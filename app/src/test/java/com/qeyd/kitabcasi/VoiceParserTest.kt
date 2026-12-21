package com.qeyd.kitabcasi

import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.domain.VoiceParser
import com.qeyd.kitabcasi.domain.VoiceTxn
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceParserTest {
    @Test fun `xerc`() = assertEquals(VoiceTxn(5000, TxnType.EXPENSE, "Market"), VoiceParser.parse("50 çıxdı market"))
    @Test fun `gelir`() = assertEquals(VoiceTxn(120000, TxnType.INCOME, "Maaş ayın"), VoiceParser.parse("1200 gəldi maaş ayın"))
    @Test fun `manat ve qepik`() = assertEquals(VoiceTxn(1250, TxnType.EXPENSE, "Taksi"), VoiceParser.parse("12 manat 50 qəpik çıxdı taksi"))
    @Test fun `kesr ve rusca`() = assertEquals(VoiceTxn(9990, TxnType.EXPENSE, "Продукты"), VoiceParser.parse("99,90 потратил продукты"))
    @Test fun `basliqdaki reqem toxunulmur`() = assertEquals(VoiceTxn(300, TxnType.EXPENSE, "3 çörək"), VoiceParser.parse("3 çıxdı 3 çörək"))
    @Test fun `nov deyilmeyib`() = assertEquals(VoiceTxn(700, null, "Kofe"), VoiceParser.parse("7 kofe"))
    @Test fun `mebleg yoxdur`() = assertEquals(VoiceTxn(null, TxnType.INCOME, "Hədiyyə"), VoiceParser.parse("gəldi hədiyyə"))
}
