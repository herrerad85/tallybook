package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

@RunWith(RobolectricTestRunner::class)
class TransactionAmountTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        ReportLedger(mContext)
    }

    private fun amountsByDescription(): List<Pair<String, TransactionAmount>> {
        mContext.contentResolver.query(DataContentProvider.CONTENT_CATEGORY_LINES, null, null, null,
                Contract.Transaction.DATE + " DESC")!!.use { cursor ->
            val amounts = TransactionAmount.readAll(cursor, DateUtils.getSQLDateTimeString(Date()))
            return amounts.indices.map { position ->
                cursor.moveToPosition(position)
                cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION)) to amounts[position]
            }
        }
    }

    @Test
    fun everyKindOfRowTheTotalsLeaveOutIsFlaggedAndNoOther() {
        val amounts = amountsByDescription()

        assertEquals(ReportLedger.LEFT_OUT, amounts.filter { !it.second.counted }.map { it.first }.toSet())
        val counted = amounts.filter { it.second.counted }.map { it.first }
        assertEquals(setOf(ReportLedger.SALARY, ReportLedger.SPLIT, ReportLedger.MOVE, ReportLedger.MOVE_WITH_FEE,
                ReportLedger.SAVINGS_LUNCH, ReportLedger.TODAY_COFFEE, ReportLedger.YEN_SALARY), counted.toSet())
        assertEquals(2, counted.count { it == ReportLedger.SPLIT })
    }

    @Test
    fun eachRowCarriesItsCurrencyDirectionAndTransferFlag() {
        val amounts = amountsByDescription()

        val salary = amounts.single { it.first == ReportLedger.YEN_SALARY }.second
        assertEquals("JPY", salary.currency)
        assertEquals(5000L, salary.money)
        assertTrue(salary.incoming)
        val move = amounts.filter { it.first == ReportLedger.MOVE }.map { it.second }
        assertEquals(listOf(true, true), move.map { it.transfer })
        assertEquals(setOf(true, false), move.map { it.incoming }.toSet())
        val moveWithFee = amounts.filter { it.first == ReportLedger.MOVE_WITH_FEE }.map { it.second }
        assertEquals(listOf(100L), moveWithFee.filter { !it.transfer }.map { it.money })
    }
}
