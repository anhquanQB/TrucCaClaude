package com.trucca.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nhận mọi loại báo thức nổ, rồi chuyển hết vào cùng một ngõ ra: [AlarmTrigger.fire]. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ShiftAlarmScheduler.ACTION_FIRE -> {
                AlarmTrigger.fire(
                    context,
                    intent.getStringExtra(AlarmService.EXTRA_TITLE) ?: "Báo thức ca",
                    intent.getStringExtra(AlarmService.EXTRA_TEXT) ?: ""
                )
                ShiftAlarmScheduler.rescheduleNext(context)
            }

            FreeAlarmScheduler.ACTION_FIRE_FREE -> {
                val id = intent.getIntExtra(FreeAlarmScheduler.EXTRA_ID, -1)
                val a = FreeAlarmStore(context).get(id) ?: return
                AlarmTrigger.fire(context, FreeAlarmScheduler.title(a), FreeAlarmScheduler.text(a))
                FreeAlarmScheduler.onFired(context, id)
            }

            CountdownScheduler.ACTION_FIRE_COUNTDOWN -> {
                CountdownScheduler.clear(context)
                AlarmTrigger.fire(context, "Hết giờ đếm ngược", "Đã đếm ngược xong")
            }
        }
    }
}
