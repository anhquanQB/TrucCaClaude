package com.trucca.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.trucca.alarm.MainActivity
import com.trucca.alarm.data.SettingsStore
import com.trucca.alarm.model.ShiftSchedule
import com.trucca.alarm.model.ShiftSlot
import com.trucca.alarm.model.text
import com.trucca.alarm.model.title
import java.time.LocalDateTime
import java.time.ZoneId

/** Chỉ đặt báo thức cho Kíp của tôi. Luôn chỉ giữ 1 báo thức kế tiếp, nổ xong tự đặt cái sau. */
object ShiftAlarmScheduler {
    const val ACTION_FIRE = "com.trucca.alarm.claude.ACTION_FIRE"
    private const val REQ_FIRE = 7001
    private const val REQ_SHOW = 7002
    private const val IMMUTABLE_UPDATE = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun peekNext(context: Context): Pair<ShiftSlot, LocalDateTime>? {
        val st = SettingsStore(context)
        return ShiftSchedule.nextAlarm(st.myKip, LocalDateTime.now()) { st.leadMin(it) }
    }

    fun rescheduleNext(context: Context): LocalDateTime? {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val next = peekNext(app)
        val base = Intent(app, AlarmReceiver::class.java).setAction(ACTION_FIRE)

        if (next == null) {
            PendingIntent.getBroadcast(
                app, REQ_FIRE, base,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )?.let { am.cancel(it) }
            return null
        }

        val slot = next.first
        val at = next.second
        base.putExtra(AlarmService.EXTRA_TITLE, slot.title)
        base.putExtra(AlarmService.EXTRA_TEXT, slot.text)
        val firePi = PendingIntent.getBroadcast(app, REQ_FIRE, base, IMMUTABLE_UPDATE)
        val showPi = PendingIntent.getActivity(
            app, REQ_SHOW, Intent(app, MainActivity::class.java), IMMUTABLE_UPDATE
        )
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // setAlarmClock: chính xác, xuyên Doze, không cần quyền SCHEDULE_EXACT_ALARM.
        am.setAlarmClock(AlarmManager.AlarmClockInfo(ms, showPi), firePi)
        return at
    }
}
