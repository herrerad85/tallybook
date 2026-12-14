package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.background.PeriodDetailSummaryLoader
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

@RunWith(RobolectricTestRunner::class)
class ReportTotalsTest {

    private lateinit var mContext: Context
    private lateinit var mLedger: ReportLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = ReportLedger(mContext)
    }

    private fun exportedAmounts(wallets: List<Long>): List<TransactionAmount> {
        val requestedEnd = Date(System.currentTimeMillis() + 2 * 24 * 60 * 60 * 1000L)
        val cappedEnd = Date(minOf(System.currentTimeMillis(), requestedEnd.time))
        val selection = "DATE (" + Contract.Transaction.DATE + ") <= DATE(?) AND DATE (" + Contract.Transaction.DATE +
                ") >= DATE(?) AND (" + wallets.joinToString(" OR ") { Contract.Transaction.WALLET_ID + " = ?" } + ")"
        val arguments = listOf(DateUtils.getSQLDateString(cappedEnd), DateUtils.getSQLDateString(ReportLedger.dayStart(10))) +
                wallets.map { it.toString() }
        mContext.contentResolver.query(DataContentProvider.CONTENT_CATEGORY_LINES, null, selection,
                arguments.toTypedArray(), Contract.Transaction.DATE + " DESC")!!.use { cursor ->
            return TransactionAmount.readAll(cursor, DateUtils.getSQLDateTimeString(Date()))
        }
    }

    private fun loaderFigures(currentWallet: Long, currency: String): List<Long> {
        PreferenceManager.setCurrentWallet(mContext, currentWallet)
        val data = PeriodDetailSummaryLoader(mContext, ReportLedger.dayStart(10), ReportLedger.dayEnd(0),
                PeriodDetailSummaryLoader.GROUP_BY_YEAR).loadInBackground()!!
        val periods = (0 until data.getPeriodCount()).map { data.getPeriodMoney(it) }
        return listOf(periods.sumOf { it.getIncomes().getMoney(currency) },
                periods.sumOf { it.getExpenses().getMoney(currency) },
                periods.sumOf { it.getTransfers().getMoney(currency) },
                periods.sumOf { it.getNetIncomes().getMoney(currency) })
    }

    private fun exportFigures(amounts: List<TransactionAmount>, currency: String): List<Long> {
        val totals = ReportTotals.sum(amounts).firstOrNull { it.currency == currency }
                ?: return listOf(0L, 0L, 0L, 0L)
        return listOf(totals.incomes, totals.expenses, totals.transfers, totals.netIncomes)
    }

    private fun assertMatchesTheLoader(currentWallet: Long, exportedWallets: List<Long>) {
        val amounts = exportedAmounts(exportedWallets)
        for (currency in listOf("EUR", "JPY")) {
            assertEquals("$currency for wallet $currentWallet", loaderFigures(currentWallet, currency),
                    exportFigures(amounts, currency))
        }
    }

    @Test
    fun eachWalletMatchesThePeriodSummaryOfThatWallet() {
        for (wallet in listOf(mLedger.checking, mLedger.savings, mLedger.yen)) {
            assertMatchesTheLoader(wallet, listOf(wallet))
        }
        assertNotEquals(0L, loaderFigures(mLedger.checking, "EUR")[2])
        assertNotEquals(0L, loaderFigures(mLedger.yen, "JPY")[0])
    }

    @Test
    fun everyWalletTogetherMatchesThePeriodSummaryOfTheTotal() {
        assertMatchesTheLoader(PreferenceManager.TOTAL_WALLET_ID, listOf(mLedger.checking, mLedger.savings, mLedger.yen))
    }

    @Test
    fun theCurrenciesAreSortedByTheirCode() {
        val amounts = exportedAmounts(listOf(mLedger.yen, mLedger.checking))

        assertEquals(listOf("EUR", "JPY"), ReportTotals.sum(amounts).map { it.currency })
    }
}
