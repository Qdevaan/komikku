package tachiyomi.domain.recap.model

import java.time.LocalDate
import java.time.Year
import java.time.YearMonth

/** The month or year that a recap is about. It's split into the days of the month, or the months of the year. */
sealed interface RecapPeriod {
    val start: LocalDate

    /** The first day after it. */
    val end: LocalDate

    val previous: RecapPeriod
    val next: RecapPeriod

    val partCount: Int

    /** Which part [date] is in, from 0. */
    fun partOf(date: LocalDate): Int

    data class Month(val month: YearMonth) : RecapPeriod {
        override val start: LocalDate get() = month.atDay(1)
        override val end: LocalDate get() = month.plusMonths(1).atDay(1)
        override val previous get() = Month(month.minusMonths(1))
        override val next get() = Month(month.plusMonths(1))
        override val partCount get() = month.lengthOfMonth()
        override fun partOf(date: LocalDate) = date.dayOfMonth - 1
    }

    data class WholeYear(val year: Year) : RecapPeriod {
        override val start: LocalDate get() = year.atDay(1)
        override val end: LocalDate get() = year.plusYears(1).atDay(1)
        override val previous get() = WholeYear(year.minusYears(1))
        override val next get() = WholeYear(year.plusYears(1))
        override val partCount get() = 12
        override fun partOf(date: LocalDate) = date.monthValue - 1
    }
}
