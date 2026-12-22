/*
 * Copyright (c) 2026.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.utils

import org.junit.After
import org.junit.Test

import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone
import java.util.concurrent.TimeUnit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class MonthlyPeriodTest {

    companion object {

        private const val HOUR = 3600000
    }

    private val mSystemTimeZone: TimeZone = TimeZone.getDefault()

    @After
    fun restoreSystemTimeZone() {
        TimeZone.setDefault(mSystemTimeZone)
    }

    @Test
    fun inHavanaWhereMidnightHappensTwiceOnTheFirstOfNovemberSixPeriodsBackAreDistinctContiguousAndNovemberStartsAtTheFirstMidnight() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Havana"))

        val periods = walkBack(localNoon(2027, Calendar.JANUARY, 15), 1, 6)

        assertDistinctContiguousAndInLength(periods)
        val novemberFirstMidnightAtUtcMinusFour = OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, ZoneOffset.ofHours(-4))
                .toInstant().toEpochMilli()
        assertEquals(Date(novemberFirstMidnightAtUtcMinusFour), periods[2].first)
    }

    @Test
    fun inAZoneWhoseClocksGoBackFromOneToMidnightOnTheFirstOfNovemberNovemberStartsAtTheFirstMidnightAndNoPeriodRepeats() {
        TimeZone.setDefault(SimpleTimeZone(-5 * HOUR, "Midnight twice on November 1",
                Calendar.MARCH, 8, 0, 0, Calendar.NOVEMBER, 1, 0, HOUR, HOUR))

        val periods = walkBack(localNoon(2027, Calendar.JANUARY, 15), 1, 6)

        assertDistinctContiguousAndInLength(periods)
        val novemberFirstMidnightAtUtcMinusFour = OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, ZoneOffset.ofHours(-4))
                .toInstant().toEpochMilli()
        assertEquals(Date(novemberFirstMidnightAtUtcMinusFour), periods[2].first)
    }

    @Test
    fun inTheAzoresWhereMidnightHappensTwiceOnTheTwentyFifthOfOctoberSixPeriodsFromThe25thAreDistinctAndContiguous() {
        TimeZone.setDefault(TimeZone.getTimeZone("Atlantic/Azores"))

        assertDistinctContiguousAndInLength(walkBack(localNoon(2026, Calendar.DECEMBER, 1), 25, 6))
    }

    @Test
    fun inNuukWhereElevenAtNightIsSkippedOnTheTwentyEighthOfMarchEveryPeriodFromThe28thStartsAtItsMidnightAndNoneRepeats() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Nuuk"))
        val format = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.ENGLISH)

        val periods = walkBack(localNoon(2026, Calendar.MAY, 15), 28, 6)

        assertDistinctContiguousAndInLength(periods)
        assertEquals(listOf("04-28", "03-28", "02-28", "01-28", "12-28", "11-28").map { "$it 00:00:00.000" },
                periods.map { format.format(it.first) })
    }

    @Test
    fun inBerlinEveryPeriodAcrossBothClockChangesStartsAtLocalMidnightOfItsFirstDayRightAfterTheOlderOneEnds() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        val format = SimpleDateFormat("dd HH:mm:ss.SSS", Locale.ENGLISH)

        for (firstDayOfMonth in listOf(1, 15)) {
            val periods = walkBack(localNoon(2026, Calendar.DECEMBER, 20), firstDayOfMonth, 12)

            assertDistinctContiguousAndInLength(periods)
            for (period in periods) {
                assertEquals(String.format(Locale.ENGLISH, "%02d 00:00:00.000", firstDayOfMonth), format.format(period.first))
            }
        }
    }

    @Test
    fun inDhakaWhereElevenAtNightIsSkippedOnTheNineteenthOfJune2009SixPeriodsFromThe20thAreDistinctContiguousAndInLength() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dhaka"))

        assertDistinctContiguousAndInLength(walkBack(localNoon(2009, Calendar.SEPTEMBER, 15), 20, 6))
    }

    @Test
    fun inPyongyangWhereHalfPastElevenAtNightIsSkippedOnTheFourthOfMay2018SixPeriodsFromTheFifthAreDistinctContiguousAndInLength() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Pyongyang"))

        assertDistinctContiguousAndInLength(walkBack(localNoon(2018, Calendar.AUGUST, 15), 5, 6))
    }

    @Test
    fun inFebruaryDayThirtyEndsAtTheEndOfThe28thWhileDayTenEndsAtTheEndOfThe10th() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        val februaryFirst = local(2026, Calendar.FEBRUARY, 1, 0, 0, 0, 0)
        val februaryLast = local(2026, Calendar.FEBRUARY, 28, 23, 59, 59, 999)

        assertEquals(februaryLast, DateUtils.getEndOfDayWithinPeriod(februaryFirst, februaryLast, 30))
        assertEquals(local(2026, Calendar.FEBRUARY, 10, 23, 59, 59, 999),
                DateUtils.getEndOfDayWithinPeriod(februaryFirst, februaryLast, 10))
    }

    @Test
    fun inPeriodsFromTheFifteenthDayThirtyOneEndsNoLaterThanTheFourteenthOfTheNextMonth() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
        val januaryFifteenth = local(2026, Calendar.JANUARY, 15, 0, 0, 0, 0)
        val februaryFourteenthEnd = local(2026, Calendar.FEBRUARY, 14, 23, 59, 59, 999)
        val februaryFifteenth = local(2026, Calendar.FEBRUARY, 15, 0, 0, 0, 0)
        val marchFourteenthEnd = local(2026, Calendar.MARCH, 14, 23, 59, 59, 999)

        assertEquals(februaryFourteenthEnd, DateUtils.getEndOfDayWithinPeriod(januaryFifteenth, februaryFourteenthEnd, 31))
        assertEquals(marchFourteenthEnd, DateUtils.getEndOfDayWithinPeriod(februaryFifteenth, marchFourteenthEnd, 31))
    }

    private fun walkBack(from: Date, firstDayOfMonth: Int, count: Int): List<Pair<Date, Date>> {
        val periods = ArrayList<Pair<Date, Date>>()
        var anchor = DateUtils.getNoonOfTheMonthlyPeriodFirstDay(from, firstDayOfMonth)
        repeat(count) {
            periods.add(Pair(DateUtils.getMonthlyPeriodStart(anchor, firstDayOfMonth),
                    DateUtils.getMonthlyPeriodEnd(anchor, firstDayOfMonth)))
            anchor = DateUtils.getNoonOfTheMonthlyPeriodFirstDay(DateUtils.getNoonOfTheDayBefore(anchor), firstDayOfMonth)
        }
        return periods
    }

    private fun assertDistinctContiguousAndInLength(periods: List<Pair<Date, Date>>) {
        assertEquals(periods.toString(), periods.size, periods.map { it.first }.toSet().size)
        for (index in periods.indices) {
            val length = periods[index].second.time + 1 - periods[index].first.time
            assertTrue("period $index of $periods lasts $length ms",
                    length >= TimeUnit.DAYS.toMillis(28) - TimeUnit.HOURS.toMillis(2)
                            && length <= TimeUnit.DAYS.toMillis(31) + TimeUnit.HOURS.toMillis(2))
            if (index > 0) {
                assertEquals("period $index of $periods", periods[index].second.time + 1, periods[index - 1].first.time)
            }
        }
    }

    private fun localNoon(year: Int, month: Int, day: Int): Date {
        return local(year, month, day, 12, 0, 0, 0)
    }

    private fun local(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int, millis: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month, day, hour, minute, second)
        calendar.set(Calendar.MILLISECOND, millis)
        return calendar.time
    }
}
