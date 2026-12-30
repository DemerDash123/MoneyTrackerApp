package com.moneytracker.app

import com.moneytracker.app.data.db.RepeatEvery
import com.moneytracker.app.domain.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun monthEndNeverDrifts() {
        val anchor = d("2026-01-31")
        var cur = anchor
        val got = (1..5).map { cur = Recurrence.nextAfter(anchor, RepeatEvery.MONTHLY, cur); cur.toString() }
        assertEquals(listOf("2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31", "2026-06-30"), got)
    }

    @Test fun weeklyAndYearly() {
        assertEquals(d("2027-01-06"), Recurrence.nextAfter(d("2026-12-30"), RepeatEvery.WEEKLY, d("2026-12-30")))
        assertEquals(d("2027-02-28"), Recurrence.nextAfter(d("2024-02-29"), RepeatEvery.YEARLY, d("2026-03-01")))
        assertEquals(d("2028-02-29"), Recurrence.nextAfter(d("2024-02-29"), RepeatEvery.YEARLY, d("2027-02-28")))
    }

    @Test fun nextIsAlwaysTheFirstOccurrenceAfterTheGivenDay() {
        for (every in RepeatEvery.entries) for (startDay in 0L..40L) {
            val anchor = d("2026-01-15").plusDays(startDay)
            for (n in -10L..800L step 7) {
                val after = anchor.plusDays(n)
                val next = Recurrence.nextAfter(anchor, every, after)
                assertTrue(next.isAfter(after))
                val earlier = (0L..60L).map { Recurrence.occurrence(anchor, every, it) }.filter { it.isAfter(after) && it.isBefore(next) }
                assertTrue("$every from $anchor after $after skipped $earlier", every == RepeatEvery.WEEKLY && n > 400 || earlier.isEmpty())
            }
        }
    }
}
