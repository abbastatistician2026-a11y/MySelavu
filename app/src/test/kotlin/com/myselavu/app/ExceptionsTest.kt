package com.myselavu.app

import com.myselavu.app.data.BudgetRepository
import com.myselavu.app.data.CategoryInput
import com.myselavu.app.data.FixedInput
import com.myselavu.app.data.db.AppDatabase
import com.myselavu.app.data.db.ExpenseEntity
import com.myselavu.app.data.settings.SettingsRepository
import com.myselavu.app.time.AppClock
import com.myselavu.core.budget.CategoryType
import com.myselavu.core.money.Money
import com.myselavu.core.rules.ApplyFrom
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

/** Real-life exceptions, end to end through the database. */
@RunWith(RobolectricTestRunner::class)
class ExceptionsTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: BudgetRepository
    private val clock = AppClock.fixed(LocalDate.of(2026, 11, 21))
    private fun r(x: Long) = Money.rupees(x)

    @Before fun setUp() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        db = AppDatabase.inMemory(app)
        val settings = SettingsRepository(app)
        settings.setSetupDone(false)
        repo = BudgetRepository(db, settings, clock)
        repo.completeSetup(
            salary = r(50000),
            fixed = listOf(FixedInput("Rent", r(12000), 5)),
            categories = listOf(
                CategoryInput("Food", "🍛", 0xFFE07A2E, CategoryType.SPENDING, r(6000)),
                CategoryInput("Savings", "🏦", 0xFF2E7D32, CategoryType.SAVINGS, r(10000)),
            ),
            startDay = 1,
        )
    }

    @After fun tearDown() { db.close() }

    @Test fun salaryCameEarlyStartsNewMonthToday() = runBlocking {
        val newMonth = repo.startNextMonthNow()!!
        assertEquals(LocalDate.of(2026, 11, 21), newMonth.start)
        assertEquals(LocalDate.of(2026, 12, 31), newMonth.end)
        val periods = db.periodDao().allPeriods()
        assertEquals(listOf(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 21)), periods.map { it.startDate })
        assertEquals(LocalDate.of(2026, 11, 20), periods[0].endDate)
        assertTrue(periods[0].closed)
        // Unspent November money (salary 50000 − rent 12000) moved to savings
        assertEquals(38_000_00L, db.planningDao().potTotal())
    }

    @Test fun lateEntryInFinishedMonthCorrectsThePot() = runBlocking {
        repo.startNextMonthNow()
        val food = db.rulesDao().categories().first { it.name == "Food" }.id
        val potBefore = db.planningDao().potTotal()
        val result = repo.saveExpense(ExpenseEntity(amountPaise = 50000, categoryId = food, date = LocalDate.of(2026, 11, 10), createdAt = 0))
        assertEquals(r(-500), result.potCorrection)
        assertEquals(potBefore - 50000, db.planningDao().potTotal())
        // Deleting it gives the money back
        repo.deleteExpense(repo.expense(result.id)!!)
        assertEquals(potBefore, db.planningDao().potTotal())
        // An expense in the current month changes nothing
        val today = repo.saveExpense(ExpenseEntity(amountPaise = 1500, categoryId = food, date = clock.today(), createdAt = 0))
        assertEquals(Money.ZERO, today.potCorrection)
    }

    @Test fun onlyThisMonthSalaryDoesNotChangeNextMonth() = runBlocking {
        repo.setSalary(r(30000), ApplyFrom.ONLY_THIS_PERIOD)
        assertEquals(30_000_00L, repo.currentPeriod()!!.salaryPaise)
        // No new rule: the next month still gets 50000
        assertEquals(listOf(50_000_00L), db.rulesDao().salaryRules().map { it.amountPaise })
    }

    @Test fun refundReducesSpending() = runBlocking {
        val food = db.rulesDao().categories().first { it.name == "Food" }.id
        repo.saveExpense(ExpenseEntity(amountPaise = 100000, categoryId = food, date = clock.today(), createdAt = 0))
        repo.saveExpense(ExpenseEntity(amountPaise = -30000, categoryId = food, note = "Refund", date = clock.today(), createdAt = 0))
        val p = repo.currentPeriod()!!
        assertEquals(70000L, db.expenseDao().sumsByCategory(p.startDate, p.endDate).single().totalPaise)
    }
}
