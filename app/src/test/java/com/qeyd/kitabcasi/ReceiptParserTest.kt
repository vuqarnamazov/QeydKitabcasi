package com.qeyd.kitabcasi

import com.qeyd.kitabcasi.domain.OcrLine
import com.qeyd.kitabcasi.domain.ReceiptParser
import com.qeyd.kitabcasi.domain.ReceiptTotal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Müxtəlif qəbzlərdə yekun məbləğin tapılması. "|" sağdakı ayrıca parçanı göstərir. */
class ReceiptParserTest {
    private fun scan(vararg rows: String) = ReceiptParser.findTotal(
        rows.flatMapIndexed { y, row ->
            row.split("|").mapIndexed { x, text -> OcrLine(text, x * 300, y * 40 + x * 3, y * 40 + 30 + x * 3) }
        },
    )
    private fun sure(minor: Long) = ReceiptTotal(minor, true)

    @Test fun `azerbaycan kassa qebzi`() = assertEquals(
        sure(1250),
        scan(
            "Tarix: 21.12.2026 Vaxt: 16:41:20", "Malın adı|Say Qiymət Cəmi", "Çörək|2.000 0.65 1.30", "Pendir|1.000 11.20 11.20",
            "YEKUN MƏBLƏĞ|12.50", "ƏDV 18% = 10.59|1.91", "TOPLAM VERGİ|1.91", "Nağd|20.00", "Qalıq qaytarıldı|7.50",
        ),
    )

    @Test fun `endirimden sonraki yekun goturulur`() =
        assertEquals(sure(1500), scan("CƏMİ|20.00", "Endirim|5.00", "YEKUN|15.00"))

    @Test fun `e herfi sehv oxunsa da tapilir`() = assertEquals(sure(834), scan("Su|0.50", "C9Mi:|8,34"))

    @Test fun `mebleg novbeti setirdedir`() = assertEquals(sure(123456), scan("TOTAL", "1 234,56"))

    @Test fun `yekun meblegi ayri setire dusse EDV goturulmur`() =
        assertEquals(sure(1700), scan("Alma|4.50", "YEKUN MƏBLƏĞ", "17.00", "9DV 18%|2.59", "Nağd|20.00"))

    @Test fun `yekun setrinde mebleg yoxdursa novbeti sozlu setir goturulmur`() =
        assertEquals(ReceiptTotal(450, false), scan("Alma|4.50", "YEKUN MƏBLƏĞ", "aDV 18%|2.59"))

    @Test fun `rusca qebz`() = assertEquals(sure(9900), scan("HTOrO|=99.00"))

    @Test fun `acar soz yoxdursa emin deyil`() = assertEquals(ReceiptTotal(740, false), scan("Kofe|3.20", "Keks|7.40", "21.12.2026"))

    @Test fun `mebleg yoxdur`() = assertNull(scan("Salam", "21.12.2026 16:41", "Tel 012 555 12 12"))
}
