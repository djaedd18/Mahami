package com.example.util

import java.util.Calendar
import java.util.concurrent.TimeUnit

object ArabicDateUtils {

    private val arabicDays = arrayOf(
        "", "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    )

    private val arabicShortDays = arrayOf(
        "", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت"
    )

    private val arabicMonths = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    fun greetingForHour(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
        when (hour) {
            in 5..11 -> "صباح الإنجاز"
            in 12..16 -> "طاب يومك"
            in 17..20 -> "مساء الهدوء"
            else -> "ليلة هانئة"
        }

    fun formatFullTodayDate(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val dayName = arabicDays[cal.get(Calendar.DAY_OF_WEEK)]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = arabicMonths[cal.get(Calendar.MONTH)]
        return "$dayName، $day $month"
    }

    fun formatDayName(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return arabicDays[cal.get(Calendar.DAY_OF_WEEK)]
    }

    fun formatShortDayName(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return arabicShortDays[cal.get(Calendar.DAY_OF_WEEK)]
    }

    fun formatMonthName(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return arabicMonths[cal.get(Calendar.MONTH)]
    }

    fun formatTime12Ar(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return formatHourMinuteAr(hour24, minute)
    }

    fun formatHourMinuteAr(hour24: Int, minute: Int): String {
        val period = if (hour24 < 12) "ص" else "م"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format("%d:%02d %s", hour12, minute, period)
    }

    fun formatRelativeDue(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return "بدون وقت"
        val timeText = formatTime12Ar(millis)
        return when {
            isSameDay(millis, nowMillis) -> "اليوم • $timeText"
            isTomorrow(millis, nowMillis) -> "غداً • $timeText"
            isYesterday(millis, nowMillis) -> "أمس • $timeText"
            else -> {
                val cal = Calendar.getInstance().apply { timeInMillis = millis }
                val day = cal.get(Calendar.DAY_OF_MONTH)
                val month = arabicMonths[cal.get(Calendar.MONTH)]
                "$day $month • $timeText"
            }
        }
    }

    fun formatOverdueDelta(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = nowMillis - dueMillis
        if (diff <= 0L) return ""
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 60 -> "متأخرة $minutes د"
            hours < 24 -> "متأخرة $hours س"
            else -> "متأخرة $days يوم"
        }
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        if (aMillis <= 0L || bMillis <= 0L) return false
        val a = Calendar.getInstance().apply { timeInMillis = aMillis }
        val b = Calendar.getInstance().apply { timeInMillis = bMillis }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun isTomorrow(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val tomorrow = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return isSameDay(millis, tomorrow.timeInMillis)
    }

    fun isYesterday(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return isSameDay(millis, yesterday.timeInMillis)
    }

    fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun defaultDueMillisForDay(dayStartMillis: Long, hour: Int = 10, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            timeInMillis = dayStartMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun buildUpcomingDays(count: Int = 14): List<Long> {
        val today = startOfDayMillis()
        return (0 until count).map { offset ->
            Calendar.getInstance().apply {
                timeInMillis = today
                add(Calendar.DAY_OF_YEAR, offset)
            }.timeInMillis
        }
    }

    fun reminderOffsetLabel(minutes: Long): String = when (minutes) {
        0L -> "في نفس الوقت"
        10L -> "قبل 10 دقائق"
        15L -> "قبل 15 دقيقة"
        30L -> "قبل 30 دقيقة"
        60L -> "قبل ساعة"
        1440L -> "قبل يوم"
        else -> "قبل $minutes دقيقة"
    }

    fun extractDayPart(millis: Long): Int {
        val hour = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 0..11 -> 0 // Morning
            in 12..16 -> 1 // Afternoon
            else -> 2 // Evening
        }
    }
}
