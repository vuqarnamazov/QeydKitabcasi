package com.qeyd.kitabcasi

import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.data.reminderFromJson
import com.qeyd.kitabcasi.data.toJson
import com.qeyd.kitabcasi.data.txnFromJson
import com.qeyd.kitabcasi.domain.Repeat
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.x versiyasının məlumatı itkisiz oxunmalıdır. */
class LegacyDataTest {
    private val now = 1_797_868_800_000L
    private val day = 86_400_000L

    @Test fun `kohne xerc oxunur`() {
        val t = txnFromJson(
            JSONObject("""{"id":7,"amount":12.35,"type":"xərc","period":"aylıq","category":"Qida","note":"çörək","receipt":"","recurring":false,"time":${now - day}}"""),
            now,
        )
        assertEquals(7L, t.id)
        assertEquals(1235L, t.amount)
        assertEquals(TxnType.EXPENSE, t.type)
        assertEquals("food", t.category)
        assertEquals("çörək", t.note)
        assertEquals(Repeat.NONE, t.repeat)
        assertNull(t.nextTime)
    }

    @Test fun `kohne tekrarlanan gelir gelecekden davam edir`() {
        val t = txnFromJson(
            JSONObject("""{"id":8,"amount":500,"type":"gəlir","period":"həftəlik","category":"Ümumi","recurring":true,"time":${now - 30 * day}}"""),
            now,
        )
        assertEquals(TxnType.INCOME, t.type)
        assertEquals(Repeat.WEEKLY, t.repeat)
        assertTrue(t.nextTime!! > now) // keçmiş üçün saxta əməliyyat yaranmır
    }

    @Test fun `kohne xeberdarliqlar oxunur`() {
        val past = reminderFromJson(JSONObject("""{"id":1,"title":"Dərman","time":${now - day},"repeat":"bir dəfə","sound":""}"""), now)
        assertFalse(past.enabled)
        val daily = reminderFromJson(JSONObject("""{"id":2,"title":"Su","time":${now - 3 * day},"repeat":"gündəlik","sound":""}"""), now)
        assertTrue(daily.enabled)
        assertTrue(daily.time > now)
    }

    @Test fun `yeni format yazilib eyni oxunur`() {
        val t = txnFromJson(JSONObject("""{"id":9,"amount":3.1,"type":"xərc","period":"illik","recurring":true,"time":$now}"""), now)
        assertEquals(t, txnFromJson(JSONObject(t.toJson().toString()), now))
    }
}
