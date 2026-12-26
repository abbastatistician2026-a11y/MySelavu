package com.myselavu.core.period

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** "My salary came today": the rules for starting a budget month on any day. */
object SalaryDay {
    /** A month younger than this was made automatically before the salary arrived, so its start is moved. */
    const val LATE_DAYS = 15L

    enum class Action {
        /** This month already started today: only the salary amount changes. */
        ALREADY_STARTED,
        /** The first month ever is only a few days old: keep it, only the salary amount changes. */
        TOO_SOON,
        /** Salary is early (or on time): close this month yesterday and start a new one today. */
        CLOSE_AND_START,
        /** Salary came a few days after the month rolled over: the days before today go back to last month. */
        MOVE_START,
    }

    fun decide(today: LocalDate, current: BudgetPeriod, hasPrevious: Boolean): Action {
        val age = ChronoUnit.DAYS.between(current.start, today)
        return when {
            age <= 0 -> Action.ALREADY_STARTED
            age >= LATE_DAYS -> Action.CLOSE_AND_START
            hasPrevious -> Action.MOVE_START
            else -> Action.TOO_SOON
        }
    }

    /** The month that starts on salary day [today]. */
    fun periodFrom(today: LocalDate): BudgetPeriod = BudgetPeriod(today, today.plusMonths(1).minusDays(1))

    /** The start day to remember, so that later months follow this salary day. */
    fun startDayFor(today: LocalDate): Int = minOf(today.dayOfMonth, PeriodCalendar.MAX_START_DAY)
}
