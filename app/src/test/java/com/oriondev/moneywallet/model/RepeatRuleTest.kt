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

package com.oriondev.moneywallet.model

import android.os.Parcel

import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils

import org.dmfs.rfc5545.recur.InvalidRecurrenceRuleException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class RepeatRuleTest {

    private class Walk(val rule: String, val dates: String)

    private class JalaliMonth(val number: Int, val firstDay: LocalDate, val length: Int)

    private companion object {

        const val MONTHLY_31 = "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD"
        const val YEARLY_30_ESFAND = "RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=12;BYMONTHDAY=30;SKIP=BACKWARD"

        val WALKS = listOf(
                Walk("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=1;SKIP=BACKWARD",
                        "2026-12-22 2027-01-21 2027-02-20 2027-03-21 2027-04-21 2027-05-22"),
                Walk(MONTHLY_31,
                        "2025-09-22 2025-10-22 2025-11-21 2025-12-21 2026-01-20 2026-02-19 2026-03-20 2026-04-20"),
                Walk(MONTHLY_31,
                        "2026-09-22 2026-10-22 2026-11-21 2026-12-21 2027-01-20 2027-02-19 2027-03-20 2027-04-20"),
                Walk("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=30;SKIP=BACKWARD",
                        "2025-10-22 2025-11-21 2025-12-21 2026-01-20 2026-02-19 2026-03-20 2026-04-19"),
                Walk("RSCALE=PERSIAN;FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=31;SKIP=BACKWARD",
                        "2026-08-22 2026-10-22 2026-12-21 2027-02-19 2027-04-20"),
                Walk("RSCALE=PERSIAN;FREQ=MONTHLY;INTERVAL=3;BYMONTHDAY=31;SKIP=BACKWARD",
                        "2026-05-21 2026-08-22 2026-11-21 2027-02-19 2027-05-21 2027-08-22"),
                Walk(YEARLY_30_ESFAND,
                        "2025-03-20 2026-03-20 2027-03-20 2028-03-19 2029-03-19 2030-03-20 2031-03-20 2032-03-19"),
                Walk("RSCALE=PERSIAN;FREQ=YEARLY;INTERVAL=2;BYMONTH=12;BYMONTHDAY=30;SKIP=BACKWARD",
                        "2025-03-20 2027-03-20 2029-03-19 2031-03-20 2033-03-19"),
                Walk("RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=1;BYMONTHDAY=1;SKIP=BACKWARD",
                        "2024-03-20 2025-03-21 2026-03-21 2027-03-21 2028-03-20 2029-03-20"),
                Walk("RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=10;BYMONTHDAY=4;SKIP=BACKWARD",
                        "2026-12-25 2027-12-25 2028-12-24 2029-12-24 2030-12-25 2031-12-25"),
                Walk("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=2;SKIP=BACKWARD",
                        "2022-01-22 2022-02-21 2022-03-22 2022-04-22 2022-05-23 2022-06-23"))

        val JALALI_MONTHS = listOf(
                "2023-03-21 2023-04-21 2023-05-22 2023-06-22 2023-07-23 2023-08-23 2023-09-23 2023-10-23 2023-11-22 2023-12-22 2024-01-21 2024-02-20",
                "2024-03-20 2024-04-20 2024-05-21 2024-06-21 2024-07-22 2024-08-22 2024-09-22 2024-10-22 2024-11-21 2024-12-21 2025-01-20 2025-02-19",
                "2025-03-21 2025-04-21 2025-05-22 2025-06-22 2025-07-23 2025-08-23 2025-09-23 2025-10-23 2025-11-22 2025-12-22 2026-01-21 2026-02-20",
                "2026-03-21 2026-04-21 2026-05-22 2026-06-22 2026-07-23 2026-08-23 2026-09-23 2026-10-23 2026-11-22 2026-12-22 2027-01-21 2027-02-20",
                "2027-03-21 2027-04-21 2027-05-22 2027-06-22 2027-07-23 2027-08-23 2027-09-23 2027-10-23 2027-11-22 2027-12-22 2028-01-21 2028-02-20",
                "2028-03-20")
                .flatMap { it.split(" ") }
                .map { LocalDate.parse(it) }
                .zipWithNext()
                .mapIndexed { index, (first, next) -> JalaliMonth(index, first, (next.toEpochDay() - first.toEpochDay()).toInt()) }

        const val FIRST_MONTH_OF_1403 = 12
    }

    private val systemTimeZone = TimeZone.getDefault()
    private val systemLocale = Locale.getDefault()

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        TimeZone.setDefault(systemTimeZone)
        Locale.setDefault(systemLocale)
    }

    @Test
    fun aJalaliRuleFallsOnTheSameJalaliDay() {
        assertWalks()
    }

    @Test
    fun aDayPastTheEndOfTheSeedsMonthIsTheRulesDay() {
        assertEquals("2025-10-22 2025-11-21 2025-12-21 2026-01-20 2026-02-19 2026-03-20 2026-04-20",
                occurrences(MONTHLY_31, "2025-10-22", "2026-04-20"))
        assertEquals("2028-03-19 2029-03-19 2030-03-20", occurrences(YEARLY_30_ESFAND, "2028-03-19", "2030-03-20"))
    }

    @Test
    fun theDatesAreTheSameInEveryZone() {
        for (zone in listOf("Asia/Tehran", "Pacific/Honolulu", "Pacific/Kiritimati")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertWalks()
            assertEquals("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=2;SKIP=BACKWARD",
                    build("2022-03-22", RecurrenceSetting.TYPE_MONTHLY).getRule())
            assertEquals("RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=1;BYMONTHDAY=2;SKIP=BACKWARD",
                    build("2022-03-22", RecurrenceSetting.TYPE_YEARLY).getRule())
            assertEquals("2022-02-21 2022-03-21, 2022-03-22 2022-04-21, 2022-04-22 2022-05-22",
                    periodsBefore("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=2;SKIP=BACKWARD", "2022-05-23", "2022-05-23"))
        }
    }

    @Test
    fun theSettingDoesNotChangeTheDatesOfAStoredRule() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        assertWalks()
        assertEquals("2026-01-31 2026-02-28 2026-03-31",
                occurrences("FREQ=MONTHLY;BYMONTHDAY=31,-1;BYSETPOS=1", "2026-01-31", "2026-04-01"))
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertWalks()
    }

    @Test
    fun aCountCountsTheFirstDate() {
        assertEquals("2025-09-22 2025-10-22 2025-11-21",
                postedOpeningEveryDay("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD;COUNT=3", "2025-09-22", "2026-04-20"))
        assertEquals("2025-09-22 2025-10-22 2025-11-21",
                occurrences("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD;COUNT=3", "2025-09-22", "2026-04-20"))
        assertEquals("2025-03-20 2027-03-20",
                occurrences("RSCALE=PERSIAN;FREQ=YEARLY;INTERVAL=2;BYMONTH=12;BYMONTHDAY=30;SKIP=BACKWARD;COUNT=2", "2025-03-20", "2033-03-19"))
    }

    @Test
    fun theEndDateIsIncluded() {
        assertEquals("2025-09-22 2025-10-22 2025-11-21",
                occurrences("$MONTHLY_31;UNTIL=20251121", "2025-09-22", "2026-04-20"))
        assertEquals("2025-09-22 2025-10-22",
                occurrences("$MONTHLY_31;UNTIL=20251120", "2025-09-22", "2026-04-20"))
        assertEquals("2025-09-22 2025-10-22 2025-11-21",
                postedOpeningEveryDay("$MONTHLY_31;UNTIL=20251121", "2025-09-22", "2026-04-20"))
        assertEquals("2025-03-20 2026-03-20", occurrences("$YEARLY_30_ESFAND;UNTIL=20270319", "2025-03-20", "2033-03-19"))
        assertEquals("2025-03-20 2026-03-20 2027-03-20",
                occurrences("$YEARLY_30_ESFAND;UNTIL=20270320", "2025-03-20", "2033-03-19"))
    }

    @Test
    fun aSeedThatIsNotADayOfTheRuleStartsOnTheNextOne() {
        val monthly = "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=15;SKIP=BACKWARD"
        assertEquals("2026-02-04 2026-03-06 2026-04-04", occurrences(monthly, "2026-01-20", "2026-04-04"))
        assertEquals("2026-02-04 2026-03-05", periodOn(monthly, "2026-01-20", "2026-02-10"))
        assertEquals("2026-03-30 2027-03-30",
                occurrences("RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=1;BYMONTHDAY=10;SKIP=BACKWARD", "2026-01-20", "2027-03-30"))
    }

    @Test
    fun everyRuleTheDialogBuildsIsGivenOutAsItWasStored() {
        for (month in JALALI_MONTHS.drop(FIRST_MONTH_OF_1403).take(12)) {
            for (day in 1..month.length) {
                val startDate = month.firstDay.plusDays(day - 1L).toString()
                val number = month.number % 12 + 1
                for ((offset, interval) in listOf(1 to "", 2 to ";INTERVAL=2")) {
                    for (end in listOf("", ";UNTIL=20301231", ";COUNT=5")) {
                        assertKept("RSCALE=PERSIAN;FREQ=MONTHLY$interval;BYMONTHDAY=$day;SKIP=BACKWARD$end",
                                build(startDate, RecurrenceSetting.TYPE_MONTHLY, offset, end), startDate)
                        assertKept("RSCALE=PERSIAN;FREQ=YEARLY$interval;BYMONTH=$number;BYMONTHDAY=$day;SKIP=BACKWARD$end",
                                build(startDate, RecurrenceSetting.TYPE_YEARLY, offset, end), startDate)
                    }
                }
            }
        }
    }

    @Test
    fun aJalaliRuleSetToRepeatZeroTimesIsGivenOutAsItWasStored() {
        val rule = build("2025-09-22", RecurrenceSetting.TYPE_MONTHLY, 1, ";COUNT=0").getRule()
        assertEquals(rule, RepeatRule(rule).toString())
    }

    @Test
    fun aDailyOrWeeklyRuleIsNeverJalali() {
        assertEquals("FREQ=DAILY;INTERVAL=2;COUNT=5", build("2025-09-22", RecurrenceSetting.TYPE_DAILY, 2, ";COUNT=5").getRule())
        val weekly = build("2025-09-22", RecurrenceSetting.TYPE_WEEKLY)
        assertEquals("FREQ=WEEKLY", weekly.getRule())
        assertFalse(weekly.isJalali())
    }

    @Test
    fun aGregorianRuleIsBuiltWhateverTheSettingIs() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val builder = RecurrenceSetting.Builder(date("2025-09-22"), RecurrenceSetting.TYPE_MONTHLY)
        builder.setRepeatSameMonthDay()
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=22", builder.build().getRule())
        assertFalse(builder.build().isJalali())
    }

    @Test
    fun aParcelKeepsTheCalendar() {
        val setting = build("2025-09-22", RecurrenceSetting.TYPE_MONTHLY)
        assertTrue(setting.isJalali())
        val parcel = Parcel.obtain()
        try {
            setting.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val copy = RecurrenceSetting.CREATOR.createFromParcel(parcel)
            assertTrue(copy.isJalali())
            assertEquals(MONTHLY_31, copy.getRule())
            assertEquals(date("2025-09-22"), copy.getStartDate())
            assertEquals("2025-10-22", sql(copy.getNextOccurrence(date("2025-09-22"))!!))
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun aMarkedRuleThatNamesNoDayIsInvalid() {
        for (rule in listOf("", "FREQ=MONTHLY", "FREQ=MONTHLY;SKIP=BACKWARD", "FREQ=YEARLY", "FREQ=YEARLY;BYMONTH=12",
                "FREQ=YEARLY;BYMONTHDAY=30", "FREQ=DAILY", "FREQ=DAILY;BYMONTHDAY=30", "FREQ=WEEKLY;BYDAY=MO").map { "RSCALE=PERSIAN;$it" }) {
            assertThrows(rule, InvalidRecurrenceRuleException::class.java) { RepeatRule(rule) }
            assertThrows(rule, InvalidRecurrenceRuleException::class.java) { RecurrenceSetting.build(date("2025-09-22"), rule) }
            assertEquals("", occurrences(rule, "2025-09-22", "2026-04-20"))
            assertNull(RecurrenceSetting.nextInstanceAfter(rule, date("2025-09-22"), date("2025-09-22")))
            assertNull(RecurrenceSetting.periodEnd(rule, date("2025-09-22"), date("2025-09-22")))
            assertNull(RecurrenceSetting.periodOn(rule, date("2025-09-22"), date("2025-09-22")))
            assertEquals("", periodsBefore(rule, "2025-09-22", "2025-09-22"))
            assertEquals("FREQ=DAILY", RecurrenceSetting(date("2025-09-22"), rule).getRule())
        }
    }

    @Test
    fun anEditOfTheRuleOrOfTheStartResumesOnTheJalaliDay() {
        val started = "2025-09-22"
        assertEquals("2026-01-20", RecurrenceSetting.resumeAfterEdit(MONTHLY_31, started, "2026-01-20", "2025-12-21",
                MONTHLY_31, started, date("2026-02-01")))
        assertEquals("2026-02-19", RecurrenceSetting.resumeAfterEdit("FREQ=MONTHLY;BYMONTHDAY=22", started, "2026-01-22", "2025-12-22",
                MONTHLY_31, started, date("2026-02-01")))
        assertEquals("2026-02-22", RecurrenceSetting.resumeAfterEdit(MONTHLY_31, started, "2026-02-19", "2026-01-20",
                "FREQ=MONTHLY;BYMONTHDAY=22", started, date("2026-02-01")))
    }

    @Test
    fun aPeriodRunsToTheDayBeforeTheNextJalaliDay() {
        assertEquals("2026-03-19", sql(RecurrenceSetting.periodEnd(MONTHLY_31, date("2025-09-22"), date("2026-02-19"))!!))
        assertEquals("2026-04-19", sql(RecurrenceSetting.periodEnd(MONTHLY_31, date("2025-09-22"), date("2026-03-20"))!!))
        assertEquals("2026-02-19 2026-03-19", periodOn(MONTHLY_31, "2025-09-22", "2026-03-19"))
        assertEquals("2026-03-20 2026-04-19", periodOn(MONTHLY_31, "2025-09-22", "2026-03-20"))
        assertEquals("2028-03-19 2029-03-18", periodOn(YEARLY_30_ESFAND, "2025-03-20", "2028-12-01"))
    }

    @Test
    fun thePeriodsBeforeADateFollowTheJalaliMonths() {
        val expected = "2026-06-21 2026-07-21, 2026-07-22 2026-08-21, 2026-08-22 2026-09-21"
        assertEquals(expected, periodsBefore(MONTHLY_31, "2026-09-22", "2026-09-22"))
        assertEquals(expected, periodsBefore(MONTHLY_31, "2025-09-22", "2026-09-22"))
        assertEquals("2025-09-23 2025-11-21, 2025-11-22 2026-01-20, 2026-01-21 2026-03-20",
                periodsBefore("RSCALE=PERSIAN;FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=1;SKIP=BACKWARD", "2026-03-21", "2026-03-21"))
        assertEquals("2024-03-19 2025-03-19, 2025-03-20 2026-03-19, 2026-03-20 2027-03-19",
                periodsBefore(YEARLY_30_ESFAND, "2025-03-20", "2027-03-20"))
    }

    @Test
    fun everyMonthlyScheduleGivesTheThreeFullPeriodsBeforeADate() {
        val date = "2027-03-20"
        for (interval in 1..3) {
            for (month in JALALI_MONTHS.drop(36).take(24)) {
                for (day in 1..month.length) {
                    val anchor = month.firstDay.plusDays(day - 1L).toString()
                    val starts = JALALI_MONTHS.filter { (it.number - month.number) % interval == 0 }
                            .map { it.firstDay.plusDays(minOf(day, it.length) - 1L) }
                            .filter { !it.isAfter(LocalDate.parse(date)) }
                            .takeLast(4)
                    val expected = starts.zipWithNext { start, next -> "$start ${next.minusDays(1)}" }.joinToString()
                    val rule = build(anchor, RecurrenceSetting.TYPE_MONTHLY, interval).getRule()
                    assertEquals("$rule from $anchor", expected, periodsBefore(rule, anchor, date))
                }
            }
        }
    }

    @Test(timeout = 20000)
    fun anIntervalTooLongForTheCalendarEnds() {
        for (interval in listOf(200000, 400000000, Int.MAX_VALUE)) {
            for (frequency in listOf("MONTHLY;INTERVAL=$interval", "YEARLY;INTERVAL=$interval;BYMONTH=6")) {
                val rule = "RSCALE=PERSIAN;FREQ=$frequency;BYMONTHDAY=31;SKIP=BACKWARD"
                assertEquals("2025-09-22", occurrences(rule, "2025-09-22", "2026-04-20"))
                assertNull(RecurrenceSetting.periodEnd(rule, date("2025-09-22"), date("2025-09-22")))
                assertEquals("", periodsBefore(rule, "2025-09-22", "2025-09-22"))
            }
        }
    }

    private fun assertWalks() {
        for (walk in WALKS) {
            val dates = walk.dates.split(" ")
            assertEquals(walk.rule, walk.dates, occurrences(walk.rule, dates.first(), dates.last()))
            assertEquals(walk.rule, walk.dates, postedOpeningEveryDay(walk.rule, dates.first(), dates.last()))
            for ((date, next) in dates.zipWithNext()) {
                assertEquals(walk.rule, next, sql(RecurrenceSetting.nextInstanceAfter(walk.rule, date(dates.first()), date(date))!!))
                assertEquals(walk.rule, next, sql(RecurrenceSetting(date(dates.first()), walk.rule).getNextOccurrence(date(date))!!))
            }
        }
    }

    private fun assertKept(expected: String, setting: RecurrenceSetting, startDate: String) {
        assertEquals(expected, setting.getRule())
        assertTrue(expected, setting.isJalali())
        assertEquals(expected, RepeatRule(expected).toString())
        assertEquals(expected, RecurrenceSetting(date(startDate), expected).getRule())
        assertEquals(expected, RecurrenceSetting.build(date(startDate), expected).getRule())
    }

    private fun build(startDate: String, type: Int, offset: Int = 1, end: String = ""): RecurrenceSetting {
        val builder = RecurrenceSetting.Builder(date(startDate), type, true)
        builder.setOffset(offset)
        when (type) {
            RecurrenceSetting.TYPE_MONTHLY -> builder.setRepeatSameMonthDay()
            RecurrenceSetting.TYPE_YEARLY -> builder.setRepeatSameYearDay()
        }
        when (end) {
            ";UNTIL=20301231" -> builder.setEndUntil(date("2030-12-31"))
            ";COUNT=5" -> builder.setEndFor(5)
            ";COUNT=0" -> builder.setEndFor(0)
        }
        return builder.build()
    }

    private fun occurrences(rule: String, seed: String, now: String): String {
        return RecurrenceSetting.computeOccurrences(rule, date(seed), date(now)).getOccurrenceDates().joinToString(" ") { sql(it) }
    }

    private fun postedOpeningEveryDay(rule: String, startDate: String, lastDate: String): String {
        val posted: MutableList<Date> = ArrayList()
        var next: Date? = date(startDate)
        var today = LocalDate.parse(startDate)
        while (!today.isAfter(LocalDate.parse(lastDate))) {
            val now = date(today.toString())
            if (next != null && !next.after(now)) {
                val update = RecurrenceSetting.computeOccurrences(rule, next, now, date(startDate))
                posted.addAll(update.getOccurrenceDates())
                next = update.getNextOccurrence()
            }
            today = today.plusDays(1)
        }
        return posted.joinToString(" ") { sql(it) }
    }

    private fun periodOn(rule: String, start: String, now: String): String {
        return RecurrenceSetting.periodOn(rule, date(start), date(now))!!.joinToString(" ") { sql(it) }
    }

    private fun periodsBefore(rule: String, anchor: String, date: String): String {
        return RecurrenceSetting.periodsBefore(rule, date(anchor), date(date), 3).joinToString { "${sql(it[0])} ${sql(it[1])}" }
    }

    private fun date(date: String): Date {
        return DateUtils.getDateFromSQLDateString(date)
    }

    private fun sql(date: Date): String {
        return DateUtils.getSQLDateString(date)
    }
}
