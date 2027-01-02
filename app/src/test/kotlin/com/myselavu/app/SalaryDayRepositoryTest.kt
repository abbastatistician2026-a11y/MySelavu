package com.myselavu.app

import com.myselavu.app.data.BudgetRepository
import com.myselavu.app.data.db.AppDatabase
import com.myselavu.app.data.db.BudgetPeriodEntity
import com.myselavu.app.data.db.CategoryEntity
import com.myselavu.app.data.db.PeriodCategoryEntity
import com.myselavu.app.data.db.PotEntryKind
import com.myselavu.app.data.db.SalaryRuleEntity
import com.myselavu.app.data.db.SavingsPotEntryEntity
import com.myselavu.app.data.settings.SettingsRepository
import com.myselavu.app.time.AppClock
import com.myselavu.core.budget.CategoryTransfer
import com.myselavu.core.budget.CategoryType
import com.myselavu.core.money.Money
import com.myselavu.core.period.SalaryDay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class SalaryDayRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsRepository

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        db = AppDatabase.inMemory(app)
        settings = SettingsRepository(app)
    }

    @After fun tearDown() { db.close() }

    private fun date(month: Int, day: Int) = LocalDate.of(2026, month, day)

    /** October (closed) and November (running), ₹50,000 salary. */
    private suspend fun seed() {
        val food = db.rulesDao().insertCategory(CategoryEntity(name = "Food", emoji = "🍛", color = 0xFFE07A2E, createdAt = 1))
        db.rulesDao().insertSalaryRule(SalaryRuleEntity(effectiveFrom = date(10, 1), amountPaise = 5_000_000, createdAt = 1))
        for (month in listOf(10, 11)) {
            db.periodDao().insertPeriod(BudgetPeriodEntity(date(month, 1), date(month, 1).plusMonths(1).minusDays(1), 5_000_000, closed = month == 10))
            db.periodDao().insertPeriodCategories(listOf(PeriodCategoryEntity(date(month, 1), food, CategoryType.SPENDING, 800_000)))
        }
    }

    @Test fun earlySalaryClosesThisMonthAndStartsANewOne() = runBlocking {
        seed()
        val repo = BudgetRepository(db, settings, AppClock.fixed(date(11, 27)))
        assertEquals(SalaryDay.Action.CLOSE_AND_START, repo.salaryCredited(Money(5_200_000)))
        val periods = db.periodDao().allPeriods()
        assertEquals(listOf(date(10, 1), date(11, 1), date(11, 27)), periods.map { it.startDate })
        assertEquals(date(11, 26), periods[1].endDate)
        assertTrue(periods[1].closed)
        assertEquals(date(12, 26), periods[2].endDate)
        assertEquals(5_200_000L, periods[2].salaryPaise)
    }

    @Test fun lateSalaryMovesTheStartOfTheMonth() = runBlocking {
        seed()
        val repo = BudgetRepository(db, settings, AppClock.fixed(date(11, 4)))
        assertEquals(SalaryDay.Action.MOVE_START, repo.salaryCredited(Money(5_000_000)))
        val periods = db.periodDao().allPeriods()
        assertEquals(listOf(date(10, 1), date(11, 4)), periods.map { it.startDate })
        assertEquals(date(11, 3), periods[0].endDate)
        assertTrue(periods[0].closed)
    }

    @Test fun moneyFromThePotIsLimitedToWhatItHolds() = runBlocking {
        seed()
        db.planningDao().insertPotEntry(SavingsPotEntryEntity(date = date(10, 31), amountPaise = 100_000, kind = PotEntryKind.MONTH_END, createdAt = 1))
        val repo = BudgetRepository(db, settings, AppClock.fixed(date(11, 18)))
        assertFalse(repo.takeFromPot(CategoryTransfer.POT, Money(200_000)))
        assertTrue(repo.takeFromPot(CategoryTransfer.POT, Money(60_000)))
        assertEquals(40_000L, db.planningDao().potTotal())
        assertEquals(1, db.periodDao().transfers(date(11, 1)).size)
    }

    @Test fun borrowingAddsToThisMonthAndTakesFromTheNext() = runBlocking {
        seed()
        val repo = BudgetRepository(db, settings, AppClock.fixed(date(11, 18)))
        settings.setSetupDone(true)
        assertTrue(repo.borrowFromNextSalary(Money(200_000), "borrowed", "payback"))
        assertEquals(200_000L, db.rulesDao().extraIncomeTotal(date(11, 1), date(11, 30)))
        assertEquals(-200_000L, db.rulesDao().extraIncomeTotal(date(12, 1), date(12, 31)))
        val one = db.rulesDao().extraIncomeAt(AppClock.fixed(date(11, 18)).millis(), 200_000)!!
        assertEquals(2, repo.deleteExtraIncome(one).size)
        assertEquals(0L, db.rulesDao().extraIncomeTotal(date(11, 1), date(12, 31)))
    }
}
