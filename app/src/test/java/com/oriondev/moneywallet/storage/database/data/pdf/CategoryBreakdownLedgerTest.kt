package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.background.PeriodDetailFlowLoader
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

@RunWith(RobolectricTestRunner::class)
class CategoryBreakdownLedgerTest {

    private class ExportedRow(val description: String, val amount: TransactionAmount)

    private lateinit var mContext: Context
    private lateinit var mLedger: ReportLedger
    private var mHome = 0L
    private var mRent = 0L

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = ReportLedger(mContext)
        val expense = Contract.CategoryType.EXPENSE
        val income = Contract.CategoryType.INCOME
        mHome = mLedger.insertCategory("Home", expense, true, null)
        mRent = mLedger.insertCategory("Rent", expense, true, mHome)
        val power = mLedger.insertCategory("Power", expense, true, mHome)
        val travel = mLedger.insertCategory("Travel", expense, true, null)
        val train = mLedger.insertCategory("Train", expense, true, travel)
        val work = mLedger.insertCategory("Work", income, true, null)
        val bonus = mLedger.insertCategory("Bonus", income, true, work)
        val day = ReportLedger.noon(2)
        insert(mLedger.checking, mHome, Contract.Direction.EXPENSE, 700L, day)
        insert(mLedger.checking, mRent, Contract.Direction.EXPENSE, 5000L, day)
        insert(mLedger.checking, power, Contract.Direction.EXPENSE, 1200L, day)
        insert(mLedger.checking, power, Contract.Direction.EXPENSE, 300L, day)
        insert(mLedger.checking, train, Contract.Direction.EXPENSE, 900L, day)
        insert(mLedger.checking, bonus, Contract.Direction.INCOME, 2500L, day)
        insert(mLedger.checking, work, Contract.Direction.INCOME, 1000L, day)
        insert(mLedger.savings, train, Contract.Direction.EXPENSE, 400L, day)
        insert(mLedger.yen, bonus, Contract.Direction.INCOME, 800L, day)
        insert(mLedger.yen, mRent, Contract.Direction.EXPENSE, 3000L, day)
        insert(mLedger.yen, mHome, Contract.Direction.EXPENSE, 200L, day)
    }

    private fun insert(wallet: Long, category: Long, direction: Int, money: Long, date: String) {
        mLedger.insertTransaction(wallet, category, direction, money, date, "seeded", true, true)
    }

    private fun exportedRows(wallets: List<Long>): List<ExportedRow> {
        val cappedEnd = Date(System.currentTimeMillis())
        val selection = "DATE (" + Contract.Transaction.DATE + ") <= DATE(?) AND DATE (" + Contract.Transaction.DATE +
                ") >= DATE(?) AND (" + wallets.joinToString(" OR ") { Contract.Transaction.WALLET_ID + " = ?" } + ")"
        val arguments = listOf(DateUtils.getSQLDateString(cappedEnd), DateUtils.getSQLDateString(ReportLedger.dayStart(10))) +
                wallets.map { it.toString() }
        mContext.contentResolver.query(DataContentProvider.CONTENT_CATEGORY_LINES, null, selection,
                arguments.toTypedArray(), Contract.Transaction.DATE + " DESC")!!.use { cursor ->
            val amounts = TransactionAmount.readAll(cursor, DateUtils.getSQLDateTimeString(Date()))
            return amounts.indices.map { position ->
                cursor.moveToPosition(position)
                ExportedRow(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION)), amounts[position])
            }
        }
    }

    private fun breakdown(wallets: List<Long>): List<CurrencyCategories> {
        return CategoryBreakdown.build(exportedRows(wallets).map { it.amount }, TopCategoryNameQuery.read(mContext.contentResolver))
    }

    private fun loaderParents(currentWallet: Long, incomes: Boolean): Pair<Set<List<Any?>>, Set<List<Any?>>> {
        PreferenceManager.setCurrentWallet(mContext, currentWallet)
        val data = PeriodDetailFlowLoader(mContext, ReportLedger.dayStart(10), ReportLedger.dayEnd(0), incomes).loadInBackground()!!
        val parents = HashSet<List<Any?>>()
        val lines = HashSet<List<Any?>>()
        for (index in 0 until data.getCategoryCount()) {
            val parent = data.getCategory(index)
            for ((currency, money) in parent.getMoney().currencyMoneys) {
                parents.add(listOf(currency, parent.getId(), parent.getName(), money))
            }
            for (child in parent.getChildren()) {
                for ((currency, money) in child.getMoney().currencyMoneys) {
                    lines.add(listOf(currency, parent.getId(), child.getId(), child.getName(), money))
                }
            }
        }
        return parents to lines
    }

    private fun exportParents(currencies: List<CurrencyCategories>, incomes: Boolean): Pair<Set<List<Any?>>, Set<List<Any?>>> {
        val parents = HashSet<List<Any?>>()
        val lines = HashSet<List<Any?>>()
        for (currency in currencies) {
            for (parent in currency.sections.filter { it.incoming == incomes }.flatMap { it.parents }) {
                parents.add(listOf(currency.currency, parent.id, parent.name, parent.money))
                for (line in parent.lines) {
                    lines.add(listOf(currency.currency, parent.id, line.id, line.name, line.money))
                }
            }
        }
        return parents to lines
    }

    private fun assertMatchesTheLoader(currentWallet: Long, exportedWallets: List<Long>) {
        val currencies = breakdown(exportedWallets)
        for (incomes in listOf(false, true)) {
            assertEquals("incomes $incomes for wallet $currentWallet", loaderParents(currentWallet, incomes),
                    exportParents(currencies, incomes))
        }
    }

    @Test
    fun eachWalletMatchesTheCategoryBreakdownOfThatWallet() {
        for (wallet in listOf(mLedger.checking, mLedger.savings, mLedger.yen)) {
            assertMatchesTheLoader(wallet, listOf(wallet))
        }
        val (_, lines) = loaderParents(mLedger.checking, false)
        assertTrue(lines.toString(), lines.contains(listOf("EUR", mHome, mHome, "Home", 700L)))
        assertTrue(lines.toString(), lines.contains(listOf("EUR", mHome, mRent, "Rent", 5000L)))
    }

    @Test
    fun everyWalletTogetherMatchesTheCategoryBreakdownOfTheTotal() {
        assertMatchesTheLoader(PreferenceManager.TOTAL_WALLET_ID, listOf(mLedger.checking, mLedger.savings, mLedger.yen))
    }

    @Test
    fun eachSectionTotalMatchesTheSummaryTotals() {
        val amounts = exportedRows(listOf(mLedger.checking, mLedger.savings, mLedger.yen)).map { it.amount }
        val currencies = CategoryBreakdown.build(amounts, TopCategoryNameQuery.read(mContext.contentResolver))
        val totals = ReportTotals.sum(amounts)

        assertEquals(listOf("EUR", "JPY"), currencies.map { it.currency })
        for (currency in currencies) {
            val expected = totals.single { it.currency == currency.currency }
            assertEquals(expected.incomes, currency.sections.filter { it.incoming }.sumOf { it.total })
            assertEquals(expected.expenses, currency.sections.filter { !it.incoming }.sumOf { it.total })
        }
    }

    @Test
    fun transfersAndRowsLeftOutOfTheTotalsAreInNoSectionAndATransferFeeIsAnExpense() {
        val rows = exportedRows(listOf(mLedger.checking, mLedger.savings, mLedger.yen))
        val currencies = CategoryBreakdown.build(rows.map { it.amount }, TopCategoryNameQuery.read(mContext.contentResolver))
        val shown = currencies.flatMap { currency ->
            currency.sections.flatMap { section -> section.parents.flatMap { parent -> listOf(parent.id) + parent.lines.map { it.id } } }
        }.toSet()

        val transfers = rows.filter { it.amount.transfer }
        assertFalse(transfers.isEmpty())
        for (transfer in transfers) {
            assertFalse(transfer.description, shown.contains(transfer.amount.categoryId))
        }
        val fee = rows.single { it.description == ReportLedger.MOVE_WITH_FEE && !it.amount.transfer }.amount
        val euroExpenses = currencies.single { it.currency == "EUR" }.sections.single { !it.incoming }
        assertEquals(fee.money, euroExpenses.parents.single { it.id == fee.categoryId }.money)
        val onlyLeftOut = rows.filter { !it.amount.counted }.map { it.amount.categoryId }.toSet() -
                rows.filter { it.amount.counted }.map { it.amount.categoryId }.toSet()
        assertFalse(onlyLeftOut.isEmpty())
        for (category in onlyLeftOut) {
            assertFalse(category.toString(), shown.contains(category))
        }
        val food = rows.filter { it.description in setOf(ReportLedger.SPLIT, ReportLedger.SAVINGS_LUNCH, ReportLedger.TODAY_COFFEE)
                && it.amount.categoryName == "Food" }.map { it.amount }
        assertEquals(1500L + 300L + 250L, euroExpenses.parents.single { it.id == food.first().categoryId }.money)
    }
}
