package com.example.n1readinglock.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val dateString = intent.getStringExtra(AlarmScheduler.EXTRA_DATE_STRING)
            ?: ScheduleCalculator.formatDate(System.currentTimeMillis())
        val slotLabel = intent.getStringExtra(AlarmScheduler.EXTRA_SLOT_LABEL)
            ?: ScheduleCalculator.inferAlarmSlot().timeLabel

        if (!isTest) {
            AlarmScheduler.scheduleNextStudyAlarm(context)
            PrefetchWorker.schedulePeriodicAndImmediate(context)
        }

        val serviceIntent = LockForegroundService.createStartIntent(
            context = context,
            dateString = dateString,
            slotLabel = slotLabel,
            isTest = isTest
        )
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
