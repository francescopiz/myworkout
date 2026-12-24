package com.myworkout.app.ui.components

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateFormats {
    private val localeIt = Locale.forLanguageTag("it-IT")
    private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM", localeIt)
    private val shortDate = DateTimeFormatter.ofPattern("d MMM", localeIt)
    private val fullDateTime = DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm", localeIt)

    fun formatShortDay(epochMs: Long): String =
        shortDay.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun formatShortDate(epochMs: Long): String =
        shortDate.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun formatFullDateTime(epochMs: Long): String =
        fullDateTime.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

    fun startOfCurrentWeekEpochMs(today: LocalDate = LocalDate.now()): Long {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
