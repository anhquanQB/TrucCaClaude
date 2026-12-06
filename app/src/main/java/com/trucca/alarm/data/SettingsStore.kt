package com.trucca.alarm.data

import android.content.Context
import com.trucca.alarm.model.Shift

class SettingsStore(context: Context) {
    private val p = context.applicationContext
        .getSharedPreferences("claude_settings", Context.MODE_PRIVATE)

    var myKip: Char
        get() = (p.getString("my_kip", "C") ?: "C").first()
        set(v) {
            p.edit().putString("my_kip", v.toString()).apply()
        }

    /** Số phút báo thức trước giờ vào ca. */
    fun leadMin(s: Shift): Int = p.getInt("lead_" + s.name, 60)

    fun setLeadMin(s: Shift, v: Int) {
        p.edit().putInt("lead_" + s.name, v.coerceIn(0, 240)).apply()
    }

    var sound: Boolean
        get() = p.getBoolean("sound", true)
        set(v) {
            p.edit().putBoolean("sound", v).apply()
        }

    var watchSync: Boolean
        get() = p.getBoolean("watch_sync", true)
        set(v) {
            p.edit().putBoolean("watch_sync", v).apply()
        }

    /** Nhịp rung / đẩy thông báo (mili giây), mặc định 2,2 giây. */
    var pulseMs: Int
        get() = p.getInt("pulse_ms", 2200)
        set(v) {
            p.edit().putInt("pulse_ms", v.coerceIn(1000, 6000)).apply()
        }

    /** Đánh thức Huawei Sức khỏe khi báo thức bắt đầu và mỗi lần chạy lại sau TẮT 1 PHÚT. */
    var wakeHealth: Boolean
        get() = p.getBoolean("wake_health", true)
        set(v) {
            p.edit().putBoolean("wake_health", v).apply()
        }
}
