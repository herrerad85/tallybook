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

import java.time.LocalDate
import java.util.TimeZone

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
class CalendarDateTest {

    companion object {

        private val ZONES = listOf("Asia/Tehran", "America/Chicago", "Pacific/Apia", "Pacific/Kiritimati")

        private const val DAYS_ON_THE_SCREEN = 73335

        private val DAYS = mapOf(
                "1900-01-01" to "1278-10-11",
                "1900-03-20" to "1278-12-29",
                "1900-03-21" to "1279-01-01",
                "1900-04-21" to "1279-02-01",
                "2022-03-21" to "1401-01-01",
                "2022-03-22" to "1401-01-02",
                "2022-09-22" to "1401-06-31",
                "2022-09-23" to "1401-07-01",
                "2025-03-20" to "1403-12-30",
                "2025-03-21" to "1404-01-01",
                "2025-04-21" to "1404-02-01",
                "2025-05-22" to "1404-03-01",
                "2025-06-22" to "1404-04-01",
                "2025-07-23" to "1404-05-01",
                "2025-08-23" to "1404-06-01",
                "2025-09-23" to "1404-07-01",
                "2025-10-23" to "1404-08-01",
                "2025-11-22" to "1404-09-01",
                "2025-12-22" to "1404-10-01",
                "2026-01-21" to "1404-11-01",
                "2026-02-20" to "1404-12-01",
                "2026-03-21" to "1405-01-01",
                "2026-04-21" to "1405-02-01",
                "2026-05-22" to "1405-03-01",
                "2026-06-22" to "1405-04-01",
                "2026-07-23" to "1405-05-01",
                "2026-08-23" to "1405-06-01",
                "2026-09-23" to "1405-07-01",
                "2026-10-23" to "1405-08-01",
                "2026-11-21" to "1405-08-30",
                "2026-11-22" to "1405-09-01",
                "2026-12-21" to "1405-09-30",
                "2026-12-22" to "1405-10-01",
                "2027-01-20" to "1405-10-30",
                "2027-01-21" to "1405-11-01",
                "2027-02-20" to "1405-12-01",
                "2027-03-20" to "1405-12-29",
                "2027-03-21" to "1406-01-01",
                "2100-12-31" to "1479-10-10"
        )
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        PreferenceManager.initialize(ApplicationProvider.getApplicationContext<Context>())
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        TimeZone.setDefault(systemTimeZone)
    }

    @Test
    fun knownDaysConvertInBothDirectionsInEveryTimeZone() {
        for (zone in ZONES) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val calendar = AppCalendar()
            for ((gregorian, jalali) in DAYS) {
                assertEquals("$gregorian in $zone", date(jalali), fromGregorian(calendar, date(gregorian)))
                assertEquals("$jalali in $zone", date(gregorian), toGregorian(calendar, date(jalali)))
            }
        }
    }

    @Test
    fun everyDayConvertsThereAndBackAndFollowsTheDayBefore() {
        val calendar = AppCalendar()
        val lastDay = LocalDate.of(2100, 12, 31)
        var day = LocalDate.of(1900, 3, 21)
        var previous = date("1278-12-29")
        var count = 0
        while (day <= lastDay) {
            val gregorian = CalendarDate(day.year, day.monthValue - 1, day.dayOfMonth)
            val jalali = fromGregorian(calendar, gregorian)
            assertEquals("$jalali", gregorian, toGregorian(calendar, jalali))
            if (jalali.day == 1) {
                assertEquals("$day is not one day after $previous", followingMonth(previous), jalali)
            } else {
                assertEquals("$day is not one day after $previous", previous.copy(day = previous.day + 1), jalali)
            }
            previous = jalali
            day = day.plusDays(1)
            count++
        }
        assertEquals(date("1479-10-10"), previous)
        assertEquals(DAYS_ON_THE_SCREEN, count)
    }

    @Test
    fun theFirstDayIsTheFirstOfFarvardin1279() {
        assertEquals(date("1279-01-01"), AppCalendar().firstDay)
    }

    @Test
    fun gregorianDatesStayTheSameInBothDirections() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        val calendar = AppCalendar()
        for (gregorian in DAYS.keys) {
            assertEquals(date(gregorian), fromGregorian(calendar, date(gregorian)))
            assertEquals(date(gregorian), toGregorian(calendar, date(gregorian)))
        }
        assertEquals(date("1900-01-01"), calendar.firstDay)
    }

    private fun followingMonth(last: CalendarDate): CalendarDate {
        val lengths = when {
            last.month < 6 -> 31..31
            last.month < 11 -> 30..30
            else -> 29..30
        }
        assertEquals("$last ends its month", true, last.day in lengths)
        return if (last.month == 11) CalendarDate(last.year + 1, 0, 1) else CalendarDate(last.year, last.month + 1, 1)
    }

    private fun fromGregorian(calendar: AppCalendar, date: CalendarDate): CalendarDate {
        return calendar.fromGregorian(date.year, date.month, date.day)
    }

    private fun toGregorian(calendar: AppCalendar, date: CalendarDate): CalendarDate {
        return calendar.toGregorian(date.year, date.month, date.day)
    }

    private fun date(text: String): CalendarDate {
        val (year, month, day) = text.split("-").map { it.toInt() }
        return CalendarDate(year, month - 1, day)
    }
}
