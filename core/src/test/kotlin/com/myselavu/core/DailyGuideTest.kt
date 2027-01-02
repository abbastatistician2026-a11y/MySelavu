package com.myselavu.core

import com.myselavu.core.budget.DailyGuide
import com.myselavu.core.budget.GuideBase
import com.myselavu.core.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyGuideTest {
    private fun perDay(base: GuideBase, left: Long) =
        DailyGuide.perDay(base, Money(left), Money(300_000), Money(3_000_000), daysLeft = 10, daysInMonth = 30).paise

    @Test fun eachChoiceUsesItsOwnMoney() {
        assertEquals(10_000L, perDay(GuideBase.MONEY_LEFT, 100_000))
        assertEquals(40_000L, perDay(GuideBase.WITH_SAVINGS, 100_000))
        assertEquals(100_000L, perDay(GuideBase.INCOME, 100_000))
    }

    @Test fun neverBelowZero() {
        assertEquals(0L, perDay(GuideBase.MONEY_LEFT, -500_000))
        assertEquals(0L, perDay(GuideBase.WITH_SAVINGS, -500_000))
    }
}
