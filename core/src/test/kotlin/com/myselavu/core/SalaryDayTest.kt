package com.myselavu.core

import com.myselavu.core.budget.CategorySnapshot
import com.myselavu.core.budget.CategoryTransfer
import com.myselavu.core.budget.CategoryType
import com.myselavu.core.budget.PeriodActivity
import com.myselavu.core.budget.PeriodSnapshot
import com.myselavu.core.budget.PeriodSummary
import com.myselavu.core.money.Money
import com.myselavu.core.period.BudgetPeriod
import com.myselavu.core.period.PeriodCalendar
import com.myselavu.core.period.SalaryDay
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SalaryDayTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val november = BudgetPeriod(d("2026-11-01"), d("2026-11-30"))

    @Test fun `what the button does depends on how old the month is`() {
        assertEquals(SalaryDay.Action.ALREADY_STARTED, SalaryDay.decide(d("2026-11-01"), november, true))
        assertEquals(SalaryDay.Action.MOVE_START, SalaryDay.decide(d("2026-11-04"), november, true))
        assertEquals(SalaryDay.Action.TOO_SOON, SalaryDay.decide(d("2026-11-04"), november, false))
        assertEquals(SalaryDay.Action.CLOSE_AND_START, SalaryDay.decide(d("2026-11-27"), november, true))
    }

    @Test fun `the next month follows the salary day without gaps`() {
        for (day in listOf("2026-11-27", "2027-01-31", "2027-02-28", "2028-02-29")) {
            val period = SalaryDay.periodFrom(d(day))
            val next = PeriodCalendar.nextPeriod(period, SalaryDay.startDayFor(d(day)))
            assertEquals(period.end.plusDays(1), next.start)
            assert(next.lengthInDays >= 15)
        }
    }

    @Test fun `money from the savings pot adds to money left and to the category`() {
        val snapshot = PeriodSnapshot(november, Money(100_000), emptyList(),
            listOf(CategorySnapshot(1, CategoryType.SPENDING, Money(100_000))))
        val activity = PeriodActivity(
            spentByCategory = mapOf(1L to Money(150_000)),
            transfers = listOf(
                CategoryTransfer(CategoryTransfer.POT, 1, Money(50_000)),
                CategoryTransfer(CategoryTransfer.POT, CategoryTransfer.POT, Money(20_000)),
            ),
        )
        val s = PeriodSummary.compute(snapshot, activity, d("2026-11-20"))
        assertEquals(Money(20_000), s.moneyLeft)
        assertEquals(Money(20_000), s.unplannedMoney)
        assertEquals(Money(0), s.category(1)!!.remaining)
    }
}
