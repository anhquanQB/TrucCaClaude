package com.trucca.alarm.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.trucca.alarm.alarm.AlarmService
import com.trucca.alarm.alarm.ShiftAlarmScheduler
import com.trucca.alarm.data.SettingsStore
import com.trucca.alarm.model.Roster
import com.trucca.alarm.model.Shift
import com.trucca.alarm.model.ShiftSchedule
import com.trucca.alarm.model.text
import com.trucca.alarm.model.title
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.YearMonth

private val TNUM = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun MainScreen() {
    val ctx = LocalContext.current
    val store = remember { SettingsStore(ctx) }
    var tab by remember { mutableIntStateOf(0) }
    var myKip by remember { mutableStateOf(store.myKip) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }
    val setKip: (Char) -> Unit = { k ->
        myKip = k
        store.myKip = k
        ShiftAlarmScheduler.rescheduleNext(ctx)
    }
    val tabs = listOf("🏠" to "Trang chủ", "📅" to "Lịch tháng", "⚙️" to "Cài đặt")

    Scaffold(
        containerColor = BgColor,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0E1B3D)) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(t.first) },
                        label = { Text(t.second, maxLines = 1) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeTab(now, myKip)
                1 -> CalendarTab(now, myKip)
                else -> SettingsTab(store, myKip, setKip)
            }
        }
    }
}

// ------------------------------------------------------------------ chung

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardColor)
            .border(BorderStroke(1.dp, CardBorder), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) { content() }
}

@Composable
private fun GlassButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Accent.copy(alpha = 0.22f))
            .border(BorderStroke(1.dp, Accent.copy(alpha = 0.6f)), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
            .border(
                BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) Accent else Color.White.copy(alpha = 0.22f)),
                RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun fmtDuration(d: Duration): String {
    val s = d.seconds.coerceAtLeast(0)
    val days = s / 86400
    val h = (s % 86400) / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    val hms = "%02d:%02d:%02d".format(h, m, sec)
    return if (days > 0) "$days ngày $hms" else hms
}

private fun DayOfWeek.vn(): String = when (this) {
    DayOfWeek.MONDAY -> "T2"
    DayOfWeek.TUESDAY -> "T3"
    DayOfWeek.WEDNESDAY -> "T4"
    DayOfWeek.THURSDAY -> "T5"
    DayOfWeek.FRIDAY -> "T6"
    DayOfWeek.SATURDAY -> "T7"
    DayOfWeek.SUNDAY -> "CN"
}

// ------------------------------------------------------------------ Trang chủ

@Composable
private fun HomeTab(now: LocalDateTime, myKip: Char) {
    val ctx = LocalContext.current
    val cur = ShiftSchedule.current(now)
    val mine = ShiftSchedule.upcomingOrRunning(myKip, now)
    val nextAlarm = ShiftAlarmScheduler.peekNext(ctx)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard {
            Text("ĐANG TRỰC", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(cur.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
            Text(cur.text, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, style = TNUM)
            Spacer(Modifier.height(8.dp))
            Text("TC TĐĐK: " + Roster.tcTdDk(cur.kip).joinToString(", "), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }

        GlassCard {
            Text("CA CỦA TÔI • KÍP $myKip", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (mine == null) {
                Text("Chưa có ca trong 45 ngày tới", color = Color.White)
            } else {
                val running = !now.isBefore(mine.start)
                val left = if (running) Duration.between(now, mine.end) else Duration.between(now, mine.start)
                Text(mine.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(mine.text, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, style = TNUM)
                Spacer(Modifier.height(8.dp))
                Text(
                    (if (running) "Đang trực • còn " else "Vào ca sau ") + fmtDuration(left),
                    color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold, style = TNUM
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (nextAlarm == null) "Báo thức kế tiếp: chưa có" else
                    "Báo thức kế tiếp: %02d:%02d • %02d/%02d".format(
                        nextAlarm.second.hour, nextAlarm.second.minute,
                        nextAlarm.second.dayOfMonth, nextAlarm.second.monthValue
                    ),
                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, style = TNUM
            )
        }
    }
}

// ------------------------------------------------------------------ Lịch tháng

@Composable
private fun CalendarTab(now: LocalDateTime, myKip: Char) {
    var ym by remember { mutableStateOf(YearMonth.from(now)) }
    val today = now.toLocalDate()
    val state = rememberLazyListState()
    val days = ym.lengthOfMonth()

    LaunchedEffect(ym) {
        state.scrollToItem(if (YearMonth.from(today) == ym) today.dayOfMonth - 1 else 0)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Chip("‹", false) { ym = ym.minusMonths(1) }
            Text("Tháng %02d/%d".format(ym.monthValue, ym.year), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Chip("›", false) { ym = ym.plusMonths(1) }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            listOf("Ngày", "Sáng", "Chiều", "Đêm").forEach {
                Text(it, Modifier.weight(1f), color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontSize = 13.sp)
            }
        }
        LazyColumn(state = state, modifier = Modifier.weight(1f)) {
            items(days) { i ->
                val date = ym.atDay(i + 1)
                val isToday = date == today
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isToday) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "%02d %s".format(date.dayOfMonth, date.dayOfWeek.vn()),
                        Modifier.weight(1f), color = Color.White, textAlign = TextAlign.Center,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal, style = TNUM
                    )
                    Shift.values().forEach { s ->
                        val k = ShiftSchedule.kipOn(date, s)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (k == myKip) Accent.copy(alpha = 0.35f) else Color.Transparent)
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Text(k.toString(), color = Color.White, fontWeight = if (k == myKip) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
            // đệm đáy để ngày cuối tháng vẫn cuộn lên sát thanh tiêu đề
            item { Spacer(Modifier.height(480.dp)) }
        }
    }
}

// ------------------------------------------------------------------ Cài đặt

@Composable
private fun SettingsTab(store: SettingsStore, myKip: Char, setKip: (Char) -> Unit) {
    val ctx = LocalContext.current
    var leads by remember { mutableStateOf(Shift.values().associateWith { store.leadMin(it) }) }
    var sound by remember { mutableStateOf(store.sound) }
    var watch by remember { mutableStateOf(store.watchSync) }
    var pulse by remember { mutableIntStateOf(store.pulseMs) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard {
            Text("Kíp của tôi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShiftSchedule.KIPS.forEach { k -> Chip(k.toString(), k == myKip) { setKip(k) } }
            }
        }

        GlassCard {
            Text("Báo thức trước giờ vào ca", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Shift.values().forEach { s ->
                val v = leads.getValue(s)
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.label, Modifier.weight(1f), color = Color.White)
                    Chip("−", false) {
                        store.setLeadMin(s, v - 5)
                        leads = leads + (s to store.leadMin(s))
                        ShiftAlarmScheduler.rescheduleNext(ctx)
                    }
                    Text("$v phút", Modifier.padding(horizontal = 12.dp), color = Color.White, style = TNUM)
                    Chip("+", false) {
                        store.setLeadMin(s, v + 5)
                        leads = leads + (s to store.leadMin(s))
                        ShiftAlarmScheduler.rescheduleNext(ctx)
                    }
                }
            }
        }

        GlassCard {
            Text("Rung & đồng hồ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Chuông trên điện thoại", Modifier.weight(1f), color = Color.White)
                Switch(checked = sound, onCheckedChange = { sound = it; store.sound = it })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Đẩy rung sang Huawei Watch", Modifier.weight(1f), color = Color.White)
                Switch(checked = watch, onCheckedChange = { watch = it; store.watchSync = it })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Nhịp rung", Modifier.weight(1f), color = Color.White)
                Chip("−", false) { store.pulseMs = pulse - 200; pulse = store.pulseMs }
                Text("%.1f giây".format(pulse / 1000.0), Modifier.padding(horizontal = 12.dp), color = Color.White, style = TNUM)
                Chip("+", false) { store.pulseMs = pulse + 200; pulse = store.pulseMs }
            }
        }

        GlassCard {
            Text("Quyền hệ thống", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("THỬ BÁO THỨC", Modifier.fillMaxWidth()) {
                    val i = Intent(ctx, AlarmService::class.java)
                        .setAction(AlarmService.ACTION_START)
                        .putExtra(AlarmService.EXTRA_TITLE, "Thử báo thức • Kíp $myKip")
                        .putExtra(AlarmService.EXTRA_TEXT, "Kiểm tra rung điện thoại & đồng hồ")
                    ContextCompat.startForegroundService(ctx, i)
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    GlassButton("Cấp quyền thông báo", Modifier.fillMaxWidth()) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                GlassButton("Bỏ tối ưu pin", Modifier.fillMaxWidth()) {
                    openSettings(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
                }
                GlassButton("Quyền khác của ứng dụng (MIUI)", Modifier.fillMaxWidth()) {
                    openSettings(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
                }
                if (Build.VERSION.SDK_INT >= 34) {
                    GlassButton("Quyền hiện toàn màn hình", Modifier.fillMaxWidth()) {
                        openSettings(ctx, Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + ctx.packageName)))
                    }
                }
            }
        }
    }
}

private fun openSettings(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}
