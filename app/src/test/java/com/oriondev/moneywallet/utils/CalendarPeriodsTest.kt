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

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
class CalendarPeriodsTest {

    companion object {

        private val TIMES = listOf("00:00:00.000", "12:00:00.000", "23:59:59.999")

        private val FIRST_DAYS_1395_TO_1410 = mapOf(
                1395 to "2016-03-20 2016-04-20 2016-05-21 2016-06-21 2016-07-22 2016-08-22 2016-09-22 2016-10-22 2016-11-21 2016-12-21 2017-01-20 2017-02-19",
                1396 to "2017-03-21 2017-04-21 2017-05-22 2017-06-22 2017-07-23 2017-08-23 2017-09-23 2017-10-23 2017-11-22 2017-12-22 2018-01-21 2018-02-20",
                1397 to "2018-03-21 2018-04-21 2018-05-22 2018-06-22 2018-07-23 2018-08-23 2018-09-23 2018-10-23 2018-11-22 2018-12-22 2019-01-21 2019-02-20",
                1398 to "2019-03-21 2019-04-21 2019-05-22 2019-06-22 2019-07-23 2019-08-23 2019-09-23 2019-10-23 2019-11-22 2019-12-22 2020-01-21 2020-02-20",
                1399 to "2020-03-20 2020-04-20 2020-05-21 2020-06-21 2020-07-22 2020-08-22 2020-09-22 2020-10-22 2020-11-21 2020-12-21 2021-01-20 2021-02-19",
                1400 to "2021-03-21 2021-04-21 2021-05-22 2021-06-22 2021-07-23 2021-08-23 2021-09-23 2021-10-23 2021-11-22 2021-12-22 2022-01-21 2022-02-20",
                1401 to "2022-03-21 2022-04-21 2022-05-22 2022-06-22 2022-07-23 2022-08-23 2022-09-23 2022-10-23 2022-11-22 2022-12-22 2023-01-21 2023-02-20",
                1402 to "2023-03-21 2023-04-21 2023-05-22 2023-06-22 2023-07-23 2023-08-23 2023-09-23 2023-10-23 2023-11-22 2023-12-22 2024-01-21 2024-02-20",
                1403 to "2024-03-20 2024-04-20 2024-05-21 2024-06-21 2024-07-22 2024-08-22 2024-09-22 2024-10-22 2024-11-21 2024-12-21 2025-01-20 2025-02-19",
                1404 to "2025-03-21 2025-04-21 2025-05-22 2025-06-22 2025-07-23 2025-08-23 2025-09-23 2025-10-23 2025-11-22 2025-12-22 2026-01-21 2026-02-20",
                1405 to "2026-03-21 2026-04-21 2026-05-22 2026-06-22 2026-07-23 2026-08-23 2026-09-23 2026-10-23 2026-11-22 2026-12-22 2027-01-21 2027-02-20",
                1406 to "2027-03-21 2027-04-21 2027-05-22 2027-06-22 2027-07-23 2027-08-23 2027-09-23 2027-10-23 2027-11-22 2027-12-22 2028-01-21 2028-02-20",
                1407 to "2028-03-20 2028-04-20 2028-05-21 2028-06-21 2028-07-22 2028-08-22 2028-09-22 2028-10-22 2028-11-21 2028-12-21 2029-01-20 2029-02-19",
                1408 to "2029-03-20 2029-04-20 2029-05-21 2029-06-21 2029-07-22 2029-08-22 2029-09-22 2029-10-22 2029-11-21 2029-12-21 2030-01-20 2030-02-19",
                1409 to "2030-03-21 2030-04-21 2030-05-22 2030-06-22 2030-07-23 2030-08-23 2030-09-23 2030-10-23 2030-11-22 2030-12-22 2031-01-21 2031-02-20",
                1410 to "2031-03-21 2031-04-21 2031-05-22 2031-06-22 2031-07-23 2031-08-23 2031-09-23 2031-10-23 2031-11-22 2031-12-22 2032-01-21 2032-02-20"
        )

        private const val FIRST_DAY_1411 = "2032-03-20"
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    private val systemLocale: Locale = Locale.getDefault()

    @Before
    fun setUp() {
        PreferenceManager.initialize(ApplicationProvider.getApplicationContext<Context>())
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        TimeZone.setDefault(systemTimeZone)
        Locale.setDefault(systemLocale)
    }

    @Test
    fun fromTheFirstEachPeriodIsAJalaliMonthInALeapYearAndInTheTwoAfterIt() {
        for (year in 1403..1405) {
            val firstDays = firstDays(year)
            val nextYear = firstDays(year + 1).first()
            for (month in firstDays.indices) {
                assertMonth(1, firstDays[month], dayBefore(firstDays.getOrElse(month + 1) { nextYear }))
            }
        }
    }

    @Test
    fun fromTheFifteenthEachPeriodRunsToTheFourteenthAcrossNowruz() {
        assertMonth(15, "2025-02-03", "2025-03-04")
        assertMonth(15, "2025-03-05", "2025-04-03")
        assertMonth(15, "2025-04-04", "2025-05-04")
        assertMonth(15, "2025-10-07", "2025-11-05")
        assertMonth(15, "2026-02-04", "2026-03-05")
        assertMonth(15, "2026-03-06", "2026-04-03")
        assertMonth(15, "2026-04-04", "2026-05-04")
    }

    @Test
    fun fromTheTwentyEighthEachPeriodRunsToTheTwentySeventhAcrossNowruz() {
        assertMonth(28, "2025-02-16", "2025-03-17")
        assertMonth(28, "2025-03-18", "2025-04-16")
        assertMonth(28, "2025-04-17", "2025-05-17")
        assertMonth(28, "2025-09-19", "2025-10-19")
        assertMonth(28, "2026-02-17", "2026-03-18")
        assertMonth(28, "2026-03-19", "2026-04-16")
        assertMonth(28, "2026-04-17", "2026-05-17")
    }

    @Test
    fun esfandEndsOnThe30thInALeapYearAndOnThe29thInACommonOne() {
        assertMonth(1, "2025-02-19", "2025-03-20")
        assertMonth(1, "2026-02-20", "2026-03-20")
        assertMonth(1, "2027-02-20", "2027-03-20")
        assertMonth(1, "2030-02-19", "2030-03-20")
        assertMonth(1, "2030-03-21", "2030-04-20")
    }

    @Test
    fun aYearRunsFromTheFirstOfFarvardinToTheLastOfEsfand() {
        assertYear("2024-03-20", "2025-03-20")
        assertYear("2025-03-21", "2026-03-20")
        assertYear("2026-03-21", "2027-03-20")
        assertYear("2029-03-20", "2030-03-20")
        assertYear("2030-03-21", "2031-03-20")
    }

    @Test
    fun theFirstOfJanuaryIsInTheYearThatStartedInMarch() {
        assertEquals(at("2025-03-21 00:00:00.000"), CalendarPeriods.getYearStart(at("2026-01-01 00:00:00.000")))
        assertEquals(at("2026-03-20 23:59:59.999"), CalendarPeriods.getYearEnd(at("2025-12-31 23:59:59.999")))
    }

    @Test
    fun inTehranFromTheFirstTheMonthsAroundBothClockChangesOf2022AreWhole() {
        assertBounds(1, "2022-03-22 12:00:00.000", "2022-03-21T00:00:00.000+03:30", "2022-04-20T23:59:59.999+04:30")
        assertBounds(1, "2022-09-21 23:30:00.000", "2022-08-23T00:00:00.000+04:30", "2022-09-22T23:59:59.999+03:30")
        assertBounds(1, "2022-09-23 00:00:00.000", "2022-09-23T00:00:00.000+03:30", "2022-10-22T23:59:59.999+03:30")
    }

    @Test
    fun inTehranFromTheSecondFarvardin1401StartsAtOneOClockBecauseItsMidnightIsSkipped() {
        assertBounds(2, "2022-03-21 23:59:59.999", "2022-02-21T00:00:00.000+03:30", "2022-03-21T23:59:59.999+03:30")
        assertBounds(2, "2022-03-22 01:00:00.000", "2022-03-22T01:00:00.000+04:30", "2022-04-21T23:59:59.999+04:30")
        assertBounds(2, "2022-04-10 00:30:00.000", "2022-03-22T01:00:00.000+04:30", "2022-04-21T23:59:59.999+04:30")
        assertEquals(at("2022-03-22 12:00:00.000"),
                CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(at("2022-04-10 00:30:00.000"), 2))
    }

    @Test
    fun inTehranFromTheTwentyEighthThePeriodsAroundBothClockChangesOf2022AreWhole() {
        assertBounds(28, "2022-03-22 01:00:00.000", "2022-03-19T00:00:00.000+03:30", "2022-04-16T23:59:59.999+04:30")
        assertBounds(28, "2022-09-21 23:30:00.000", "2022-09-19T00:00:00.000+04:30", "2022-10-19T23:59:59.999+03:30")
    }

    @Test
    fun bothPassesOfTheRepeatedHourInTehranAreInTheSamePeriodAndYear() {
        val firstPass = instant("2022-09-21T23:30:00.000+04:30")
        val secondPass = instant("2022-09-21T23:30:00.000+03:30")
        for (firstDayOfMonth in listOf(1, 2, 28)) {
            assertEquals(CalendarPeriods.getMonthlyPeriodStart(firstPass, firstDayOfMonth),
                    CalendarPeriods.getMonthlyPeriodStart(secondPass, firstDayOfMonth))
            assertEquals(CalendarPeriods.getMonthlyPeriodEnd(firstPass, firstDayOfMonth),
                    CalendarPeriods.getMonthlyPeriodEnd(secondPass, firstDayOfMonth))
        }
        assertEquals(instant("2022-03-21T00:00:00.000+03:30"), CalendarPeriods.getYearStart(secondPass))
        assertEquals(instant("2023-03-20T23:59:59.999+03:30"), CalendarPeriods.getYearEnd(secondPass))
    }

    @Test
    fun inTehranEveryFirstDayGivesContiguousPeriodsFrom1395To1410() {
        assertContiguousFrom1395To1410()
    }

    @Test
    fun inHavanaWhereMidnightHappensTwiceEveryFirstDayGivesContiguousPeriodsFrom1395To1410() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Havana"))
        assertContiguousFrom1395To1410()
        assertBounds(16, "2021-11-20 12:00:00.000", "2021-11-07T00:00:00.000-04:00", "2021-12-06T23:59:59.999-05:00")
    }

    @Test
    fun yearsAreContiguousFrom1395To1410() {
        for (year in FIRST_DAYS_1395_TO_1410.keys) {
            val end = CalendarPeriods.getYearEnd(at(firstDays(year).first() + " 12:00:00.000"))
            assertEquals(end.time + 1, CalendarPeriods.getYearStart(Date(end.time + 1)).time)
            assertEquals(at(firstDays(year + 1).first() + " 00:00:00.000"), Date(end.time + 1))
        }
    }

    @Test
    fun theDayIsReadWithTheJavaOffsetWhenIcuHasAnotherForTheZone() {
        TimeZone.setDefault(SimpleTimeZone(16200000, "Asia/Tehran"))
        assertMonth(1, "2026-03-21", "2026-04-20")
        assertMonth(1, "2026-04-21", "2026-05-21")
        assertYear("2026-03-21", "2027-03-20")
    }

    @Test
    fun withGregorianEveryMonthlyAnswerIsTheOneOfDateUtils() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        for (date in everyThirdDay("2021-12-01", "2025-04-01")) {
            for (firstDayOfMonth in 1..28) {
                assertEquals(DateUtils.getMonthlyPeriodEnd(date, firstDayOfMonth),
                        CalendarPeriods.getMonthlyPeriodEnd(date, firstDayOfMonth))
                assertEquals(DateUtils.getMonthlyPeriodStart(date, firstDayOfMonth),
                        CalendarPeriods.getMonthlyPeriodStart(date, firstDayOfMonth))
                assertEquals(DateUtils.getNoonOfTheMonthlyPeriodFirstDay(date, firstDayOfMonth),
                        CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(date, firstDayOfMonth))
            }
        }
    }

    @Test
    fun withGregorianAYearRunsFromTheFirstOfJanuaryToThe31stOfDecember() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertYear("2024-01-01", "2024-12-31")
        assertYear("2025-01-01", "2025-12-31")
    }

    @Test
    fun withGregorianTheLastDayOfAPeriodIsTheDayBeforeTheNextFirstDay() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertMonth(1, "2024-02-01", "2024-02-29")
        assertMonth(15, "2025-12-15", "2026-01-14")
    }

    @Test
    fun inNuukTheLastDayBeforeThe28thIsThe27thThoughItsLastHourIsSkipped() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Nuuk"))
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertEquals(at("2027-03-27 12:00:00.000"),
                CalendarPeriods.getNoonOfTheMonthlyPeriodLastDay(at("2027-03-10 12:00:00.000"), 28))
    }

    @Test
    fun inNuukTheLastDayBeforeThe28thIsThe27thThoughTheLastHourOfThe28thIsSkipped() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Nuuk"))
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertEquals(at("2026-03-27 12:00:00.000"),
                CalendarPeriods.getNoonOfTheMonthlyPeriodLastDay(at("2026-03-10 23:30:00.000"), 28))
    }

    @Test
    fun theSameDayOfTheNextJalaliMonthKeepsTheTimeOfDay() {
        assertNextMonth("2026-12-24 14:35:07.250", "2027-01-23 14:35:07.250")
        assertNextMonth("2026-06-10 00:00:00.000", "2026-07-11 00:00:00.000")
        assertNextMonth("2026-08-22 23:59:59.999", "2026-09-22 23:59:59.999")
        assertNextMonth("2027-03-20 12:00:00.000", "2027-04-18 12:00:00.000")
    }

    @Test
    fun aDayTheNextJalaliMonthDoesNotHaveBecomesItsLastDay() {
        assertNextMonth("2026-09-22 12:00:00.000", "2026-10-22 12:00:00.000")
        assertNextMonth("2027-02-19 12:00:00.000", "2027-03-20 12:00:00.000")
        assertNextMonth("2025-02-18 12:00:00.000", "2025-03-20 12:00:00.000")
        assertNextMonth("2025-03-20 12:00:00.000", "2025-04-19 12:00:00.000")
    }

    @Test
    fun inTehranTheNextJalaliMonthIsRightAcrossBothClockChangesOf2022() {
        assertNextMonth("2022-02-21 12:00:00.000", "2022-03-22 12:00:00.000")
        assertNextMonth("2022-02-21 00:30:00.000", "2022-03-22 01:30:00.000")
        assertNextMonth("2022-03-20 23:59:59.999", "2022-04-18 23:59:59.999")
        assertNextMonth("2022-08-23 00:00:00.000", "2022-09-23 00:00:00.000")
    }

    @Test
    fun withGregorianTheNextMonthIsTheGregorianOne() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertNextMonth("2026-12-24 14:35:07.250", "2027-01-24 14:35:07.250")
        assertNextMonth("2027-01-31 12:00:00.000", "2027-02-28 12:00:00.000")
        assertNextMonth("2028-01-31 12:00:00.000", "2028-02-29 12:00:00.000")
    }

    private fun assertNextMonth(date: String, expected: String) {
        assertEquals(date, expected, text(CalendarPeriods.getSameDayOfNextMonth(at(date))))
    }

    private fun assertMonth(firstDayOfMonth: Int, firstDay: String, lastDay: String) {
        for (day in listOf(firstDay, middle(firstDay, lastDay), lastDay)) {
            for (time in TIMES) {
                val date = at("$day $time")
                val message = "$day $time from $firstDayOfMonth"
                assertEquals(message, "$firstDay 00:00:00.000", text(CalendarPeriods.getMonthlyPeriodStart(date, firstDayOfMonth)))
                assertEquals(message, "$lastDay 23:59:59.999", text(CalendarPeriods.getMonthlyPeriodEnd(date, firstDayOfMonth)))
                assertEquals(message, "$firstDay 12:00:00.000", text(CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(date, firstDayOfMonth)))
                assertEquals(message, "$lastDay 12:00:00.000", text(CalendarPeriods.getNoonOfTheMonthlyPeriodLastDay(date, firstDayOfMonth)))
            }
        }
    }

    private fun assertYear(firstDay: String, lastDay: String) {
        for (day in listOf(firstDay, middle(firstDay, lastDay), lastDay)) {
            for (time in TIMES) {
                assertEquals("$day $time", "$firstDay 00:00:00.000", text(CalendarPeriods.getYearStart(at("$day $time"))))
                assertEquals("$day $time", "$lastDay 23:59:59.999", text(CalendarPeriods.getYearEnd(at("$day $time"))))
            }
        }
    }

    private fun assertBounds(firstDayOfMonth: Int, date: String, start: String, end: String) {
        assertEquals(instant(start), CalendarPeriods.getMonthlyPeriodStart(at(date), firstDayOfMonth))
        assertEquals(instant(end), CalendarPeriods.getMonthlyPeriodEnd(at(date), firstDayOfMonth))
    }

    private fun assertContiguousFrom1395To1410() {
        val firstDaysOfMonths = FIRST_DAYS_1395_TO_1410.keys.flatMap { firstDays(it) }
        for (firstDayOfMonth in 1..28) {
            var date = noonOfDay(firstDaysOfMonths.first(), firstDayOfMonth)
            var previousEnd = CalendarPeriods.getMonthlyPeriodEnd(DateUtils.getNoonOfTheDayBefore(date), firstDayOfMonth)
            for (firstDay in firstDaysOfMonths) {
                val message = "$firstDay from $firstDayOfMonth"
                val start = CalendarPeriods.getMonthlyPeriodStart(date, firstDayOfMonth)
                val end = CalendarPeriods.getMonthlyPeriodEnd(date, firstDayOfMonth)
                assertEquals(message, previousEnd.time + 1, start.time)
                assertEquals(message, noonOfDay(firstDay, firstDayOfMonth),
                        CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(start, firstDayOfMonth))
                assertTrue(message, start.time <= date.time && date.time <= end.time)
                assertEquals(message, start, CalendarPeriods.getMonthlyPeriodStart(end, firstDayOfMonth))
                assertEquals(message, end, CalendarPeriods.getMonthlyPeriodEnd(end, firstDayOfMonth))
                previousEnd = end
                date = Date(end.time + 1)
            }
        }
    }

    private fun noonOfDay(firstDayOfJalaliMonth: String, day: Int): Date {
        val calendar = DateUtils.getCalendar(at("$firstDayOfJalaliMonth 12:00:00.000"))
        return DateUtils.addDays(calendar, day - 1)
    }

    private fun everyThirdDay(from: String, to: String): List<Date> {
        val calendar = Calendar.getInstance()
        calendar.time = at("$from 12:00:00.000")
        val end = at("$to 12:00:00.000")
        val dates = ArrayList<Date>()
        while (calendar.time.before(end)) {
            dates.add(calendar.time)
            calendar.add(Calendar.DAY_OF_MONTH, 3)
            calendar.add(Calendar.HOUR_OF_DAY, 5)
        }
        return dates
    }

    private fun firstDays(year: Int): List<String> {
        return FIRST_DAYS_1395_TO_1410[year]?.split(" ") ?: listOf(FIRST_DAY_1411)
    }

    private fun dayBefore(day: String): String {
        return text(DateUtils.addDays(DateUtils.getCalendar(at("$day 12:00:00.000")), -1)).substring(0, 10)
    }

    private fun middle(firstDay: String, lastDay: String): String {
        return text(Date((at("$firstDay 12:00:00.000").time + at("$lastDay 12:00:00.000").time) / 2)).substring(0, 10)
    }

    private fun instant(offsetDateTime: String): Date {
        return Date(OffsetDateTime.parse(offsetDateTime).toInstant().toEpochMilli())
    }

    private fun at(dateTime: String): Date {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH).parse(dateTime)!!
    }

    private fun text(date: Date): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH).format(date)
    }
}
