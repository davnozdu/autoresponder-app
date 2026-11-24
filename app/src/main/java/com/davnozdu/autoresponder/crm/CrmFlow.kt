package com.davnozdu.autoresponder.crm

import android.content.Context
import com.davnozdu.autoresponder.data.EventLog
import com.davnozdu.autoresponder.data.Settings

/**
 * Разговор о статусе заказа.
 *
 * Факты собираются кодом, а не моделью: придуманное «будет готов завтра» породит не
 * меньше звонков, а больше — то есть ровно обратное тому, ради чего всё затевалось.
 * LLM здесь не участвует; ей достаётся [promptBlock] на случай, когда клиент спросил
 * не про статус, но заказ у него есть — тогда пусть говорит своими словами, зная факты.
 *
 * Порядок разговора:
 *   вопрос → статус (или «про какой заказ?») → клиент пишет ДА → вопрос уходит мастеру.
 */
object CrmFlow {

    /** Запасной срок жизни ответа — когда отпечатка нет (старая CRM, номер вне реестра). */
    private const val CACHE_MS = 5 * 60_000L
    /** Отпечаток есть — ответ верен, пока он не изменился; сутки стоят как страховка. */
    private const val CACHE_STAMPED_MS = 24 * 60 * 60_000L

    private data class Cached(val at: Long, val stamp: String, val value: CrmLookup)
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Cached>()

    /* ---------------- Определение вопроса ---------------- */

    // Слова о предмете разговора и слова о его состоянии. Требуем и то, и другое:
    // одно «когда» есть и в «когда вы работаете?», на который отвечать статусом нельзя.
    private val subject = listOf(
        "заказ", "ремонт", "устройств", "телефон", "ноутбук", "планшет", "часы", "приняли",
        "zakázk", "zakazk", "oprav", "telefon", "notebook", "zařízen", "zarizen",
        "order", "repair", "device", "laptop", "phone")
    private val state = listOf(
        "готов", "статус", "когда", "что с", "как там", "что там", "срок", "долго", "ещё не",
        "hotov", "stav", "kdy", "jak dlouho", "termín", "termin",
        "ready", "status", "when", "how long", "eta", "done")

    private fun norm(t: String) = t.lowercase().replace('ё', 'е')

    fun looksLikeStatusQuestion(text: String): Boolean {
        val t = norm(text)
        if (t.length > 400) return false          // длинное письмо — это не «ну что там?»
        val hasSubject = subject.any { it in t }
        val hasState = state.any { it in t }
        return hasSubject && hasState
    }

    private val yesWords = listOf(
        "да", "ага", "давай", "давайте", "конечно",
        "ano", "jo", "chci",
        "yes", "yep", "okay", "ok", "sure", "+", "👍", "✅")

    /**
     * Согласие позвать мастера и, если клиент его дописал, сам вопрос.
     *
     * Клиента просят написать «ДА и следом ваш вопрос», поэтому длина сообщения больше
     * ничего не решает — важно, что оно начинается со слова согласия. Остаток строки
     * и уходит мастеру: свежий вопрос полезнее того, с которого начался разговор.
     *
     * @return null, если согласия нет; иначе вопрос (может быть пустым).
     */
    fun yesWithQuestion(text: String): String? {
        val t = norm(text).trimStart()
        for (w in yesWords) {
            if (!t.startsWith(w)) continue
            val rest = t.substring(w.length)
            // «да» — согласие, «даже», «давление» — нет: за словом должен идти
            // разделитель или конец строки.
            if (rest.isNotEmpty() && (rest[0].isLetter() || rest[0].isDigit())) continue
            return rest.trimStart(' ', ',', '.', '!', ':', ';', '-', '—', '\n').trim()
        }
        return null
    }

    fun isYes(text: String): Boolean = yesWithQuestion(text) != null

    /* ---------------- Сопоставление заказа ---------------- */

    /**
     * Какой из заказов имеет в виду клиент.
     *
     * Смотрим тремя способами: цифры («42», «0042», «ZK-2026-0042»), слово из названия
     * устройства («ноутбук») и порядковый номер в списке. Совпал ровно один — он и есть;
     * совпало несколько — не угадываем.
     */
    fun match(text: String, records: List<CrmRecord>): CrmRecord? {
        if (records.isEmpty()) return null
        if (records.size == 1 && numbersIn(text).isEmpty()) return null
        val t = norm(text)
        val hits = LinkedHashSet<CrmRecord>()

        for (d in numbersIn(text)) {
            for (r in records) {
                val rd = r.number.filter { it.isDigit() }
                if (rd.isNotEmpty() && d.length >= 2 && rd.endsWith(d)) hits.add(r)
            }
        }
        if (hits.size == 1) return hits.first()

        for (r in records) {
            val words = norm(r.device).split(' ', '-', ',').filter { it.length >= 4 }
            if (words.any { it in t }) hits.add(r)
        }
        if (hits.size == 1) return hits.first()

        // Порядковый номер — только если в тексте больше ничего похожего на выбор.
        if (hits.isEmpty()) {
            val ord = when {
                t.startsWith("перв") || t.trim() == "1" -> 0
                t.startsWith("втор") || t.trim() == "2" -> 1
                t.startsWith("трет") || t.trim() == "3" -> 2
                else -> -1
            }
            if (ord in records.indices) return records[ord]
        }
        return null
    }

    /** Цифровые куски длиннее одного знака: «ZK-2026-0042» → 2026, 0042. */
    private fun numbersIn(text: String): List<String> =
        Regex("\\d{2,}").findAll(text).map { it.value }.toList()

    /* ---------------- Данные из CRM ---------------- */

    /**
     * Что в работе у этого человека, или null — если спрашивать не нужно либо не вышло.
     *
     * Кеш держится не на времени, а на отпечатке состояния из реестра. Раньше ответ жил
     * пять минут: дольше — риск сказать про уже закрытый заказ, короче — запрос в CRM на
     * каждое «ну что там?». Теперь реестр (условный запрос, обычно пустой ответ 304)
     * сообщает, у кого что-то изменилось, и выброшен будет ровно этот номер.
     *
     * Перед ответом реестр при необходимости досинхронизируется: вопрос о статусе приходит
     * несколько раз в день, лишние 200 мс на пустой 304 дешевле устаревшего ответа.
     */
    fun lookup(context: Context, phones: List<String>): CrmLookup? {
        val s = Settings(context)
        if (!s.crmReady) return null
        CrmRoster.sync(context)
        if (!CrmRoster.shouldAsk(context, phones)) return null

        // Найденный клиент без активных записей — тоже ответ: карточке звонящего нужно имя.
        // Раньше он выбрасывался (условие требовало непустой список работ), хотя поле name
        // в CrmLookup заведено ровно для этого, и из кеша тот же ответ имя возвращал —
        // ветки расходились. Держим запасным: если у другого номера работы есть, покажем их.
        var nameOnly: CrmLookup? = null
        for (p in phones) {
            val key = p.filter { it.isDigit() }.takeLast(9)
            if (key.length < 6) continue
            val stamp = CrmRoster.stampFor(context, p)
            var answeredFromCache = false
            cache[key]?.let { c ->
                val age = System.currentTimeMillis() - c.at
                val fresh = if (stamp.isNotEmpty() && c.stamp == stamp) age < CACHE_STAMPED_MS
                            else age < CACHE_MS
                if (fresh) {
                    answeredFromCache = true
                    if (c.value.found) {
                        if (c.value.records.isNotEmpty()) return c.value
                        if (nameOnly == null) nameOnly = c.value
                    }
                }
            }
            // Свежий ответ «не найден» — не повод бросать остальные номера человека.
            if (answeredFromCache) continue
            val res = CrmApi.lookup(context, p) ?: continue
            cache[key] = Cached(System.currentTimeMillis(), stamp, res)
            if (res.found) {
                if (res.records.isNotEmpty()) return res
                if (nameOnly == null) nameOnly = res
            }
        }
        return nameOnly
    }

    /**
     * Карточка звонящего без сети: работы — из свежего кеша ответов, имя — из справочника,
     * скачанного вместе с реестром (crm_names.txt). Это то, что показывается сразу при
     * звонке; [callerCard] потом дополняет карточку работами, если их не было в кеше.
     * null — ничего про номер не знаем.
     */
    fun cachedCard(context: Context, phones: List<String>): CrmLookup? {
        if (!Settings(context).crmReady) return null
        val now = System.currentTimeMillis()
        var named: CrmLookup? = null
        for (p in phones) {
            val key = p.filter { it.isDigit() }.takeLast(9)
            if (key.length < 6) continue
            val dirName = CrmRoster.nameFor(context, p)
            cache[key]?.let { c ->
                val stamp = CrmRoster.stampFor(context, p)
                val fresh = if (stamp.isNotEmpty() && c.stamp == stamp) now - c.at < CACHE_STAMPED_MS
                            else now - c.at < CACHE_MS
                if (fresh && c.value.found) {
                    val v = withName(c.value, dirName)
                    if (v.records.isNotEmpty()) return v
                    if (named == null && v.name.isNotBlank()) named = v
                }
            }
            if (named == null && dirName.isNotBlank()) named = CrmLookup(true, "", emptyList(), dirName)
        }
        return named
    }

    /**
     * Полные данные для карточки звонящего: то же, что [cachedCard], плюс работы, за
     * которыми при пустом кеше приходится сходить в CRM ([lookup]: условный запрос реестра
     * раз в 15 минут и запрос по номеру клиента из реестра). Поэтому вызывается ПОСЛЕ того,
     * как карточка из [cachedCard] уже на экране, — имя не ждёт сети. Клиент без работы в
     * процессе узнаётся по справочнику — живая жалоба «клиент в CRM есть, а на карточке
     * только номер».
     */
    fun callerCard(context: Context, phones: List<String>): CrmLookup? {
        lookup(context, phones)?.let { found ->
            val dirName = phones.firstNotNullOfOrNull { CrmRoster.nameFor(context, it).ifBlank { null } }.orEmpty()
            return withName(found, dirName)
        }
        return cachedCard(context, phones)
    }

    /** Имя из ответа CRM в приоритете; пустое (CRM старой версии) — берём из справочника. */
    private fun withName(v: CrmLookup, dirName: String): CrmLookup =
        if (v.name.isBlank() && dirName.isNotBlank()) v.copy(name = dirName) else v

    /**
     * Показывать ли карточку на этот номер. Клиент — номер в реестре (работа в процессе)
     * или в справочнике имён (клиент вообще). Если реестр несвежий (синк отвалился), «не
     * знаем» не значит «не клиент»: карточку с номером лучше показать лишний раз.
     */
    fun isCardWorthy(context: Context, phone: String): Boolean =
        CrmRoster.contains(context, phone) || CrmRoster.nameFor(context, phone).isNotBlank() ||
            !CrmRoster.isFresh(context)

    /** Забыть ответ по одному номеру (у него в CRM что-то изменилось). */
    fun invalidate(phoneKey: String) {
        cache.remove(phoneKey.filter { it.isDigit() }.takeLast(9))
    }

    fun invalidateAll() = cache.clear()

    /** Сколько ответов сейчас в памяти. Ноль — процесс только поднялся, работать нечем. */
    fun cachedCount(): Int = cache.size

    /** Положить ответ по номеру в память заранее, чтобы карточка звонящего собралась без сети. */
    fun warm(context: Context, phone: String) { lookup(context, listOf(phone)) }

    /** В CRM чешский обозначен как «cz», в приложении — «cs». */
    private fun crmLang(v: String) = if (v.equals("cz", true)) "cs" else v.lowercase()

    /* ---------------- Разговор ---------------- */

    /**
     * Готовый ответ или null, если случай не наш и отвечать надо как обычно.
     *
     * @param key  ключ человека (тот же, что у истории), под ним живёт состояние разговора
     */
    fun answer(context: Context, key: String, phones: List<String>, text: String,
               channel: String, lang: String): String? {
        val s = Settings(context)
        if (!s.crmReady) return null
        val log = EventLog(context)

        val st = CrmState.get(context, key)
        // Язык разговора выбирается один раз (карточка клиента важнее определения по
        // тексту) и держится до конца: иначе ответ «ДА» латиницей уводил бы переписку
        // на английский посреди чешского разговора.
        val talk = st?.lang?.ifBlank { null } ?: lang

        // 1. Мы спрашивали, про какой заказ речь.
        if (st != null && st.kind == CrmState.Kind.CHOICE) {
            val picked = match(text, st.records)
            if (picked != null) {
                CrmState.put(context, key, CrmState.Kind.ASK, listOf(picked), st.question, talk)
                log.add("CRM[$key] выбран заказ ${picked.number}")
                return CrmText.status(picked, talk)
            }
            if (st.retries < 1) {
                CrmState.put(context, key, CrmState.Kind.CHOICE, st.records, st.question, talk, st.retries + 1)
                return CrmText.choose(st.records, talk)
            }
            // Второй промах — не мучаем: отдаём всё разом и переводим в ASK, т.к. CrmText.all()
            // явно предлагает ответить «ДА» для связи с мастером.
            CrmState.put(context, key, CrmState.Kind.ASK, st.records, st.question, talk)
            log.add("CRM[$key] выбор не удался, отдаю все статусы")
            return CrmText.all(st.records, talk)
        }

        // 2. Мы предложили позвать мастера.
        val yes = if (st != null && st.kind == CrmState.Kind.ASK) yesWithQuestion(text) else null
        if (yes != null) {
            val rec = st!!.records.firstOrNull()
            if (rec == null) { CrmState.clear(context, key); return null }
            if (!rec.canAsk) { CrmState.clear(context, key); return CrmText.askClosed(talk) }
            val phone = phones.firstOrNull { it.filter { c -> c.isDigit() }.length >= 6 }
                ?: run { CrmState.clear(context, key); return null }
            // Клиент дописал вопрос после «ДА» — уходит он; иначе тот, с которого
            // начался разговор.
            val question = yes.ifBlank { st.question }
            val err = CrmApi.ask(context, phone, rec.entity, rec.id, question, channel)
            log.add("CRM[$key] вопрос мастеру по ${rec.number}: ${err ?: "принят"}")
            // Стираем состояние только при успехе: если CRM не ответила, клиент сможет повторить «ДА».
            if (err == null) {
                CrmState.clear(context, key)
                return CrmText.asked(talk)
            }
            return CrmText.askFailed(talk)
        }

        // 3. Новый вопрос о статусе.
        val hasNumber = numbersIn(text).isNotEmpty()
        if (!looksLikeStatusQuestion(text) && !hasNumber) return null

        val res = lookup(context, phones) ?: return null
        if (!res.found || res.records.isEmpty()) return null
        // Язык карточки клиента важнее определения по тексту: мастерская проставила его
        // осознанно. Карточка молчит — берём язык сообщения, а если и он не определился,
        // LangDetect вернул язык по умолчанию (у мастерской чешский).
        val l = if (res.lang.isNotBlank()) crmLang(res.lang) else lang

        // Номер заказа прямо в сообщении — отвечаем сразу про него, ничего не переспрашивая.
        match(text, res.records)?.let { rec ->
            CrmState.put(context, key, CrmState.Kind.ASK, listOf(rec), text, l)
            log.add("CRM[$key] статус по номеру из сообщения: ${rec.number}")
            return CrmText.status(rec, l)
        }

        if (res.records.size == 1) {
            val rec = res.records.first()
            CrmState.put(context, key, CrmState.Kind.ASK, listOf(rec), text, l)
            log.add("CRM[$key] статус: ${rec.number} — ${rec.label}")
            return CrmText.status(rec, l)
        }

        CrmState.put(context, key, CrmState.Kind.CHOICE, res.records, text, l)
        log.add("CRM[$key] активных записей ${res.records.size}, спрашиваю про какую")
        return CrmText.choose(res.records, l)
    }

    /**
     * Факты для промпта — когда клиент известен и заказ у него есть, но спросил он не
     * про статус. Пусть модель говорит своими словами, но с опорой на действительность.
     */
    fun promptBlock(context: Context, phones: List<String>): String {
        val res = lookup(context, phones) ?: return ""
        if (!res.found || res.records.isEmpty()) return ""
        val lines = res.records.joinToString("\n") { r ->
            val last = if (r.lastLabel != null) ", last update: ${r.lastLabel}" else ""
            "- ${if (r.entity == "claim") "claim" else "repair order"} ${r.number}" +
            (if (r.device.isNotBlank()) " (${r.device})" else "") + ": ${r.label}$last"
        }
        return "\nCRM — this client has work in progress right now:\n$lines\n" +
               "Mention it only if it fits the question. Never invent numbers, dates or prices.\n"
    }
}
