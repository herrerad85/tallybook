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

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.CategoryMoney
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.PeriodDetailFlowData
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.Date

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class PeriodDetailFlowLoaderTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver

    private var mEuros = 0L
    private var mDollars = 0L
    private var mOutside = 0L
    private var mHome = 0L
    private var mRent = 0L
    private var mPower = 0L
    private var mFood = 0L
    private var mSalary = 0L

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
        mEuros = insertWallet("Euros", "EUR", true)
        mDollars = insertWallet("Dollars", "USD", true)
        mOutside = insertWallet("Outside", "EUR", false)
        mHome = insertCategory("Home", null, Contract.CategoryType.EXPENSE, true)
        mRent = insertCategory("Rent", mHome, Contract.CategoryType.EXPENSE, true)
        mPower = insertCategory("Power", mHome, Contract.CategoryType.EXPENSE, true)
        mFood = insertCategory("Food", null, Contract.CategoryType.EXPENSE, true)
        mSalary = insertCategory("Salary", null, Contract.CategoryType.INCOME, true)
        val hidden = insertCategory("Hidden", null, Contract.CategoryType.EXPENSE, false)
        insertRow(mEuros, mRent, Contract.Direction.EXPENSE, 1000L, midJanuary(), true, true)
        insertRow(mEuros, mPower, Contract.Direction.EXPENSE, 300L, midJanuary(), true, true)
        insertRow(mEuros, mPower, Contract.Direction.EXPENSE, 200L, midJanuary(), true, true)
        insertRow(mEuros, mHome, Contract.Direction.EXPENSE, 150L, midJanuary(), true, true)
        insertRow(mEuros, mFood, Contract.Direction.EXPENSE, 400L, midJanuary(), true, true)
        insertRow(mEuros, mSalary, Contract.Direction.INCOME, 2000L, midJanuary(), true, true)
        insertRow(mDollars, mRent, Contract.Direction.EXPENSE, 700L, midJanuary(), true, true)
        insertRow(mEuros, mFood, Contract.Direction.EXPENSE, 50L, midJanuary(), false, true)
        insertRow(mEuros, mFood, Contract.Direction.EXPENSE, 60L, midJanuary(), true, false)
        insertRow(mEuros, hidden, Contract.Direction.EXPENSE, 70L, midJanuary(), true, true)
        insertRow(mEuros, mFood, Contract.Direction.EXPENSE, 80L, dayAfterNow(), true, true)
        insertRow(mOutside, mFood, Contract.Direction.EXPENSE, 500L, midJanuary(), true, true)
        insertTransfer(mEuros, mDollars, 90L)
    }

    @Test
    fun oneWalletRollsItsConfirmedCountedReportedPastExpensesUpToTheParentWithItsOwnMoneyLeadingTheChildren() {
        PreferenceManager.setCurrentWallet(mContext, mEuros)

        val data = load(false)

        val homeRentThousandPlusPowerThreeHundredPlusTwoHundredPlusOwnHundredFifty = 1000L + 300 + 200 + 150
        val foodFourHundredOnly = 400L
        assertEquals(listOf(
                row(mHome, "Home", "EUR" to homeRentThousandPlusPowerThreeHundredPlusTwoHundredPlusOwnHundredFifty,
                        children = listOf(
                                row(mHome, "Home", "EUR" to 150L),
                                row(mPower, "Power", "EUR" to 300L + 200),
                                row(mRent, "Rent", "EUR" to 1000L))),
                row(mFood, "Food", "EUR" to foodFourHundredOnly)
        ), rows(data))
        assertEquals(mapOf("EUR" to homeRentThousandPlusPowerThreeHundredPlusTwoHundredPlusOwnHundredFifty + foodFourHundredOnly),
                currencies(data.getTotalMoney()))
        assertEquals(listOf(listOf("Home" to homeRentThousandPlusPowerThreeHundredPlusTwoHundredPlusOwnHundredFifty,
                "Food" to foodFourHundredOnly)), pies(data))
    }

    @Test
    fun theTotalViewAddsEveryCountedWalletKeepsEachCurrencyApartAndLeavesOutTheWalletNotCounted() {
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)

        val data = load(false)

        val homeEurosThousandPlusThreeHundredPlusTwoHundredPlusHundredFifty = 1000L + 300 + 200 + 150
        val homeDollarsRentSevenHundred = 700L
        assertEquals(listOf(
                row(mHome, "Home", "EUR" to homeEurosThousandPlusThreeHundredPlusTwoHundredPlusHundredFifty,
                        "USD" to homeDollarsRentSevenHundred,
                        children = listOf(
                                row(mHome, "Home", "EUR" to 150L),
                                row(mPower, "Power", "EUR" to 300L + 200),
                                row(mRent, "Rent", "EUR" to 1000L, "USD" to 700L))),
                row(mFood, "Food", "EUR" to 400L)
        ), rows(data))
        assertEquals(mapOf("EUR" to homeEurosThousandPlusThreeHundredPlusTwoHundredPlusHundredFifty + 400L,
                "USD" to homeDollarsRentSevenHundred), currencies(data.getTotalMoney()))
        assertEquals(setOf(listOf("Home" to homeEurosThousandPlusThreeHundredPlusTwoHundredPlusHundredFifty, "Food" to 400L),
                listOf("Home" to homeDollarsRentSevenHundred)), pies(data).toSet())
    }

    @Test
    fun theWalletLeftOutOfTheTotalStillShowsItsOwnRowsWhenItIsTheCurrentWallet() {
        PreferenceManager.setCurrentWallet(mContext, mOutside)

        assertEquals(listOf(row(mFood, "Food", "EUR" to 500L)), rows(load(false)))
    }

    @Test
    fun theIncomesTabShowsOnlyIncomesAndNeitherLegOfTheTransfer() {
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)

        val data = load(true)

        assertEquals(listOf(row(mSalary, "Salary", "EUR" to 2000L)), rows(data))
        assertEquals(mapOf("EUR" to 2000L), currencies(data.getTotalMoney()))
    }

    private fun load(incomes: Boolean): PeriodDetailFlowData {
        return PeriodDetailFlowLoader(mContext, rangeStart(), rangeEnd(), incomes).loadInBackground()!!
    }

    private fun row(id: Long, name: String, vararg money: Pair<String, Long>, children: List<String> = emptyList()): String {
        return id.toString() + " " + name + " " + money.toMap().toSortedMap() + " " + children
    }

    private fun rows(data: PeriodDetailFlowData): List<String> {
        return (0 until data.getCategoryCount()).map { render(data.getCategory(it)) }
    }

    private fun render(category: CategoryMoney): String {
        return category.getId().toString() + " " + category.getName() + " " +
                currencies(category.getMoney()).toSortedMap() + " " + category.getChildren().map { render(it) }
    }

    private fun currencies(money: Money): Map<String, Long> {
        return money.currencyMoneys.entries.associate { it.key!! to it.value }
    }

    private fun pies(data: PeriodDetailFlowData): List<List<Pair<String, Long>>> {
        return (0 until data.getChartCount()).map { index ->
            data.getChartData(index).getAllSlices().map { it.getName()!! to it.getValue() }
        }
    }

    private fun rangeStart(): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 1, 0, 0, 0)
        return calendar.time
    }

    private fun rangeEnd(): Date {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_MONTH, 10)
        return calendar.time
    }

    private fun midJanuary(): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 15, 12, 0, 0)
        return calendar.time
    }

    private fun dayAfterNow(): Date {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_MONTH, 1)
        return calendar.time
    }

    private fun insertWallet(name: String, currency: String, countInTotal: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, countInTotal)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String, parent: Long?, type: Contract.CategoryType, showReport: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, type.value)
        values.put(Contract.Category.SHOW_REPORT, showReport)
        if (parent != null) {
            values.put(Contract.Category.PARENT, parent)
        }
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun insertRow(wallet: Long, category: Long, direction: Int, money: Long, date: Date,
                          confirmed: Boolean, countInTotal: Boolean) {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(date))
        values.put(Contract.Transaction.DESCRIPTION, "Row")
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, wallet)
        values.put(Contract.Transaction.CONFIRMED, confirmed)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, countInTotal)
        mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
    }

    private fun insertTransfer(from: Long, to: Long, money: Long) {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(DateUtils.getSQLDateTimeString(midJanuary()))
                .fromWalletId(from)
                .toWalletId(to)
                .taxWalletId(from)
                .fromMoney(money)
                .toMoney(money)
                .taxMoney(0L)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)
    }
}
