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

package com.oriondev.moneywallet.background

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.OverviewSetting
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class OverviewMonthlyPeriodsTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
    }

    @Test
    fun onTheFirstEachMonthlyRowIsACalendarMonthAcrossTheYearEndWithFebruaryEndingOnThe28th() {
        PreferenceManager.setCurrentFirstDayOfMonth(1)

        val periods = periods(date(2025, Calendar.NOVEMBER, 1), dayEnd(2026, Calendar.MARCH, 31))

        assertEquals(listOf(
                "2025-11-01 00:00:00.000 2025-11-30 23:59:59.999",
                "2025-12-01 00:00:00.000 2025-12-31 23:59:59.999",
                "2026-01-01 00:00:00.000 2026-01-31 23:59:59.999",
                "2026-02-01 00:00:00.000 2026-02-28 23:59:59.999",
                "2026-03-01 00:00:00.000 2026-03-31 23:59:59.999"
        ), periods)
    }

    @Test
    fun onTheFirstALeapFebruaryEndsOnThe29th() {
        PreferenceManager.setCurrentFirstDayOfMonth(1)

        val periods = periods(date(2024, Calendar.FEBRUARY, 1), dayEnd(2024, Calendar.MARCH, 31))

        assertEquals(listOf(
                "2024-02-01 00:00:00.000 2024-02-29 23:59:59.999",
                "2024-03-01 00:00:00.000 2024-03-31 23:59:59.999"
        ), periods)
    }

    @Test
    fun onTheFifteenthEachMonthlyRowRunsFromThe15thToThe14thAcrossTheYearEndAndThroughFebruary() {
        PreferenceManager.setCurrentFirstDayOfMonth(15)

        val periods = periods(date(2025, Calendar.NOVEMBER, 15), dayEnd(2026, Calendar.MARCH, 14))

        assertEquals(listOf(
                "2025-11-15 00:00:00.000 2025-12-14 23:59:59.999",
                "2025-12-15 00:00:00.000 2026-01-14 23:59:59.999",
                "2026-01-15 00:00:00.000 2026-02-14 23:59:59.999",
                "2026-02-15 00:00:00.000 2026-03-14 23:59:59.999"
        ), periods)
    }

    @Test
    fun onTheFifteenthAYearStartingOnTheFirstOpensWithAShortRowToThe14thAndClosesOnTheLastDayOfTheSetting() {
        PreferenceManager.setCurrentFirstDayOfMonth(15)

        val periods = periods(date(2026, Calendar.JANUARY, 1), date(2026, Calendar.MARCH, 31))

        assertEquals(listOf(
                "2026-01-01 00:00:00.000 2026-01-14 23:59:59.999",
                "2026-01-15 00:00:00.000 2026-02-14 23:59:59.999",
                "2026-02-15 00:00:00.000 2026-03-14 23:59:59.999",
                "2026-03-15 00:00:00.000 2026-03-31 23:59:59.999"
        ), periods)
    }

    private fun periods(start: Date, end: Date): List<String> {
        val data = OverviewDataLoader(mContext, OverviewSetting(start, end, Group.MONTHLY,
                OverviewSetting.CashFlow.NET_INCOMES)).loadInBackground()!!
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH)
        return (0 until data.getPeriodCount()).map {
            val period = data.getPeriodMoney(it)
            format.format(period.getStartDate()) + " " + format.format(period.getEndDate())
        }
    }

    private fun dayEnd(year: Int, month: Int, day: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month, day, 23, 59, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        return calendar.time
    }

    private fun date(year: Int, month: Int, day: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month, day)
        return calendar.time
    }
}
