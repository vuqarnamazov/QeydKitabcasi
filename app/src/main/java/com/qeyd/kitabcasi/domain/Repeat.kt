package com.qeyd.kitabcasi.domain

import java.util.Calendar

/** Təkrarlanma növü. Xəbərdarlıqlar ilk üçündən, ödənişlər hamısından istifadə edir. */
enum class Repeat { NONE, DAILY, WEEKLY, MONTHLY, YEARLY }

private const val DAY_MS = 86_400_000L

/**
 * Başlanğıcdan sonrakı [k]-cı təkrarın vaxtı.
 * Həmişə başlanğıcdan hesablanır: 31 yanvar -> 28 fevral -> 31 mart (gün "sürüşmür").
 */
private fun occurrence(anchor: Long, repeat: Repeat, k: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = anchor
        when (repeat) {
            Repeat.NONE -> Unit
            Repeat.DAILY -> add(Calendar.DAY_OF_YEAR, k)
            Repeat.WEEKLY -> add(Calendar.WEEK_OF_YEAR, k)
            Repeat.MONTHLY -> add(Calendar.MONTH, k)
            Repeat.YEARLY -> add(Calendar.YEAR, k)
        }
    }.timeInMillis

/** [after] vaxtından sonrakı ən yaxın təkrar. Təkrar yoxdursa null. */
fun nextAfter(anchor: Long, repeat: Repeat, after: Long): Long? {
    if (repeat == Repeat.NONE) return null
    if (anchor > after) return anchor
    // Uzun dövrələrin qarşısını almaq üçün əvvəlcə təxmini addım tapılır (bir az az götürülür)
    val step = when (repeat) {
        Repeat.DAILY -> DAY_MS
        Repeat.WEEKLY -> 7 * DAY_MS
        Repeat.MONTHLY -> 31 * DAY_MS
        else -> 366 * DAY_MS
    }
    var k = (((after - anchor) / step).toInt() - 1).coerceAtLeast(1)
    while (occurrence(anchor, repeat, k) <= after) k++
    return occurrence(anchor, repeat, k)
}
