package com.trucca.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.trucca.alarm.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId

/** Báo thức tự do do người dùng nhập giờ. */
data class FreeAlarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String,
    val enabled: Boolean,
    val daily: Boolean
)

class FreeAlarmStore(context: Context) {
    private val p = context.applicationContext
        .getSharedPreferences("claude_free_alarms", Context.MODE_PRIVATE)

    fun all(): List<FreeAlarm> {
        val raw = p.getString("list", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FreeAlarm(
                    o.getInt("id"), o.getInt("h"), o.getInt("m"),
                    o.optString("label", ""), o.optBoolean("on", true), o.optBoolean("daily", false)
                )
            }.sortedWith(compareBy<FreeAlarm>({ it.hour }, { it.minute }))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(list: List<FreeAlarm>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("h", it.hour).put("m", it.minute)
                    .put("label", it.label).put("on", it.enabled).put("daily", it.daily)
            )
        }
        p.edit().putString("list", arr.toString()).apply()
    }

    fun add(hour: Int, minute: Int, label: String, daily: Boolean): FreeAlarm {
        val id = p.getInt("next_id", 1)
        p.edit().putInt("next_id", id + 1).apply()
        val a = FreeAlarm(id, hour, minute, label, true, daily)
        save(all() + a)
        return a
    }

    fun update(a: FreeAlarm) = save(all().map { if (it.id == a.id) a else it })

    fun remove(id: Int) = save(all().filter { it.id != id })

    fun get(id: Int): FreeAlarm? = all().firstOrNull { it.id == id }
}

object FreeAlarmScheduler {
    const val ACTION_FIRE_FREE = "com.trucca.alarm.claude.ACTION_FIRE_FREE"
    const val EXTRA_ID = "extra_free_id"
    private const val REQ_BASE = 8000
    private const val REQ_SHOW = 7003
    private const val IMMUTABLE_UPDATE = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun nextTime(a: FreeAlarm, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        var t = now.toLocalDate().atTime(a.hour, a.minute)
        if (!t.isAfter(now)) t = t.plusDays(1)
        return t
    }

    fun title(a: FreeAlarm): String = "Báo thức %02d:%02d".format(a.hour, a.minute)

    fun text(a: FreeAlarm): String = if (a.label.isBlank()) "Báo thức tự do" else a.label

    fun schedule(context: Context, a: FreeAlarm): LocalDateTime? {
        if (!a.enabled) {
            cancel(context, a.id)
            return null
        }
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val at = nextTime(a)
        val i = Intent(app, AlarmReceiver::class.java)
            .setAction(ACTION_FIRE_FREE)
            .putExtra(EXTRA_ID, a.id)
        val pi = PendingIntent.getBroadcast(app, REQ_BASE + a.id, i, IMMUTABLE_UPDATE)
        val showPi = PendingIntent.getActivity(
            app, REQ_SHOW, Intent(app, MainActivity::class.java), IMMUTABLE_UPDATE
        )
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAlarmClock(AlarmManager.AlarmClockInfo(ms, showPi), pi)
        return at
    }

    fun cancel(context: Context, id: Int) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(app, AlarmReceiver::class.java).setAction(ACTION_FIRE_FREE)
        PendingIntent.getBroadcast(
            app, REQ_BASE + id, i, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let {
            am.cancel(it)
            it.cancel()
        }
    }

    fun rescheduleAll(context: Context) {
        FreeAlarmStore(context).all().forEach { schedule(context, it) }
    }

    /** Gọi sau khi báo thức nổ: lặp hằng ngày thì đặt lại, một lần thì tắt. */
    fun onFired(context: Context, id: Int) {
        val st = FreeAlarmStore(context)
        val a = st.get(id) ?: return
        if (a.daily) schedule(context, a) else st.update(a.copy(enabled = false))
    }
}
