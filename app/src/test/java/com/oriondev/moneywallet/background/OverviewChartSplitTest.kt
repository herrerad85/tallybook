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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Color

import androidx.test.core.app.ApplicationProvider

import com.github.mikephil.charting.data.BarDataSet
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.model.OverviewSetting
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.Util
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.Date

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue

/**
 * The Overview bar chart, one stacked bar per currency per period: the expenses below zero and
 * the incomes above it. Every setting here is YEARLY over January 2026, so every row falls in
 * the one period it draws.
 */
@RunWith(RobolectricTestRunner::class)
class OverviewChartSplitTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
    }

    @Test
    fun aNetIncomesBarStacksTwoEurosOfExpensesUnderFiveEurosOfIncomesInTheThemeColors() {
        val wallet = insertWallet("Checking", "EUR")
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 500L)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 200L)

        val barData = load(OverviewSetting.CashFlow.NET_INCOMES).getBarData()!!

        assertEquals(1, barData.dataSetCount)
        val dataSet = barData.getDataSetByIndex(0) as BarDataSet
        assertEquals("EUR", dataSet.label)
        assertTrue("the bar is not stacked", dataSet.isStacked)
        assertEquals(1, dataSet.entryCount)
        assertArrayEquals(floatArrayOf(-2f, 5f), dataSet.getEntryForIndex(0).yVals, 0f)
        val theme = ThemeEngine.getTheme()
        val expenseColor = theme.getVisibleColor(PreferenceManager.getCurrentExpenseColor(),
                PreferenceManager.getDefaultColorExpense())
        val incomeColor = theme.getVisibleColor(PreferenceManager.getCurrentIncomeColor(),
                PreferenceManager.getDefaultColorIncome())
        assertNotEquals("the two halves share one color, so their order is not checked",
                expenseColor, incomeColor)
        assertEquals(listOf(expenseColor, incomeColor), dataSet.colors)
        assertEquals(listOf("Expenses", "Incomes"), dataSet.stackLabels.toList())
    }

    @Test
    fun anOnlyIncomesBarHasNoExpensesHalfAndAnOnlyExpensesBarHasNoIncomesHalf() {
        val wallet = insertWallet("Checking", "EUR")
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 500L)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 200L)

        val incomes = load(OverviewSetting.CashFlow.INCOMES).getBarData()!!.getDataSetByIndex(0)
        assertArrayEquals(floatArrayOf(0f, 5f), incomes.getEntryForIndex(0).yVals, 0f)
        val expenses = load(OverviewSetting.CashFlow.EXPENSES).getBarData()!!.getDataSetByIndex(0)
        assertArrayEquals(floatArrayOf(-2f, 0f), expenses.getEntryForIndex(0).yVals, 0f)
    }

    @Test
    fun theBarLeavesOutBothTransferLegsAndKeepsTheFeeWhileTheNetAndTheLineKeepTheLegs() {
        val wallet = insertWallet("Checking", "EUR")
        val other = insertWallet("Savings", "EUR")
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 500L)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 200L)
        insertTransfer(other, wallet, 300L, 0L)
        insertTransfer(wallet, other, 100L, 10L)

        val data = load(OverviewSetting.CashFlow.NET_INCOMES)

        val incomeOnly = 5f
        val expensePlusFeeTwoEurosAndTenCents = 2.1f
        assertArrayEquals(floatArrayOf(-expensePlusFeeTwoEurosAndTenCents, incomeOnly),
                data.getBarData()!!.getDataSetByIndex(0).getEntryForIndex(0).yVals, 0f)
        val incomeMinusExpenseMinusFeePlusLegInMinusLegOut = 500L - 200 - 10 + 300 - 100
        assertEquals(incomeMinusExpenseMinusFeePlusLegInMinusLegOut,
                data.getPeriodMoney(0).getNetIncomes().getMoney("EUR"))
        val lineNetFourEurosAndNinetyCents = 4.9f
        assertEquals(lineNetFourEurosAndNinetyCents,
                data.getLineData()!!.getDataSetByIndex(0).getEntryForIndex(0).y, 0f)
        assertEquals(lineNetFourEurosAndNinetyCents,
                data.getRadarData()!!.getDataSetByIndex(0).getEntryForIndex(0).y, 0f)
    }

    @Test
    fun anIncomeAndAnExpenseColorThatDoNotHoldUpOnTheThemeFallBackToTheDefaultColors() {
        val wallet = insertWallet("Checking", "EUR")
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 500L)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 200L)
        PreferenceManager.setCurrentIncomeColor(Color.WHITE)
        PreferenceManager.setCurrentExpenseColor(Color.WHITE)
        assertFalse("white holds up on the theme, so no fallback is checked",
                Util.holdsUpAnywhere(ThemeEngine.getTheme(), Color.WHITE))
        assertNotEquals("the two defaults are one color, so their order is not checked",
                PreferenceManager.getDefaultColorExpense(), PreferenceManager.getDefaultColorIncome())

        val dataSet = load(OverviewSetting.CashFlow.NET_INCOMES).getBarData()!!.getDataSetByIndex(0)

        assertEquals(listOf(PreferenceManager.getDefaultColorExpense(), PreferenceManager.getDefaultColorIncome()),
                dataSet.colors)
    }

    @Test
    fun twoCurrenciesDrawTwoStackedBarsInCurrencyOrderEachEightTenthsOverTwoWide() {
        insertTotalWallets()

        val barData = load(OverviewSetting.CashFlow.NET_INCOMES).getBarData()!!

        val halves = mapOf("EUR" to floatArrayOf(-2f, 5f), "USD" to floatArrayOf(-1f, 7f))
        val order = currencyOrder()
        assertEquals(2, barData.dataSetCount)
        for (at in 0 until order.size) {
            val dataSet = barData.getDataSetByIndex(at)
            assertEquals(order[at], dataSet.label)
            assertTrue(order[at] + " is not stacked", dataSet.isStacked)
            assertArrayEquals(halves.getValue(order[at]!!), dataSet.getEntryForIndex(0).yVals, 0f)
        }
        val barWidthEightTenthsOverTwo = 0.4f
        assertEquals(barWidthEightTenthsOverTwo, barData.barWidth, 0f)
    }

    @Test
    fun theLineAndRadarKeepThePaletteOneAheadOfTheCurrencyIndexAndTheLineKeepsTheNet() {
        insertTotalWallets()

        val data = load(OverviewSetting.CashFlow.NET_INCOMES)

        val paletteOneForCurrencyZeroPlusOne = Color.parseColor("#FF5722")
        val paletteTwoForCurrencyOnePlusOne = Color.parseColor("#FDD835")
        val colors = listOf(paletteOneForCurrencyZeroPlusOne, paletteTwoForCurrencyOnePlusOne)
        val nets = mapOf("EUR" to 5f - 2f, "USD" to 7f - 1f)
        val order = currencyOrder()
        val lineData = data.getLineData()!!
        val radarData = data.getRadarData()!!
        for (at in 0 until order.size) {
            val line = lineData.getDataSetByIndex(at)
            assertEquals(order[at], line.label)
            assertEquals(colors[at], line.color)
            assertEquals(colors[at], line.getCircleColor(0))
            assertEquals(nets.getValue(order[at]!!), line.getEntryForIndex(0).y, 0f)
            val radar = radarData.getDataSetByIndex(at)
            assertEquals(order[at], radar.label)
            assertEquals(colors[at], radar.color)
            assertEquals(colors[at], radar.fillColor)
        }
    }

    @Test
    fun aCategoryBarOfHouseholdHasNoIncomesHalfAndItsReportedLinesAsTheExpensesHalf() {
        PreferenceManager.initialize(mContext)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        SplitLedger.build(mContext)

        val barData = OverviewDataLoader(mContext, OverviewSetting(start(), end(), Group.YEARLY,
                SplitLedger.HOUSEHOLD)).loadInBackground()!!.getBarData()!!

        val euros = barData.getDataSetByLabel("EUR", false)!!
        val householdLinesWithoutTheHiddenPart = 20f + 20f + (50f - 12f) + 10f + 15f + 22f
        assertArrayEquals(floatArrayOf(-householdLinesWithoutTheHiddenPart, 0f),
                euros.getEntryForIndex(0).yVals, 0f)
    }

    @Test
    fun aCategoryBarOfTransferStacksTheLegOutUnderTheLegInAndLeavesOutTheFee() {
        val wallet = insertWallet("Checking", "EUR")
        val other = insertWallet("Savings", "EUR")
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransfer(other, wallet, 300L, 0L)
        insertTransfer(wallet, other, 100L, 10L)

        val data = OverviewDataLoader(mContext, OverviewSetting(start(), end(), Group.YEARLY,
                transferCategoryId())).loadInBackground()!!

        val legOutOneEuro = 1f
        val legInThreeEuros = 3f
        assertArrayEquals(floatArrayOf(-legOutOneEuro, legInThreeEuros),
                data.getBarData()!!.getDataSetByIndex(0).getEntryForIndex(0).yVals, 0f)
        assertEquals(300L - 100, data.getPeriodMoney(0).getNetIncomes().getMoney("EUR"))
    }

    private fun transferCategoryId(): Long {
        mResolver.query(DataContentProvider.CONTENT_CATEGORIES, arrayOf(Contract.Category.ID),
                Contract.Category.TAG + " = ?", arrayOf(Contract.CategoryTag.TRANSFER), null)!!.use {
            assertTrue(it.moveToFirst())
            return it.getLong(0)
        }
    }

    private fun load(cashFlow: OverviewSetting.CashFlow): OverviewData {
        return OverviewDataLoader(mContext, OverviewSetting(start(), end(), Group.YEARLY, cashFlow))
                .loadInBackground()!!
    }

    private fun insertTotalWallets() {
        val euros = insertWallet("Euros", "EUR")
        val dollars = insertWallet("Dollars", "USD")
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(euros, Contract.Direction.INCOME, 500L)
        insertTransaction(euros, Contract.Direction.EXPENSE, 200L)
        insertTransaction(dollars, Contract.Direction.INCOME, 700L)
        insertTransaction(dollars, Contract.Direction.EXPENSE, 100L)
    }

    private fun currencyOrder(): List<String?> {
        val money = Money()
        money.addMoney("EUR", 1L)
        money.addMoney("USD", 1L)
        return money.currencies.toList()
    }

    private fun start(): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 1, 0, 0, 0)
        return calendar.time
    }

    private fun end(): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 31, 23, 59, 59)
        return calendar.time
    }

    private fun midMonth(): String {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 15, 12, 0, 0)
        return DateUtils.getSQLDateTimeString(calendar.time)
    }

    private fun insertWallet(name: String, currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertTransaction(walletId: Long, direction: Int, money: Long) {
        val category = ContentValues()
        category.put(Contract.Category.NAME, if (direction == Contract.Direction.INCOME) "Salary" else "Food")
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, if (direction == Contract.Direction.INCOME)
            Contract.CategoryType.INCOME.value else Contract.CategoryType.EXPENSE.value)
        category.put(Contract.Category.SHOW_REPORT, true)
        val categoryId = ContentUris.parseId(
                mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, midMonth())
        values.put(Contract.Transaction.DESCRIPTION, "Row")
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, walletId)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
    }

    private fun insertTransfer(fromWalletId: Long, toWalletId: Long, money: Long, fee: Long) {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(midMonth())
                .fromWalletId(fromWalletId)
                .toWalletId(toWalletId)
                .taxWalletId(fromWalletId)
                .fromMoney(money)
                .toMoney(money)
                .taxMoney(fee)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)
    }
}
