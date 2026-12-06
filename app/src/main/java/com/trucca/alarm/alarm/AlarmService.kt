package com.trucca.alarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import com.trucca.alarm.R
import com.trucca.alarm.data.SettingsStore

/**
 * Phiên báo thức 60 phút: rung nhịp liên tục (mặc định 2,2 giây/nhịp), đẩy thông báo sang đồng hồ
 * qua kênh trucca_huawei_watch_msg_v4 (CATEGORY_MESSAGE, KHÔNG dùng CallStyle), cancel() trước notify().
 * TẮT 1 PHÚT = tạm ngừng 60 giây rồi tự rung lại; HỦY = dừng hẳn phiên.
 */
class AlarmService : Service() {

    companion object {
        const val ACTION_START = "com.trucca.alarm.claude.START"
        const val ACTION_SNOOZE = "com.trucca.alarm.claude.SNOOZE"
        const val ACTION_CANCEL = "com.trucca.alarm.claude.CANCEL"
        const val ACTION_SESSION_ENDED = "com.trucca.alarm.claude.SESSION_ENDED"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"

        private const val CH_WATCH = "trucca_huawei_watch_msg_v4"
        private const val CH_FG = "trucca_claude_alarm_fg_v1"
        private const val NOTIF_FG = 2001
        private const val NOTIF_PULSE = 2002
        private const val SESSION_MS = 60L * 60L * 1000L
        private const val SNOOZE_MS = 60L * 1000L
        private val VIB_PATTERN = longArrayOf(0, 800, 200, 800)
        private const val IMMUTABLE_UPDATE = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: SettingsStore
    private lateinit var nm: NotificationManager

    private var title = ""
    private var text = ""
    private var running = false
    private var sessionEndAt = 0L
    private var pausedUntil = 0L
    private var resumeFromSnooze = false

    private var player: MediaPlayer? = null
    private var cpuLock: PowerManager.WakeLock? = null
    private var screenLock: PowerManager.WakeLock? = null
    private var largeIcon: Bitmap? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this)
        nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> stopSession()
            ACTION_SNOOZE -> snooze()
            else -> startSession(intent)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopSound()
        releaseLocks()
        running = false
        super.onDestroy()
    }

    // ---------------------------------------------------------------- phiên báo thức

    private fun startSession(intent: Intent?) {
        title = intent?.getStringExtra(EXTRA_TITLE) ?: "Báo thức"
        text = intent?.getStringExtra(EXTRA_TEXT) ?: ""
        startFg()
        running = true
        sessionEndAt = SystemClock.elapsedRealtime() + SESSION_MS
        pausedUntil = 0L
        resumeFromSnooze = false
        acquireLocks()
        stopSound()
        if (store.sound) startSound()
        launchPopup()
        if (store.wakeHealth) wakeHuaweiHealth()
        handler.removeCallbacksAndMessages(null)
        handler.post(pulse)
    }

    private val pulse = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (now >= sessionEndAt) {
                stopSession()
                return
            }
            if (now < pausedUntil) {
                handler.postDelayed(this, pausedUntil - now)
                return
            }
            if (resumeFromSnooze) {
                resumeFromSnooze = false
                if (store.sound) startSound()
                launchPopup()
                if (store.wakeHealth) wakeHuaweiHealth()
            }
            doPulse()
            handler.postDelayed(this, store.pulseMs.toLong())
        }
    }

    private fun doPulse() {
        vibratePhone()
        if (store.watchSync) {
            nm.cancel(NOTIF_PULSE) // cancel() trước notify() trên cùng ID để không bị dồn/nghẽn
            nm.notify(NOTIF_PULSE, buildPulseNotification())
        }
    }

    private fun snooze() {
        if (!running) return
        pausedUntil = SystemClock.elapsedRealtime() + SNOOZE_MS
        resumeFromSnooze = true
        stopSound()
        vibrator()?.cancel()
        nm.cancel(NOTIF_PULSE)
        handler.removeCallbacks(pulse)
        handler.postDelayed(pulse, SNOOZE_MS)
    }

    private fun stopSession() {
        running = false
        handler.removeCallbacksAndMessages(null)
        stopSound()
        vibrator()?.cancel()
        releaseLocks()
        nm.cancel(NOTIF_PULSE)
        sendBroadcast(Intent(ACTION_SESSION_ENDED).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ---------------------------------------------------------------- thông báo

    private fun createChannels() {
        val watch = NotificationChannel(CH_WATCH, "Báo thức • Đồng hồ", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Đẩy nhịp rung sang đồng hồ thông minh"
            enableVibration(true)
            vibrationPattern = VIB_PATTERN
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val fg = NotificationChannel(CH_FG, "Báo thức đang chạy", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Hiện pop-up báo thức trên màn hình khóa"
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(listOf(watch, fg))
    }

    private fun popupIntent(): Intent =
        Intent(this, WakePopupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_TEXT, text)

    private fun popupPi(): PendingIntent =
        PendingIntent.getActivity(this, 11, popupIntent(), IMMUTABLE_UPDATE)

    private fun cancelPi(): PendingIntent =
        PendingIntent.getService(
            this, 12, Intent(this, AlarmService::class.java).setAction(ACTION_CANCEL), IMMUTABLE_UPDATE
        )

    private fun icon(): Bitmap? {
        if (largeIcon == null) {
            largeIcon = BitmapFactory.decodeResource(resources, R.drawable.ic_watch_large)
        }
        return largeIcon
    }

    private fun buildFgNotification(): Notification =
        NotificationCompat.Builder(this, CH_FG)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(icon())
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(popupPi())
            .setFullScreenIntent(popupPi(), true)
            .addAction(0, "HỦY BÁO THỨC", cancelPi())
            .build()

    private fun buildPulseNotification(): Notification =
        NotificationCompat.Builder(this, CH_WATCH)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(icon())
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(VIB_PATTERN)
            .setAutoCancel(false)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(popupPi())
            .addAction(0, "HỦY BÁO THỨC", cancelPi())
            .build()

    private fun startFg() {
        val n = buildFgNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_FG, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_FG, n)
        }
    }

    // ---------------------------------------------------------------- phone: rung, chuông, màn hình

    @Suppress("DEPRECATION")
    private fun vibrator(): Vibrator? = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    @Suppress("DEPRECATION")
    private fun vibratePhone() {
        val v = vibrator() ?: return
        val effect = VibrationEffect.createWaveform(VIB_PATTERN, -1)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        try {
            v.vibrate(effect, attrs)
        } catch (_: Exception) {
            v.vibrate(effect)
        }
    }

    private fun startSound() {
        if (player != null) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            player = mp
        } catch (_: Exception) {
            player = null
        }
    }

    private fun stopSound() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        releaseLocks()
        cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "trucca:alarm_cpu").apply {
            setReferenceCounted(false)
            acquire(SESSION_MS + 60_000L)
        }
        screenLock = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "trucca:alarm_screen"
        ).apply {
            setReferenceCounted(false)
            acquire(15_000L)
        }
    }

    private fun releaseLocks() {
        try {
            if (cpuLock?.isHeld == true) cpuLock?.release()
        } catch (_: Exception) {
        }
        try {
            if (screenLock?.isHeld == true) screenLock?.release()
        } catch (_: Exception) {
        }
        cpuLock = null
        screenLock = null
    }

    private fun launchPopup() {
        try {
            startActivity(popupIntent())
        } catch (_: Exception) {
            // Bị chặn chạy nền: đã có fullScreenIntent trên thông báo làm phương án dự phòng.
        }
    }

    /** Đánh thức nhẹ Huawei Sức khỏe rồi gọi lại pop-up để vẫn nổi trên màn hình khóa. */
    private fun wakeHuaweiHealth() {
        try {
            val li = packageManager.getLaunchIntentForPackage("com.huawei.health") ?: return
            li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(li)
            handler.postDelayed({ if (running) launchPopup() }, 900L)
        } catch (_: Exception) {
        }
    }
}
