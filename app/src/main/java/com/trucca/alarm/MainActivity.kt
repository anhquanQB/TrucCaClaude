package com.trucca.alarm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.trucca.alarm.alarm.FreeAlarmScheduler
import com.trucca.alarm.alarm.ShiftAlarmScheduler
import com.trucca.alarm.ui.ClaudeTheme
import com.trucca.alarm.ui.MainScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShiftAlarmScheduler.rescheduleNext(this)
        FreeAlarmScheduler.rescheduleAll(this)
        setContent {
            ClaudeTheme {
                MainScreen()
            }
        }
    }
}
