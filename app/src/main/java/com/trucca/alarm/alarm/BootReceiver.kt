package com.trucca.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Sau khởi động máy / cập nhật app / đổi giờ: đặt lại cả 3 loại báo thức. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ShiftAlarmScheduler.rescheduleNext(context)
        FreeAlarmScheduler.rescheduleAll(context)
        CountdownScheduler.rescheduleOnBoot(context)
    }
}
