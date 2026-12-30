package com.moneytracker.app.domain

import com.moneytracker.app.data.db.RepeatEvery
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Date arithmetic for repeating transactions. */
object Recurrence {

    /** The [n]-th occurrence. Always counted from [anchor], so "the 31st" never drifts to the 28th. */
    fun occurrence(anchor: LocalDate, every: RepeatEvery, n: Long): LocalDate = when (every) {
        RepeatEvery.WEEKLY -> anchor.plusWeeks(n)
        RepeatEvery.MONTHLY -> anchor.plusMonths(n)
        RepeatEvery.YEARLY -> anchor.plusYears(n)
    }

    /** First occurrence strictly after [after]. */
    fun nextAfter(anchor: LocalDate, every: RepeatEvery, after: LocalDate): LocalDate {
        var n = when (every) {
            RepeatEvery.WEEKLY -> ChronoUnit.WEEKS.between(anchor, after)
            RepeatEvery.MONTHLY -> ChronoUnit.MONTHS.between(anchor, after)
            RepeatEvery.YEARLY -> ChronoUnit.YEARS.between(anchor, after)
        }.coerceAtLeast(0)
        var d = occurrence(anchor, every, n)
        while (!d.isAfter(after)) d = occurrence(anchor, every, ++n)
        return d
    }
}
