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

package com.oriondev.moneywallet.ui.adapter.pager

import android.content.Context
import android.view.View
import android.widget.FrameLayout

import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider

import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.RadarChart
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.RadarData
import com.github.mikephil.charting.data.RadarDataSet
import com.github.mikephil.charting.data.RadarEntry
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class OverviewBalancePageTest {

    private val mBarData = BarData(BarDataSet(mutableListOf(BarEntry(0f, 1f)), "bar"))
    private val mLineData = LineData(LineDataSet(mutableListOf(Entry(0f, 1f)), "line"))
    private val mRadarData = RadarData(RadarDataSet(mutableListOf(RadarEntry(1f), RadarEntry(2f), RadarEntry(3f)), "radar"))

    private fun themed(): Context {
        return ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme)
    }

    private fun periods(count: Int): MutableList<PeriodMoney> {
        return MutableList(count) { PeriodMoney(Date(), Date()) }
    }

    private fun balanceData(count: Int): LineData {
        return LineData(LineDataSet(MutableList(count) { Entry(it.toFloat(), 100f) }, "Balance, EUR"))
    }

    private fun page(adapter: OverviewChartViewPagerAdapter, position: Int): View {
        return adapter.instantiateItem(FrameLayout(themed()), position) as View
    }

    private fun adapter(balanceData: LineData?, periodCount: Int): OverviewChartViewPagerAdapter {
        val adapter = OverviewChartViewPagerAdapter()
        adapter.setData(OverviewData(mBarData, mLineData, mRadarData, periods(periodCount), balanceData))
        return adapter
    }

    @Test
    fun theFourthPageIsALineChartOfTheBalanceDataAndNotOfTheNetLine() {
        val balance = balanceData(1)
        val adapter = adapter(balance, 1)

        assertEquals(4, adapter.count)
        val chart = page(adapter, 3).findViewById<LineChart>(R.id.line_chart_view)
        assertNotNull("the fourth page carries no line chart", chart)
        assertSame(balance, chart.data)
        assertNotSame(mLineData, chart.data)
    }

    @Test
    fun theBalancePageDrawsNoAmountLabelsWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)

        val chart = page(adapter(balanceData(1), 1), 3).findViewById<LineChart>(R.id.line_chart_view)

        assertFalse(chart.axisLeft.isDrawLabelsEnabled)
        assertTrue(chart.data.dataSets.none { it.isDrawValuesEnabled })
    }

    @Test
    fun theBalancePageDrawsItsAmountLabelsWhileAmountsAreShown() {
        PreferenceManager.setHideAmountsEnabled(false)

        val chart = page(adapter(balanceData(1), 1), 3).findViewById<LineChart>(R.id.line_chart_view)

        assertTrue(chart.axisLeft.isDrawLabelsEnabled)
        assertTrue(chart.data.dataSets.all { it.isDrawValuesEnabled })
    }

    @Test
    fun theBalanceAxisSpansEveryPeriodWhenTheLineStopsShortOfTheLast() {
        val fivePeriods = 5
        val threeStartedPeriods = 3

        val chart = page(adapter(balanceData(threeStartedPeriods), fivePeriods), 3).findViewById<LineChart>(R.id.line_chart_view)

        val halfAPeriodBeforeTheFirst = -0.5f
        val fiveMinusHalf = 4.5f
        assertEquals(halfAPeriodBeforeTheFirst, chart.xAxis.axisMinimum, 0f)
        assertEquals(fiveMinusHalf, chart.xAxis.axisMaximum, 0f)
    }

    @Test
    fun theFirstThreePagesStillShowTheBarTheNetLineAndTheRadarData() {
        val adapter = adapter(balanceData(1), 1)

        assertSame(mBarData, page(adapter, 0).findViewById<BarChart>(R.id.bar_chart_view).data)
        assertSame(mLineData, page(adapter, 1).findViewById<LineChart>(R.id.line_chart_view).data)
        assertSame(mRadarData, page(adapter, 2).findViewById<RadarChart>(R.id.radar_chart_view).data)
    }

    @Test
    fun aMissingBalanceLeavesTheFourthPageChartEmpty() {
        val chart = page(adapter(null, 1), 3).findViewById<LineChart>(R.id.line_chart_view)

        assertNotNull("the fourth page carries no line chart", chart)
        assertNull(chart.data)
    }
}
