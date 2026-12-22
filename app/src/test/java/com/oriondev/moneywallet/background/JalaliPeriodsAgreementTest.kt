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
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.DateRangeHeader
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class JalaliPeriodsAgreementTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mContext)
        TestDatabases.useFreshDatabase(mContext)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
    }

    @Test
    fun theHeaderTheOverviewRowTheReportBarAndTheCompareColumnOfOneJalaliMonthHaveTheSameEnds() = JalaliInTehran.run {
        assertSameMonth(1, "2025-03-05 12:00:00", "2025-02-19 00:00:00.000 2025-03-20 23:59:59.999")
        assertSameMonth(1, "2026-04-05 12:00:00", "2026-03-21 00:00:00.000 2026-04-20 23:59:59.999")
        assertSameMonth(15, "2026-03-21 12:00:00", "2026-03-06 00:00:00.000 2026-04-03 23:59:59.999")
        assertSameMonth(28, "2026-03-21 12:00:00", "2026-03-19 00:00:00.000 2026-04-16 23:59:59.999")
        assertSameMonth(1, "2022-04-05 12:00:00", "2022-03-21 00:00:00.000 2022-04-20 23:59:59.999")
        assertSameMonth(2, "2022-04-05 12:00:00", "2022-03-22 01:00:00.000 2022-04-21 23:59:59.999")
        assertSameMonth(1, "2022-09-21 23:30:00", "2022-08-23 00:00:00.000 2022-09-22 23:59:59.999")
    }

    @Test
    fun theHeaderTheOverviewRowAndTheReportBarOfOneJalaliYearHaveTheSameEnds() = JalaliInTehran.run {
        val year1403 = "2024-03-20 00:00:00.000 2025-03-20 23:59:59.999"
        val date = at("2025-01-01 12:00:00")
        val header = DateRangeHeader(Group.YEARLY, null, null, date)
        assertEquals(year1403, text(header.startDate, header.endDate))
        assertEquals(year1403, overviewRow(Group.YEARLY, date))
        assertEquals(year1403, reportBar(PeriodDetailSummaryLoader.GROUP_BY_YEAR, date))
    }

    private fun assertSameMonth(firstDayOfMonth: Int, sqlDateTime: String, expected: String) {
        PreferenceManager.setCurrentFirstDayOfMonth(firstDayOfMonth)
        val date = at(sqlDateTime)
        val header = DateRangeHeader(Group.MONTHLY, null, null, date)
        assertEquals("header", expected, text(header.startDate, header.endDate))
        assertEquals("overview", expected, overviewRow(Group.MONTHLY, date))
        assertEquals("report", expected, reportBar(PeriodDetailSummaryLoader.GROUP_BY_MONTH, date))
        assertEquals("compare", expected, compareColumn(date))
    }

    private fun overviewRow(group: Group, date: Date): String {
        val data = OverviewDataLoader(mContext, OverviewSetting(yearsLater(date, -2), yearsLater(date, 2), group,
                OverviewSetting.CashFlow.NET_INCOMES)).loadInBackground()!!
        return textOfTheOneWith(date, (0 until data.getPeriodCount()).map { data.getPeriodMoney(it) })
    }

    private fun reportBar(groupType: Int, date: Date): String {
        val data = PeriodDetailSummaryLoader(mContext, yearsLater(date, -2), yearsLater(date, 2), groupType)
                .loadInBackground()!!
        return textOfTheOneWith(date, (0 until data.getPeriodCount()).map { data.getPeriodMoney(it) })
    }

    private fun compareColumn(date: Date): String {
        val months = FixedClock.at(DateUtils.addDays(DateUtils.getCalendar(date), 60)) {
            CompareMonthsLoader(mContext, 0, 4, false).loadInBackground()!!.months
        }
        val month = months.single { it.start.time <= date.time && date.time <= it.end.time }
        return text(month.start, month.end)
    }

    private fun textOfTheOneWith(date: Date, periods: List<PeriodMoney>): String {
        val period = periods.single { it.getStartDate()!!.time <= date.time && date.time <= it.getEndDate()!!.time }
        return text(period.getStartDate()!!, period.getEndDate()!!)
    }

    private fun yearsLater(date: Date, years: Int): Date {
        return DateUtils.addMonths(DateUtils.getCalendar(date), 12 * years)
    }

    private fun at(sqlDateTime: String): Date {
        return DateUtils.getDateFromSQLDateTimeString(sqlDateTime)
    }

    private fun text(start: Date, end: Date): String {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH)
        return format.format(start) + " " + format.format(end)
    }
}
