package com.qeyd.kitabcasi.domain

import com.qeyd.kitabcasi.data.TxnType
import java.util.Locale

/** Səsli ödəniş: məbləğ, növ (null = deyilməyib) və başlıq. */
data class VoiceTxn(val amount: Long?, val type: TxnType?, val title: String)

/**
 * "50 çıxdı market" -> 50 ₼ xərc, başlıq "market".
 * "1200 gəldi maaş" -> 1200 ₼ gəlir. Söz sırası səhv olsa da işləyir.
 */
object VoiceParser {
    private val income = setOf(
        "gəldi", "geldi", "gəlib", "gəlir", "gelir", "daxil", "aldım", "aldim",
        "пришло", "пришли", "пришёл", "получил", "получила", "доход", "income", "received", "got", "earned",
    )
    private val expense = setOf(
        "çıxdı", "cixdi", "çixdi", "cıxdı", "çıxıb", "xərc", "xerc", "xərclədim", "verdim", "ödədim", "odedim",
        "ушло", "ушли", "потратил", "потратила", "расход", "заплатил", "spent", "paid", "expense",
    )
    private val currency = setOf(
        "manat", "man", "azn", "₼", "qəpik", "qepik", "rubl", "рубль", "рубля", "рублей", "руб", "копеек",
        "dollar", "dollars", "$", "usd", "евро", "euro", "eur", "€", "доллар", "долларов",
    )
    private val number = Regex("""\d+(?:[.,]\d{1,2})?""")

    fun parse(text: String): VoiceTxn {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        var type: TxnType? = null
        val numbers = mutableListOf<String>()
        val rest = mutableListOf<String>()
        for (w in words) {
            val key = w.lowercase(Locale.ROOT).trim('.', ',', '!', '?', ':', ';')
            when {
                type == null && key in income -> type = TxnType.INCOME
                type == null && key in expense -> type = TxnType.EXPENSE
                key in currency -> Unit
                // Rəqəmlər yalnız başlıq başlamazdan əvvəl məbləğ sayılır ("50 çıxdı 3 çörək")
                rest.isEmpty() && (type == null || numbers.isEmpty()) && number.matches(key.trimEnd('₼', '$', '€')) -> numbers += key.trimEnd('₼', '$', '€')
                else -> rest += w
            }
        }
        // "12 manat 50 qəpik" -> 12.50
        val amountText = when {
            numbers.isEmpty() -> null
            numbers.size >= 2 && !numbers[0].any { it == '.' || it == ',' } &&
                (numbers[1].toIntOrNull() ?: 100) in 0..99 -> "${numbers[0]}.${numbers[1].padStart(2, '0')}"
            else -> numbers[0]
        }
        return VoiceTxn(amountText?.let(::parseAmount), type, rest.joinToString(" ").replaceFirstChar { it.uppercase() })
    }
}
