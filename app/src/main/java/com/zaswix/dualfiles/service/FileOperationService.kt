package com.zaswix.dualfiles.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.zaswix.dualfiles.MainActivity
import com.zaswix.dualfiles.R
import com.zaswix.dualfiles.data.OperationManager
import com.zaswix.dualfiles.model.OperationProgress
import com.zaswix.dualfiles.model.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service keeping long-running file transfers/archives alive when the app
 * is backgrounded, with live progress and a Cancel action in the notification shade.
 */
class FileOperationService : Service() {

    companion object {
        const val ACTION_START = "com.zaswix.dualfiles.action.OP_START"
        const val ACTION_STOP = "com.zaswix.dualfiles.action.OP_STOP"
        const val ACTION_CANCEL_ALL = "com.zaswix.dualfiles.action.OP_CANCEL_ALL"

        private const val CHANNEL_ID = "dualfiles_operations"
        private const val NOTIFICATION_ID = 4201
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isObserving = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_ALL -> {
                OperationManager.getInstance(this).cancelAll()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val initialNotification = buildNotification(OperationManager.getInstance(this).activeOperations.value.firstOrNull())
        startForegroundCompat(initialNotification)

        if (!isObserving) {
            isObserving = true
            serviceScope.launch {
                OperationManager.getInstance(this@FileOperationService)
                    .activeOperations
                    .collectLatest { active ->
                        val primary = active.firstOrNull()
                        if (primary == null) {
                            stopForegroundCompat()
                            stopSelf()
                        } else {
                            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                            runCatching { nm.notify(NOTIFICATION_ID, buildNotification(primary)) }
                        }
                    }
            }
        }
        return START_NOT_STICKY
    }

    /** Android 15 (API 35+) dataSync foreground service timeout callback. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        OperationManager.getInstance(this).cancelAll()
        stopForegroundCompat()
        stopSelf(startId)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "File Operations",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Progress notifications for file copy, move, and archive tasks"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(progress: OperationProgress?): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FileOperationService::class.java).apply { action = ACTION_CANCEL_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = progress?.title ?: "Running file operation"
        val pct = ((progress?.fraction ?: 0f) * 100).toInt().coerceIn(0, 100)
        val contentText = if (progress != null && progress.currentFileName.isNotBlank()) {
            val speedText = if (progress.speedBytesPerSec > 0L) {
                " • ${formatBytes(progress.speedBytesPerSec)}/s"
            } else ""
            "${progress.currentFileName} ($pct%)$speedText"
        } else {
            "Preparing files…"
        }

        val indeterminate = progress == null || progress.totalBytes <= 0L
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, indeterminate)
            .addAction(0, "Cancel", cancelIntent)
            .build()
    }
}
