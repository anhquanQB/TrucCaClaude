package com.trucca.alarm.alarm

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * NGÕ RA DUY NHẤT của mọi loại báo thức (theo ca, nhập giờ, đếm ngược, thử).
 * Mọi nguồn đều gọi [fire]; AlarmService lo: đổ chuông + rung điện thoại, đánh thức Huawei Sức khỏe,
 * đẩy thông báo sang đồng hồ, pop-up khóa màn hình, TẮT 1 PHÚT rồi tự chạy lại như ban đầu.
 */
object AlarmTrigger {
    fun fire(context: Context, title: String, text: String) {
        val i = Intent(context, AlarmService::class.java)
            .setAction(AlarmService.ACTION_START)
            .putExtra(AlarmService.EXTRA_TITLE, title)
            .putExtra(AlarmService.EXTRA_TEXT, text)
        ContextCompat.startForegroundService(context, i)
    }
}
