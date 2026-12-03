package com.trucca.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ShiftAlarmScheduler.ACTION_FIRE) return
        val svc = Intent(context, AlarmService::class.java)
            .setAction(AlarmService.ACTION_START)
            .putExtra(AlarmService.EXTRA_TITLE, intent.getStringExtra(AlarmService.EXTRA_TITLE))
            .putExtra(AlarmService.EXTRA_TEXT, intent.getStringExtra(AlarmService.EXTRA_TEXT))
        ContextCompat.startForegroundService(context, svc)
        ShiftAlarmScheduler.rescheduleNext(context)
    }
}
