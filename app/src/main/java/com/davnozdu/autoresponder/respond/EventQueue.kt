package com.davnozdu.autoresponder.respond

import android.content.Context
import com.davnozdu.autoresponder.data.EventLog
import com.davnozdu.autoresponder.store.RuntimeDb
import com.davnozdu.autoresponder.notif.NotifListenerService
import com.davnozdu.autoresponder.notif.NotifResponder
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.security.MessageDigest

/** Durable work, three independent customers, FIFO for each verified identity. */
object EventQueue {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scheduling = Mutex()
    private val active = mutableSetOf<String>()
    private var wake: Job? = null
    @Volatile private var started = false
    // Short history imports only. Network calls never run in this lane.
    private val history = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    init {
        scope.launch {
            // Внешний while обязателен: раньше CancellationException от одного блока рвала цикл
            // `for` вместе с корутиной, канал оставался открытым, и submitMsg продолжал
            // принимать задачи в никуда — без единой строки в журнале.
            while (true) {
                val job = history.receiveCatching().getOrNull() ?: break
                try { job() }
                catch (e: kotlinx.coroutines.CancellationException) { /* отменили один блок — полоса жива */ }
                catch (e: Exception) { EventLog().add("QUEUE(hist): ${e.javaClass.simpleName}: ${e.message}") }
            }
        }
    }
    fun submitMsg(block: suspend () -> Unit) { history.trySend(block) }
    fun submit(block: suspend () -> Unit) { scope.launch { block() } }

    @Synchronized fun start(context: Context) {
        if (started) return
        RuntimeDb.get(context).recover()
        started = true
        kick(context)
    }
    fun token(raw: String): String = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
    fun enqueue(context: Context, who: String, kind: String, payload: JSONObject, token: String, ttl: Long, availableInMs: Long = 0) {
        val app = context.applicationContext
        start(app)
        RuntimeDb.get(app).enqueue(token, who, kind, payload.toString(), ttl, availableInMs)
        kick(app)
    }
    fun kick(context: Context) {
        val app = context.applicationContext
        scope.launch {
            scheduling.withLock {
                val db = RuntimeDb.get(app)
                while (active.size < 3) {
                    val job = db.next(active.map { db.canonical(it) }.toSet(), NotifListenerService.isConnected)
                    if (job == null) {
                        val wait=db.nextDelay()
                        if(wait>0) {
                            wake?.cancel(); wake=scope.launch { delay(wait); kick(app) }
                            // Будильник — страховка на случай, когда процесс заморожен Doze и
                            // корутинный delay просыпается с опозданием. Для коротких пауз он
                            // не нужен: два пробуждения на одно и то же время только зря будят.
                            if (wait > 60_000L) scheduleWake(app, wait)
                        }
                        break
                    }
                    active.add(job.who)
                    scope.launch {
                        try {
                            val p = JSONObject(job.payload)
                            if (job.kind == "notification") NotifResponder.replay(app, p, job.id, job.created)
                            else Responder.process(app, p.optString("number"), p.optString("text").ifBlank { null },
                                Kind.valueOf(job.kind), p.optInt("subId", -1), job.id, job.created,
                                fromQuietHold = p.optBoolean("quietHold", false))
                            db.finish(job.id)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            db.state(job.id, "failed", "${e.javaClass.simpleName}: ${e.message}")
                            EventLog(app).add("QUEUE #${job.id}: ${e.javaClass.simpleName}: ${e.message}")
                        } finally {
                            scheduling.withLock { active.remove(job.who) }
                            kick(app)
                        }
                    }
                }
            }
        }
    }
    const val ACTION_WAKE = "com.davnozdu.autoresponder.QUEUE_WAKE"

    /**
     * Страховка для корутинного таймера выше: у спящего телефона процесс замораживается, и
     * `delay` просыпается с опозданием. 25.10 запуск, назначенный на 08:55, случился только
     * после 09:00, когда задание уже истекло, — голосовое клиента не обработалось. Будильник
     * с allowWhileIdle будит процесс сам. Неточный (точный требует отдельного разрешения),
     * но TTL заданий рассчитан с запасом. Лишний kick безвреден: очередь просто ничего не найдёт.
     */
    private fun scheduleWake(context: Context, wait: Long) {
        try {
            val am = context.getSystemService(android.app.AlarmManager::class.java) ?: return
            val pi = android.app.PendingIntent.getBroadcast(context, 31,
                android.content.Intent(context, com.davnozdu.autoresponder.notif.NotifActionReceiver::class.java)
                    .setAction(ACTION_WAKE),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + wait + 1_000L, pi)
        } catch (e: Exception) {
            EventLog(context).add("QUEUE: будильник не поставлен: ${e.message}")
        }
    }

    fun defer(context: Context, id: Long) { RuntimeDb.get(context).defer(id,10_000) }
    fun beforeSend(context: Context, job: Long): Boolean {
        val db = RuntimeDb.get(context)
        if (!db.valid(job)) {
            db.state(job, "expired", "Ответ устарел во время подготовки")
            // Раньше это состояние оседало только в RuntimeDb (видно лишь через прямой SQL-
            // запрос к БД) — снаружи неотличимо от "уведомление вовсе не пришло". Найдено при
            // разборе реального пропущенного ответа клиенту: подготовка (историческая
            // MsgrBridge.sync внутри Responder.historyBlock) заняла в разы дольше своего
            // короткого бюджета и съела весь TTL задания — EventLog. молчал.
            EventLog(context).add("QUEUE #$job: ответ устарел во время подготовки, не отправлен")
            return false
        }
        db.state(job, "sending")
        return true
    }
}
