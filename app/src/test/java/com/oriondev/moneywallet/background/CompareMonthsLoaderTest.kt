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

import com.oriondev.moneywallet.model.CompareMonthsData
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.After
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class CompareMonthsLoaderTest {

    private val mHostTimeZone: TimeZone = TimeZone.getDefault()
    private lateinit var mContext: Context
    private lateinit var mLedger: CompareMonthsLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mContext)
        TestDatabases.useFreshDatabase(mContext)
        PreferenceManager.setCurrentFirstDayOfMonth(1)
        mLedger = CompareMonthsLedger(mContext)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(mHostTimeZone)
    }

    @Test
    fun everyMonthTotalOfEachCurrencyEqualsThePeriodDetailTotalForTheSameDatesAndDirection() {
        val euros = mLedger.wallet("Euros", "EUR", true)
        val dollars = mLedger.wallet("Dollars", "USD", true)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val home = expenseCategory("Home", null)
        val rent = expenseCategory("Rent", home)
        val food = expenseCategory("Food", null)
        val salary = mLedger.category("Salary", null, Contract.CategoryType.INCOME)
        mLedger.expense(euros, rent, 1000L, midMonth(1))
        mLedger.expense(euros, home, 150L, midMonth(1))
        mLedger.expense(euros, food, 400L, midMonth(1))
        mLedger.expense(dollars, food, 700L, midMonth(1))
        mLedger.income(euros, salary, 2000L, midMonth(1))
        mLedger.expense(euros, food, 250L, midMonth(2))
        mLedger.expense(dollars, rent, 300L, midMonth(2))
        mLedger.income(dollars, salary, 900L, midMonth(2))
        mLedger.expense(euros, rent, 900L, midMonth(3))
        mLedger.expense(euros, food, 50L, CompareMonthsLedger.day(0, 1, 1, 0))
        mLedger.expense(euros, food, 60L, midMonth(4))

        for (incomes in listOf(false, true)) {
            val data = load(1, 3, incomes)
            for (index in data.months.indices) {
                val month = data.months[index]
                assertEquals(CompareMonthsLedger.periodStart(index + 1, 1), month.start)
                assertEquals(CompareMonthsLedger.periodEnd(index + 1, 1), month.end)
                val flow = PeriodDetailFlowLoader(mContext, month.start, month.end, incomes).loadInBackground()!!.getTotalMoney()
                for (currency in listOf("EUR", "USD")) {
                    val section = data.sections.firstOrNull { it.currency == currency }
                    assertEquals("$currency month $index incomes $incomes", flow.getMoney(currency),
                            section?.total?.amounts?.get(index) ?: 0L)
                }
            }
        }
        val rentThousandPlusHomeHundredFiftyPlusFoodFourHundred = 1000L + 150 + 400
        assertEquals(rentThousandPlusHomeHundredFiftyPlusFoodFourHundred, section(load(1, 3, false), "EUR").total.amounts[0])
    }

    @Test
    fun aCategoryEmptyInEveryMonthIsLeftOutWhileOneEmptyInSomeMonthsKeepsZerosAndSoDoesAChild() {
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        val books = expenseCategory("Books", null)
        val home = expenseCategory("Home", null)
        val rent = expenseCategory("Rent", home)
        val power = expenseCategory("Power", home)
        val garden = expenseCategory("Garden", null)
        val pool = expenseCategory("Pool", garden)
        val gifts = expenseCategory("Gifts", null)
        val cleaning = expenseCategory("Cleaning", home)
        mLedger.expense(euros, food, 500L, midMonth(1))
        mLedger.expense(euros, gifts, 0L, midMonth(2))
        mLedger.expense(euros, cleaning, 0L, midMonth(1))
        mLedger.expense(euros, food, 200L, midMonth(3))
        mLedger.expense(euros, books, 80L, midMonth(5))
        mLedger.expense(euros, rent, 600L, midMonth(1))
        mLedger.expense(euros, rent, 400L, midMonth(3))
        mLedger.expense(euros, power, 70L, midMonth(5))
        mLedger.expense(euros, garden, 100L, midMonth(1))
        mLedger.expense(euros, pool, 300L, midMonth(2))

        val section = section(load(1, 3, false), "EUR")

        assertEquals(setOf(food, home, garden), section.rows.map { it.id }.toSet())
        assertEquals(listOf(500L, 0L, 200L), row(section.rows, food).amounts.toList())
        val homeRow = row(section.rows, home)
        assertEquals(listOf(600L, 0L, 400L), homeRow.amounts.toList())
        assertEquals(listOf(rent), homeRow.children.map { it.id })
        assertEquals(listOf(600L, 0L, 400L), row(homeRow.children, rent).amounts.toList())
        val gardenRow = row(section.rows, garden)
        assertEquals(listOf(100L, 300L, 0L), gardenRow.amounts.toList())
        assertEquals(listOf(garden, pool), gardenRow.children.map { it.id })
        assertEquals(listOf(100L, 0L, 0L), gardenRow.children[0].amounts.toList())
        assertEquals(listOf(0L, 300L, 0L), gardenRow.children[1].amounts.toList())
    }

    @Test
    fun twoCurrenciesGiveTwoSectionsInCodeOrderThatAreNeverSummedTogether() {
        val euros = mLedger.wallet("Euros", "EUR", true)
        val dollars = mLedger.wallet("Dollars", "USD", true)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val food = expenseCategory("Food", null)
        mLedger.expense(dollars, food, 700L, midMonth(1))
        mLedger.expense(euros, food, 500L, midMonth(1))

        val data = load(1, 2, false)

        assertEquals(listOf("EUR", "USD"), data.sections.map { it.currency })
        assertEquals(listOf(500L, 0L), row(section(data, "EUR").rows, food).amounts.toList())
        assertEquals(listOf(700L, 0L), row(section(data, "USD").rows, food).amounts.toList())
        assertEquals(listOf(500L, 0L), section(data, "EUR").total.amounts.toList())
        assertEquals(listOf(700L, 0L), section(data, "USD").total.amounts.toList())
    }

    @Test
    fun theAverageOfThreeEarlierMonthsCountsTheEmptyOneAsZeroAndDividesByThree() {
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, food, 1000L, midMonth(1))
        mLedger.expense(euros, food, 600L, midMonth(2))
        mLedger.expense(euros, food, 300L, midMonth(4))

        val foodRow = row(section(load(1, 4, false), "EUR").rows, food)

        val sixHundredPlusZeroPlusThreeHundredOverThree = (600L + 0 + 300) / 3
        assertEquals(listOf(1000L, 600L, 0L, 300L), foodRow.amounts.toList())
        assertEquals(sixHundredPlusZeroPlusThreeHundredOverThree, foodRow.average)
        assertEquals(1000L - sixHundredPlusZeroPlusThreeHundredOverThree, foodRow.change)
        assertEquals((1000.0 - 300.0) / 300.0, foodRow.percent!!, 1e-9)
    }

    @Test
    fun anAverageOfZeroGivesNoPercentAndTheWholeNewestMonthAsTheChange() {
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, food, 500L, midMonth(1))

        val section = section(load(1, 2, false), "EUR")

        val foodRow = row(section.rows, food)
        assertEquals(0L, foodRow.average)
        assertEquals(500L, foodRow.change)
        assertNull(foodRow.percent)
        assertNull(section.total.percent)
    }

    @Test
    fun aRunningMonthIsComparedWithTheSameFirstDaysOfEachEarlierMonth() {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val firstDayOfMonth = Math.min(today, 28)
        val dayN = today - firstDayOfMonth + 1
        PreferenceManager.setCurrentFirstDayOfMonth(firstDayOfMonth)
        val euros = singleEuroWallet()
        val rent = expenseCategory("Rent", null)
        val groceries = expenseCategory("Groceries", null)
        for (monthsBack in 0..2) {
            mLedger.expense(euros, rent, 1000L, CompareMonthsLedger.day(monthsBack, 1, firstDayOfMonth, 0))
        }
        mLedger.expense(euros, groceries, 200L, CompareMonthsLedger.day(1, dayN + 1, firstDayOfMonth, 12))
        mLedger.expense(euros, groceries, 100L, CompareMonthsLedger.day(2, dayN, firstDayOfMonth, 12))

        val data = load(0, 3, false)

        assertTrue(data.months[0].running)
        assertEquals(dayN, data.sameDays)
        val section = section(data, "EUR")
        val rentRow = row(section.rows, rent)
        assertEquals(listOf(1000L, 1000L, 1000L), rentRow.amounts.toList())
        assertEquals(1000L, rentRow.average)
        assertEquals(0L, rentRow.change)
        val groceriesRow = row(section.rows, groceries)
        assertEquals(listOf(0L, 200L, 100L), groceriesRow.amounts.toList())
        val dayAfterNLeftOutZeroPlusDayNHundredOverTwo = (0L + 100) / 2
        assertEquals(dayAfterNLeftOutZeroPlusDayNHundredOverTwo, groceriesRow.average)
        assertEquals(0L - dayAfterNLeftOutZeroPlusDayNHundredOverTwo, groceriesRow.change)
        val rentThousandPlusZeroAndRentThousandPlusHundredOverTwo = ((1000L + 0) + (1000L + 100)) / 2
        assertEquals(listOf(1000L, 1200L, 1100L), section.total.amounts.toList())
        assertEquals(rentThousandPlusZeroAndRentThousandPlusHundredOverTwo, section.total.average)
    }

    @Test
    fun onTheFifteenthEachColumnRunsFromThe15thToThe14thLikeTheOverviewRows() {
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, food, 100L, CompareMonthsLedger.periodStart(1, 15))
        mLedger.expense(euros, food, 200L, Date(CompareMonthsLedger.periodEnd(1, 15).time - 3599999L))
        mLedger.expense(euros, food, 40L, Date(CompareMonthsLedger.periodEnd(2, 15).time - 3599999L))
        mLedger.expense(euros, food, 9L, CompareMonthsLedger.periodStart(0, 15))

        val data = load(1, 3, false)

        val format = SimpleDateFormat("dd HH:mm:ss.SSS", Locale.ENGLISH)
        for (index in data.months.indices) {
            assertEquals("15 00:00:00.000", format.format(data.months[index].start))
            assertEquals("14 23:59:59.999", format.format(data.months[index].end))
            assertEquals(CompareMonthsLedger.periodStart(index + 1, 15), data.months[index].start)
        }
        val fifteenthHundredPlusFourteenthTwoHundred = 100L + 200
        assertEquals(listOf(fifteenthHundredPlusFourteenthTwoHundred, 40L, 0L),
                row(section(data, "EUR").rows, food).amounts.toList())
    }

    @Test
    fun theTotalRowAddsEveryParentWithItsChildrenAndAveragesAndChangesThoseTotals() {
        val euros = singleEuroWallet()
        val home = expenseCategory("Home", null)
        val rent = expenseCategory("Rent", home)
        val power = expenseCategory("Power", home)
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, rent, 1000L, midMonth(1))
        mLedger.expense(euros, power, 300L, midMonth(1))
        mLedger.expense(euros, home, 150L, midMonth(1))
        mLedger.expense(euros, food, 400L, midMonth(1))
        mLedger.expense(euros, rent, 1000L, midMonth(2))
        mLedger.expense(euros, food, 200L, midMonth(2))
        mLedger.expense(euros, power, 250L, midMonth(3))
        mLedger.expense(euros, home, 50L, midMonth(3))

        val total = section(load(1, 3, false), "EUR").total

        val newestRentThousandPowerThreeHundredHomeHundredFiftyFoodFourHundred = 1000L + 300 + 150 + 400
        val secondRentThousandFoodTwoHundred = 1000L + 200
        val thirdPowerTwoHundredFiftyHomeFifty = 250L + 50
        assertEquals(listOf(newestRentThousandPowerThreeHundredHomeHundredFiftyFoodFourHundred,
                secondRentThousandFoodTwoHundred, thirdPowerTwoHundredFiftyHomeFifty), total.amounts.toList())
        val averageTwelveHundredPlusThreeHundredOverTwo = (secondRentThousandFoodTwoHundred + thirdPowerTwoHundredFiftyHomeFifty) / 2
        assertEquals(averageTwelveHundredPlusThreeHundredOverTwo, total.average)
        assertEquals(newestRentThousandPowerThreeHundredHomeHundredFiftyFoodFourHundred - averageTwelveHundredPlusThreeHundredOverTwo,
                total.change)
    }

    @Test
    fun incomesShowOnlyIncomeCategoriesAndATransferIsInNeitherDirection() {
        val euros = singleEuroWallet()
        val savings = mLedger.wallet("Savings", "EUR", true)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val food = expenseCategory("Food", null)
        val salary = mLedger.category("Salary", null, Contract.CategoryType.INCOME)
        mLedger.income(euros, salary, 2000L, midMonth(1))
        mLedger.expense(euros, food, 400L, midMonth(1))
        mLedger.transfer(euros, savings, 300L, midMonth(1))

        val incomes = section(load(1, 2, true), "EUR")
        val expenses = section(load(1, 2, false), "EUR")

        assertEquals(listOf(salary), incomes.rows.map { it.id })
        assertEquals(listOf(2000L, 0L), incomes.total.amounts.toList())
        assertEquals(listOf(food), expenses.rows.map { it.id })
        assertEquals(listOf(400L, 0L), expenses.total.amounts.toList())
    }

    @Test
    fun theTotalViewAddsTheCountedWalletsAndLeavesOutTheOtherWhileOneWalletShowsOnlyItself() {
        val first = mLedger.wallet("First", "EUR", true)
        val second = mLedger.wallet("Second", "EUR", true)
        val outside = mLedger.wallet("Outside", "EUR", false)
        val food = expenseCategory("Food", null)
        mLedger.expense(first, food, 100L, midMonth(1))
        mLedger.expense(second, food, 200L, midMonth(1))
        mLedger.expense(outside, food, 400L, midMonth(1))

        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val total = row(section(load(1, 2, false), "EUR").rows, food)
        PreferenceManager.setCurrentWallet(mContext, first)
        val single = row(section(load(1, 2, false), "EUR").rows, food)

        val firstHundredPlusSecondTwoHundred = 100L + 200
        assertEquals(listOf(firstHundredPlusSecondTwoHundred, 0L), total.amounts.toList())
        assertEquals(listOf(100L, 0L), single.amounts.toList())
    }

    @Test
    fun theSixMonthsOfTheWindowAreDistinctAndEachStartsOneMillisecondAfterTheOlderOneEnds() {
        singleEuroWallet()

        val months = load(0, 6, false).months

        assertEquals(6, months.map { it.start }.toSet().size)
        for (index in 0 until months.size - 1) {
            assertEquals("month $index", months[index + 1].end.time + 1, months[index].start.time)
        }
    }

    @Test
    fun inDhakaOnThe20thTheSixMonthsFromSeptember2009BackCrossTheSkippedElevenAtNightOfJune19WithoutRepeatingAMonthAndMatchTheOverviewRows() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dhaka"))
        PreferenceManager.setCurrentFirstDayOfMonth(20)
        singleEuroWallet()

        val months = load(monthsBackTo(2009, Calendar.SEPTEMBER, 20), 6, false).months

        assertDistinctContiguousAndOnTheOverviewRows(months, 20)
        assertEquals(listOf("2009-09-20", "2009-08-20", "2009-07-20", "2009-06-20", "2009-05-20", "2009-04-20"),
                months.map { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(it.start) })
    }

    @Test
    fun inTheAzoresOnThe25thTheSixMonthsFromNovember2026BackCrossTheRepeatedMidnightOfOctober25WithoutRepeatingAMonthAndMatchTheOverviewRows() {
        TimeZone.setDefault(TimeZone.getTimeZone("Atlantic/Azores"))
        PreferenceManager.setCurrentFirstDayOfMonth(25)
        singleEuroWallet()

        val months = load(monthsBackTo(2026, Calendar.NOVEMBER, 25), 6, false).months

        assertDistinctContiguousAndOnTheOverviewRows(months, 25)
        assertEquals(listOf("2026-11-25", "2026-10-25", "2026-09-25", "2026-08-25", "2026-07-25", "2026-06-25"),
                months.map { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(it.start) })
    }

    @Test
    fun withJalaliFromTheFifteenthTheColumnsCrossNowruz() = JalaliInTehran.run {
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, food, 100L, moment("2025-04-03 23:59:59"))
        mLedger.expense(euros, food, 20L, moment("2025-04-04 00:00:00"))
        mLedger.expense(euros, food, 3L, moment("2025-03-05 00:00:00"))

        val data = loadAt("2025-05-10 12:00:00", 1, 3)

        assertEquals(listOf(
                "2025-04-04 00:00:00.000 2025-05-04 23:59:59.999",
                "2025-03-05 00:00:00.000 2025-04-03 23:59:59.999",
                "2025-02-03 00:00:00.000 2025-03-04 23:59:59.999"
        ), ranges(data))
        assertEquals(0, data.sameDays)
        assertEquals(listOf(20L, 103L, 0L), row(section(data, "EUR").rows, food).amounts.toList())
    }

    @Test
    fun withJalaliARunningFarvardinIsComparedWithTheSameFirstDaysOfEsfandAndBahman() = JalaliInTehran.run {
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, food, 1000L, moment("2025-03-21 00:00:00"))
        mLedger.expense(euros, food, 300L, moment("2025-03-06 23:59:59"))
        mLedger.expense(euros, food, 40L, moment("2025-03-07 00:00:00"))
        mLedger.expense(euros, food, 100L, moment("2025-02-04 23:59:59"))
        mLedger.expense(euros, food, 5L, moment("2025-02-05 00:00:00"))

        val data = loadAt("2025-04-05 12:00:00", 0, 3)

        assertEquals(listOf(
                "2025-03-21 00:00:00.000 2025-04-20 23:59:59.999",
                "2025-02-19 00:00:00.000 2025-03-20 23:59:59.999",
                "2025-01-20 00:00:00.000 2025-02-18 23:59:59.999"
        ), ranges(data))
        assertEquals(listOf(true, false, false), data.months.map { it.running })
        assertEquals(16, data.sameDays)
        val foodRow = row(section(data, "EUR").rows, food)
        assertEquals(listOf(1000L, 340L, 105L), foodRow.amounts.toList())
        val threeHundredPlusOneHundredOverTwo = (300L + 100) / 2
        assertEquals(threeHundredPlusOneHundredOverTwo, foodRow.average)
    }

    @Test
    fun withJalaliOnThe31stOfOrdibeheshtTheWholeOfAThirtyDayEsfandIsCompared() = JalaliInTehran.run {
        val euros = singleEuroWallet()
        val food = expenseCategory("Food", null)
        mLedger.expense(euros, food, 600L, moment("2025-03-20 23:59:59"))
        mLedger.expense(euros, food, 200L, moment("2025-03-21 00:00:00"))
        mLedger.expense(euros, food, 40L, moment("2025-04-20 23:59:59"))

        val data = loadAt("2025-05-21 12:00:00", 0, 3)

        assertEquals(31, data.sameDays)
        val foodRow = row(section(data, "EUR").rows, food)
        assertEquals(listOf(0L, 240L, 600L), foodRow.amounts.toList())
        val farvardinTwoHundredFortyPlusEsfandSixHundredOverTwo = (240L + 600) / 2
        assertEquals(farvardinTwoHundredFortyPlusEsfandSixHundredOverTwo, foodRow.average)
    }

    private fun loadAt(now: String, monthsBack: Int, count: Int): CompareMonthsData {
        return FixedClock.at(moment(now)) { load(monthsBack, count, false) }
    }

    private fun ranges(data: CompareMonthsData): List<String> {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH)
        return data.months.map { format.format(it.start) + " " + format.format(it.end) }
    }

    private fun moment(sqlDateTime: String): Date {
        return DateUtils.getDateFromSQLDateTimeString(sqlDateTime)
    }

    private fun load(monthsBack: Int, count: Int, incomes: Boolean): CompareMonthsData {
        return CompareMonthsLoader(mContext, monthsBack, count, incomes).loadInBackground()!!
    }

    private fun monthsBackTo(year: Int, month: Int, firstDayOfMonth: Int): Int {
        val today = Calendar.getInstance()
        if (today.get(Calendar.DAY_OF_MONTH) < firstDayOfMonth) {
            today.add(Calendar.MONTH, -1)
        }
        return today.get(Calendar.YEAR) * 12 + today.get(Calendar.MONTH) - (year * 12 + month)
    }

    private fun assertDistinctContiguousAndOnTheOverviewRows(months: List<CompareMonthsData.Month>, firstDayOfMonth: Int) {
        assertEquals(months.map { it.start }.toString(), 6, months.map { it.start }.toSet().size)
        for (index in 0 until months.size - 1) {
            assertEquals("month $index", months[index + 1].end.time + 1, months[index].start.time)
        }
        var start = months.last().start
        for (index in months.indices.reversed()) {
            val end = DateUtils.getMonthlyPeriodEnd(start, firstDayOfMonth)
            assertEquals("overview row for month $index", start, months[index].start)
            assertEquals("overview row for month $index", end, months[index].end)
            start = Date(end.time + 1)
        }
    }

    private fun singleEuroWallet(): Long {
        val wallet = mLedger.wallet("Euros", "EUR", true)
        PreferenceManager.setCurrentWallet(mContext, wallet)
        return wallet
    }

    private fun expenseCategory(name: String, parent: Long?): Long {
        return mLedger.category(name, parent, Contract.CategoryType.EXPENSE)
    }

    private fun midMonth(monthsBack: Int): Date {
        return CompareMonthsLedger.day(monthsBack, 10, 1, 12)
    }

    private fun section(data: CompareMonthsData, currency: String): CompareMonthsData.Section {
        return data.sections.single { it.currency == currency }
    }

    private fun row(rows: List<CompareMonthsData.Row>, id: Long): CompareMonthsData.Row {
        return rows.single { it.id == id }
    }
}
