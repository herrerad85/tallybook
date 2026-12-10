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

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.view.View
import android.widget.FrameLayout

import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider

import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.utils.ColorTemplate
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.OverviewDataLoader
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.model.OverviewSetting
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.util.Calendar
import java.util.Date
import java.util.Locale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * The value labels and the legend of the Overview bar page over stacked bars. A half with
 * nothing in it draws no label, and every other label reads as the chart's own default would
 * print it.
 */
@RunWith(RobolectricTestRunner::class)
class OverviewStackedBarLabelTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val PERSIAN_ZERO = 0x06F0
        private const val PERSIAN_NINE = 0x06F9
    }

    private val mNoExpenses = BarEntry(0f, floatArrayOf(-0f, 500f))
    private val mNoIncomes = BarEntry(1f, floatArrayOf(-200f, 0f))

    private fun themed(): Context {
        return ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                R.style.MoneyWalletAppTheme)
    }

    private fun periods(count: Int): MutableList<PeriodMoney> {
        val periods: MutableList<PeriodMoney> = ArrayList()
        for (at in 0 until count) {
            periods.add(PeriodMoney(Date(), Date()))
        }
        return periods
    }

    private fun barPage(barData: BarData, count: Int): BarChart {
        val adapter = OverviewChartViewPagerAdapter()
        adapter.setData(OverviewData(barData, null, null, periods(count)))
        val page = adapter.instantiateItem(FrameLayout(themed()), 0) as View
        val chart = page.findViewById<BarChart>(R.id.bar_chart_view)
        assertNotNull("the page carries no bar chart", chart)
        return chart
    }

    private fun stackedPage(): BarChart {
        val dataSet = BarDataSet(mutableListOf(mNoExpenses, mNoIncomes), "EUR")
        dataSet.stackLabels = arrayOf("Expenses", "Incomes")
        return barPage(BarData(dataSet), 2)
    }

    private fun plainReferenceLabel(value: Float): String {
        val reference = barPage(BarData(BarDataSet(mutableListOf(BarEntry(0f, -200f),
                BarEntry(1f, 500f)), "EUR")), 2)
        return reference.defaultValueFormatter.getBarLabel(BarEntry(0f, value))
    }

    @Test
    fun aZeroHalfDrawsNoLabelAndAnyOtherHalfReadsAsThePlainBarOverTheSameRange() {
        val formatter = stackedPage().data.getDataSetByIndex(0).valueFormatter

        assertEquals("", formatter.getBarStackedLabel(-0f, mNoExpenses))
        assertEquals("", formatter.getBarStackedLabel(0f, mNoIncomes))
        val fiveHundredOverARangeOfSevenHundredHasNoDecimals = "500"
        assertEquals(fiveHundredOverARangeOfSevenHundredHasNoDecimals, plainReferenceLabel(500f))
        assertEquals(plainReferenceLabel(500f), formatter.getBarStackedLabel(500f, mNoExpenses))
        assertEquals(plainReferenceLabel(-200f), formatter.getBarStackedLabel(-200f, mNoIncomes))
    }

    @Test
    fun aHalfThatReadsAsZeroOverTheRangeDrawsNoLabelAndAHalfThatRoundsUpStillDoes() {
        val formatter = stackedPage().data.getDataSetByIndex(0).valueFormatter

        assertEquals("", formatter.getBarStackedLabel(-0.3f, mNoExpenses))
        assertEquals("", formatter.getBarStackedLabel(0.3f, mNoIncomes))
        val sixTenthsOverARangeOfSevenHundredRoundsToOne = "1"
        assertEquals(sixTenthsOverARangeOfSevenHundredRoundsToOne, plainReferenceLabel(0.6f))
        assertEquals(plainReferenceLabel(0.6f), formatter.getBarStackedLabel(0.6f, mNoIncomes))
    }

    @Test
    fun everyCurrencyDrawsNoLabelOnItsEmptyHalf() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val context: Context = ApplicationProvider.getApplicationContext()
        val euros = insertWallet(context, "Euros", "EUR")
        val dollars = insertWallet(context, "Dollars", "USD")
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(context, euros, Contract.Direction.INCOME, 500L)
        insertTransaction(context, dollars, Contract.Direction.INCOME, 700L)

        val barData = barPageOf(context).data

        assertEquals(2, barData.dataSetCount)
        for (at in 0 until barData.dataSetCount) {
            val dataSet = barData.getDataSetByIndex(at)
            val entry = dataSet.getEntryForIndex(0)
            assertEquals(dataSet.label + " has an expenses half", 0f, entry.yVals[0], 0f)
            assertEquals(dataSet.label + " labels its empty half", "",
                    dataSet.valueFormatter.getBarStackedLabel(entry.yVals[0], entry))
        }
    }

    @Test
    @Config(qualifiers = "fa-rIR")
    fun aStackedHalfIsWrittenInPersianDigitsAndAZeroHalfStaysBlank() {
        assertEquals("the qualifier did not reach the default locale, so nothing below is a check",
                "fa", Locale.getDefault().language)
        val formatter = stackedPage().data.getDataSetByIndex(0).valueFormatter

        val label = formatter.getBarStackedLabel(500f, mNoExpenses)
        assertEquals("five hundred is three digits", 3, label.length)
        for (character in label) {
            assertTrue(label + " carries " + character + " from outside the Persian set",
                    character.code >= PERSIAN_ZERO && character.code <= PERSIAN_NINE)
        }
        assertEquals("", formatter.getBarStackedLabel(-0f, mNoExpenses))
        assertEquals("", formatter.getBarStackedLabel(-0.3f, mNoExpenses))
    }

    @Test
    fun theLegendNamesEachHalfThenEachCurrencyWithNoColorBox() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val context: Context = ApplicationProvider.getApplicationContext()
        val euros = insertWallet(context, "Euros", "EUR")
        val dollars = insertWallet(context, "Dollars", "USD")
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(context, euros, Contract.Direction.INCOME, 500L)
        insertTransaction(context, euros, Contract.Direction.EXPENSE, 200L)
        insertTransaction(context, dollars, Contract.Direction.INCOME, 700L)
        insertTransaction(context, dollars, Contract.Direction.EXPENSE, 100L)
        val legend = barPageOf(context).legend
        val entries = legend.entries

        assertTrue("the legend does not wrap, so a third currency runs off the edge",
                legend.isWordWrapEnabled)
        assertEquals(listOf("Expenses", "Incomes", "EUR", "Expenses", "Incomes", "USD"),
                entries.map { it.label })
        for (at in listOf(2, 5)) {
            assertEquals(entries[at].label + " carries a form", Legend.LegendForm.NONE, entries[at].form)
            assertEquals(entries[at].label + " carries a color", ColorTemplate.COLOR_NONE, entries[at].formColor)
        }
    }

    @Test
    fun aStackedBarDrawsNoAxisLabelsAndNoValuesWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)
        val chart = stackedPage()

        assertFalse("the value axis still draws its labels", chart.axisLeft.isDrawLabelsEnabled)
        assertFalse("a stacked set still draws its values",
                chart.data.dataSets.any { it.isDrawValuesEnabled })
    }

    @Test
    fun aPlainBarReadsAsBeforeMinusFortyAndThreeHundredFiftyWithNoDecimals() {
        val minusForty = BarEntry(0f, -40f)
        val threeHundredFifty = BarEntry(1f, 350f)
        val chart = barPage(BarData(BarDataSet(mutableListOf(minusForty, threeHundredFifty), "EUR")), 2)
        val formatter = chart.data.getDataSetByIndex(0).valueFormatter

        assertEquals("-40", formatter.getBarLabel(minusForty))
        assertEquals("350", formatter.getBarLabel(threeHundredFifty))
    }

    private fun barPageOf(context: Context): BarChart {
        val data = OverviewDataLoader(context, OverviewSetting(at(1, 0), at(31, 23), Group.YEARLY,
                OverviewSetting.CashFlow.NET_INCOMES)).loadInBackground()!!
        val adapter = OverviewChartViewPagerAdapter()
        adapter.setData(data)
        val page = adapter.instantiateItem(FrameLayout(themed()), 0) as View
        return page.findViewById<BarChart>(R.id.bar_chart_view)
    }

    private fun at(day: Int, hour: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, day, hour, 0, 0)
        return calendar.time
    }

    private fun insertWallet(context: Context, name: String, currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(context.contentResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertTransaction(context: Context, walletId: Long, direction: Int, money: Long) {
        val category = ContentValues()
        category.put(Contract.Category.NAME, if (direction == Contract.Direction.INCOME) "Salary" else "Food")
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, if (direction == Contract.Direction.INCOME)
            Contract.CategoryType.INCOME.value else Contract.CategoryType.EXPENSE.value)
        category.put(Contract.Category.SHOW_REPORT, true)
        val categoryId = ContentUris.parseId(
                context.contentResolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(at(15, 12)))
        values.put(Contract.Transaction.DESCRIPTION, "Row")
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, walletId)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        context.contentResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
    }
}
