package com.qeyd.kitabcasi.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Pul qəpiklə (tam ədəd) saxlanır ki, 0.1 + 0.2 kimi yuvarlaqlaşdırma xətaları olmasın. */
private val MAX_AMOUNT = BigDecimal("1000000000")

/** "12,50" və ya "12.5" -> 1250. Səhv və ya sıfır məbləğ üçün null. */
fun parseAmount(text: String): Long? {
    val value = text.trim().replace(" ", "").replace(',', '.').toBigDecimalOrNull() ?: return null
    if (value <= BigDecimal.ZERO || value > MAX_AMOUNT) return null
    return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong().takeIf { it > 0 }
}

/** 123450 -> "1 234,50" (ayırıcılar dilə görə seçilir). */
fun formatAmount(minor: Long, locale: Locale): String =
    DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(locale))
        .format(BigDecimal.valueOf(minor, 2))

/** Redaktə sahəsi üçün sadə yazılış: 1250 -> "12.50". */
fun amountToInput(minor: Long): String = BigDecimal.valueOf(minor, 2).toPlainString()
