package com.qeyd.kitabcasi.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** Qəbz şəklindən oxunmuş bir mətn parçası və onun yeri. */
data class OcrLine(val text: String, val left: Int, val top: Int, val bottom: Int) {
    val center get() = (top + bottom) / 2
}

/** [sure] = "YEKUN" kimi söz tapılıb; əks halda məbləğ sadəcə ehtimaldır. */
data class ReceiptTotal(val amount: Long, val sure: Boolean)

/** Qəbzin yekun məbləğini tapır. Kamera "Ə" hərfini bəzən a/9/o kimi oxuyur, bu nəzərə alınıb. */
object ReceiptParser {
    // Son ödəniləcək məbləğ (endirimdən sonra)
    private val finalWords = Regex("""yekun|\b[a-z]{1,2}t[o0][rg][o0]\b|итого|к оплате|grand total|amount due|[o0]d[ea9o]nil[ea9o]c[ea9o]k""")
    private val sumWords = Regex("""\bc[ea9o]m[i1l]\b|toplam|\btotal\b|всего""")
    // Vergi, qalıq, endirim, verilən nağd pul və cədvəl başlıqları yekun deyil
    private val skipWords = Regex(
        """\b[ea9o0]?dv\b|\d ?%|vergi|\bvat\b|\btax\b|ндс|qal[i1l]q|qaytar|change|сдача|endirim|discount|скидка|sub ?total|\bara\b|bonus|n[a9]gd(?!s)|\bcash\b|наличн|qiym[ea9o]t|miqdar|\bprice\b|\bqty\b""",
    )
    private val onlyAmount = Regex("""[\d\s.,:=*₼$€]*(azn|manat|man|m|usd|eur|rub)?[\d\s.,:=*₼$€]*""")
    private val amount = Regex("""(?<![\d.,:/-])(\d{1,3}(?:[ .,]\d{3})+|\d{1,7})[.,] ?(\d{2})(?![\d:/%]|[.,]\d| ?%)""")

    fun findTotal(lines: List<OcrLine>): ReceiptTotal? {
        val rows = toRows(lines).map { normalize(it) }
        fun search(words: Regex): Long? = rows.indices.mapNotNull { i ->
            val row = rows[i]
            if (!words.containsMatchIn(row) || skipWords.containsMatchIn(row)) null
            // Məbləğ bəzən növbəti sətirdə tək yazılır (yanında başqa söz olmamalıdır)
            else amounts(row).maxOrNull() ?: rows.getOrNull(i + 1)?.takeIf { onlyAmount.matches(it) }
                ?.let { amounts(it).maxOrNull() }
        }.maxOrNull()

        (search(finalWords) ?: search(sumWords))?.let { return ReceiptTotal(it, sure = true) }
        return rows.filterNot { skipWords.containsMatchIn(it) }.flatMap(::amounts).maxOrNull()
            ?.let { ReceiptTotal(it, sure = false) }
    }

    /** Eyni hündürlükdəki parçaları (söz solda, məbləğ sağda) bir sətirdə birləşdirir. */
    private fun toRows(lines: List<OcrLine>): List<String> {
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in lines.sortedBy { it.center }) {
            val last = rows.lastOrNull()?.last()
            if (last != null && abs(line.center - last.center) < minOf(last.bottom - last.top, line.bottom - line.top) / 2) {
                rows.last() += line
            } else rows += mutableListOf(line)
        }
        return rows.map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text } }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").replace('ə', 'e').replace('ı', 'i').replace(Regex("\\s+"), " ")

    private fun amounts(row: String): List<Long> = amount.findAll(row).mapNotNull {
        val whole = it.groupValues[1].filter(Char::isDigit)
        parseAmount("$whole.${it.groupValues[2]}")
    }.toList()
}
