package app.dhyan.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

fun now(): Long = System.currentTimeMillis()

fun today(): LocalDate = LocalDate.now()

fun dayKey(date: LocalDate = today()): String = date.toString()

fun startOfDayMillis(date: LocalDate = today()): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun endOfDayMillis(date: LocalDate = today()): Long =
    date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun formatDuration(ms: Long): String {
    val totalMinutes = ms / 60_000
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        m > 0 -> "${m}m"
        else -> "${ms / 1000}s"
    }
}

fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatMinuteOfDay(minute: Int): String {
    val t = LocalTime.of((minute / 60) % 24, minute % 60)
    return "%02d:%02d".format(t.hour, t.minute)
}

fun minuteOfDayNow(): Int {
    val t = LocalTime.now()
    return t.hour * 60 + t.minute
}
