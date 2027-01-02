package com.myselavu.core.budget

import com.myselavu.core.money.Money

/** What the daily suggestion on the home screen is worked out from. */
enum class GuideBase { MONEY_LEFT, WITH_SAVINGS, INCOME }

object DailyGuide {
    /**
     * About how much can be spent a day, in whole rupees, never below zero.
     * MONEY_LEFT and WITH_SAVINGS spread what is there over the days left;
     * INCOME spreads the month's income (after fixed bills) over the whole month.
     */
    fun perDay(
        base: GuideBase, moneyLeft: Money, savings: Money, incomeAfterBills: Money,
        daysLeft: Int, daysInMonth: Int,
    ): Money {
        val (amount, days) = when (base) {
            GuideBase.MONEY_LEFT -> moneyLeft to daysLeft
            GuideBase.WITH_SAVINGS -> (moneyLeft + savings) to daysLeft
            GuideBase.INCOME -> incomeAfterBills to daysInMonth
        }
        if (days <= 0) return Money.ZERO
        return amount.coerceAtLeastZero().divFloor(days.toLong()).floorToRupee()
    }
}
