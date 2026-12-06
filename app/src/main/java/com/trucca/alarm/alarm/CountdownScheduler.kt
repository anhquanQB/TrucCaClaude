package com.trucca.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.trucca.alarm.MainActivity

/** Báo thức đếm ngược: lưu thời điểm kết thúc, đặt bằng setAlarmClock nên vẫn chính xác khi tắt màn hình. */
object CountdownScheduler {
    const val ACTION_FIRE_COUNTDOWN = "com.trucca.alarm.claude.ACTION_FIRE_COUNTDOWN"
    private const val REQ_FIRE = 9001
    private const val REQ_SHOW = 9002
    private const val IMMUTABLE_UPDATE = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("claude_countdown", Context.MODE_PRIVATE)

    fun start(context: Context, seconds: Long) {
        if (seconds <= 0L) return
        val end = System.currentTimeMillis() + seconds * 1000L
        prefs(context).edit().putLong("end", end).apply()
        schedule(context, end)
    }

    private fun schedule(context: Context, endMs: Long) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(app, AlarmReceiver::class.java).setAction(ACTION_FIRE_COUNTDOWN)
        val pi = PendingIntent.getBroadcast(app, REQ_FIRE, i, IMMUTABLE_UPDATE)
        val showPi = PendingIntent.getActivity(
            app, REQ_SHOW, Intent(app, MainActivity::class.java), IMMUTABLE_UPDATE
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(endMs, showPi), pi)
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(app, AlarmReceiver::class.java).setAction(ACTION_FIRE_COUNTDOWN)
        PendingIntent.getBroadcast(
            app, REQ_FIRE, i, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let {
            am.cancel(it)
            it.cancel()
        }
        clear(context)
    }

    fun clear(context: Context) {
        prefs(context).edit().remove("end").apply()
    }

    /** Số mili giây còn lại; 0 nếu không có đếm ngược nào đang chạy. */
    fun remainingMs(context: Context): Long {
        val end = prefs(context).getLong("end", 0L)
        return if (end == 0L) 0L else (end - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun isRunning(context: Context): Boolean = remainingMs(context) > 0L

    fun rescheduleOnBoot(context: Context) {
        val end = prefs(context).getLong("end", 0L)
        if (end > System.currentTimeMillis()) schedule(context, end) else clear(context)
    }
}
