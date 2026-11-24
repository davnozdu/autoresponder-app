package com.davnozdu.autoresponder.store

import android.content.Context
import com.davnozdu.autoresponder.data.EventLog
import java.io.File

/**
 * Мост к базам мессенджеров: просит модуль обновить копии и переносит из них переписку
 * в журнал.
 *
 * Зачем вообще: из уведомлений видно только то, что показала система — входящее, пока
 * робот включён, не старше пяти минут, с кнопкой «Ответить». Сообщения, которые владелец
 * написал клиенту руками, уведомлений не порождают вовсе, и в контекст LLM уходил
 * односторонний монолог клиента: робот отвечал так, будто разговора не было.
 *
 * Базы мессенджеров лежат под чужим uid с правами 0600 — приложению их не открыть. Root
 * есть у модуля, поэтому копирование делает он (`bridge.sh`), а разбор схемы остаётся
 * здесь: в shell ни схему WhatsApp, ни TL-блобы Telegram не разобрать, а в Kotlin это
 * покрывается тестами.
 *
 * Протокол — три файла в приватной папке приложения (на `/sdcard` переписка клиентов
 * была бы видна любому приложению с доступом к хранилищу):
 *   `bridge/request`   пишем «<epoch>» — обычный прогон, «<epoch> <метки>» — только эти базы
 *   `bridge/<канал>/`  копии баз
 *   `bridge/response`  «<epoch> ok|partial|none <каналы>»
 *
 * Сами копии модуль держит в ОЗУ (tmpfs поверх этой папки) и переписывает только те файлы,
 * что изменились у источника. Копия одноразовая: после перезагрузки её нет, модуль снимает
 * её заново при старте. Отсюда и правило здесь — просить обновление там, где свежесть
 * действительно нужна, а не по таймеру каждые несколько минут.
 *
 * Модуля может не быть (приложение поставили без него) или он может быть старым — тогда
 * `request` никто не читает, ответ не обновляется, и мы просто работаем по тому, что есть.
 * Автоответчик не должен переставать отвечать из-за отсутствия моста.
 */
object MsgrBridge {

    private const val DIR = "bridge"
    /**
     * Время, РАНЬШЕ которого фоновый проход не делаем.
     *
     * Раньше хранилось время последней попытки, и отсчёт шёл от неё независимо от исхода.
     * После перезагрузки это стоило часа простоя: модуль поднимает копии при старте, а
     * приложение подключается раньше (15.09 — на 44 секунды), не застаёт ничего и всё
     * равно откладывает следующий проход на час. Теперь час отсчитывается только от
     * УДАЧНОГО прохода, а после неудачного пробуем снова через [RETRY_GAP_MS].
     */
    private const val K_NEXT_TRY = "bridge_next_sync"
    private const val K_WA = "bridge_wm_wa"
    private const val K_WA2 = "bridge_wm_wa2"
    private const val K_TG = "bridge_wm_tg"

    /** Сколько ждём модуль после просьбы обновить копии. */
    private const val WAIT_MS = 12_000L
    private const val POLL_MS = 300L

    /**
     * Сколько ждём на пути ответа клиенту.
     *
     * Там ожидание идёт поверх запроса к LLM. Импорт оттуда убран (его делает prewarm() при
     * приходе сообщения), осталась только просьба демону переписать изменившиеся файлы:
     * копии лежат в ОЗУ, обычный прогон укладывается в доли секунды. Полторы секунды — с
     * запасом; не успел — отвечаем по тому, что есть.
     */
    private const val REPLY_WAIT_MS = 1_500L

    /**
     * Фоновый проход — не чаще раза в час.
     *
     * Раньше было две минуты, и будильник heartbeat дёргал мост каждые десять минут:
     * 144 полных копирования в сутки, около 26 ГБ записи на флеш ради нескольких новых
     * сообщений. Свежесть от этого не зависит — там, где она нужна (перед ответом клиенту,
     * при включении «Не беспокоить», на экране состояния), проход идёт принудительно и
     * с ожиданием. Час — это страховка на случай, если ни одно из событий не случилось.
     */
    private const val MIN_GAP_MS = 60 * 60_000L

    /**
     * Через сколько пробовать снова, если модуль не ответил.
     *
     * Совпадает с периодом будильника heartbeat — значит следующая же его отработка и будет
     * повторной попыткой, отдельного будильника не нужно.
     */
    private const val RETRY_GAP_MS = 10 * 60_000L

    /**
     * Насколько отступаем назад от водяного знака при следующем чтении.
     *
     * Знак — время снятия копии, а мессенджер записывает сообщение позже, чем стоит его
     * отметка времени (у сервера она своя). Сообщение, попавшее в базу сразу после копии,
     * но с отметкой чуть раньше, иначе не вернулось бы никогда. Перекрытие безвредно:
     * повторы отсекает дедуп в [HistoryDb].
     */
    private const val OVERLAP_MS = 900_000L

    /** Бюджет ожидания для пути ответа клиенту — см. [REPLY_WAIT_MS]. */
    fun replyWaitMs(): Long = REPLY_WAIT_MS

    private fun dir(context: Context) = File(context.filesDir, DIR)

    /** Отдельный файл настроек: водяные знаки не должны попадать в экспорт/восстановление
     *  настроек — иначе на чистой установке первый импорт решил бы, что всё уже втянуто. */
    private fun prefs(context: Context) =
        context.getSharedPreferences("autoresp_bridge", Context.MODE_PRIVATE)

    private fun since(p: android.content.SharedPreferences, key: String): Long {
        val wm = p.getLong(key, 0L)
        return if (wm <= 0L) 0L else (wm - OVERLAP_MS).coerceAtLeast(0L)
    }

    /** Есть ли мост вообще: модуль создаёт папку при старте. */
    fun available(context: Context): Boolean = dir(context).isDirectory

    /**
     * Когда модуль последний раз обновил копии — для экрана состояния.
     *
     * Берём время самого файла ответа, а не нашу отметку о попытке: попытка делается и
     * когда модуля нет, и тогда строка состояния показывала бы «всё свежо» при мёртвом
     * мосте — то есть ровно в том случае, ради которого её и смотрят.
     */
    fun lastSync(context: Context): Long = File(dir(context), "response").lastModifiedSafe()

    /**
     * Обновить копии баз и НЕ импортировать.
     *
     * Нужен там, где базу спрашивают напрямую: номер отправителя RCS ищется в копии
     * `bugle_db` по тексту сообщения (см. [RcsFinder]), и копия должна быть свежее этого
     * сообщения. Импорт в этот момент лишний — клиент ждёт ответа.
     */
    fun refresh(context: Context, vararg tags: String) {
        val app = context.applicationContext
        val d = dir(app)
        if (!d.isDirectory) return
        if (!lock.tryLock()) return
        try {
            val resp = File(d, "response")
            val before = resp.lastModifiedSafe()
            try { File(d, "request").writeText(ask(tags, false)) }
            catch (e: Exception) {
                EventLog(app).add("Мост: не удалось попросить обновление (${e.message})"); return
            }
            waitForResponse(resp, before, WAIT_MS)
        } finally { lock.unlock() }
    }

    /**
     * Обновить копии и втянуть новое заранее — пока клиенту ещё не отвечаем.
     *
     * Раньше импорт шёл на пути ответа (`historyBlock` → `sync`), и на телефоне это стоило
     * 4–7 с на каждый ответ внутри транзакции history.db. Теперь он делается здесь: сообщение
     * только что пришло, впереди окно склейки в несколько минут, и этой работы никто не ждёт.
     * Повторные вызовы в пределах [PREWARM_GAP_MS] схлопываются — на серию сообщений от одного
     * клиента достаточно одного прохода.
     */
    @Volatile private var lastPrewarmAt = 0L
    private const val PREWARM_GAP_MS = 30_000L

    fun prewarm(context: Context) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        if (now - lastPrewarmAt < PREWARM_GAP_MS) return
        lastPrewarmAt = now
        com.davnozdu.autoresponder.respond.EventQueue.submitMsg {
            sync(app, force = true, waitMs = WAIT_MS, import = true)
        }
    }

    /**
     * Текст просьбы: `<epoch>` — обычный прогон, `<epoch> <метки>` — только названные базы.
     *
     * Адресность нужна тяжёлым базам, которые в обычный прогон не входят: копия Google
     * Messages весит 17 МБ, а нужна редко — когда RCS-отправитель пришёл без номера.
     */
    /**
     * Умеет ли установленный модуль метку `now`.
     *
     * Старый `bridge.sh` (до v0.4.2) трактует второе поле запроса как имя базы: на
     * `"<epoch> now"` он не найдёт такой метки и не скопирует НИЧЕГО. Поэтому метку шлём только
     * модулю, который её понимает, — версию берём из `files/module-health`, который пишет
     * watchdog. Пока модуль не обновлён, приложение работает по-старому (просто без
     * принудительного обновления).
     */
    @Volatile private var nowSupportAt = 0L
    @Volatile private var nowSupport = false
    private fun supportsNow(context: Context): Boolean {
        val now = System.currentTimeMillis()
        if (now - nowSupportAt < 10 * 60_000L) return nowSupport
        nowSupportAt = now
        nowSupport = try {
            val health = File(context.filesDir, "module-health")
            val line = health.readLines().firstOrNull { it.startsWith("Модуль") }
            val m = Regex("v?(\\d+)\\.(\\d+)\\.(\\d+)").find(line.orEmpty())
            if (m == null) false else {
                val (a, b, c) = m.destructured
                val code = a.toInt() * 10000 + b.toInt() * 100 + c.toInt()
                code >= 402
            }
        } catch (_: Exception) { false }
        return nowSupport
    }

    /**
     * Текст просьбы: `<epoch>` — обычный прогон, `<epoch> now` — «прошу прямо сейчас»
     * (обходит троттлинг MIN_GAP в bridge.sh), `<epoch> now <метки>` — принудительно и только
     * названные базы.
     *
     * Метка `now` появилась из-за реального дефекта: приложение просит обновление перед
     * КАЖДЫМ ответом клиенту, а демон видел в такой просьбе обычную и отбрасывал её по
     * MIN_GAP=60. Приложение ждало свой таймаут впустую и оставалось со старыми копиями.
     */
    private fun ask(tags: Array<out String>, force: Boolean): String {
        val now = System.currentTimeMillis()
        val parts = ArrayList<String>(tags.size + 2)
        parts.add(now.toString())
        if (force) parts.add("now")
        tags.forEach { parts.add(it) }
        return parts.joinToString(" ")
    }

    /**
     * Синхронизацию ведём по одному. Замок, а не `@Synchronized`, потому что вызывающие
     * разные: фоновый будильник может ждать модуль до [WAIT_MS], а путь ответа клиенту
     * ждать не должен вовсе — он просто пропускает проход, если синхронизация уже идёт.
     */
    private val lock = java.util.concurrent.locks.ReentrantLock()

    /**
     * Обновить копии и втянуть новое в журнал.
     *
     * @param force игнорировать [MIN_GAP_MS] — для ручной кнопки и для включения «Не беспокоить»,
     *              когда нужно разом подобрать всё, что владелец написал за день.
     * @param wait ждать, пока модуль обновит копии.
     * @param waitMs бюджет ожидания; на пути ответа клиенту — короткий [REPLY_WAIT_MS],
     *               потому что там ожидание ложится поверх запроса к LLM.
     * @return число добавленных записей, -1 если моста нет.
     */
    fun sync(context: Context, force: Boolean = false, wait: Boolean = true,
             waitMs: Long = WAIT_MS, import: Boolean = true): Int {
        // Раньше здесь был безусловный lock.lock() — если этот вызов застаёт занятой
        // блокировку (например, тот же mетод уже идёт в другом потоке — фоновый форс-синк
        // после ре-бинда слушателя, реакция на смену DND и т.п.), он ждал БЕЗ ограничения по
        // времени, полностью игнорируя собственный [waitMs]. На пути ответа клиенту это и
        // есть свой короткий REPLY_WAIT_MS=4с — а реальный пропущенный ответ клиенту в
        // проде ждал так ~10 МИНУТ и съел весь TTL задания в очереди, пока не сорвался как
        // "устарел во время подготовки". Найдено разбором реального инцидента. tryLock с
        // тем же бюджетом восстанавливает документированный контракт: "не успели — отвечаем
        // по тому, что есть" должен относиться и к ожиданию самой блокировки, не только к
        // waitForResponse() внутри неё.
        val locked = if (wait) lock.tryLock(waitMs, java.util.concurrent.TimeUnit.MILLISECONDS) else lock.tryLock()
        if (!locked) return 0
        try {
            return syncLocked(context, force, wait, waitMs, import)
        } finally { lock.unlock() }
    }

    private fun syncLocked(context: Context, force: Boolean, wait: Boolean, waitMs: Long, import: Boolean): Int {
        val app = context.applicationContext
        val log = EventLog(app)
        val d = dir(app)
        if (!d.isDirectory) return -1

        val p = prefs(app)
        val now = System.currentTimeMillis()
        if (!force && now < p.getLong(K_NEXT_TRY, 0L)) return 0

        val resp = File(d, "response")
        val before = resp.lastModifiedSafe()
        // Пишем в request — модуль слушает его через inotifyd и копирует базы. Именно
        // ЗАПИСЬ, а не setLastModified: тот на части файловых систем молча возвращает false,
        // и просьба не уходила бы вовсе.
        val req = File(d, "request")
        // Метку `now` шлём только модулю, который её понимает (см. supportsNow): старый
        // bridge.sh принял бы её за имя базы и не скопировал бы ничего.
        val useNow = force && supportsNow(app)
        val asked = try {
            req.writeText(ask(emptyArray(), useNow))
            true
        } catch (e: Exception) {
            log.add("Мост: не удалось попросить обновление (${e.message})"); false
        }
        if (asked && wait) waitForResponse(resp, before, waitMs)

        var total = 0
        // Импорт — самая дорогая часть прохода (на телефоне замерено 4–7 с: до 4000 строк
        // на базу и 2–3 запроса в history.db на строку). На пути ответа клиенту он не нужен:
        // там важны только уже перенесённые сообщения, а свежие подтягивает prewarm() в
        // фоновой полосе, пока идёт окно склейки.
        if (import) {
            val wa1 = File(d, "whatsapp/msgstore.db")
            val wa2 = File(d, "whatsapp2/msgstore.db")
            val tg = File(d, "telegram/cache4.db")
            val r1 = importOne(app, wa1, "whatsapp", K_WA, p)
            val r2 = importOne(app, wa2, "whatsapp", K_WA2, p)
            val r3 = importTelegram(app, tg, p)
            r1?.let { total += it }; r2?.let { total += it }; r3?.let { total += it }
            // null значит «копии нет или она не открылась». Первое — уборка в простое
            // (bridge.sh удаляет тяжёлые снимки после 15 минут тишины), второе — снимок снят
            // на живой базе. И то и другое лечится одной повторной просьбой: мост снимет
            // свежую копию, второй импорт обычно проходит (31.10 07:27: «файла нет»).
            fun configured(f: File) = f.parentFile?.isDirectory == true
            val retry = (r1 == null && configured(wa1)) || (r2 == null && configured(wa2)) ||
                (r3 == null && configured(tg))
            // Без ожидания повтор бессмысленен: мост ещё не успел снять новую копию, и второй
            // импорт споткнулся бы о ту же самую. Тогда просьба уйдёт со следующим проходом.
            if (retry && wait) {
                val before2 = resp.lastModifiedSafe()
                val asked2 = runCatching { req.writeText(ask(emptyArray(), supportsNow(app))) }.isSuccess
                if (asked2 && wait) waitForResponse(resp, before2, waitMs)
                if (r1 == null && configured(wa1)) importOne(app, wa1, "whatsapp", K_WA, p)?.let { total += it }
                if (r2 == null && configured(wa2)) importOne(app, wa2, "whatsapp", K_WA2, p)?.let { total += it }
                if (r3 == null && configured(tg)) importTelegram(app, tg, p)?.let { total += it }
            }
        }

        // Модуль ответил — значит копии свежие, и целый час трогать его незачем. Не ответил
        // (не запущен, раздел ещё не расшифрован, просьба не записалась) — пробуем снова
        // скоро: иначе после перезагрузки журнал стоит до следующего часа.
        val answered = when {
            !asked -> false
            !wait -> true
            else -> resp.lastModifiedSafe() > before
        }
        if (import) {
            p.edit().putLong(K_NEXT_TRY, now + if (answered) MIN_GAP_MS else RETRY_GAP_MS).apply()
        }
        if (total > 0) log.add("Мост: добавлено $total сообщений в журнал")
        return total
    }

    /** Ждём, пока модуль перепишет response. Нет ответа — работаем по прошлым копиям. */
    private fun waitForResponse(resp: File, before: Long, budget: Long) {
        val until = System.currentTimeMillis() + budget
        while (System.currentTimeMillis() < until) {
            if (resp.lastModifiedSafe() > before) return
            try { Thread.sleep(POLL_MS) } catch (_: InterruptedException) { return }
        }
    }

    private fun File.lastModifiedSafe(): Long = try { lastModified() } catch (_: Exception) { 0L }

    private fun importOne(context: Context, db: File, channel: String, key: String,
                          p: android.content.SharedPreferences): Int? {
        if (!db.exists()) return null
        val r = WaImporter.import(context, db, channel, since(p, key))
        p.edit().putString("health_${db.parentFile?.name}", if(r.added<0) "Ошибка импорта" else "Импорт OK · ${java.text.SimpleDateFormat("dd.MM HH:mm",java.util.Locale.getDefault()).format(java.util.Date())} · +${r.added}").apply()
        if (r.added < 0) return null
        // Водяной знак — по timestamp последней ПРОСМОТРЕННОЙ строки прохода (r.lastTs), а
        // не по mtime копии: SQL режет проход на 4000 строк, и при большой первичной истории
        // mtime сразу перепрыгивал бы весь backlog, теряя навсегда всё за пределами первых
        // 4000. r.lastTs == -1 — проход не вернул ни одной строки (реально нечего импортить),
        // тогда безопасно и эффективнее продвинуться до mtime, а не пере-сканировать 120 дней
        // на каждом следующем проходе.
        p.edit().putLong(key, if (r.lastTs >= 0) r.lastTs else db.lastModifiedSafe()).apply()
        return r.added
    }

    private fun importTelegram(context: Context, db: File,
                               p: android.content.SharedPreferences): Int? {
        if (!db.exists()) return null
        val r = TgImporter.import(context, db, since(p, K_TG))
        p.edit().putString("health_${db.parentFile?.name}", if(r.added<0) "Ошибка импорта" else "Импорт OK · ${java.text.SimpleDateFormat("dd.MM HH:mm",java.util.Locale.getDefault()).format(java.util.Date())} · +${r.added}").apply()
        if (r.added < 0) return null
        p.edit().putLong(K_TG, if (r.lastTs >= 0) r.lastTs else db.lastModifiedSafe()).apply()
        return r.added
    }
    fun health(context: Context): String {
        val p=prefs(context)
        val response=runCatching { File(dir(context),"response").readText().trim() }.getOrDefault("Нет ответа")
        return "Мост: $response\n" + listOf("whatsapp","whatsapp2","telegram").joinToString("\n") { tag ->
            "$tag: " + p.getString("health_$tag", "Ещё не импортирован / источник отсутствует")
        }
    }

}
