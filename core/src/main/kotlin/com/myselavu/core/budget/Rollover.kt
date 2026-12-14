package com.myselavu.core.budget

import com.myselavu.core.money.Money
import com.myselavu.core.period.BudgetPeriod
import com.myselavu.core.period.PeriodCalendar
import java.time.LocalDate

/** The result of closing one budget month. */
data class CloseResult(
    val period: BudgetPeriod,
    val mode: UnspentMode,
    /** Money left at month end (salary + extra + carried in − fixed − spent). Can be negative. */
    val moneyLeft: Money,
    /**
     * Per-category amounts carried into the same category next month.
     * Positive = unspent money (CARRY_FORWARD); negative = overspending that savings could not cover.
     */
    val carryToNext: Map<Long, Money>,
    /** Amount added to the Savings pot ("Moved to savings"). Never negative. */
    val savingsDeposit: Money,
    /** Amount taken back out of the Savings pot to cover overspent categories. Never negative. */
    val potWithdrawal: Money = Money.ZERO,
    /** How much each category went over its money this month. */
    val overspent: Map<Long, Money> = emptyMap(),
) {
    /** Net change of the Savings pot. */
    val potChange: Money get() = savingsDeposit - potWithdrawal
    /** Overspending pushed to next month (as a positive number). */
    val deficitCarried: Money get() = Money(carryToNext.values.filter { it.isNegative }.sumOf { -it.paise })
}

/** What has to be written to the database to bring the budget up to date. */
data class CatchUpPlan(
    val closed: List<CloseResult>,
    val created: List<PeriodSnapshot>,
) {
    val isEmpty: Boolean get() = closed.isEmpty() && created.isEmpty()
}

object Rollover {

    /**
     * Closes a month and works out what happens to unspent and overspent money.
     *
     * Unspent money (by [mode]):
     * - Unspent SAVINGS-category money always goes to the Savings pot.
     * - MOVE_TO_SAVINGS: all money left over goes to the Savings pot.
     * - CARRY_FORWARD: each SPENDING category's unspent money is added to the same category next month.
     * - RESET: SPENDING-category leftovers are not carried over.
     *
     * Overspent categories, when [coverOverspending] is on (the default), are covered in this order:
     *  1. this month's Savings-category money (and, in MOVE_TO_SAVINGS, this month's other leftovers),
     *  2. the Savings pot built up in earlier months ([potBalance]),
     *  3. whatever is still missing is taken from the SAME category next month (a negative carry).
     */
    fun close(
        snapshot: PeriodSnapshot,
        activity: PeriodActivity,
        mode: UnspentMode,
        potBalance: Money = Money.ZERO,
        coverOverspending: Boolean = true,
    ): CloseResult {
        val summary = PeriodSummary.compute(snapshot, activity, snapshot.period.end)
        val moneyLeft = summary.moneyLeft
        val cash = moneyLeft.coerceAtLeastZero()

        val savingsUnspent = Money(
            summary.categories
                .filter { it.type == CategoryType.SAVINGS }
                .sumOf { it.remaining.coerceAtLeastZero().paise }
        )
        val spendingLeftovers = summary.categories
            .filter { it.type == CategoryType.SPENDING && it.remaining.isPositive }
            .associate { it.categoryId to it.remaining }
        val overspent = summary.categories
            .filter { it.remaining.isNegative }
            .associate { it.categoryId to -it.remaining }

        if (!coverOverspending) {
            // Overspending simply reduces what is left; nothing is carried as a debt.
            return when (mode) {
                UnspentMode.MOVE_TO_SAVINGS -> CloseResult(snapshot.period, mode, moneyLeft, emptyMap(), cash, overspent = overspent)
                UnspentMode.RESET -> CloseResult(
                    snapshot.period, mode, moneyLeft, emptyMap(),
                    com.myselavu.core.money.minOf(savingsUnspent, cash), overspent = overspent,
                )
                UnspentMode.CARRY_FORWARD -> {
                    val deposit = com.myselavu.core.money.minOf(savingsUnspent, cash)
                    CloseResult(snapshot.period, mode, moneyLeft, scaleDown(spendingLeftovers, cash - deposit), deposit, overspent = overspent)
                }
            }
        }

        val totalOverspent = Money(overspent.values.sumOf { it.paise })
        // What this month adds to the Savings pot before covering anything.
        val deposit = when (mode) {
            // = unplanned + spending leftovers + savings leftovers (moneyLeft already subtracted the overspending)
            UnspentMode.MOVE_TO_SAVINGS -> (moneyLeft + totalOverspent).coerceAtLeastZero()
            UnspentMode.RESET, UnspentMode.CARRY_FORWARD -> savingsUnspent
        }
        val available = deposit + potBalance.coerceAtLeastZero()
        val covered = com.myselavu.core.money.minOf(available, totalOverspent)
        val stillMissing = totalOverspent - covered
        val debts = distribute(stillMissing, overspent).mapValues { -it.value }
        val carries = when (mode) {
            UnspentMode.CARRY_FORWARD -> spendingLeftovers + debts
            else -> debts
        }
        return CloseResult(snapshot.period, mode, moneyLeft, carries, deposit, covered, overspent)
    }

    /**
     * Splits [total] across categories in proportion to [weights], in whole paise.
     * Leftover paise from rounding go to the biggest weights first, so the parts always add up to [total].
     */
    fun distribute(total: Money, weights: Map<Long, Money>): Map<Long, Money> {
        if (!total.isPositive || weights.isEmpty()) return emptyMap()
        val sum = weights.values.sumOf { it.paise }
        if (sum <= 0) return emptyMap()
        val ordered = weights.entries.sortedWith(compareByDescending<Map.Entry<Long, Money>> { it.value.paise }.thenBy { it.key })
        val parts = LinkedHashMap<Long, Long>()
        var given = 0L
        for ((id, w) in ordered) {
            val part = java.math.BigInteger.valueOf(total.paise).multiply(java.math.BigInteger.valueOf(w.paise))
                .divide(java.math.BigInteger.valueOf(sum)).toLong()
            parts[id] = part
            given += part
        }
        var rest = total.paise - given
        for ((id, _) in ordered) {
            if (rest <= 0) break
            parts[id] = parts.getValue(id) + 1
            rest--
        }
        return parts.filterValues { it > 0 }.mapValues { Money(it.value) }
    }

    /**
     * If categories want to carry more than the money actually left, shrink every carry
     * proportionally (rounding down to whole paise) so the total never exceeds [limit].
     */
    internal fun scaleDown(wanted: Map<Long, Money>, limit: Money): Map<Long, Money> {
        val total = wanted.values.sumOf { it.paise }
        if (total <= limit.paise) return wanted
        if (limit.paise <= 0) return emptyMap()
        val out = LinkedHashMap<Long, Money>()
        for ((id, amount) in wanted.entries.sortedBy { it.key }) {
            // amount * limit / total, computed without overflow for realistic values
            val scaled = java.math.BigInteger.valueOf(amount.paise)
                .multiply(java.math.BigInteger.valueOf(limit.paise))
                .divide(java.math.BigInteger.valueOf(total))
                .toLong()
            if (scaled > 0) out[id] = Money(scaled)
        }
        return out
    }

    /**
     * Brings the budget up to date, even if the app wasn't opened for months.
     * Closes the open period(s) that ended before [today] in order, applying [mode] to each,
     * and creates every missing period up to the one containing [today].
     *
     * @param latest the newest existing period snapshot, or null on first use.
     * @param activityFor actual spending/income for a period (empty for periods that never existed).
     */
    fun catchUp(
        latest: PeriodSnapshot?,
        today: LocalDate,
        startDay: Int,
        rules: BudgetRules,
        mode: UnspentMode,
        activityFor: (BudgetPeriod) -> PeriodActivity,
        maxPeriods: Int = 240,
        potBalance: Money = Money.ZERO,
        coverOverspending: Boolean = true,
    ): CatchUpPlan {
        var pot = potBalance
        val closed = ArrayList<CloseResult>()
        val created = ArrayList<PeriodSnapshot>()

        var current = latest ?: run {
            val first = Snapshotter.snapshot(PeriodCalendar.periodContaining(today, startDay), rules)
            created.add(first)
            first
        }

        var guard = 0
        while (today.isAfter(current.period.end)) {
            check(guard++ < maxPeriods) { "Too many missing periods" }
            // Newly created periods have no activity yet, except what activityFor knows
            // (e.g. backdated expenses), so always ask.
            val result = close(current, activityFor(current.period), mode, pot, coverOverspending)
            pot += result.potChange
            closed.add(result)
            val nextPeriod = PeriodCalendar.nextPeriod(current.period, startDay)
            val next = Snapshotter.snapshot(nextPeriod, rules, result.carryToNext)
            created.add(next)
            current = next
        }
        return CatchUpPlan(closed, created)
    }
}
