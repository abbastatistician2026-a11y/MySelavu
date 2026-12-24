package com.myselavu.core

import com.myselavu.core.backup.BackupCodec
import com.myselavu.core.money.AmountExpression
import com.myselavu.core.money.IndianFormat
import com.myselavu.core.money.Money
import com.myselavu.core.period.PeriodCalendar
import com.myselavu.core.recurring.Frequency
import com.myselavu.core.recurring.RecurringSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** Rules that must hold for any input, checked over many dates and random values. */
class PropertyTest {
    @Test fun everyDayFallsInExactlyOnePeriodForEveryStartDay() {
        for (startDay in PeriodCalendar.MIN_START_DAY..PeriodCalendar.MAX_START_DAY) {
            var period = PeriodCalendar.periodContaining(LocalDate.of(2023, 1, 1), startDay)
            repeat(48) {
                val next = PeriodCalendar.nextPeriod(period, startDay)
                assertEquals(period.end.plusDays(1), next.start)
                assertEquals(next, PeriodCalendar.periodContaining(next.start, startDay))
                assertEquals(next, PeriodCalendar.periodContaining(next.end, startDay))
                assertTrue(next.lengthInDays in 28..31)
                period = next
            }
        }
    }

    @Test fun changingTheStartDayNeverLeavesAGapOrAVeryShortPeriod() {
        for (from in 1..28) for (to in 1..28) {
            var period = PeriodCalendar.periodContaining(LocalDate.of(2026, 1, 15), from)
            repeat(14) {
                val next = PeriodCalendar.nextPeriod(period, to)
                assertEquals(period.end.plusDays(1), next.start)
                assertTrue("$from to $to gave ${next.lengthInDays} days", next.lengthInDays in 15..62)
                period = next
            }
            assertEquals(to, period.start.dayOfMonth)
        }
    }

    @Test fun formattedAmountsReadBackTheSame() {
        val random = Random(1)
        repeat(5000) {
            val money = Money(random.nextLong(0, 1_000_000_000_000L))
            assertEquals(money, IndianFormat.parse(IndianFormat.format(money)))
        }
    }

    @Test fun anyTypedTextGivesAResultWithoutFailing() {
        val random = Random(2)
        val keys = "0123456789+-.,₹− x"
        repeat(20000) {
            val text = String(CharArray(random.nextInt(0, 24)) { keys[random.nextInt(keys.length)] })
            val result = AmountExpression.evaluate(text)
            if (result is AmountExpression.Result.Ok) {
                assertTrue(text, !result.amount.isNegative && result.amount <= AmountExpression.MAX)
            }
        }
    }

    @Test fun monthEndRemindersNeverDrift() {
        val schedule = RecurringSchedule(LocalDate.of(2026, 1, 31), Frequency.Monthly)
        val dates = schedule.occurrencesBetween(LocalDate.of(2026, 1, 1), LocalDate.of(2028, 12, 31))
        assertEquals(36, dates.size)
        dates.forEach { assertEquals(it.lengthOfMonth(), it.dayOfMonth) }
    }

    @Test fun backupsReadBackAndDamagedFilesAreRefused() {
        val json = "{\"note\":\"தமிழ் ₹ " + "x".repeat(5000) + "\"}"
        for (password in listOf<CharArray?>(null, "secret".toCharArray())) {
            val bytes = BackupCodec.encode(json, password)
            assertEquals(json, BackupCodec.decode(bytes, password))
            for (cut in listOf(1, 10, bytes.size / 2)) {
                val damaged = bytes.copyOf(bytes.size - cut)
                val failure = runCatching { BackupCodec.decode(damaged, password) }.exceptionOrNull()
                assertTrue(
                    "cut $cut: $failure",
                    failure is BackupCodec.NotABackupException || failure is BackupCodec.WrongPasswordException,
                )
            }
        }
    }
}
