package com.example.n1readinglock.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.n1readinglock.model.StudySlot

object AlarmScheduler {

    const val ACTION_STUDY_ALARM = "com.example.n1readinglock.ACTION_STUDY_ALARM"
    const val ACTION_TEST_ALARM = "com.example.n1readinglock.ACTION_TEST_ALARM"
    const val EXTRA_DATE_STRING = "extra_date_string"
    const val EXTRA_SLOT_LABEL = "extra_slot_label"
    const val EXTRA_IS_TEST = "extra_is_test"

    private const val LEGACY_REQUEST_CODE_NEXT_STUDY = 1001
    private const val REQUEST_CODE_TEST = 1002
    private const val REQUEST_CODE_SLOT_BASE = 1100

    fun scheduleNextStudyAlarm(context: Context) {
        val next = ScheduleCalculator.computeNextOccurrence()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Cancel legacy shared PendingIntent (1001) and any other slot's pending alarm.
        cancelLegacyAlarm(context, alarmManager)
        StudySlot.entries.forEach { slot ->
            if (slot != next.slot) {
                cancelSlotAlarm(context, alarmManager, slot)
            }
        }

        val intent = buildSlotAlarmIntent(
            context = context,
            slot = next.slot,
            dateString = next.dateString
        )
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeForSlot(next.slot),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactSafely(alarmManager, next.triggerAtMillis, pendingIntent)
    }

    fun scheduleTestAlarm(context: Context, delaySeconds: Int = 10) {
        val now = System.currentTimeMillis()
        val triggerAt = now + delaySeconds * 1_000L
        val slot: StudySlot = ScheduleCalculator.inferCurrentSlot(now)
        val dateString = ScheduleCalculator.formatDate(now)

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TEST_ALARM
            putExtra(EXTRA_DATE_STRING, dateString)
            putExtra(EXTRA_SLOT_LABEL, slot.timeLabel)
            putExtra(EXTRA_IS_TEST, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        scheduleExactSafely(alarmManager, triggerAt, pendingIntent)
    }

    private fun requestCodeForSlot(slot: StudySlot): Int = REQUEST_CODE_SLOT_BASE + slot.ordinal

    private fun buildSlotAlarmIntent(
        context: Context,
        slot: StudySlot,
        dateString: String? = null
    ): Intent = Intent(context, AlarmReceiver::class.java).apply {
        action = ACTION_STUDY_ALARM
        data = Uri.parse("n1readinglock://alarm/${slot.timeLabel}")
        if (dateString != null) {
            putExtra(EXTRA_DATE_STRING, dateString)
        }
        putExtra(EXTRA_SLOT_LABEL, slot.timeLabel)
        putExtra(EXTRA_IS_TEST, false)
    }

    private fun cancelSlotAlarm(context: Context, alarmManager: AlarmManager, slot: StudySlot) {
        val existing = PendingIntent.getBroadcast(
            context,
            requestCodeForSlot(slot),
            buildSlotAlarmIntent(context, slot),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun cancelLegacyAlarm(context: Context, alarmManager: AlarmManager) {
        val legacyIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_STUDY_ALARM
        }
        val existing = PendingIntent.getBroadcast(
            context,
            LEGACY_REQUEST_CODE_NEXT_STUDY,
            legacyIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun scheduleExactSafely(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }
}
