package com.trucca.alarm.alarm

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.trucca.alarm.R

/** Pop-up báo thức hiện trên màn hình khóa: TẮT BÁO THỨC (1 PHÚT) ở giữa, HỦY đỏ nhỏ ở góc trên bên phải. */
class WakePopupActivity : Activity() {

    private val endReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finish()
        }
    }
    private var receiverRegistered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        setContentView(R.layout.dialog_wake_popup)
        applyBlurBehind()
        bindTexts(intent)

        findViewById<View>(R.id.btn_snooze).setOnClickListener {
            send(AlarmService.ACTION_SNOOZE)
            finish()
        }
        findViewById<View>(R.id.btn_cancel).setOnClickListener {
            send(AlarmService.ACTION_CANCEL)
            finish()
        }

        ContextCompat.registerReceiver(
            this, endReceiver, IntentFilter(AlarmService.ACTION_SESSION_ENDED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        bindTexts(intent)
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            try {
                unregisterReceiver(endReceiver)
            } catch (_: Exception) {
            }
        }
        super.onDestroy()
    }

    private fun bindTexts(i: Intent?) {
        findViewById<TextView>(R.id.tv_title).text = i?.getStringExtra(AlarmService.EXTRA_TITLE) ?: "Báo thức"
        findViewById<TextView>(R.id.tv_text).text = i?.getStringExtra(AlarmService.EXTRA_TEXT) ?: ""
    }

    private fun send(action: String) {
        startService(Intent(this, AlarmService::class.java).setAction(action))
    }

    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Làm mờ nền phía sau (API 31+), máy cũ hơn bỏ qua an toàn. */
    private fun applyBlurBehind() {
        if (Build.VERSION.SDK_INT < 31) return
        try {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            val lp = window.attributes
            lp.blurBehindRadius = 48
            window.attributes = lp
        } catch (_: Exception) {
        }
    }
}
