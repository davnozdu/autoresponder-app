package com.davnozdu.autoresponder.notif

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.davnozdu.autoresponder.data.EventLog
import com.davnozdu.autoresponder.data.Settings

/** Ловит входящие сообщения выбранных мессенджеров через уведомления. */
class NotifListenerService : NotificationListenerService() {

    private val messagesPkg = "com.google.android.apps.messaging"

    private val dndReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) { AutoNotifications.onDndChanged(c) }
    }

    override fun onListenerConnected() {
        instance = this
        com.davnozdu.autoresponder.respond.EventQueue.kick(this)
        AutoNotifications.ensureChannels(this)
        try {
            registerReceiver(dndReceiver, android.content.IntentFilter(
                android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED),
                android.content.Context.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {}
        AutoNotifications.onDndChanged(this)  // синхронизировать текущее состояние
        com.davnozdu.autoresponder.store.Backup.schedule(this)  // ежедневный бэкап БД
        com.davnozdu.autoresponder.store.Heartbeat.tick(this)   // признак жизни для модуля
        // Запись звонков в мессенджерах: армит политику захвата и слушает VoIP-потоки событийно
        // (без фоновых сервисов и polling). Тот же живой слушатель держит процесс — отдельного
        // сервиса не заводим. На ре-бинде переармится сам.
        com.davnozdu.autoresponder.msgrec.MsgrCaptureManager.refresh(this)
        // Журнал переписки ведётся постоянно, а не только по тому, что показали уведомления:
        // исходящие SMS владельца ловим через провайдер, переписку мессенджеров — через
        // root-мост модуля. Процесс держится живым этим же слушателем, поэтому и заводим здесь.
        com.davnozdu.autoresponder.store.SmsWatcher.start(this)
        // force: фоновый проход моста ограничен часом, а подключение слушателя — это
        // загрузка или ре-бинд, то есть ровно тот момент, когда догнать переписку надо
        // сразу. 15.09 после перезагрузки приложение подключилось на минуту РАНЬШЕ, чем
        // модуль поднял копии, отметилось часовой отметкой — и журнал стоял бы до
        // следующего часа. Ре-бинды редки, и модуль со своей стороны чаще раза в минуту
        // обычный прогон не делает.
        Thread {
            com.davnozdu.autoresponder.store.MsgrBridge.sync(applicationContext, force = true)
        }.start()
        // Восстановление после простоя: слушатель мог быть отвязан (падение процесса, ре-бинд
        // watchdog'ом, перезагрузка) — на переподключении система НЕ переигрывает onNotificationPosted,
        // поэтому активно подхватываем ещё свежие непрочитанные. Возрастной фильтр (5 мин) внутри
        // handlePosted отсекает старьё, а персистентный ReplyStore не даёт ответить повторно.
        try { activeNotifications?.forEach { sbn -> com.davnozdu.autoresponder.respond.EventQueue.submitMsg { handlePosted(sbn) } } } catch (_: Exception) {}
    }
    override fun onListenerDisconnected() {
        instance = null
        try { unregisterReceiver(dndReceiver) } catch (_: Exception) {}
        com.davnozdu.autoresponder.store.SmsWatcher.stop(this)
    }

    companion object {
        @Volatile private var instance: NotifListenerService? = null
        /** Подключён ли слушатель на самом деле — уходит в heartbeat для модуля. */
        val isConnected: Boolean get() = instance != null
        fun current(key: String): StatusBarNotification? = try {
            instance?.activeNotifications?.firstOrNull { it.key == key }
        } catch (_: Exception) { null }
        fun callNotifications(pkg: String): List<StatusBarNotification> = try {
            instance?.activeNotifications?.filter {
                it.packageName == pkg && isCallNotification(it.notification)
            }.orEmpty()
        } catch (_: Exception) { emptyList() }
        /** Имя собеседника из уведомления активного звонка. Может отсутствовать из-за настроек приватности. */
        fun activeCallPeer(pkg: String): String? = try {
            instance?.activeNotifications?.asSequence()
                ?.filter { it.packageName == pkg }
                ?.mapNotNull { callPeer(it) }
                ?.firstOrNull()
        } catch (_: Exception) { null }

        /**
         * Пакет из [whitelist], у которого сейчас висит уведомление активного звонка. Это авторитетно
         * определяет, КАКОЙ мессенджер звонит, без привилегий: пакет уведомления — факт, а не догадка.
         * Сотовый звонок уведомления от мессенджера не создаёт, поэтому отсекается сам собой.
         */
        fun activeCallApp(whitelist: Set<String>): String? = try {
            instance?.activeNotifications?.asSequence()
                ?.filter { it.packageName in whitelist }
                ?.firstOrNull { sbn -> sbn.notification?.let { isCallNotification(it) } == true }
                ?.packageName
        } catch (_: Exception) { null }

        private val callFields = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_TEXT)
        private val callWords = listOf("call", "звон", "вызов", "hovor")
        // Слова статуса/приложения: если они есть в кандидате, это не имя собеседника, а надпись
        // «Текущий звонок Telegram» / «Ongoing call» и т.п. WhatsApp кладёт имя в title, Telegram —
        // в text («Текущий звонок Telegram» + «Мама Нидерланды»), поэтому берём первое ЧИСТОЕ поле.
        private val statusWords = callWords + listOf("telegram", "whatsapp", "ongoing", "incoming",
            "outgoing", "текущий", "входящ", "исходящ", "voip", "video", "видео")

        /**
         * Похоже ли уведомление на активный звонок: категория CALL, либо ongoing-уведомление, в
         * ЛЮБОМ из полей (заголовок/подзаголовок/текст/канал) которого есть слово-маркер звонка.
         * Заголовок обязателен в маркере: у Telegram category=null, а «звонок» стоит в title.
         */
        private fun isCallNotification(n: Notification): Boolean {
            if (n.category == Notification.CATEGORY_CALL) return true
            if (n.flags and Notification.FLAG_ONGOING_EVENT == 0) return false
            val fields = callFields.joinToString(" ") { n.extras.getCharSequence(it)?.toString().orEmpty() }
            val marker = "${n.channelId.orEmpty()} $fields".lowercase()
            return callWords.any { it in marker }
        }

        fun callPeer(sbn: StatusBarNotification): String? {
            val n = sbn.notification ?: return null
            if (!isCallNotification(n)) return null
            return callFields.asSequence()
                .mapNotNull { n.extras.getCharSequence(it)?.toString()?.trim() }
                .firstOrNull { c -> c.isNotBlank() && statusWords.none { w -> w in c.lowercase() } }
                ?.take(80)
        }
        /** Снять уведомление после ответа, чтобы не обрабатывать повторно. */
        fun dismiss(key: String?) {
            if (key == null) return
            try { instance?.cancelNotification(key) } catch (_: Exception) {}
        }
    }

    private fun tagFor(pkg: String): String = when (pkg) {
        messagesPkg -> "rcs"
        "com.whatsapp", "com.whatsapp.w4b" -> "whatsapp"
        "org.telegram.messenger" -> "telegram"
        else -> try {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(pkg, 0)).toString().lowercase()
        } catch (e: Exception) { pkg.substringAfterLast('.') }
    }

    /**
     * Личный ли это чат Telegram — по id канала уведомления.
     *
     * Telegram называет каналы `<аккаунт>channel_<тип>_<хэш>`, где тип — `private`, `groups`,
     * `channel`, `silent` и так далее. Проверка «содержит private» отсекала лишнее: у чата с
     * приглушёнными уведомлениями тип `silent`, и личная переписка молча пропускалась. Поэтому
     * не ищем разрешённое, а отбрасываем заведомо неличное; незнакомый тип пропускаем дальше —
     * группу всё равно отсеет `isGroupConversation`, а «Избранные» и маска отсеют не-клиента.
     */
    private fun isTelegramPrivate(channelId: String?): Boolean {
        val id = (channelId ?: "").lowercase()
        val type = id.substringAfter("channel_", "").substringBefore('_')
        return type !in setOf("groups", "group", "channel", "channels", "stories", "reactions")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        com.davnozdu.autoresponder.msgrec.MsgrAnswerManager.onPosted(this, sbn)
        com.davnozdu.autoresponder.msgrec.MsgrCaptureManager.onNotificationEvent(sbn)
        // Разбор, запись в журнал, проверка «это бот» (открывает копию cache4.db и сканирует
        // таблицу users), решения и постановка задания уходят в полосу журнала. На главном
        // потоке слушателя это стоило дорого и задерживало обработку следующих уведомлений.
        com.davnozdu.autoresponder.respond.EventQueue.submitMsg { handlePosted(sbn) }
    }

    private fun handlePosted(sbn: StatusBarNotification) {
        try {
            val pkg = sbn.packageName ?: return
            val s = Settings(this)
            if (pkg !in s.monitoredApps) return
            val n = sbn.notification ?: return
            // Дальше уведомление НАШЕ (пакет отслеживается) — каждый отказ логируем,
            // иначе «в журнале пусто» невозможно отличить от «уведомление не пришло».
            val tag = tagFor(pkg)
            fun drop(why: String) { EventLog(this).add("NOTIF[$tag] пропуск: $why") }

            // Сводка группы уведомлений и постоянное уведомление сообщениями не являются
            // вообще — их отсекаем до разбора, иначе в журнал полезут дубли и служебные строки.
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) { drop("сводка группы уведомлений"); return }
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) { drop("постоянное уведомление"); return }

            // Канал или группа Telegram — это вообще не личная переписка: ни отвечать, ни
            // писать в журнал. Проверка стоит до разбора, иначе посты каналов заводили бы
            // в истории собственные ветки и вытесняли разговоры с клиентами.
            if (pkg == "org.telegram.messenger" && !isTelegramPrivate(n.channelId)) {
                drop("Telegram: не личный чат (channel=${n.channelId})"); return
            }

            val ex = NotifResponder.extract(n)
            if (ex == null) { drop("не удалось разобрать (нет MessagingStyle/title/text)"); return }
            val channel = if (pkg == messagesPkg) Channel.MESSAGES else Channel.MESSENGER

            // Боты Telegram — ни в журнал, ни в ответ.
            //
            // Проверка стоит ДО записи в журнал, потому что импортёр переписки ботов туда
            // тоже не пускает: иначе одна и та же лента попадала бы в контекст LLM через
            // уведомления и не попадала через базу. Прежняя проверка смотрела на
            // ОТОБРАЖАЕМОЕ имя и не ловила почти никого: у @bigtweak_post_bot уведомление
            // приходит от «BigTweak autopost», у @hermes_nascz_bot — от «NAS-Hermes»,
            // и 13.09 «NAS-Hermes» получил три автоответа подряд. Теперь username
            // спрашивается у копии базы Telegram (см. TgBots).
            if (pkg == "org.telegram.messenger" &&
                com.davnozdu.autoresponder.store.TgBots.isBot(applicationContext, ex.sender)) {
                drop("Telegram: бот (${ex.sender.take(20)}), не человек"); return
            }

            // ЖУРНАЛ — раньше всех правил ответа.
            //
            // Раньше история писалась внутри NotifResponder.process, то есть после проверок
            // «свежее пяти минут», «есть кнопка Ответить», «робот включён». Всё, что их не
            // проходило, не попадало в журнал вообще — а в контекст следующего ответа уходил
            // разговор с дырами, и робот отвечал так, будто переписки не было. Записывать
            // надо всегда; отвечать — по правилам ниже.
            // RCS идёт своим путём: там запись согласована с дедупом SMS↔RCS.
            // В ту же полосу, что и ответ: работа с БД не должна идти на потоке слушателя,
            // а порядок «сначала записали, потом ответили» обязан сохраниться.
            if (channel == Channel.MESSENGER)
                com.davnozdu.autoresponder.respond.EventQueue.submitMsg {
                    try { NotifResponder.logHistory(applicationContext, ex, tag) }
                    catch (t: Throwable) {
                        if (t !is kotlinx.coroutines.CancellationException)
                            EventLog(applicationContext)
                                .add("NOTIF[$tag] сбой записи в журнал: ${t.javaClass.simpleName}: ${t.message}")
                        throw t
                    }
                }

            // Игнорируем старые/восстановленные уведомления (после перезагрузки система
            // восстанавливает непрочитанные — на них отвечать нельзя). Только свежие.
            val ageMin = (System.currentTimeMillis() - sbn.postTime) / 60_000L
            if (System.currentTimeMillis() - sbn.postTime > s.notifMaxAgeMin * 60_000L) {
                drop("старое уведомление ($ageMin мин > ${s.notifMaxAgeMin})"); return
            }
            val history = n.extras.getCharSequenceArray(Notification.EXTRA_REMOTE_INPUT_HISTORY)
            if (history != null && history.isNotEmpty()) { drop("уже отвечено из уведомления"); return }

            val sender = ex.sender
            val text = ex.text
            if (text.isBlank()) { drop("пустой текст (вложение/стикер?)"); return }
            // Служебные строки WhatsApp приходят под видом чата: ход резервного копирования,
            // «содержимое скрыто», пропущенный звонок. На пропущенный звонок робот отвечал
            // «Сейчас нерабочее время» — клиенту, который ничего не писал.
            if (NotifResponder.isServiceNotification(sender, text)) {
                drop("служебное уведомление мессенджера, не сообщение"); return
            }
            // Заглушки (фото без подписи, стикер, реакция) отсекаем ДО постановки в EventQueue:
            // иначе в окне склейки они пометят предыдущий текстовый вопрос как superseded и
            // сами отбросятся, оставив клиента без ответа.
            if (!NotifText.isVoice(text) && NotifText.isNotAMessage(text)) {
                drop("заглушка/не сообщение (фото/реакция/стикер)"); return
            }

            val hasReply = n.actions?.any { !it.remoteInputs.isNullOrEmpty() } == true
            EventLog(this).add("NOTIF[$tag] from='${sender.take(20)}' group=${ex.isGroup} reply=$hasReply text='${text.take(36)}'")
            NotifResponder.handle(this, sbn, sender, text, channel, tag, ex.isGroup, hasReply,
                ex.senderUris, ex.ts)
        } catch (e: Exception) {
            EventLog(this).add("NOTIF error: ${e.message}")
        }
    }
}
