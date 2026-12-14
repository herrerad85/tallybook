package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.ContentUris
import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

@RunWith(RobolectricTestRunner::class)
class WalletBalanceQueryTest {

    private lateinit var mContext: Context
    private lateinit var mLedger: ReportLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = ReportLedger(mContext)
    }

    private fun wallet(id: Long, name: String): Wallet {
        return Wallet(id, name, null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
    }

    private fun checkingBalance(startDate: Date?, endDate: Date): WalletBalance {
        return WalletBalanceQuery.read(mContext.contentResolver, listOf(wallet(mLedger.checking, "Checking")),
                startDate, endDate).single()
    }

    private fun startAndTotalMoney(id: Long): Long {
        val projection = arrayOf(Contract.Wallet.START_MONEY, Contract.Wallet.TOTAL_MONEY)
        mContext.contentResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, id), projection,
                null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getLong(0) + cursor.getLong(1)
        }
    }

    @Test
    fun aRangeInThePastStartsBeforeItsFirstDayAndEndsAfterItsLastDay() {
        val balance = checkingBalance(ReportLedger.dayStart(5), ReportLedger.dayStart(3))

        assertEquals("Checking", balance.walletName)
        assertEquals("EUR", balance.currency)
        assertEquals(ReportLedger.CHECKING_START + 30000L, balance.balance.atStart)
        assertEquals(ReportLedger.CHECKING_START + 30000L - 800L - 4000L - 600L - 2000L, balance.balance.atEnd)
    }

    @Test
    fun aRangeEndingTodayEndsAtTheBalanceTheWalletShows() {
        val balance = checkingBalance(ReportLedger.dayStart(3), Date())

        val beforeTheStart = ReportLedger.CHECKING_START + 30000L - 800L - 4000L
        assertEquals(beforeTheStart, balance.balance.atStart)
        assertEquals(beforeTheStart - 600L - 2000L - 1000L - 100L - 250L, balance.balance.atEnd)
        assertEquals(startAndTotalMoney(mLedger.checking), balance.balance.atEnd)
    }

    @Test
    fun noStartDateStartsAtTheStartMoney() {
        val balance = checkingBalance(null, Date())

        assertEquals(ReportLedger.CHECKING_START, balance.balance.atStart)
    }

    @Test
    fun eachWalletGetsItsOwnBalanceAndAWalletTheDatabaseDoesNotHaveGetsNone() {
        val balances = WalletBalanceQuery.read(mContext.contentResolver, listOf(wallet(mLedger.savings, "Savings"),
                wallet(9999L, "Missing"), wallet(mLedger.yen, "Yen")), null, Date())

        assertEquals(listOf("Savings", "Yen"), balances.map { it.walletName })
        assertEquals(listOf("EUR", "JPY"), balances.map { it.currency })
        assertEquals(ReportLedger.SAVINGS_START + 2000L + 1000L - 300L, balances[0].balance.atEnd)
        assertEquals(ReportLedger.YEN_START + 5000L, balances[1].balance.atEnd)
    }
}
