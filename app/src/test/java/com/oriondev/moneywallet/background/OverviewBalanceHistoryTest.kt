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
import android.view.View
import android.widget.FrameLayout

import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider

import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.model.OverviewSetting
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.adapter.pager.OverviewChartViewPagerAdapter
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue

@RunWith(RobolectricTestRunner::class)
class OverviewBalanceHistoryTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        PreferenceManager.initialize(mContext)
        mResolver = mContext.contentResolver
    }

    @Test
    fun aStartBalanceOfOneHundredWithFiftyInAndTwentyOutDrawsOneFiftyThenOneThirtyTwice() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, day(2025, Calendar.FEBRUARY, 15))

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        assertEquals(1, balance.dataSetCount)
        val hundredPlusFiftyThenMinusTwentyThenNothing = listOf(150f, 130f, 130f)
        assertEquals(hundredPlusFiftyThenMinusTwentyThenNothing, points(byLabel(balance, "EUR")))
    }

    @Test
    fun anIncomeOfThirtyBeforeTheStartDateMovesEveryPointUpByThirty() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, day(2025, Calendar.FEBRUARY, 15))
        insertTransaction(wallet, Contract.Direction.INCOME, 3000L, day(2024, Calendar.DECEMBER, 15))

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        val oneFiftyOneThirtyOneThirtyEachPlusThirty = listOf(180f, 160f, 160f)
        assertEquals(oneFiftyOneThirtyOneThirtyEachPlusThirty, points(byLabel(balance, "EUR")))
    }

    @Test
    fun anExpenseInACategoryHiddenFromReportsCountsSoTheLastPointEqualsTheDrawer() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, day(2025, Calendar.JANUARY, 15))
        val hidden = insertCategory("Hidden", Contract.Direction.EXPENSE, false)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, day(2025, Calendar.FEBRUARY, 15), hidden)

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        val points = points(byLabel(balance, "EUR"))
        val hundredPlusFiftyThenMinusHiddenTwenty = listOf(150f, 130f, 130f)
        assertEquals(hundredPlusFiftyThenMinusHiddenTwenty, points)
        assertEquals(drawerCents(wallet) / 100f, points.last(), 0f)
    }

    @Test
    fun anUnconfirmedRowARowLeftOutOfTheTotalADeletedRowAndARowAfterNowChangeNothing() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, midMonth(-2))
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, midMonth(-1))
        insertTransaction(wallet, Contract.Direction.EXPENSE, 700L, midMonth(-2), confirmed = false)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 800L, midMonth(-2), countInTotal = false)
        val deleted = insertTransaction(wallet, Contract.Direction.EXPENSE, 900L, midMonth(-2))
        assertEquals(1, mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, deleted), null, null))
        val lastSecondOfThisMonth = monthEnd(0)
        assertTrue("the row meant to be after now is not", lastSecondOfThisMonth.after(Date()))
        insertTransaction(wallet, Contract.Direction.EXPENSE, 1000L, lastSecondOfThisMonth)

        val setting = OverviewSetting(monthStart(-2), monthEnd(0), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES)
        val balance = load(setting).getBalanceData()!!

        val hundredPlusFiftyThenMinusTwentyThenNothing = listOf(150f, 130f, 130f)
        assertEquals(hundredPlusFiftyThenMinusTwentyThenNothing, points(byLabel(balance, "EUR")))
    }

    @Test
    fun netIncomesIncomesExpensesAndTheExpenseCategoryAllDrawTheSameBalance() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, day(2025, Calendar.JANUARY, 15))
        val food = insertCategory("Food", Contract.Direction.EXPENSE, true)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, day(2025, Calendar.FEBRUARY, 15), food)

        val hundredPlusFiftyThenMinusTwentyThenNothing = listOf(150f, 130f, 130f)
        for (cashFlow in OverviewSetting.CashFlow.values()) {
            val balance = load(firstQuarterOf2025(cashFlow)).getBalanceData()!!
            assertEquals(cashFlow.name, hundredPlusFiftyThenMinusTwentyThenNothing, points(byLabel(balance, "EUR")))
        }
        val category = OverviewSetting(day(2025, Calendar.JANUARY, 1), day(2025, Calendar.MARCH, 31), Group.MONTHLY, food)
        assertEquals("CATEGORY", hundredPlusFiftyThenMinusTwentyThenNothing,
                points(byLabel(load(category).getBalanceData()!!, "EUR")))
    }

    @Test
    fun theTotalDrawsOneLinePerCurrencyCountingTheArchivedWalletAndNotTheUncountedOne() {
        val euros = insertWallet("Euros", "EUR", 10000L)
        val dollars = insertWallet("Dollars", "USD", 20000L)
        val uncounted = insertWallet("Uncounted", "EUR", 100000L, countInTotal = false)
        val archived = insertWallet("Archived", "EUR", 5000L, archived = true)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(euros, Contract.Direction.INCOME, 1000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(dollars, Contract.Direction.EXPENSE, 500L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(uncounted, Contract.Direction.INCOME, 100L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(archived, Contract.Direction.EXPENSE, 200L, day(2025, Calendar.JANUARY, 15))

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        assertEquals(2, balance.dataSetCount)
        val labels = balance.dataSets.map { it.label }.toSet()
        assertEquals(setOf(mContext.getString(R.string.hint_balance_currency, "EUR"),
                mContext.getString(R.string.hint_balance_currency, "USD")), labels)
        val hundredPlusTenPlusArchivedFiftyMinusTwo = 158f
        assertEquals(List(3) { hundredPlusTenPlusArchivedFiftyMinusTwo }, points(byLabel(balance, "EUR")))
        val twoHundredMinusFive = 195f
        assertEquals(List(3) { twoHundredMinusFive }, points(byLabel(balance, "USD")))
    }

    @Test
    fun aTransferWithAFeeMovesTheTotalByMinusTheFeeAndEachWalletByItsOwnLegs() {
        val from = insertWallet("Checking", "EUR", 10000L)
        val to = insertWallet("Savings", "EUR", 5000L)
        insertTransfer(from, to, 3000L, 200L, day(2025, Calendar.FEBRUARY, 15))

        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val total = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!
        val hundredFiftyThenMinusTwoOfFee = listOf(150f, 148f, 148f)
        assertEquals(hundredFiftyThenMinusTwoOfFee, points(byLabel(total, "EUR")))

        PreferenceManager.setCurrentWallet(mContext, from)
        val sender = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!
        val hundredThenMinusThirtyMinusTwoOfFee = listOf(100f, 68f, 68f)
        assertEquals(hundredThenMinusThirtyMinusTwoOfFee, points(byLabel(sender, "EUR")))

        PreferenceManager.setCurrentWallet(mContext, to)
        val receiver = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!
        val fiftyThenPlusThirty = listOf(50f, 80f, 80f)
        assertEquals(fiftyThenPlusThirty, points(byLabel(receiver, "EUR")))
    }

    @Test
    fun aDollarWalletWithAStartBalanceAndNoRowDrawsOneFlatLineAtFortyTwo() {
        val wallet = insertWallet("Dollars", "USD", 4200L)
        PreferenceManager.setCurrentWallet(mContext, wallet)

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()

        assertNotNull("a wallet with no row drew no balance at all", balance)
        assertEquals(1, balance!!.dataSetCount)
        assertEquals(mContext.getString(R.string.hint_balance_currency, "USD"), balance.getDataSetByIndex(0).label)
        val startBalanceFortyTwoThreeTimes = listOf(42f, 42f, 42f)
        assertEquals(startBalanceFortyTwoThreeTimes, points(byLabel(balance, "USD")))
    }

    @Test
    fun aRangeFromTwoMonthsAgoToTwoMonthsAheadDrawsThreeOfFivePeriodsEndingAtTheDrawer() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, midMonth(-2))
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, midMonth(-1))
        insertTransaction(wallet, Contract.Direction.INCOME, 9900L, midMonth(1))

        val data = load(OverviewSetting(monthStart(-2), monthEnd(2), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES))

        val twoAgoOneAgoThisNextAndTheOneAfter = 5
        assertEquals(twoAgoOneAgoThisNextAndTheOneAfter, data.getPeriodCount())
        val points = points(byLabel(data.getBalanceData()!!, "EUR"))
        val twoAgoOneAgoAndThisMonth = 3
        assertEquals(twoAgoOneAgoAndThisMonth, points.size)
        val hundredPlusFiftyThenMinusTwentyThenNothing = listOf(150f, 130f, 130f)
        assertEquals(hundredPlusFiftyThenMinusTwentyThenNothing, points)
        assertEquals(drawerCents(wallet) / 100f, points.last(), 0f)
    }

    @Test
    fun aRangeWhollyInTheFutureHasNoBalanceData() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, midMonth(-1))

        val data = load(OverviewSetting(monthStart(1), monthEnd(2), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES))

        assertNull(data.getBalanceData())
    }

    @Test
    fun eachBalanceLineTakesThePaletteColorOneAheadOfItsPositionLikeTheNetLine() {
        val euros = insertWallet("Euros", "EUR", 10000L)
        val dollars = insertWallet("Dollars", "USD", 20000L)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(euros, Contract.Direction.INCOME, 1000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(dollars, Contract.Direction.INCOME, 1000L, day(2025, Calendar.JANUARY, 15))

        val data = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES))

        val paletteOneForPositionZeroPlusOne = Color.parseColor("#FF5722")
        val paletteTwoForPositionOnePlusOne = Color.parseColor("#FDD835")
        val colors = listOf(paletteOneForPositionZeroPlusOne, paletteTwoForPositionOnePlusOne)
        val balance = data.getBalanceData()!!
        val net = data.getLineData()!!.getDataSetByIndex(0)
        assertEquals(2, balance.dataSetCount)
        for (k in 0 until balance.dataSetCount) {
            val line = balance.getDataSetByIndex(k)
            assertEquals(colors[k], line.color)
            assertEquals(colors[k], line.getCircleColor(0))
            assertEquals(net.circleRadius, line.circleRadius, 0f)
            assertEquals(net.lineWidth, line.lineWidth, 0f)
        }
    }

    @Test
    fun anExpenseMovedToTheTrashDoesNotMoveTheBalance() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 5000L, day(2025, Calendar.JANUARY, 15))
        val trashed = insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, day(2025, Calendar.FEBRUARY, 15))
        assertEquals(1, DeletedLedger(mContext).flagTransactionDeleted(trashed))

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        val hundredPlusFiftyWithoutTheTrashedTwenty = listOf(150f, 150f, 150f)
        assertEquals(hundredPlusFiftyWithoutTheTrashedTwenty, points(byLabel(balance, "EUR")))
    }

    @Test
    fun aDeletedWalletCountedInTheTotalWhoseRowsAreStillThereDoesNotMoveTheTotal() {
        val euros = insertWallet("Euros", "EUR", 10000L)
        val closed = insertWallet("Closed", "EUR", 0L)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(euros, Contract.Direction.INCOME, 1000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(closed, Contract.Direction.INCOME, 5000L, day(2025, Calendar.JANUARY, 15))
        DeletedLedger(mContext).database().execSQL("UPDATE wallets SET deleted = 1 WHERE wallet_id = $closed")

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        val hundredPlusTenWithoutTheClosedFifty = listOf(110f, 110f, 110f)
        assertEquals(hundredPlusTenWithoutTheClosedFifty, points(byLabel(balance, "EUR")))
    }

    @Test
    fun aYenWalletStartingAtOneThousandWithNoRowDrawsOneThousandAtEachOfThreePastMonths() {
        val wallet = insertWallet("Yen", "JPY", 1000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)

        val setting = OverviewSetting(monthStart(-3), monthEnd(-1), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES)
        val balance = load(setting).getBalanceData()!!

        val oneThousandYenWithNoDecimalsThreeTimes = listOf(1000f, 1000f, 1000f)
        assertEquals(oneThousandYenWithNoDecimalsThreeTimes, points(byLabel(balance, "JPY")))
    }

    @Test
    fun aEuroWalletDrawsOneLineLabeledBalanceCommaEur() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        assertEquals(1, balance.dataSetCount)
        assertEquals("Balance, EUR", balance.getDataSetByIndex(0).label)
    }

    @Test
    fun theFourthPageDrawsTheAmountLabelsOfEveryLineTheLoaderBuiltWhileAmountsAreShown() {
        val euros = insertWallet("Euros", "EUR", 10000L)
        val dollars = insertWallet("Dollars", "USD", 20000L)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(euros, Contract.Direction.INCOME, 1000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(dollars, Contract.Direction.EXPENSE, 500L, day(2025, Calendar.FEBRUARY, 15))
        PreferenceManager.setHideAmountsEnabled(false)
        val adapter = OverviewChartViewPagerAdapter()
        adapter.setData(load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)))

        val page = adapter.instantiateItem(FrameLayout(ContextThemeWrapper(mContext, R.style.MoneyWalletAppTheme)), 3) as View
        val chart = page.findViewById<LineChart>(R.id.line_chart_view)

        assertNotNull("the fourth page carries no balance data", chart.data)
        assertEquals(2, chart.data.dataSetCount)
        assertTrue(chart.data.dataSets.all { it.isDrawValuesEnabled })
    }

    @Test
    fun aRowAtTheLastSecondOfAMonthAndOneAtTheFirstSecondOfTheNextEachLandInTheirOwnMonth() {
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 1000L, monthEnd(-3))
        insertTransaction(wallet, Contract.Direction.INCOME, 2000L, monthStart(-2))

        val setting = OverviewSetting(monthStart(-3), monthEnd(-1), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES)
        val balance = load(setting).getBalanceData()!!

        val hundredPlusTenThenPlusTwentyThenNothing = listOf(110f, 130f, 130f)
        assertEquals(hundredPlusTenThenPlusTwentyThenNothing, points(byLabel(balance, "EUR")))
    }

    @Test
    fun withMonthsStartingOnTheFifteenthARowAtTheLastSecondOfTheFourteenthAndOneAtTheFirstSecondOfTheFifteenthEachLandInTheirOwnMonth() {
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.INCOME, 1000L, at(-3, 14, 23, 59, 59))
        insertTransaction(wallet, Contract.Direction.INCOME, 2000L, at(-3, 15, 0, 0, 0))

        val setting = OverviewSetting(at(-4, 15, 0, 0, 0), at(-1, 14, 0, 0, 0), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES)
        val balance = load(setting).getBalanceData()!!

        val hundredPlusTenThenPlusTwentyThenNothing = listOf(110f, 130f, 130f)
        assertEquals(hundredPlusTenThenPlusTwentyThenNothing, points(byLabel(balance, "EUR")))
    }

    @Test
    fun anExpenseOfTwentyDatedOneHourAgoTodayDrawsEightyEqualToTheDrawer() {
        val oneHourAgo = Date(System.currentTimeMillis() - 60L * 60L * 1000L)
        assumeTrue("one hour ago is not today", DateUtils.isTheSameDay(oneHourAgo, Date()))
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, oneHourAgo)

        val setting = OverviewSetting(monthStart(0), monthEnd(0), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES)
        val points = points(byLabel(load(setting).getBalanceData()!!, "EUR"))

        val hundredMinusTwentyFromEarlierToday = listOf(80f)
        assertEquals(hundredMinusTwentyFromEarlierToday, points)
        assertEquals(drawerCents(wallet) / 100f, points.last(), 0f)
    }

    @Test
    fun anExpenseOfTwentyDatedOneHourFromNowTodayDrawsOneHundredEqualToTheDrawer() {
        val oneHourFromNow = Date(System.currentTimeMillis() + 60L * 60L * 1000L)
        assumeTrue("one hour from now is not today", DateUtils.isTheSameDay(oneHourFromNow, Date()))
        val wallet = insertWallet("Checking", "EUR", 10000L)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertTransaction(wallet, Contract.Direction.EXPENSE, 2000L, oneHourFromNow)

        val setting = OverviewSetting(monthStart(0), monthEnd(0), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES)
        val points = points(byLabel(load(setting).getBalanceData()!!, "EUR"))

        val hundredWithoutTheLaterTwenty = listOf(100f)
        assertEquals(hundredWithoutTheLaterTwenty, points)
        assertEquals(drawerCents(wallet) / 100f, points.last(), 0f)
    }

    @Test
    fun onTheTotalADollarIncomeInJanuaryAndAEuroIncomeInFebruaryEachLandInTheirOwnMonth() {
        val euros = insertWallet("Euros", "EUR", 10000L)
        val dollars = insertWallet("Dollars", "USD", 10000L)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(dollars, Contract.Direction.INCOME, 1000L, day(2025, Calendar.JANUARY, 15))
        insertTransaction(euros, Contract.Direction.INCOME, 1000L, day(2025, Calendar.FEBRUARY, 15))

        val balance = load(firstQuarterOf2025(OverviewSetting.CashFlow.NET_INCOMES)).getBalanceData()!!

        val hundredPlusTenFromJanuary = listOf(110f, 110f, 110f)
        assertEquals(hundredPlusTenFromJanuary, points(byLabel(balance, "USD")))
        val hundredThenPlusTenFromFebruary = listOf(100f, 110f, 110f)
        assertEquals(hundredThenPlusTenFromFebruary, points(byLabel(balance, "EUR")))
    }

    private fun byLabel(balance: LineData, currency: String): ILineDataSet {
        val label = mContext.getString(R.string.hint_balance_currency, currency)
        val dataSet = balance.getDataSetByLabel(label, false)
        assertNotNull("no data set is labeled " + label, dataSet)
        return dataSet!!
    }

    private fun points(dataSet: ILineDataSet): List<Float> {
        return (0 until dataSet.entryCount).map {
            assertEquals(it.toFloat(), dataSet.getEntryForIndex(it).x, 0f)
            dataSet.getEntryForIndex(it).y
        }
    }

    private fun drawerCents(walletId: Long): Long {
        mResolver.query(DataContentProvider.CONTENT_WALLETS,
                arrayOf(Contract.Wallet.START_MONEY, Contract.Wallet.TOTAL_MONEY),
                Contract.Wallet.ID + " = ?", arrayOf(walletId.toString()), null)!!.use {
            assertTrue(it.moveToFirst())
            return it.getLong(0) + it.getLong(1)
        }
    }

    private fun load(setting: OverviewSetting): OverviewData {
        return OverviewDataLoader(mContext, setting).loadInBackground()!!
    }

    private fun firstQuarterOf2025(cashFlow: OverviewSetting.CashFlow): OverviewSetting {
        return OverviewSetting(day(2025, Calendar.JANUARY, 1), day(2025, Calendar.MARCH, 31), Group.MONTHLY, cashFlow)
    }

    private fun day(year: Int, month: Int, dayOfMonth: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month, dayOfMonth, 12, 0, 0)
        return calendar.time
    }

    private fun monthCalendar(offset: Int): Calendar {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.add(Calendar.MONTH, offset)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar
    }

    private fun monthStart(offset: Int): Date {
        val calendar = monthCalendar(offset)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        return calendar.time
    }

    private fun midMonth(offset: Int): Date {
        val calendar = monthCalendar(offset)
        calendar.set(Calendar.DAY_OF_MONTH, 15)
        calendar.set(Calendar.HOUR_OF_DAY, 12)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        return calendar.time
    }

    private fun at(monthOffset: Int, dayOfMonth: Int, hour: Int, minute: Int, second: Int): Date {
        val calendar = monthCalendar(monthOffset)
        calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, second)
        return calendar.time
    }

    private fun monthEnd(offset: Int): Date {
        val calendar = monthCalendar(offset + 1)
        calendar.add(Calendar.DAY_OF_MONTH, -1)
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        return calendar.time
    }

    private fun insertWallet(name: String, currency: String, startMoney: Long, countInTotal: Boolean = true, archived: Boolean = false): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, startMoney)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, countInTotal)
        values.put(Contract.Wallet.ARCHIVED, archived)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String, direction: Int, showReport: Boolean): Long {
        val category = ContentValues()
        category.put(Contract.Category.NAME, name)
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, if (direction == Contract.Direction.INCOME)
            Contract.CategoryType.INCOME.value else Contract.CategoryType.EXPENSE.value)
        category.put(Contract.Category.SHOW_REPORT, showReport)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
    }

    private fun insertTransaction(walletId: Long, direction: Int, money: Long, date: Date,
                                  categoryId: Long = insertCategory(if (direction == Contract.Direction.INCOME) "Salary" else "Food", direction, true),
                                  confirmed: Boolean = true, countInTotal: Boolean = true): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(date))
        values.put(Contract.Transaction.DESCRIPTION, "Row")
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, walletId)
        values.put(Contract.Transaction.CONFIRMED, confirmed)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, countInTotal)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }

    private fun insertTransfer(fromWalletId: Long, toWalletId: Long, money: Long, fee: Long, date: Date) {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(DateUtils.getSQLDateTimeString(date))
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
