package com.qeyd.kitabcasi

import com.qeyd.kitabcasi.domain.Period
import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.domain.formatAmount
import com.qeyd.kitabcasi.domain.isNewerVersion
import com.qeyd.kitabcasi.domain.nextAfter
import com.qeyd.kitabcasi.domain.parseAmount
import com.qeyd.kitabcasi.domain.range
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

/** Hesablama məntiqinin yoxlanması (telefonsuz işləyir). */
class DomainTest {
    private fun time(y: Int, m: Int, d: Int, h: Int = 8): Long = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, h, 0)
    }.timeInMillis

    @Test fun `ayliq tekrar ayin sonunda surusmur`() {
        val jan31 = time(2026, 1, 31)
        val feb = nextAfter(jan31, Repeat.MONTHLY, jan31)!!
        assertEquals(time(2026, 2, 28), feb)
        assertEquals(time(2026, 3, 31), nextAfter(jan31, Repeat.MONTHLY, feb))
    }

    @Test fun `uzun fasileden sonra novbeti vaxt gelecekdedir`() {
        val start = time(2020, 1, 1)
        val now = time(2026, 12, 21, 20)
        assertEquals(time(2026, 12, 22), nextAfter(start, Repeat.DAILY, now))
        assertEquals(time(2026, 12, 23), nextAfter(start, Repeat.WEEKLY, now))
        assertEquals(time(2027, 1, 1), nextAfter(start, Repeat.MONTHLY, now))
        assertEquals(time(2027, 1, 1), nextAfter(start, Repeat.YEARLY, now))
        assertNull(nextAfter(start, Repeat.NONE, now))
    }

    @Test fun `dovr araliqlari duzgundur`() {
        val sunday = time(2026, 12, 20, 23)
        assertEquals(time(2026, 12, 14, 0), Period.WEEK.range(sunday).start)
        assertEquals(time(2026, 12, 21, 0), Period.WEEK.range(sunday).end)
        assertEquals(time(2026, 11, 1, 0), Period.MONTH.range(sunday, -1).start)
        assertEquals(time(2026, 12, 1, 0), Period.MONTH.range(sunday, -1).end)
        assertEquals(time(2026, 1, 1, 0), Period.YEAR.range(sunday).start)
        assertTrue(sunday in Period.DAY.range(sunday))
    }

    @Test fun `mebleg oxunur ve yazilir`() {
        assertEquals(1250L, parseAmount("12,5"))
        assertEquals(30L, parseAmount("0.30"))
        assertNull(parseAmount("0"))
        assertNull(parseAmount("-5"))
        assertNull(parseAmount("abc"))
        assertEquals("1,234.50", formatAmount(123450, Locale.US))
    }

    @Test fun `versiya ededle muqayise olunur`() {
        assertTrue(isNewerVersion("v2.10", "2.9"))
        assertFalse(isNewerVersion("v1.3", "2.0"))
        assertFalse(isNewerVersion("v2.0", "2.0"))
    }
}
