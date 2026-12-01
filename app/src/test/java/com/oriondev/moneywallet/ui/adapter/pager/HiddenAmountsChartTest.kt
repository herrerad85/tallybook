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
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.model.PeriodDetailSummaryData
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class HiddenAmountsChartTest {

    private fun themed(): Context {
        return ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme)
    }

    private fun periods(): MutableList<PeriodMoney> {
        return mutableListOf(PeriodMoney(Date(), Date()))
    }

    private fun barData(): BarData {
        return BarData(BarDataSet(mutableListOf(BarEntry(0f, 1f)), "first"),
                BarDataSet(mutableListOf(BarEntry(0f, 2f)), "second"))
    }

    private fun overviewPage(position: Int): View {
        val adapter = OverviewChartViewPagerAdapter()
        adapter.setData(OverviewData(barData(),
                LineData(LineDataSet(mutableListOf(Entry(0f, 1f)), "line")),
                RadarData(RadarDataSet(mutableListOf(RadarEntry(1f), RadarEntry(2f), RadarEntry(3f)), "radar")),
                periods()))
        return adapter.instantiateItem(FrameLayout(themed()), position) as View
    }

    private fun summaryPage(): View {
        val adapter = BarChartViewPagerAdapter()
        adapter.setData(PeriodDetailSummaryData(Money(), mutableListOf(barData()),
                mutableListOf<CurrencyUnit?>(CurrencyUnit("USD", "US Dollar", "$", 2)), periods()))
        return adapter.instantiateItem(FrameLayout(themed()), 0) as View
    }

    private fun labels(page: View): List<String> {
        val labels: MutableList<String> = ArrayList()
        val bar = page.findViewById<BarChart>(R.id.bar_chart_view)
        if (bar != null) {
            labels.add("bar axis " + bar.axisLeft.isDrawLabelsEnabled)
            labels.add("bar values " + bar.data.dataSets.all { it.isDrawValuesEnabled })
        }
        val line = page.findViewById<LineChart>(R.id.line_chart_view)
        if (line != null) {
            labels.add("line axis " + line.axisLeft.isDrawLabelsEnabled)
            labels.add("line values " + line.data.dataSets.all { it.isDrawValuesEnabled })
        }
        val radar = page.findViewById<RadarChart>(R.id.radar_chart_view)
        if (radar != null) {
            labels.add("radar axis " + radar.yAxis.isDrawLabelsEnabled)
            labels.add("radar values " + radar.data.dataSets.all { it.isDrawValuesEnabled })
        }
        return labels
    }

    @Test
    fun theOverviewChartsDrawNoAmountLabelsWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)
        assertEquals(listOf("bar axis false", "bar values false"), labels(overviewPage(0)))
        assertEquals(listOf("line axis false", "line values false"), labels(overviewPage(1)))
        assertEquals(listOf("radar axis false", "radar values false"), labels(overviewPage(2)))
    }

    @Test
    fun theOverviewChartsDrawTheirAmountLabelsWhileAmountsAreShown() {
        assertEquals(listOf("bar axis true", "bar values true"), labels(overviewPage(0)))
        assertEquals(listOf("line axis true", "line values true"), labels(overviewPage(1)))
        assertEquals(listOf("radar axis true", "radar values true"), labels(overviewPage(2)))
    }

    @Test
    fun theSummaryChartDrawsNoAmountLabelsWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)
        assertEquals(listOf("bar axis false", "bar values false"), labels(summaryPage()))
    }

    @Test
    fun theSummaryChartDrawsItsAmountLabelsWhileAmountsAreShown() {
        assertEquals(listOf("bar axis true", "bar values true"), labels(summaryPage()))
    }
}
