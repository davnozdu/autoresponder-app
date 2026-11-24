package com.davnozdu.autoresponder.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Синхронные настройки на SharedPreferences — удобно читать из сервисов/ресиверов.
 */
class Settings(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("autoresp", Context.MODE_PRIVATE)

    // --- уведомления ---
    var notificationsEnabled: Boolean
        get() = sp.getBoolean(K_NOTIF_ON, true)
        set(v) = sp.edit().putBoolean(K_NOTIF_ON, v).apply()

    // пауза авто-ответа: 0=нет, 1=до следующего DND, 2=до перезагрузки
    var pauseMode: Int
        get() = sp.getInt(K_PAUSE_MODE, 0)
        set(v) = sp.edit().putInt(K_PAUSE_MODE, v).apply()
    var pauseBootMarker: Long
        get() = sp.getLong(K_PAUSE_BOOT, 0L)
        set(v) = sp.edit().putLong(K_PAUSE_BOOT, v).apply()
    var dndWasOn: Boolean
        get() = sp.getBoolean(K_DND_WAS_ON, false)
        set(v) = sp.edit().putBoolean(K_DND_WAS_ON, v).apply()
    // уведомления ЧС: 0=выкл, 1=через N мин, 2=сводка за день
    var blNotifMode: Int
        get() = sp.getInt(K_BLN_MODE, 1)
        set(v) = sp.edit().putInt(K_BLN_MODE, v).apply()
    var blNotifDelayMin: Int
        get() = sp.getInt(K_BLN_DELAY, 60)
        set(v) = sp.edit().putInt(K_BLN_DELAY, v).apply()
    var blDailyTimeMin: Int
        get() = sp.getInt(K_BLN_DAILY, 9 * 60)
        set(v) = sp.edit().putInt(K_BLN_DAILY, v).apply()
    var blAlarmSet: Boolean
        get() = sp.getBoolean(K_BLN_ALARM, false)
        set(v) = sp.edit().putBoolean(K_BLN_ALARM, v).apply()
    var lastDndOnTime: Long
        get() = sp.getLong(K_DND_ON_TS, 0L)
        set(v) = sp.edit().putLong(K_DND_ON_TS, v).apply()

    // --- общий вкл/выкл ---
    var enabled: Boolean
        get() = sp.getBoolean(K_ENABLED, true)
        set(v) = sp.edit().putBoolean(K_ENABLED, v).apply()

    // --- когда считаем, что «закрыто» ---
    /** реагировать, если включён системный DND */
    var triggerOnDnd: Boolean
        get() = sp.getBoolean(K_TRIG_DND, true)
        set(v) = sp.edit().putBoolean(K_TRIG_DND, v).apply()

    /** реагировать по собственному расписанию (ночной режим) */
    var triggerOnSchedule: Boolean
        get() = sp.getBoolean(K_TRIG_SCHED, true)
        set(v) = sp.edit().putBoolean(K_TRIG_SCHED, v).apply()

    // режим расписания: 0 = закрытое окно (start..end), 1 = рабочие часы/дни
    var scheduleMode: Int
        get() = sp.getInt(K_SCHED_MODE, 0)
        set(v) = sp.edit().putInt(K_SCHED_MODE, v).apply()
    var workStartMin: Int
        get() = sp.getInt(K_WORK_START, 8 * 60)
        set(v) = sp.edit().putInt(K_WORK_START, v).apply()
    var workEndMin: Int
        get() = sp.getInt(K_WORK_END, 17 * 60)
        set(v) = sp.edit().putInt(K_WORK_END, v).apply()
    // битовая маска рабочих дней (Calendar.DAY_OF_WEEK 1..7); деф Пн-Пт = 124
    var workDaysMask: Int
        get() = sp.getInt(K_WORK_DAYS, 124)
        set(v) = sp.edit().putInt(K_WORK_DAYS, v).apply()

    /** начало окна «закрыто», минуты от полуночи (напр. 21:00 = 1260) */
    var scheduleStartMin: Int
        get() = sp.getInt(K_SCHED_START, 21 * 60)
        set(v) = sp.edit().putInt(K_SCHED_START, v).apply()

    /** конец окна «закрыто», минуты от полуночи (напр. 09:00 = 540) */
    var scheduleEndMin: Int
        get() = sp.getInt(K_SCHED_END, 9 * 60)
        set(v) = sp.edit().putInt(K_SCHED_END, v).apply()

    // --- скрининг звонков: своё расписание, независимое от расписания «закрыто» ---
    /** Включён ли интерактивный скрининг (карточка «Принять»/«Отклонить» в рабочее время). */
    var screeningEnabled: Boolean
        get() = sp.getBoolean(K_SCREEN_ENABLED, false)
        set(v) = sp.edit().putBoolean(K_SCREEN_ENABLED, v).apply()

    /** При входе в DND — выключить скрининг (весь трафик молча на автоответчик, личное время);
     *  при выходе из DND — включить обратно. См. AutoNotifications.onDndChanged. */
    var autoScreeningByDnd: Boolean
        get() = sp.getBoolean(K_AUTO_SCREEN_DND, false)
        set(v) = sp.edit().putBoolean(K_AUTO_SCREEN_DND, v).apply()

    /** Битовая маска дней скрининга (Calendar.DAY_OF_WEEK 1..7), по умолчанию Пн-Пт = 124. */
    var screeningWorkDaysMask: Int
        get() = sp.getInt(K_SCREEN_DAYS, 124)
        set(v) = sp.edit().putInt(K_SCREEN_DAYS, v).apply()

    var screeningStartMin: Int
        get() = sp.getInt(K_SCREEN_START, 9 * 60)
        set(v) = sp.edit().putInt(K_SCREEN_START, v).apply()

    var screeningEndMin: Int
        get() = sp.getInt(K_SCREEN_END, 18 * 60)
        set(v) = sp.edit().putInt(K_SCREEN_END, v).apply()

    // --- маска стран, раздельно по SIM ---
    // Номер обслуживается, если попал в список ЛЮБОЙ из карт; с какой карты отвечаем —
    // определяет то, в чей список он попал (см. slotForNumber).
    private fun prefixList(key: String, def: String): List<String> =
        (sp.getString(key, def) ?: def).split(",").map { it.trim() }.filter { it.isNotEmpty() }

    // Миграция со старой ОБЩЕЙ маски: она достаётся той карте, которая уже была выбрана для
    // отправки. Иначе у всех, у кого стояла SIM2, ответы после обновления ушли бы с SIM1.
    private fun legacyMask() = sp.getString(K_PREFIXES, "+420") ?: "+420"

    /** Используется ли SIM1 для автоответа (карту можно выключить целиком). */
    var sim1Enabled: Boolean
        get() = sp.getBoolean(K_SIM1_ON, smsSlot == 0 || prefixList(K_PREFIXES_S1, "").isNotEmpty())
        set(v) = sp.edit().putBoolean(K_SIM1_ON, v).apply()

    /** Используется ли SIM2 для автоответа. */
    var sim2Enabled: Boolean
        get() = sp.getBoolean(K_SIM2_ON, smsSlot == 1 || prefixList(K_PREFIXES_S2, "").isNotEmpty())
        set(v) = sp.edit().putBoolean(K_SIM2_ON, v).apply()

    /** Префиксы, которые обслуживает SIM1 (пусто, если карта выключена). */
    var prefixesSim1: List<String>
        get() = if (!sim1Enabled) emptyList()
                else prefixList(K_PREFIXES_S1, if (smsSlot == 0) legacyMask() else "")
        set(v) = sp.edit().putString(K_PREFIXES_S1, v.joinToString(",")).apply()

    /** Префиксы, которые обслуживает SIM2 (пусто, если карта выключена). */
    var prefixesSim2: List<String>
        get() = if (!sim2Enabled) emptyList()
                else prefixList(K_PREFIXES_S2, if (smsSlot == 1) legacyMask() else "")
        set(v) = sp.edit().putString(K_PREFIXES_S2, v.joinToString(",")).apply()

    /** Сырые списки для UI: показываем введённое даже у выключенной карты. */
    fun prefixesRaw(slot: Int): List<String> =
        if (slot == 0) prefixList(K_PREFIXES_S1, if (smsSlot == 0) legacyMask() else "")
        else prefixList(K_PREFIXES_S2, if (smsSlot == 1) legacyMask() else "")

    /** Префиксы, попавшие в оба списка сразу — конфликт правил (для предупреждения в UI). */
    fun conflictingPrefixes(): List<String> {
        fun norm(p: String) = (if (p.startsWith("+")) p else "+$p").trim()
        val a = prefixesRaw(0).map(::norm).toSet()
        val b = prefixesRaw(1).map(::norm).toSet()
        return (a intersect b).sorted()
    }

    /** Общая маска: объединение правил ВКЛЮЧЁННЫХ карт (кому вообще отвечаем). */
    val allowedPrefixes: List<String>
        get() = (prefixesSim1 + prefixesSim2).distinct()

    /** SIM по умолчанию с оглядкой на выключенные карты. */
    private val effectiveDefaultSlot: Int
        get() = when {
            smsSlot == 0 && sim1Enabled -> 0
            smsSlot == 1 && sim2Enabled -> 1
            sim2Enabled -> 1
            sim1Enabled -> 0
            else -> smsSlot          // обе выключены — отвечать всё равно некому
        }

    /**
     * Слот SIM для ответа этому номеру: 0 = SIM1, 1 = SIM2.
     *
     * Выигрывает САМОЕ ДЛИННОЕ подходящее правило: если у SIM1 стоит «+4», а у SIM2 «+420»,
     * номер +420… уйдёт с SIM2 как с более точного совпадения. При полностью одинаковом
     * префиксе в обоих списках спор решается в пользу SIM по умолчанию — так поведение
     * предсказуемо, а не зависит от порядка проверки.
     */
    fun slotForNumber(number: String?): Int {
        val n = com.davnozdu.autoresponder.rules.PhoneMask.normalize(number) ?: return effectiveDefaultSlot
        fun bestMatch(list: List<String>): Int = list.mapNotNull { p ->
            val pp = if (p.startsWith("+")) p else "+$p"
            if (n.startsWith(pp)) pp.length else null
        }.maxOrNull() ?: -1

        val m1 = bestMatch(prefixesSim1)
        val m2 = bestMatch(prefixesSim2)
        return when {
            m1 < 0 && m2 < 0 -> effectiveDefaultSlot
            m1 == m2 -> effectiveDefaultSlot      // одинаковые правила — решает карта по умолчанию
            m2 > m1 -> 1
            else -> 0
        }
    }

    // --- Избранные: ОДИН список на все каналы (звонки, SMS, WhatsApp, Telegram) ---
    // Раньше номера и имена жили в двух списках, и одного человека приходилось вписывать
    // дважды: в SMS приходит номер, а WhatsApp/Telegram кладут в уведомление имя контакта
    // из книги (не @username и не никнейм профиля), для незнакомца — номер в своём формате.
    // Запись — имя, номер или маска; как именно она сопоставляется, показывает NameMatch.
    var favorites: List<String>
        get() {
            if (sp.contains(K_EXCLUDED)) mergeLegacyNumbers()
            return sp.getString(K_EXCL_NAMES, "")!!
                .split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        }
        set(v) = sp.edit().putString(K_EXCL_NAMES, v.joinToString("\n")).apply()

    /** Разовый перенос старого списка номеров в общий; старый ключ после этого не нужен. */
    private fun mergeLegacyNumbers() {
        val old = sp.getString(K_EXCLUDED, "")!!
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        sp.edit().remove(K_EXCLUDED).apply()   // синхронно в памяти — рекурсии в геттере нет
        if (old.isNotEmpty()) addFavorites(old)
    }

    fun addFavorite(entry: String) { addFavorites(listOf(entry)) }

    /**
     * Добавить сразу несколько записей (импорт из телефонной книги). Возвращает,
     * сколько реально добавлено — остальные уже были в списке.
     */
    fun addFavorites(entries: List<String>): Int {
        val cur = favorites.toMutableList()
        var added = 0
        for (raw in entries) {
            val n = com.davnozdu.autoresponder.rules.PhoneMask
                .canonical(raw.replace("\n", " "))
            if (n.isEmpty()) continue
            // Тот же номер в другом формате («+31 6 1234 5678» и «31612345678») — не дубликат
            // по тексту, но один и тот же человек. Второй раз не добавляем.
            val exists = cur.any {
                it.equals(n, true) ||
                com.davnozdu.autoresponder.rules.PhoneMask.sameNumber(it, n)
            }
            if (!exists) { cur.add(n); added++ }
        }
        if (added > 0) favorites = cur
        return added
    }

    fun removeFavorite(entry: String) {
        favorites = favorites.filterNot { it.equals(entry.trim(), true) }
    }

    /**
     * Отправитель в списке избранных: имя, номер или маска.
     *
     * Сравнение без учёта регистра и префикса @, с поддержкой масок (`*`, `?`) — см.
     * [com.davnozdu.autoresponder.rules.NameMatch]. Если обе стороны похожи на номер —
     * сравниваем по цифрам, а не посимвольно: формат у книги, мессенджера и ручного
     * ввода разный.
     */
    fun isFavorite(sender: String?): Boolean {
        if (sender.isNullOrBlank()) return false
        return favorites.any { com.davnozdu.autoresponder.rules.NameMatch.matches(sender, it) }
    }

    /** Есть ли в списке записи, которые сопоставляются как имя (тогда нужен поиск в книге). */
    fun favoritesHaveNames(): Boolean =
        favorites.any { !com.davnozdu.autoresponder.rules.PhoneMask.looksLikeNumber(it) }

    /** не отвечать звёздным (избранным) контактам телефона */
    var excludeStarred: Boolean
        get() = sp.getBoolean(K_EXCL_STARRED, true)
        set(v) = sp.edit().putBoolean(K_EXCL_STARRED, v).apply()

    /** не отвечать любым контактам из телефонной книги */
    var excludeContacts: Boolean
        get() = sp.getBoolean(K_EXCL_CONTACTS, false)
        set(v) = sp.edit().putBoolean(K_EXCL_CONTACTS, v).apply()

    /** уважать приоритетных отправителей режима «Не беспокоить» */
    var respectDndPriority: Boolean
        get() = sp.getBoolean(K_RESPECT_DND, true)
        set(v) = sp.edit().putBoolean(K_RESPECT_DND, v).apply()

    // --- отвечать на звонки / SMS ---
    var respondCalls: Boolean
        get() = sp.getBoolean(K_RESP_CALLS, true)
        set(v) = sp.edit().putBoolean(K_RESP_CALLS, v).apply()

    var respondSms: Boolean
        get() = sp.getBoolean(K_RESP_SMS, true)
        set(v) = sp.edit().putBoolean(K_RESP_SMS, v).apply()

    /** При подключённой Bluetooth-гарнитуре звонки НЕ от избранных всегда идут на голосовой
     *  автоответчик, независимо от открытых/закрытых часов и режима SMS/голос. */
    var headsetForceAnswer: Boolean
        get() = sp.getBoolean(K_HEADSET_FORCE_ANSWER, false)
        set(v) = sp.edit().putBoolean(K_HEADSET_FORCE_ANSWER, v).apply()

    // --- голосовой автоответчик ---
    /** Как обрабатывать входящий ЗВОНОК в закрытом режиме: 0 = ответ по SMS (как раньше),
     *  1 = голосовой автоответчик. Чёрный список всегда идёт на голос независимо от этого. */
    var callClosedMode: Int
        get() = sp.getInt(K_AM_CLOSED_MODE, 0)
        set(v) = sp.edit().putInt(K_AM_CLOSED_MODE, v).apply()

    /** Источник приветствия: 0 = TTS по языку клиента, 1 = загруженный аудиофайл. */
    var amGreetingSource: Int
        get() = sp.getInt(K_AM_GREET_SRC, 0)
        set(v) = sp.edit().putInt(K_AM_GREET_SRC, v).apply()

    /** Путь к готовому WAV приветствия (PCM 48к/16/stereo), если источник = файл. */
    var amGreetingFile: String
        get() = sp.getString(K_AM_GREET_FILE, "") ?: ""
        set(v) = sp.edit().putString(K_AM_GREET_FILE, v).apply()

    /** Текст приветствия для TTS (по умолчанию — общий, язык подставляется на озвучке). */
    var amGreetingText: String
        get() = sp.getString(K_AM_GREET_TEXT, DEF_AM_GREETING) ?: DEF_AM_GREETING
        set(v) = sp.edit().putString(K_AM_GREET_TEXT, v).apply()

    /** Явный язык TTS общего приветствия: "" = авто (язык устройства — ненадёжно, если у
     *  движка TTS нет нужного голоса, он молча озвучивает чем есть, обычно английским; см.
     *  Greeting.kt). Раньше language клиента никак не определялся — always null — и общее, и
     *  каждый ЧС-прompt озвучивались одним и тем же непредсказуемым голосом. */
    var amGreetingLang: String
        get() = sp.getString(K_AM_GREET_LANG, "") ?: ""
        set(v) = sp.edit().putString(K_AM_GREET_LANG, v).apply()

    /** Язык приветствия скрининга по умолчанию для ВСЕХ звонков (не автоопределение —
     *  пользователь явно хочет чешский по умолчанию, независимо от языка/страны абонента). */
    var screeningDefaultLang: String
        get() = sp.getString(K_SCREEN_LANG, "cs") ?: "cs"
        set(v) = sp.edit().putString(K_SCREEN_LANG, v).apply()

    // --- библиотека приветствий скрининга: свой слот на каждый из трёх языков ---
    // У каждого слота ЕЩЁ и свой явный язык TTS (screeningGreetingLang*, по умолчанию
    // совпадает с языком слота) — раньше язык синтеза молча выводился из того, какая из
    // трёх коробок читается (см. Greeting.prepareScreening), пользователь попросил явный
    // чип в каждой коробке, а не неявную привязку к позиции коробки.
    var screeningGreetingSourceCs: Int
        get() = sp.getInt(K_SCREEN_SRC_CS, 0)
        set(v) = sp.edit().putInt(K_SCREEN_SRC_CS, v).apply()
    var screeningGreetingFileCs: String
        get() = sp.getString(K_SCREEN_FILE_CS, "") ?: ""
        set(v) = sp.edit().putString(K_SCREEN_FILE_CS, v).apply()
    var screeningGreetingTextCs: String
        get() = sp.getString(K_SCREEN_TEXT_CS, DEF_SCREEN_GREETING_CS) ?: DEF_SCREEN_GREETING_CS
        set(v) = sp.edit().putString(K_SCREEN_TEXT_CS, v).apply()
    var screeningGreetingLangCs: String
        get() = sp.getString(K_SCREEN_LANG_CS, "cs") ?: "cs"
        set(v) = sp.edit().putString(K_SCREEN_LANG_CS, v).apply()
    /** Свой аудиофайл «после приветствия» (музыка/сообщение по кругу) вместо зуммера —
     *  необязательно, пусто = обычный зуммер. */
    var screeningHoldFileCs: String
        get() = sp.getString(K_SCREEN_HOLD_CS, "") ?: ""
        set(v) = sp.edit().putString(K_SCREEN_HOLD_CS, v).apply()

    var screeningGreetingSourceRu: Int
        get() = sp.getInt(K_SCREEN_SRC_RU, 0)
        set(v) = sp.edit().putInt(K_SCREEN_SRC_RU, v).apply()
    var screeningGreetingFileRu: String
        get() = sp.getString(K_SCREEN_FILE_RU, "") ?: ""
        set(v) = sp.edit().putString(K_SCREEN_FILE_RU, v).apply()
    var screeningGreetingTextRu: String
        get() = sp.getString(K_SCREEN_TEXT_RU, DEF_SCREEN_GREETING_RU) ?: DEF_SCREEN_GREETING_RU
        set(v) = sp.edit().putString(K_SCREEN_TEXT_RU, v).apply()
    var screeningGreetingLangRu: String
        get() = sp.getString(K_SCREEN_LANG_RU, "ru") ?: "ru"
        set(v) = sp.edit().putString(K_SCREEN_LANG_RU, v).apply()
    var screeningHoldFileRu: String
        get() = sp.getString(K_SCREEN_HOLD_RU, "") ?: ""
        set(v) = sp.edit().putString(K_SCREEN_HOLD_RU, v).apply()

    var screeningGreetingSourceEn: Int
        get() = sp.getInt(K_SCREEN_SRC_EN, 0)
        set(v) = sp.edit().putInt(K_SCREEN_SRC_EN, v).apply()
    var screeningGreetingFileEn: String
        get() = sp.getString(K_SCREEN_FILE_EN, "") ?: ""
        set(v) = sp.edit().putString(K_SCREEN_FILE_EN, v).apply()
    var screeningGreetingTextEn: String
        get() = sp.getString(K_SCREEN_TEXT_EN, DEF_SCREEN_GREETING_EN) ?: DEF_SCREEN_GREETING_EN
        set(v) = sp.edit().putString(K_SCREEN_TEXT_EN, v).apply()
    var screeningGreetingLangEn: String
        get() = sp.getString(K_SCREEN_LANG_EN, "en") ?: "en"
        set(v) = sp.edit().putString(K_SCREEN_LANG_EN, v).apply()
    var screeningHoldFileEn: String
        get() = sp.getString(K_SCREEN_HOLD_EN, "") ?: ""
        set(v) = sp.edit().putString(K_SCREEN_HOLD_EN, v).apply()

    // --- переброс на автоответчик (кнопка на карточке скрининга) ---
    /** Сколько секунд карточка ждёт решения владельца, прежде чем автоматически
     *  переброситься на автоответчик — ОТДЕЛЬНО от amMaxMessageSec (тот отвечает только за
     *  длительность записи сообщения, не за ожидание карточки). */
    var screeningWaitSec: Int
        get() = sp.getInt(K_SCREEN_WAIT, 300)
        set(v) = sp.edit().putInt(K_SCREEN_WAIT, v).apply()

    /** Длительность записи клиента ПОСЛЕ переброса на автоответчик. */
    var voicemailMaxSec: Int
        get() = sp.getInt(K_VM_MAX_SEC, 60)
        set(v) = sp.edit().putInt(K_VM_MAX_SEC, v).apply()

    // --- voicemail-приветствие («мы не можем сейчас связаться, оставьте сообщение»),
    // свой слот на каждый из трёх языков — зеркалит screeningGreeting*, но БЕЗ hold-файла
    // (эта фраза проигрывается один раз, следом сразу стартует запись). ---
    var voicemailGreetingSourceCs: Int
        get() = sp.getInt(K_VM_SRC_CS, 0)
        set(v) = sp.edit().putInt(K_VM_SRC_CS, v).apply()
    var voicemailGreetingFileCs: String
        get() = sp.getString(K_VM_FILE_CS, "") ?: ""
        set(v) = sp.edit().putString(K_VM_FILE_CS, v).apply()
    var voicemailGreetingTextCs: String
        get() = sp.getString(K_VM_TEXT_CS, DEF_VOICEMAIL_GREETING_CS) ?: DEF_VOICEMAIL_GREETING_CS
        set(v) = sp.edit().putString(K_VM_TEXT_CS, v).apply()
    var voicemailGreetingLangCs: String
        get() = sp.getString(K_VM_LANG_CS, "cs") ?: "cs"
        set(v) = sp.edit().putString(K_VM_LANG_CS, v).apply()

    var voicemailGreetingSourceRu: Int
        get() = sp.getInt(K_VM_SRC_RU, 0)
        set(v) = sp.edit().putInt(K_VM_SRC_RU, v).apply()
    var voicemailGreetingFileRu: String
        get() = sp.getString(K_VM_FILE_RU, "") ?: ""
        set(v) = sp.edit().putString(K_VM_FILE_RU, v).apply()
    var voicemailGreetingTextRu: String
        get() = sp.getString(K_VM_TEXT_RU, DEF_VOICEMAIL_GREETING_RU) ?: DEF_VOICEMAIL_GREETING_RU
        set(v) = sp.edit().putString(K_VM_TEXT_RU, v).apply()
    var voicemailGreetingLangRu: String
        get() = sp.getString(K_VM_LANG_RU, "ru") ?: "ru"
        set(v) = sp.edit().putString(K_VM_LANG_RU, v).apply()

    var voicemailGreetingSourceEn: Int
        get() = sp.getInt(K_VM_SRC_EN, 0)
        set(v) = sp.edit().putInt(K_VM_SRC_EN, v).apply()
    var voicemailGreetingFileEn: String
        get() = sp.getString(K_VM_FILE_EN, "") ?: ""
        set(v) = sp.edit().putString(K_VM_FILE_EN, v).apply()
    var voicemailGreetingTextEn: String
        get() = sp.getString(K_VM_TEXT_EN, DEF_VOICEMAIL_GREETING_EN) ?: DEF_VOICEMAIL_GREETING_EN
        set(v) = sp.edit().putString(K_VM_TEXT_EN, v).apply()
    var voicemailGreetingLangEn: String
        get() = sp.getString(K_VM_LANG_EN, "en") ?: "en"
        set(v) = sp.edit().putString(K_VM_LANG_EN, v).apply()

    // --- режим отпуска/болезни: одна кнопка, ведёт себя как обычное «закрыто» (избранные
    // звонят как обычно, ЧС и скрининг работают как всегда), но со своим приветствием ---
    var vacationModeEnabled: Boolean
        get() = sp.getBoolean(K_VACATION_ON, false)
        set(v) = sp.edit().putBoolean(K_VACATION_ON, v).apply()

    /** Язык приветствия отпуска по умолчанию для ВСЕХ звонков — как screeningDefaultLang. */
    var vacationDefaultLang: String
        get() = sp.getString(K_VACATION_LANG, "cs") ?: "cs"
        set(v) = sp.edit().putString(K_VACATION_LANG, v).apply()

    var vacationGreetingSourceCs: Int
        get() = sp.getInt(K_VAC_SRC_CS, 0)
        set(v) = sp.edit().putInt(K_VAC_SRC_CS, v).apply()
    var vacationGreetingFileCs: String
        get() = sp.getString(K_VAC_FILE_CS, "") ?: ""
        set(v) = sp.edit().putString(K_VAC_FILE_CS, v).apply()
    var vacationGreetingTextCs: String
        get() = sp.getString(K_VAC_TEXT_CS, DEF_VACATION_GREETING_CS) ?: DEF_VACATION_GREETING_CS
        set(v) = sp.edit().putString(K_VAC_TEXT_CS, v).apply()
    var vacationGreetingLangCs: String
        get() = sp.getString(K_VAC_LANG_CS, "cs") ?: "cs"
        set(v) = sp.edit().putString(K_VAC_LANG_CS, v).apply()

    var vacationGreetingSourceRu: Int
        get() = sp.getInt(K_VAC_SRC_RU, 0)
        set(v) = sp.edit().putInt(K_VAC_SRC_RU, v).apply()
    var vacationGreetingFileRu: String
        get() = sp.getString(K_VAC_FILE_RU, "") ?: ""
        set(v) = sp.edit().putString(K_VAC_FILE_RU, v).apply()
    var vacationGreetingTextRu: String
        get() = sp.getString(K_VAC_TEXT_RU, DEF_VACATION_GREETING_RU) ?: DEF_VACATION_GREETING_RU
        set(v) = sp.edit().putString(K_VAC_TEXT_RU, v).apply()
    var vacationGreetingLangRu: String
        get() = sp.getString(K_VAC_LANG_RU, "ru") ?: "ru"
        set(v) = sp.edit().putString(K_VAC_LANG_RU, v).apply()

    var vacationGreetingSourceEn: Int
        get() = sp.getInt(K_VAC_SRC_EN, 0)
        set(v) = sp.edit().putInt(K_VAC_SRC_EN, v).apply()
    var vacationGreetingFileEn: String
        get() = sp.getString(K_VAC_FILE_EN, "") ?: ""
        set(v) = sp.edit().putString(K_VAC_FILE_EN, v).apply()
    var vacationGreetingTextEn: String
        get() = sp.getString(K_VAC_TEXT_EN, DEF_VACATION_GREETING_EN) ?: DEF_VACATION_GREETING_EN
        set(v) = sp.edit().putString(K_VAC_TEXT_EN, v).apply()
    var vacationGreetingLangEn: String
        get() = sp.getString(K_VAC_LANG_EN, "en") ?: "en"
        set(v) = sp.edit().putString(K_VAC_LANG_EN, v).apply()

    /** Сколько секунд держим линию под сообщение клиента, затем отбой. */
    var amMaxMessageSec: Int
        get() = sp.getInt(K_AM_MSG_SEC, 45)
        set(v) = sp.edit().putInt(K_AM_MSG_SEC, v).apply()

    /** Тихий режим: глушить вывод к владельцу (громкость 0), чтобы не будить. */
    var amVibrateToOwner: Boolean
        get() = sp.getBoolean("am_vibrate", true)
        set(v) = sp.edit().putBoolean("am_vibrate", v).apply()

    var amVibrationIntervalSec: Int
        get() = sp.getInt("am_vibration_interval_sec", 2).coerceIn(1, 60)
        set(v) = sp.edit().putInt("am_vibration_interval_sec", v.coerceIn(1, 60)).apply()

    var amSilentToOwner: Boolean
        get() = sp.getBoolean(K_AM_SILENT, true)
        set(v) = sp.edit().putBoolean(K_AM_SILENT, v).apply()

    // --- анти-флуд: не более N обычных авто-ответов на номер, затем 1 предупреждение и таймаут ---
    var maxReplies: Int
        get() = sp.getInt(K_MAX_REPLIES, 6)
        set(v) = sp.edit().putInt(K_MAX_REPLIES, v).apply()

    /** таймаут после исчерпания лимита, часы (по умолчанию 1 ч = 60 мин) */
    var timeoutHours: Int
        get() = sp.getInt(K_TIMEOUT, 1)
        set(v) = sp.edit().putInt(K_TIMEOUT, v).apply()

    /** Отправлять ли одно системное предупреждение (№ maxReplies+1) перед уходом в тишину. */
    var warnEnabled: Boolean
        get() = sp.getBoolean(K_WARN_ON, true)
        set(v) = sp.edit().putBoolean(K_WARN_ON, v).apply()

    /** Промпт для генерации предупреждающего сообщения (LLM); {hours} — часы таймаута. */
    var promptWarn: String
        get() = sp.getString(K_PROMPT_WARN, DEF_PROMPT_WARN) ?: DEF_PROMPT_WARN
        set(v) = sp.edit().putString(K_PROMPT_WARN, v).apply()

    /** Сырой шаблон предупреждения (с плейсхолдером {hours}) — для редактирования в UI. */
    fun warnTemplateRaw(lang: String): String {
        val def = defWarnTemplate(lang)
        return sp.getString(K_TPL_WARN_PREFIX + lang, def) ?: def
    }

    private fun defWarnTemplate(lang: String): String = when (lang) {
        "ru" -> "Это автоматический ответ (AI). Ваши сообщения увидит живой сотрудник в ближайшее рабочее время или они будут обработаны примерно через {hours} ч. Можете продолжать писать — мы всё получим."
        "cs" -> "Toto je automatická odpověď (AI). Vaše zprávy uvidí náš pracovník v nejbližší pracovní době, případně budou zpracovány přibližně za {hours} h. Klidně pište dál — vše dostaneme."
        else -> "This is an automated (AI) reply. A human will see your messages during our next working hours, or they will be handled in about {hours} h. Feel free to keep writing — we'll receive everything."
    }

    /** Офлайн-шаблон предупреждения по языку; {hours} заменяется на часы таймаута. */
    fun warnTemplate(lang: String, hours: Int): String =
        warnTemplateRaw(lang).replace("{hours}", hours.toString())
    fun setWarnTemplate(lang: String, text: String) =
        sp.edit().putString(K_TPL_WARN_PREFIX + lang, text).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong(K_UPD_CHECK, 0L)
        set(v) = sp.edit().putLong(K_UPD_CHECK, v).apply()

    // --- Ежедневный бэкап БД истории ---
    var backupEnabled: Boolean
        get() = sp.getBoolean(K_BK_ON, true)
        set(v) = sp.edit().putBoolean(K_BK_ON, v).apply()
    /** сколько копий хранить (ротация) */
    var backupKeep: Int
        get() = sp.getInt(K_BK_KEEP, 10)
        set(v) = sp.edit().putInt(K_BK_KEEP, v).apply()
    // --- Управление по SMS с доверенного номера ---
    var smsCommandsOn: Boolean
        get() = sp.getBoolean(K_SMSCMD_ON, false)
        set(v) = sp.edit().putBoolean(K_SMSCMD_ON, v).apply()
    var smsCommandNumbers: List<String>
        get() = sp.getString(K_SMSCMD_NUM, "")!!
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        set(v) = sp.edit().putString(K_SMSCMD_NUM, v.joinToString(",")).apply()
    fun addSmsCommandNumber(number: String) {
        val n = com.davnozdu.autoresponder.rules.PhoneMask.canonical(number)
        if (n.isEmpty()) return
        val cur = smsCommandNumbers.toMutableList()
        if (cur.none { it.equals(n, true) }) { cur.add(n); smsCommandNumbers = cur }
    }
    fun removeSmsCommandNumber(number: String) {
        smsCommandNumbers = smsCommandNumbers.filterNot { it.equals(number.trim(), true) }
    }

    // --- Сводка после «Не беспокоить» ---
    // Приходит в момент выключения DND, а не в назначенный час: сводка нужна, когда
    // человек взял телефон в руки, — тогда видно, что случилось за только что
    // закончившийся сеанс, и по горячим следам понятно, кому перезвонить.
    var digestEnabled: Boolean
        get() = sp.getBoolean(K_DIGEST_ON, true)
        set(v) = sp.edit().putBoolean(K_DIGEST_ON, v).apply()

    // --- Счётчики текущего сеанса DND ---
    // Тикают в момент события (см. notif.DndStats). Ради живого уведомления не заводим
    // ни таймера, ни периодического опроса БД — процесс просыпается только тогда, когда
    // звонок или сообщение и так его разбудили.
    var dndInCalls: Int
        get() = sp.getInt(K_DND_C_CALLS, 0)
        set(v) = sp.edit().putInt(K_DND_C_CALLS, v).apply()
    var dndInMsgs: Int
        get() = sp.getInt(K_DND_C_MSGS, 0)
        set(v) = sp.edit().putInt(K_DND_C_MSGS, v).apply()
    var dndAutoReplies: Int
        get() = sp.getInt(K_DND_C_AUTO, 0)
        set(v) = sp.edit().putInt(K_DND_C_AUTO, v).apply()

    fun resetDndCounters() {
        sp.edit().putInt(K_DND_C_CALLS, 0).putInt(K_DND_C_MSGS, 0).putInt(K_DND_C_AUTO, 0).apply()
    }

    // --- Тихий час (авто-SMS по отклонённым звонкам придерживается до утра) ---
    var quietHoursOn: Boolean
        get() = sp.getBoolean(K_QUIET_ON, false)
        set(v) = sp.edit().putBoolean(K_QUIET_ON, v).apply()
    var quietStartMin: Int
        get() = sp.getInt(K_QUIET_START, 22 * 60)
        set(v) = sp.edit().putInt(K_QUIET_START, v).apply()
    var quietEndMin: Int
        get() = sp.getInt(K_QUIET_END, 8 * 60)
        set(v) = sp.edit().putInt(K_QUIET_END, v).apply()

    // --- Журнал в файл ---
    /** Дублировать журнал в /sdcard/AutoResponder/logs (иначе он живёт только в памяти). */
    var logToFile: Boolean
        get() = sp.getBoolean(K_LOG_FILE, true)
        set(v) { sp.edit().putBoolean(K_LOG_FILE, v).apply()
                 com.davnozdu.autoresponder.data.LogFile.enabled = v }
    /** сколько суток хранить файлы журнала */
    var logKeepDays: Int
        get() = sp.getInt(K_LOG_KEEP, 7)
        set(v) { sp.edit().putInt(K_LOG_KEEP, v).apply()
                 com.davnozdu.autoresponder.data.LogFile.keepDays = v }

    /** час суток для бэкапа (0-23) */
    var backupHour: Int
        get() = sp.getInt(K_BK_HOUR, 3)
        set(v) = sp.edit().putInt(K_BK_HOUR, v).apply()
    var lastBackup: Long
        get() = sp.getLong(K_BK_LAST, 0L)
        set(v) = sp.edit().putLong(K_BK_LAST, v).apply()
    /** Включать API-ключи LLM в экспорт настроек (буфер/файл). По умолчанию выкл. */
    var exportSecrets: Boolean
        get() = sp.getBoolean(K_EXP_SECRETS, false)
        set(v) = sp.edit().putBoolean(K_EXP_SECRETS, v).apply()

    // --- CRM: статус заказа по номеру телефона (бизнес-функция, по умолчанию выключена) ---

    /** Главный тумблер функции. */
    var crmEnabled: Boolean
        get() = sp.getBoolean(K_CRM_ON, false)
        set(v) = sp.edit().putBoolean(K_CRM_ON, v).apply()

    /** Адрес CRM без хвоста: https://crm.example.cz */
    var crmBaseUrl: String
        get() = sp.getString(K_CRM_URL, "")!!.trim().trimEnd('/')
        set(v) = sp.edit().putString(K_CRM_URL, v.trim().trimEnd('/')).apply()

    var crmToken: String
        get() = sp.getString(K_CRM_TOKEN, "")!!
        set(v) = sp.edit().putString(K_CRM_TOKEN, v.trim()).apply()

    /**
     * Отвечать по CRM и в рабочее время.
     *
     * Обычный автоответ уходит только когда «закрыто», но статус заказа — не «мы закрыты»,
     * и спрашивают о нём чаще всего как раз днём. Отвечаем при этом ТОЛЬКО известному
     * клиенту и ТОЛЬКО на вопрос о статусе: иначе бот начнёт отвечать вместо человека.
     */
    var crmAlwaysAnswer: Boolean
        get() = sp.getBoolean(K_CRM_ALWAYS, false)
        set(v) = sp.edit().putBoolean(K_CRM_ALWAYS, v).apply()

    /** Когда последний раз синхронизировали реестр номеров. */
    var crmRosterAt: Long
        get() = sp.getLong(K_CRM_ROSTER_AT, 0L)
        set(v) = sp.edit().putLong(K_CRM_ROSTER_AT, v).apply()

    /** ETag реестра: не изменился — CRM отвечает 304 и пустым телом. */
    var crmRosterEtag: String
        get() = sp.getString(K_CRM_ETAG, "")!!
        set(v) = sp.edit().putString(K_CRM_ETAG, v).apply()

    val crmReady: Boolean
        get() = crmEnabled && crmBaseUrl.isNotBlank() && crmToken.isNotBlank()

    /** Учитывать список праздников (когда офис закрыт) в ответах LLM. По умолчанию выкл. */
    var holidaysEnabled: Boolean
        get() = sp.getBoolean(K_HOL_ON, false)
        set(v) = sp.edit().putBoolean(K_HOL_ON, v).apply()

    // --- макс. возраст уведомления для ответа (мин) — защита от старых/восстановленных ---
    var notifMaxAgeMin: Int
        get() = sp.getInt(K_NOTIF_AGE, 5)
        set(v) = sp.edit().putInt(K_NOTIF_AGE, v).apply()

    // --- приложения-мессенджеры для мониторинга (пакеты) ---
    var monitoredApps: Set<String>
        get() = sp.getStringSet(K_MON_APPS, DEFAULT_APPS)!!.toSet()
        set(v) = sp.edit().putStringSet(K_MON_APPS, v).apply()

    // --- запись звонков в мессенджерах (свой захват через loopback-render, см. msgrec/) ---
    var msgrRecEnabled: Boolean
        get() = sp.getBoolean(K_MSGR_REC_ON, false)
        set(v) = sp.edit().putBoolean(K_MSGR_REC_ON, v).apply()
    // Пакеты, звонки которых записывать (выбор галочками из установленных).
    var msgrRecApps: Set<String>
        get() = sp.getStringSet(K_MSGR_REC_APPS, DEFAULT_APPS)!!.toSet()
        set(v) = sp.edit().putStringSet(K_MSGR_REC_APPS, v).apply()

    /** Experimental audio greeting for incoming CallStyle calls in the selected messengers. */
    var msgrAmEnabled: Boolean
        get() = sp.getBoolean("msgr_am_enabled", false)
        set(v) = sp.edit().putBoolean("msgr_am_enabled", v).apply()

    // --- SIM по умолчанию: 0=SIM1, 1=SIM2. «Системная» убрана: она отдавала отправку
    // системному выбору по умолчанию, и ответ уходил не с той карты. ---
    var smsSlot: Int
        get() = sp.getInt(K_SMS_SLOT, 1).coerceIn(0, 1)
        set(v) = sp.edit().putInt(K_SMS_SLOT, v.coerceIn(0, 1)).apply()

    // --- задержка перед авто-ответом (мс), для звонков и SMS ---
    var replyDelayMs: Long
        get() = sp.getLong(K_REPLY_DELAY, 1500L)
        set(v) = sp.edit().putLong(K_REPLY_DELAY, v).apply()

    // --- окно тишины перед ответом на SMS/мессенджер (мс): клиент часто пишет несколько
    // сообщений подряд с интервалом в минуты — каждое новое сообщение от того же адресата
    // отодвигает ответ ещё на это время; отвечаем один раз на всё, что накопилось за окно
    // тишины, а не на каждое сообщение по отдельности. 0 — отвечать сразу, как раньше. ---
    var batchWaitMs: Long
        get() = sp.getLong(K_BATCH_WAIT, 180_000L)
        set(v) = sp.edit().putLong(K_BATCH_WAIT, v).apply()

    // --- максимум SMS-сегментов в одном ответе ---
    var maxSegments: Int
        get() = sp.getInt(K_MAX_SEG, 6)
        set(v) = sp.edit().putInt(K_MAX_SEG, v).apply()

    // --- шаблоны ответа по языкам (офлайн) ---
    fun template(lang: String): String {
        val def = when (lang) {
            "ru" -> "Здравствуйте! Сейчас нерабочее время. Ответим в ближайшее рабочее время."
            "cs" -> "Dobrý den! Momentálně máme zavřeno. Odpovíme v nejbližší pracovní době."
            else -> "Hello! We are currently closed. We will reply during our next working hours."
        }
        return sp.getString(K_TPL_PREFIX + lang, def) ?: def
    }
    fun setTemplate(lang: String, text: String) =
        sp.edit().putString(K_TPL_PREFIX + lang, text).apply()

    var defaultLang: String
        get() = sp.getString(K_DEF_LANG, "en") ?: "en"
        set(v) = sp.edit().putString(K_DEF_LANG, v).apply()

    // --- Резервная LLM (если основная недоступна) ---
    var llm2Enabled: Boolean
        get() = sp.getBoolean(K_LLM2_ON, false)
        set(v) = sp.edit().putBoolean(K_LLM2_ON, v).apply()
    var llm2Provider: String
        get() = sp.getString(K_LLM2_PROV, "gemini") ?: "gemini"
        set(v) = sp.edit().putString(K_LLM2_PROV, v).apply()
    var llm2BaseUrl: String
        get() = sp.getString(K_LLM2_URL, "") ?: ""
        set(v) = sp.edit().putString(K_LLM2_URL, v).apply()
    var llm2ApiKey: String
        get() = sp.getString(K_LLM2_KEY, "") ?: ""
        set(v) = sp.edit().putString(K_LLM2_KEY, v).apply()
    var llm2Model: String
        get() = sp.getString(K_LLM2_MODEL, "") ?: ""
        set(v) = sp.edit().putString(K_LLM2_MODEL, v).apply()

    // --- Редактируемые промпты (LLM) ---
    var promptCall: String
        get() = sp.getString(K_PROMPT_CALL, DEF_PROMPT_CALL) ?: DEF_PROMPT_CALL
        set(v) = sp.edit().putString(K_PROMPT_CALL, v).apply()

    var promptSms: String
        get() = sp.getString(K_PROMPT_SMS, DEF_PROMPT_SMS) ?: DEF_PROMPT_SMS
        set(v) = sp.edit().putString(K_PROMPT_SMS, v).apply()

    /** Факты о компании (база знаний для LLM): часы, ссылки, email, политика ремонта. */
    var businessInfo: String
        get() = sp.getString(K_BIZ, DEF_BUSINESS_INFO) ?: DEF_BUSINESS_INFO
        set(v) = sp.edit().putString(K_BIZ, v).apply()

    /** Префикс в начале каждого исходящего сообщения (пометка, что это ИИ). */
    var aiPrefix: String
        get() = sp.getString(K_AI_PREFIX, DEF_AI_PREFIX) ?: DEF_AI_PREFIX
        set(v) = sp.edit().putString(K_AI_PREFIX, v).apply()

    // --- дневной лимит обращений к LLM (0 = без лимита) ---
    var llmDailyCap: Int
        get() = sp.getInt(K_LLM_CAP, 0)
        set(v) = sp.edit().putInt(K_LLM_CAP, v).apply()
    var llmDay: Int
        get() = sp.getInt(K_LLM_DAY, 0)
        set(v) = sp.edit().putInt(K_LLM_DAY, v).apply()
    var llmCount: Int
        get() = sp.getInt(K_LLM_COUNT, 0)
        set(v) = sp.edit().putInt(K_LLM_COUNT, v).apply()

    // --- LLM ---
    var llmEnabled: Boolean
        get() = sp.getBoolean(K_LLM_ON, false)
        set(v) = sp.edit().putBoolean(K_LLM_ON, v).apply()

    /** "cloud" | "local" | "auto". Existing installs retain cloud behaviour. */
    var llmMode: String
        get() = sp.getString(K_LLM_MODE, "cloud") ?: "cloud"
        set(v) = sp.edit().putString(K_LLM_MODE, v).apply()

    var llmLocalGpu: Boolean
        get() = sp.getBoolean(K_LLM_LOCAL_GPU, false)
        set(v) = sp.edit().putBoolean(K_LLM_LOCAL_GPU, v).apply()

    /** Режим размышления (reasoning). false — прямой краткий ответ (подходит всем моделям);
     *  true — модель думает (большой бюджет токенов), ответ всё равно обрезается под лимит SMS. */
    var llmThink: Boolean
        get() = sp.getBoolean(K_LLM_THINK, false)
        set(v) = sp.edit().putBoolean(K_LLM_THINK, v).apply()

    /** "ollama" | "openai" | "claude" */
    var llmProvider: String
        get() = sp.getString(K_LLM_PROV, "ollama") ?: "ollama"
        set(v) = sp.edit().putString(K_LLM_PROV, v).apply()

    var llmBaseUrl: String
        get() = sp.getString(K_LLM_URL, "https://ollama.com") ?: "https://ollama.com"
        set(v) = sp.edit().putString(K_LLM_URL, v).apply()

    var llmApiKey: String
        get() = sp.getString(K_LLM_KEY, "") ?: ""
        set(v) = sp.edit().putString(K_LLM_KEY, v).apply()

    var llmModel: String
        get() = sp.getString(K_LLM_MODEL, "") ?: ""
        set(v) = sp.edit().putString(K_LLM_MODEL, v).apply()

    // --- Дешифровка записей автоответчика (речь → текст) ---
    /** Пока только "groq" (OpenAI-совместимый /audio/transcriptions, Whisper). */
    var transcribeProvider: String
        get() = sp.getString(K_TR_PROV, "groq") ?: "groq"
        set(v) = sp.edit().putString(K_TR_PROV, v).apply()

    var transcribeApiKey: String
        get() = sp.getString(K_TR_KEY, "") ?: ""
        set(v) = sp.edit().putString(K_TR_KEY, v).apply()

    var transcribeModel: String
        get() = sp.getString(K_TR_MODEL, "whisper-large-v3-turbo") ?: "whisper-large-v3-turbo"
        set(v) = sp.edit().putString(K_TR_MODEL, v).apply()

    // --- Импорт/экспорт всех настроек (с сохранением типов) ---
    /**
     * @param withKeys включать ли API-ключи LLM. По умолчанию НЕТ: выгрузка уходит в буфер обмена
     *   и в файл на общем хранилище, где ключи доступны другим приложениям.
     */
    fun exportJson(withKeys: Boolean = false): String {
        val root = JSONObject()
        for ((k, v) in sp.all) {
            if (!withKeys && k in SECRET_KEYS) continue
            val o = JSONObject()
            when (v) {
                is Boolean -> { o.put("t", "b"); o.put("v", v) }
                is Int -> { o.put("t", "i"); o.put("v", v) }
                is Long -> { o.put("t", "l"); o.put("v", v) }
                is Float -> { o.put("t", "f"); o.put("v", v.toDouble()) }
                is String -> { o.put("t", "s"); o.put("v", v) }
                is Set<*> -> {
                    val arr = org.json.JSONArray()
                    v.filterIsInstance<String>().forEach { arr.put(it) }
                    o.put("t", "ss"); o.put("v", arr)
                }
                else -> continue
            }
            root.put(k, o)
        }
        return root.toString(2)
    }

    /**
     * Возвращает true при успехе. Полностью заменяет текущие настройки.
     * Секреты, которых нет в файле (экспорт без ключей), СОХРАНЯЮТСЯ — иначе импорт
     * настроек молча стирал бы уже введённые API-ключи.
     */
    fun importJson(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            val keptSecrets = SECRET_KEYS
                .filter { !root.has(it) }
                .mapNotNull { k -> sp.getString(k, null)?.let { k to it } }
            val e = sp.edit().clear()
            for ((k, v) in keptSecrets) e.putString(k, v)
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = root.getJSONObject(k)
                when (o.getString("t")) {
                    "b" -> e.putBoolean(k, o.getBoolean("v"))
                    "i" -> e.putInt(k, o.getInt("v"))
                    "l" -> e.putLong(k, o.getLong("v"))
                    "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                    "s" -> e.putString(k, o.getString("v"))
                    "ss" -> {
                        val arr = o.getJSONArray("v")
                        val set = LinkedHashSet<String>()
                        for (i in 0 until arr.length()) set.add(arr.getString(i))
                        e.putStringSet(k, set)
                    }
                }
            }
            e.apply()
            true
        } catch (ex: Exception) {
            false
        }
    }

    companion object {
        private const val K_ENABLED = "enabled"
        private const val K_NOTIF_ON = "notif_on"
        private const val K_PAUSE_MODE = "pause_mode"
        private const val K_PAUSE_BOOT = "pause_boot"
        private const val K_DND_ON_TS = "dnd_on_ts"
        private const val K_DND_WAS_ON = "dnd_was_on"
        private const val K_BLN_MODE = "bln_mode"
        private const val K_BLN_DELAY = "bln_delay"
        private const val K_BLN_DAILY = "bln_daily"
        private const val K_BLN_ALARM = "bln_alarm"
        private const val K_TRIG_DND = "trig_dnd"
        private const val K_TRIG_SCHED = "trig_sched"
        private const val K_SCHED_MODE = "sched_mode"
        private const val K_WORK_START = "work_start"
        private const val K_WORK_END = "work_end"
        private const val K_WORK_DAYS = "work_days"
        private const val K_SCHED_START = "sched_start"
        private const val K_SCHED_END = "sched_end"
        private const val K_PREFIXES = "prefixes"        // старая общая маска (миграция)
        private const val K_PREFIXES_S1 = "prefixes_sim1"
        private const val K_PREFIXES_S2 = "prefixes_sim2"
        private const val K_SIM1_ON = "sim1_on"
        private const val K_SIM2_ON = "sim2_on"
        private const val K_EXCLUDED = "excluded"
        private const val K_EXCL_NAMES = "excluded_names"
        private const val K_EXCL_STARRED = "excl_starred"
        private const val K_EXCL_CONTACTS = "excl_contacts"
        private const val K_RESPECT_DND = "respect_dnd"
        private const val K_RESP_CALLS = "resp_calls"
        private const val K_RESP_SMS = "resp_sms"
        private const val K_HEADSET_FORCE_ANSWER = "headset_force_answer"
        private const val K_SCREEN_ENABLED = "screen_enabled"
        private const val K_AUTO_SCREEN_DND = "auto_screen_dnd"
        private const val K_SCREEN_DAYS = "screen_days"
        private const val K_SCREEN_START = "screen_start"
        private const val K_SCREEN_END = "screen_end"
        private const val K_SCREEN_LANG = "screen_lang"
        private const val K_SCREEN_SRC_CS = "screen_src_cs"
        private const val K_SCREEN_FILE_CS = "screen_file_cs"
        private const val K_SCREEN_TEXT_CS = "screen_text_cs"
        private const val K_SCREEN_LANG_CS = "screen_lang_cs"
        private const val K_SCREEN_HOLD_CS = "screen_hold_cs"
        private const val K_SCREEN_SRC_RU = "screen_src_ru"
        private const val K_SCREEN_FILE_RU = "screen_file_ru"
        private const val K_SCREEN_TEXT_RU = "screen_text_ru"
        private const val K_SCREEN_LANG_RU = "screen_lang_ru"
        private const val K_SCREEN_HOLD_RU = "screen_hold_ru"
        private const val K_SCREEN_SRC_EN = "screen_src_en"
        private const val K_SCREEN_FILE_EN = "screen_file_en"
        private const val K_SCREEN_TEXT_EN = "screen_text_en"
        private const val K_SCREEN_LANG_EN = "screen_lang_en"
        private const val K_SCREEN_HOLD_EN = "screen_hold_en"
        private const val K_SCREEN_WAIT = "screen_wait_sec"
        private const val K_VM_MAX_SEC = "vm_max_sec"
        private const val K_VM_SRC_CS = "vm_src_cs"
        private const val K_VM_FILE_CS = "vm_file_cs"
        private const val K_VM_TEXT_CS = "vm_text_cs"
        private const val K_VM_LANG_CS = "vm_lang_cs"
        private const val K_VM_SRC_RU = "vm_src_ru"
        private const val K_VM_FILE_RU = "vm_file_ru"
        private const val K_VM_TEXT_RU = "vm_text_ru"
        private const val K_VM_LANG_RU = "vm_lang_ru"
        private const val K_VM_SRC_EN = "vm_src_en"
        private const val K_VM_FILE_EN = "vm_file_en"
        private const val K_VM_TEXT_EN = "vm_text_en"
        private const val K_VM_LANG_EN = "vm_lang_en"
        private const val K_VACATION_ON = "vacation_on"
        private const val K_VACATION_LANG = "vacation_lang"
        private const val K_VAC_SRC_CS = "vac_src_cs"
        private const val K_VAC_FILE_CS = "vac_file_cs"
        private const val K_VAC_TEXT_CS = "vac_text_cs"
        private const val K_VAC_LANG_CS = "vac_lang_cs"
        private const val K_VAC_SRC_RU = "vac_src_ru"
        private const val K_VAC_FILE_RU = "vac_file_ru"
        private const val K_VAC_TEXT_RU = "vac_text_ru"
        private const val K_VAC_LANG_RU = "vac_lang_ru"
        private const val K_VAC_SRC_EN = "vac_src_en"
        private const val K_VAC_FILE_EN = "vac_file_en"
        private const val K_VAC_TEXT_EN = "vac_text_en"
        private const val K_VAC_LANG_EN = "vac_lang_en"
        private const val K_MAX_REPLIES = "max_replies"
        private const val K_TIMEOUT = "timeout_h"
        private const val K_MAX_SEG = "max_seg"
        private const val K_REPLY_DELAY = "reply_delay_ms"
        private const val K_BATCH_WAIT = "batch_wait_ms"
        private const val K_AM_CLOSED_MODE = "am_closed_mode"
        private const val K_AM_GREET_SRC = "am_greet_src"
        private const val K_AM_GREET_FILE = "am_greet_file"
        private const val K_AM_GREET_TEXT = "am_greet_text"
        private const val K_AM_GREET_LANG = "am_greet_lang"
        private const val K_AM_MSG_SEC = "am_msg_sec"
        private const val K_AM_SILENT = "am_silent"
        private const val K_SMS_SLOT = "sms_slot"
        private const val K_MON_APPS = "monitored_apps"
        private const val K_MSGR_REC_ON = "msgr_rec_on"
        private const val K_MSGR_REC_APPS = "msgr_rec_apps"
        private const val K_NOTIF_AGE = "notif_age_min"
        private const val K_UPD_CHECK = "last_upd_check"
        private const val K_SMSCMD_ON = "smscmd_on"
        private const val K_SMSCMD_NUM = "smscmd_numbers"
        private const val K_DIGEST_ON = "digest_on"
        private const val K_DND_C_CALLS = "dnd_c_calls"
        private const val K_DND_C_MSGS = "dnd_c_msgs"
        private const val K_DND_C_AUTO = "dnd_c_auto"
        private const val K_QUIET_ON = "quiet_on"
        private const val K_QUIET_START = "quiet_start"
        private const val K_QUIET_END = "quiet_end"
        private const val K_LOG_FILE = "log_to_file"
        private const val K_LOG_KEEP = "log_keep_days"
        private const val K_BK_ON = "backup_on"
        private const val K_BK_KEEP = "backup_keep"
        private const val K_BK_HOUR = "backup_hour"
        private const val K_BK_LAST = "backup_last"
        private const val K_HOL_ON = "holidays_on"
        private const val K_EXP_SECRETS = "export_secrets"
        private const val K_CRM_ON = "crm_on"
        private const val K_CRM_URL = "crm_url"
        private const val K_CRM_TOKEN = "crm_token"
        private const val K_CRM_ALWAYS = "crm_always"
        private const val K_CRM_ROSTER_AT = "crm_roster_at"
        private const val K_CRM_ETAG = "crm_etag"
        val DEFAULT_APPS = setOf(
            "com.google.android.apps.messaging", "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger")
        private const val K_TPL_PREFIX = "tpl_"
        private const val K_DEF_LANG = "def_lang"
        private const val K_LLM_CAP = "llm_cap"
        private const val K_LLM_DAY = "llm_day"
        private const val K_LLM_COUNT = "llm_count"
        private const val K_LLM_ON = "llm_on"
        private const val K_LLM_MODE = "llm_mode"
        private const val K_LLM_LOCAL_GPU = "llm_local_gpu"
        private const val K_LLM_THINK = "llm_think"
        private const val K_LLM_PROV = "llm_prov"
        private const val K_LLM_URL = "llm_url"
        private const val K_LLM_KEY = "llm_key"
        private const val K_LLM_MODEL = "llm_model"
        private const val K_TR_PROV = "tr_provider"
        private const val K_TR_KEY = "tr_key"
        private const val K_TR_MODEL = "tr_model"
        private const val K_LLM2_ON = "llm2_on"
        private const val K_LLM2_PROV = "llm2_prov"
        private const val K_LLM2_URL = "llm2_url"
        private const val K_LLM2_KEY = "llm2_key"
        private const val K_LLM2_MODEL = "llm2_model"
        private const val K_PROMPT_CALL = "prompt_call"
        private const val K_PROMPT_SMS = "prompt_sms"
        private const val K_PROMPT_WARN = "prompt_warn"
        private const val K_WARN_ON = "warn_on"
        private const val K_TPL_WARN_PREFIX = "tplwarn_"
        private const val K_AI_PREFIX = "ai_prefix"
        private const val K_BIZ = "business_info"

        /** Ключи, которые не попадают в экспорт настроек без явного согласия. */
        private val SECRET_KEYS = setOf(K_LLM_KEY, K_LLM2_KEY, K_CRM_TOKEN, K_TR_KEY)

        const val DEF_AI_PREFIX = "Ответ от AI:"
        const val DEF_AM_GREETING =
            "Здравствуйте! Сейчас нерабочее время, ответить не можем. " +
            "Оставьте сообщение после сигнала — мы прослушаем его в ближайшее рабочее время."
        // Скрининг звонит именно В рабочее время (не после часов) — отдельные дефолты на
        // каждый язык, а не DEF_AM_GREETING («сейчас нерабочее время»), которое звучало бы
        // прямо противоположно происходящему. См. ревью ветки, finding 5.
        const val DEF_SCREEN_GREETING_CS = "Dobrý den, prosím počkejte, brzy vás spojíme."
        const val DEF_SCREEN_GREETING_RU = "Здравствуйте, пожалуйста подождите, скоро мы вас соединим."
        const val DEF_SCREEN_GREETING_EN = "Hello, please hold, we will connect you shortly."
        const val DEF_VOICEMAIL_GREETING_CS = "Momentálně se s vámi nemůžeme spojit. Prosím, zanechte zprávu."
        const val DEF_VOICEMAIL_GREETING_RU = "Сейчас мы не можем с вами связаться. Пожалуйста, оставьте сообщение."
        const val DEF_VOICEMAIL_GREETING_EN = "We're unable to take your call right now. Please leave a message."
        const val DEF_VACATION_GREETING_CS = "Momentálně jsme na dovolené / nemocní a nemůžeme odpovědět. Zanechte prosím zprávu po signálu, ozveme se vám co nejdříve."
        const val DEF_VACATION_GREETING_RU = "Сейчас мы в отпуске или на больничном и не можем ответить. Пожалуйста, оставьте сообщение после сигнала — мы свяжемся с вами при первой возможности."
        const val DEF_VACATION_GREETING_EN = "We're currently on vacation or unwell and unable to answer. Please leave a message after the tone and we'll get back to you as soon as we can."
        const val DEF_PROMPT_CALL =
            "Ты — вежливый автоответчик компании (сейчас нерабочее время). " +
            "Клиент звонил, но мы не можем ответить сейчас. Кратко, в рамках лимита символов, " +
            "сообщи, что сейчас ответить не можем, попроси написать SMS, и что ответим или перезвоним в ближайшее рабочее время."

        const val DEF_PROMPT_SMS =
            "Ты — автоответчик-секретарь компании (сейчас нерабочее время). " +
            "Отвечай кратко, вежливо и СТРОГО в рамках лимита символов, на языке клиента, используя факты о компании. " +
            "Если клиент ПРЯМО спрашивает про часы работы / когда открыто / когда можно подойти — сообщи рабочее время и дай ссылку на запись. " +
            "Если клиент ПРЯМО спрашивает про ремонт — скажи, что возможность ремонта зависит от поломки, и попроси прислать данные о проблеме и устройстве на email. " +
            "Если сообщение непонятное, очень короткое или без явного вопроса — НЕ придумывай тему (не предлагай ремонт и т.п.), просто вежливо сообщи, что сейчас нерабочее время. " +
            "НЕ обещай ответить «как можно скорее» — пиши, что ответим в ближайшее рабочее время / по мере возможности. " +
            "Новому контакту: «Спасибо за сообщение, ответим вам в ближайшее рабочее время». " +
            "Повторному: «Спасибо, ответим в ближайшее рабочее время»."

        const val DEF_PROMPT_WARN =
            "Ты — автоответчик компании. Клиент исчерпал лимит автоматических ответов. " +
            "Напиши ОДНО короткое вежливое сообщение на языке клиента: что дальше отвечает автоответчик (AI), " +
            "а живой сотрудник увидит переписку в ближайшее рабочее время либо сообщения будут обработаны примерно через {hours} ч. " +
            "Добавь, что клиент может продолжать писать — всё будет получено. Без подписи и эмодзи, строго в рамках лимита символов."

        const val DEF_BUSINESS_INFO =
            "Рабочее время: Пн-Пт 08:00-17:00 (Сб-Вс выходной). " +
            "Запись: https://cal.com/bigtweak/bookcz . " +
            "Все резервации: https://cal.com/bigtweak . " +
            "Ремонт: зависит от поломки — данные о проблеме и устройстве присылать на info@bigtweak.cz"
    }
}
