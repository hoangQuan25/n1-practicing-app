package com.example.n1readinglock.scheduler

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.n1readinglock.LockActivity
import com.example.n1readinglock.R
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.model.StudySlotKind

class LockForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_LOCK_SERVICE) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val dateString = intent?.getStringExtra(AlarmScheduler.EXTRA_DATE_STRING)
            ?: ScheduleCalculator.formatDate(System.currentTimeMillis())
        val slotLabel = intent?.getStringExtra(AlarmScheduler.EXTRA_SLOT_LABEL)
            ?: ScheduleCalculator.inferAlarmSlot().timeLabel
        val isTest = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false) ?: false

        ensureNotificationChannel(this)
        wakeScreenBriefly()

        val slot = StudySlot.fromTimeLabel(slotLabel)
        val lockIntent = LockActivity.createIntent(
            context = this,
            dateString = dateString,
            slotLabel = slotLabel,
            isTest = isTest
        ).apply {
            data = Uri.parse("n1readinglock://lock/$dateString/$slotLabel/$isTest")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_FULL_SCREEN_BASE + slot.ordinal,
            lockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = buildLockNotification(fullScreenPendingIntent, isTest, slot.kind)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        // Launch directly when overlay permission is granted or foreground launch is permitted.
        runCatching { startActivity(lockIntent) }

        return START_NOT_STICKY
    }

    private fun buildLockNotification(
        fullScreenPendingIntent: PendingIntent,
        isTest: Boolean,
        kind: StudySlotKind
    ): Notification {
        val title = when {
            isTest -> "必須N1（テスト）"
            kind == StudySlotKind.KANJI_QUIZ -> "漢字クイズの時間です"
            else -> "読解学習の時間です"
        }
        val body = if (kind == StudySlotKind.KANJI_QUIZ) {
            "20問中90%以上でロックを解除しましょう"
        } else {
            "短文2問に挑戦してロックを解除しましょう"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()
    }

    private fun wakeScreenBriefly() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wakeLock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE,
            "N1ReadingLock:AlarmWakeLock"
        )
        runCatching { wakeLock.acquire(5_000L) }
    }

    companion object {
        const val CHANNEL_ID = "n1_reading_lock_alarm_channel"
        private const val NOTIFICATION_ID = 4101
        private const val REQUEST_CODE_FULL_SCREEN_BASE = 4110
        const val ACTION_STOP_LOCK_SERVICE = "com.example.n1readinglock.ACTION_STOP_LOCK_SERVICE"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "読解ロック通知",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "スケジュールされた学習時間（読解・漢字クイズ）を全画面で表示します"
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun createStartIntent(
            context: Context,
            dateString: String,
            slotLabel: String,
            isTest: Boolean
        ): Intent = Intent(context, LockForegroundService::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_DATE_STRING, dateString)
            putExtra(AlarmScheduler.EXTRA_SLOT_LABEL, slotLabel)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
        }

        fun stop(context: Context) {
            val stopIntent = Intent(context, LockForegroundService::class.java).apply {
                action = ACTION_STOP_LOCK_SERVICE
            }
            runCatching { context.stopService(stopIntent) }
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(NOTIFICATION_ID)
        }
    }
}
