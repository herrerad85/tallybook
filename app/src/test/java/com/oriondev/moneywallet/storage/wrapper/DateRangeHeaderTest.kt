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

package com.oriondev.moneywallet.storage.wrapper

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class DateRangeHeaderTest {

    @Before
    fun setUp() {
        PreferenceManager.initialize(ApplicationProvider.getApplicationContext<Context>())
        PreferenceManager.setCurrentFirstDayOfMonth(1)
    }

    @Test
    fun aJalaliMonthFromTheFirstIsTheWholeMonth() = JalaliInTehran.run {
        val farvardin = "2026-03-21 00:00:00.000 2026-04-20 23:59:59.999"
        assertEquals(farvardin, header(Group.MONTHLY, "2026-03-21 00:00:00"))
        assertEquals(farvardin, header(Group.MONTHLY, "2026-04-05 12:00:00"))
        assertEquals(farvardin, header(Group.MONTHLY, "2026-04-20 23:59:59"))
        assertEquals("2025-02-19 00:00:00.000 2025-03-20 23:59:59.999", header(Group.MONTHLY, "2025-03-20 12:00:00"))
        assertEquals("2026-02-20 00:00:00.000 2026-03-20 23:59:59.999", header(Group.MONTHLY, "2026-03-20 23:59:59"))
    }

    @Test
    fun aJalaliMonthFromTheFifteenthRunsToTheFourteenth() = JalaliInTehran.run {
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        val fromEsfand = "2026-03-06 00:00:00.000 2026-04-03 23:59:59.999"
        assertEquals(fromEsfand, header(Group.MONTHLY, "2026-03-06 00:00:00"))
        assertEquals(fromEsfand, header(Group.MONTHLY, "2026-03-21 12:00:00"))
        assertEquals(fromEsfand, header(Group.MONTHLY, "2026-04-03 23:59:59"))
        assertEquals("2026-04-04 00:00:00.000 2026-05-04 23:59:59.999", header(Group.MONTHLY, "2026-04-04 00:00:00"))
    }

    @Test
    fun aJalaliYearRunsFromNowruzToTheLastOfEsfandWhateverTheFirstDayOfMonth() = JalaliInTehran.run {
        for (firstDayOfMonth in listOf(1, 15)) {
            PreferenceManager.setCurrentFirstDayOfMonth(firstDayOfMonth)
            assertEquals("2024-03-20 00:00:00.000 2025-03-20 23:59:59.999", header(Group.YEARLY, "2025-03-20 23:59:59"))
            assertEquals("2025-03-21 00:00:00.000 2026-03-20 23:59:59.999", header(Group.YEARLY, "2026-01-01 00:00:00"))
            assertEquals("2026-03-21 00:00:00.000 2027-03-20 23:59:59.999", header(Group.YEARLY, "2026-03-21 00:00:00"))
        }
    }

    @Test
    fun theBoundsClipAJalaliMonthAndAJalaliYear() = JalaliInTehran.run {
        val lower = at("2026-04-01 00:00:00")
        val upper = at("2026-04-10 23:59:59")
        val clipped = "2026-04-01 00:00:00.000 2026-04-10 23:59:59.000"
        for (group in listOf(Group.MONTHLY, Group.YEARLY)) {
            assertEquals(clipped, text(DateRangeHeader(group, lower, upper, at("2026-04-05 12:00:00"))))
        }
        assertEquals("2026-04-01 00:00:00.000 2026-04-20 23:59:59.999",
                text(DateRangeHeader(Group.MONTHLY, lower, null, at("2026-04-05 12:00:00"))))
        assertEquals("2026-03-21 00:00:00.000 2026-04-10 23:59:59.000",
                text(DateRangeHeader(Group.MONTHLY, null, upper, at("2026-04-05 12:00:00"))))
        assertEquals("2026-03-21 00:00:00.000 2026-04-20 23:59:59.999",
                text(DateRangeHeader(Group.MONTHLY, at("2026-01-01 00:00:00"), at("2026-12-31 23:59:59"), at("2026-04-05 12:00:00"))))
    }

    @Test
    fun fromTheSecondFarvardin1401StartsAtOneOClockBecauseItsMidnightIsSkipped() = JalaliInTehran.run {
        PreferenceManager.setCurrentFirstDayOfMonth(2)
        assertEquals("2022-03-22 01:00:00.000 2022-04-21 23:59:59.999", header(Group.MONTHLY, "2022-04-01 12:00:00"))
        assertEquals("2022-02-21 00:00:00.000 2022-03-21 23:59:59.999", header(Group.MONTHLY, "2022-03-21 23:59:59"))
    }

    @Test
    fun daysAndWeeksAreTheSameInBothCalendars() = JalaliInTehran.run {
        PreferenceManager.setCurrentFirstDayOfWeek(Calendar.SATURDAY)
        assertEquals("2026-03-21 00:00:00.000 2026-03-21 23:59:59.999", header(Group.DAILY, "2026-03-21 12:00:00"))
        assertEquals("2026-03-14 00:00:00.000 2026-03-20 23:59:59.999", header(Group.WEEKLY, "2026-03-20 12:00:00"))
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertEquals("2026-03-21 00:00:00.000 2026-03-21 23:59:59.999", header(Group.DAILY, "2026-03-21 12:00:00"))
        assertEquals("2026-03-14 00:00:00.000 2026-03-20 23:59:59.999", header(Group.WEEKLY, "2026-03-20 12:00:00"))
    }

    @Test
    fun withGregorianAMonthAndAYearAreTheGregorianOnes() = JalaliInTehran.run {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertEquals("2026-03-01 00:00:00.000 2026-03-31 23:59:59.999", header(Group.MONTHLY, "2026-03-21 12:00:00"))
        assertEquals("2026-01-01 00:00:00.000 2026-12-31 23:59:59.999", header(Group.YEARLY, "2026-03-21 12:00:00"))
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        assertEquals("2026-02-15 00:00:00.000 2026-03-14 23:59:59.999", header(Group.MONTHLY, "2026-03-14 12:00:00"))
    }

    @Test
    fun inNuukAGregorianMonthWhoseLastHourIsSkippedEndsBeforeOneOClockOfTheNextDay() = JalaliInTehran.run {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        PreferenceManager.setCurrentFirstDayOfMonth(28)
        TimeZone.setDefault(TimeZone.getTimeZone("America/Nuuk"))
        assertEquals("2027-02-28 00:00:00.000 2027-03-28 00:59:59.999", header(Group.MONTHLY, "2027-03-10 12:00:00"))
    }

    private fun header(group: Group, date: String): String {
        return text(DateRangeHeader(group, null, null, at(date)))
    }

    private fun at(sqlDateTime: String): Date {
        return DateUtils.getDateFromSQLDateTimeString(sqlDateTime)
    }

    private fun text(header: DateRangeHeader): String {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH)
        return format.format(header.startDate) + " " + format.format(header.endDate)
    }
}
