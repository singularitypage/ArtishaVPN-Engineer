package com.artisha.engineer.ota

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.artisha.engineer.MainActivity
import com.artisha.engineer.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

/** Discord-style status-bar progress for download, verification and PackageInstaller install. */
class UpdateStatusService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collecting = false
    private val nm by lazy { getSystemService(NotificationManager::class.java) }

    override fun onCreate() { super.onCreate(); createChannel() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = AppUpdater.get(applicationContext).state.value
        startForeground(NOTIFICATION_ID, buildNotification(state))
        if (!collecting) {
            collecting = true
            scope.launch { AppUpdater.get(applicationContext).state.collectLatest { s -> publish(s) } }
        }
        return START_NOT_STICKY
    }

    private fun publish(state: OtaState) {
        if (!isActive(state.phase)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE) else { @Suppress("DEPRECATION") stopForeground(true) }
            stopSelf()
            return
        }
        nm.notify(NOTIFICATION_ID, buildNotification(state))
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun isActive(phase: OtaPhase): Boolean = phase == OtaPhase.DOWNLOADING || phase == OtaPhase.VERIFYING || phase == OtaPhase.READY_TO_INSTALL || phase == OtaPhase.INSTALLING || phase == OtaPhase.AWAITING_CONFIRMATION

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Обновления Artisha Engineer", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Прогресс скачивания и установки обновлений приложения"
            setShowBadge(false)
        })
    }

    private fun buildNotification(s: OtaState): Notification {
        val version = s.manifest?.versionName ?: "новой версии"
        val percent = (s.progress.coerceIn(0f, 1f) * 100f).toInt()
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("Artisha Continuum Engineer — обновление")
            .setOngoing(true).setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW).setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        when (s.phase) {
            OtaPhase.DOWNLOADING -> {
                builder.setContentText("Скачиваем " + version + " · " + percent + "%")
                builder.setSubText(human(s.downloadedBytes) + " из " + human(s.totalBytes))
                builder.setProgress(100, percent, false)
            }
            OtaPhase.VERIFYING -> { builder.setContentText("Проверяем SHA-256 и подпись · " + version); builder.setProgress(0, 0, true) }
            OtaPhase.READY_TO_INSTALL -> builder.setContentText("Скачано и проверено — готово к установке")
            OtaPhase.INSTALLING -> { builder.setContentText("Установка " + version + " · PackageInstaller"); builder.setProgress(0, 0, true) }
            OtaPhase.AWAITING_CONFIRMATION -> { builder.setContentText("Подтвердите установку в системном окне"); builder.setProgress(0, 0, true) }
            else -> builder.setContentText("Обновление Artisha Continuum Engineer")
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return builder.setContentIntent(open).build()
    }

    private fun human(bytes: Long): String = if (bytes >= 1024L * 1024L) String.format(Locale.US, "%.1f МБ", bytes / (1024.0 * 1024.0)) else String.format(Locale.US, "%.0f КБ", bytes / 1024.0)

    companion object {
        private const val CHANNEL_ID = "artisha_ota"
        private const val NOTIFICATION_ID = 7202
        fun start(context: Context) {
            try { ContextCompat.startForegroundService(context, Intent(context, UpdateStatusService::class.java)) } catch (_: Throwable) {}
        }
    }
}
