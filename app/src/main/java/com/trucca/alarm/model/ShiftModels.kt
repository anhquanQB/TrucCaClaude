package com.trucca.alarm.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

enum class Shift(val label: String, val startHour: Int, val endHour: Int) {
    MORNING("Ca Sáng", 7, 15),
    AFTERNOON("Ca Chiều", 15, 23),
    NIGHT("Ca Khuya", 23, 7)
}

data class ShiftSlot(val date: LocalDate, val shift: Shift, val kip: Char) {
    val start: LocalDateTime
        get() = date.atTime(shift.startHour, 0)
    val end: LocalDateTime
        get() = if (shift == Shift.NIGHT) date.plusDays(1).atTime(shift.endHour, 0)
        else date.atTime(shift.endHour, 0)
}

val ShiftSlot.title: String
    get() = "${shift.label} • Kíp $kip"

val ShiftSlot.text: String
    get() = "%02d:00 – %02d:00 • %02d/%02d".format(
        shift.startHour, shift.endHour, date.dayOfMonth, date.monthValue
    )

/** Chu kỳ 5 Kíp / 10 ngày, mốc ngày 01/12/2026 (khớp Phụ lục 2 - Tháng 12/2026). */
object ShiftSchedule {
    val KIPS = listOf('A', 'B', 'C', 'D', 'E')
    private val anchor: LocalDate = LocalDate.of(2026, 12, 1)
    private val patterns = mapOf(
        Shift.MORNING to "BBCCDDEEAA",
        Shift.AFTERNOON to "CDDEEAABBC",
        Shift.NIGHT to "AABBCCDDEE"
    )

    fun kipOn(date: LocalDate, shift: Shift): Char {
        val idx = Math.floorMod(ChronoUnit.DAYS.between(anchor, date), 10L).toInt()
        return patterns.getValue(shift)[idx]
    }

    fun slot(date: LocalDate, shift: Shift): ShiftSlot = ShiftSlot(date, shift, kipOn(date, shift))

    fun slotsOf(date: LocalDate): List<ShiftSlot> = Shift.values().map { slot(date, it) }

    /** Ca đang diễn ra tại thời điểm [now]. */
    fun current(now: LocalDateTime): ShiftSlot {
        val d = now.toLocalDate()
        val candidates = (-1L..0L).flatMap { slotsOf(d.plusDays(it)) }
        return candidates.first { !now.isBefore(it.start) && now.isBefore(it.end) }
    }

    /** Ca gần nhất của [kip] đang chạy hoặc sắp tới. */
    fun upcomingOrRunning(kip: Char, now: LocalDateTime): ShiftSlot? {
        val d0 = now.toLocalDate()
        var best: ShiftSlot? = null
        for (off in -1L..45L) {
            for (s in Shift.values()) {
                val sl = slot(d0.plusDays(off), s)
                if (sl.kip != kip || !sl.end.isAfter(now)) continue
                if (best == null || sl.start.isBefore(best.start)) best = sl
            }
        }
        return best
    }

    /** Báo thức kế tiếp của [kip]: (ca, thời điểm báo = giờ vào ca - lead). */
    fun nextAlarm(kip: Char, now: LocalDateTime, lead: (Shift) -> Int): Pair<ShiftSlot, LocalDateTime>? {
        val d0 = now.toLocalDate()
        var best: Pair<ShiftSlot, LocalDateTime>? = null
        for (off in -1L..45L) {
            for (s in Shift.values()) {
                val sl = slot(d0.plusDays(off), s)
                if (sl.kip != kip) continue
                val at = sl.start.minusMinutes(lead(s).toLong())
                if (!at.isAfter(now)) continue
                if (best == null || at.isBefore(best.second)) best = Pair(sl, at)
            }
        }
        return best
    }
}

/** Nhân sự TC TĐĐK từng Kíp (Phụ lục 1, mục 4). */
object Roster {
    private val tcTdDk = mapOf(
        'A' to listOf("Trần Xuân An", "Nguyễn Văn Tuấn", "Trần Đình Hợi (DP)"),
        'B' to listOf("Phạm Đình Tuấn", "Trần Xuân Lộc", "Hoàng Đức Kỳ"),
        'C' to listOf("Chu Tiến Đạt", "Nguyễn Văn Dũng", "Nguyễn Anh Quân"),
        'D' to listOf("Đặng Đình Dương", "Trần Quốc An", "Hoàng Minh Dương"),
        'E' to listOf("Hoàng Thanh Hòa", "Phạm Thành Vinh", "Phạm Thị Thủy (DP)")
    )

    fun tcTdDk(kip: Char): List<String> = tcTdDk[kip] ?: emptyList()
}
