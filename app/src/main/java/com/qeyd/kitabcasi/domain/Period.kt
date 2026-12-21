package com.qeyd.kitabcasi.domain

import java.util.Calendar

/** Ödənişlər ekranındakı tarix filtri. */
enum class Period { DAY, WEEK, MONTH, YEAR, ALL }

/** Tarix aralığı: [start] daxildir, [end] daxil deyil. */
data class DateRange(val start: Long, val end: Long) {
    operator fun contains(time: Long) = time in start until end
}

/** Seçilmiş dövrün aralığı. [offset]: 0 = indiki, -1 = əvvəlki, 1 = növbəti. */
fun Period.range(now: Long, offset: Int = 0): DateRange {
    if (this == Period.ALL) return DateRange(Long.MIN_VALUE, Long.MAX_VALUE)
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val field = when (this) {
        Period.DAY -> Calendar.DAY_OF_YEAR
        Period.WEEK -> {
            val sinceMonday = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            cal.add(Calendar.DAY_OF_YEAR, -sinceMonday)
            Calendar.WEEK_OF_YEAR
        }
        Period.MONTH -> { cal.set(Calendar.DAY_OF_MONTH, 1); Calendar.MONTH }
        else -> { cal.set(Calendar.DAY_OF_YEAR, 1); Calendar.YEAR }
    }
    cal.add(field, offset)
    val start = cal.timeInMillis
    cal.add(field, 1)
    return DateRange(start, cal.timeInMillis)
}
