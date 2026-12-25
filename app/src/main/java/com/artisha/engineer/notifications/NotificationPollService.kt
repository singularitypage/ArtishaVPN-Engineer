package com.artisha.engineer.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.artisha.engineer.MainActivity
import com.artisha.engineer.R
import com.artisha.engineer.data.ApiClient
import com.artisha.engineer.data.AppNotification
import com.artisha.engineer.data.UnauthorizedException
import kotlinx.coroutines.runBlocking

/**
 * A small foreground poller gives Artisha Engineer real push-like delivery of server-side
 * notification events (new access requests, approvals, rejects, limits, etc.) without
 * Firebase or Google Play Services. The API is long-poll friendly and cheap: one tiny JSON
 * request every 1.5 s, with a single low-importance ongoing notification required by Android.
 */
class NotificationPollService : Service() {
    private val workerLock = Any()
    private var worker: Thread? = null
    @Volatile private var running = false
    private var userId: Long = 0L
    private lateinit var prefs: SharedPreferences

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("artisha_notification_service", MODE_PRIVATE)
        userId = prefs.getLong("user_id", 0L)
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val incoming = intent?.getLongExtra(EXTRA_USER_ID, 0L) ?: 0L
        if (incoming > 0L) {
            if (incoming != userId) {
                synchronized(workerLock) {
                    running = false
                    worker?.interrupt()
                    worker = null
                }
            }
            userId = incoming
            prefs.edit().putLong("user_id", userId).apply()
        }
        if (userId <= 0L) { stopSelf(); return START_NOT_STICKY }
        startForeground(SERVICE_ID, ongoingNotification())
        ensureWorker()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        worker = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureWorker() {
        synchronized(workerLock) {
            if (worker?.isAlive == true) return
            running = true
            val context = applicationContext
            worker = Thread({
                val api = ApiClient(context)
                val key = "last_seen_" + userId
                var last = prefs.getLong(key, 0L)
                while (running) {
                    try {
                        val feed = runBlocking { api.notifications(if (last > 0L) last else 0L) }
                        if (last == 0L) {
                            // The app's foreground poller shows existing unread requests as the big modal.
                            last = feed.latestId
                            prefs.edit().putLong(key, last).apply()
                        } else {
                            for (n in feed.items.sortedBy { it.id }) {
                                if (n.id > last) {
                                    if (!n.read && !n.stale) showEvent(n)
                                    last = n.id
                                }
                            }
                            if (feed.latestId > last) last = feed.latestId
                            prefs.edit().putLong(key, last).apply()
                        }
                    } catch (_: UnauthorizedException) {
                        running = false
                        stopSelf()
                        return@Thread
                    } catch (_: Throwable) {}
                    try { Thread.sleep(1500) } catch (_: InterruptedException) { break }
                }
            }, "ArtishaNotificationPoll").also { it.isDaemon = true; it.start() }
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_EVENTS, "События Artisha", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Заявки, одобрения, отказы и изменения аккаунта"
        })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_SERVICE, "Фоновые уведомления", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Постоянное уведомление, пока Engineer слушает новые события"
            setShowBadge(false)
        })
    }

    private fun ongoingNotification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("Artisha Continuum Engineer")
            .setContentText("Слежу за новыми заявками и событиями")
            .setOngoing(true).setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW).setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(open).build()
    }

    private fun showEvent(n: AppNotification) {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(this, (n.id % 100000).toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val note = NotificationCompat.Builder(this, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(n.title).setContentText(n.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.body))
            .setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setWhen(n.createdAt * 1000L).setShowWhen(true)
            .setContentIntent(pending).build()
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(10000 + (n.id % 100000).toInt(), note)
    }

    companion object {
        private const val CHANNEL_EVENTS = "artisha_events"
        private const val CHANNEL_SERVICE = "artisha_notification_service"
        private const val SERVICE_ID = 7101
        private const val EXTRA_USER_ID = "notification_user_id"
        fun start(context: Context, userId: Long) {
            val i = Intent(context, NotificationPollService::class.java).putExtra(EXTRA_USER_ID, userId)
            ContextCompat.startForegroundService(context, i)
        }
        fun stop(context: Context) { context.stopService(Intent(context, NotificationPollService::class.java)) }
    }
}
