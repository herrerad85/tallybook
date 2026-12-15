package com.oriondev.moneywallet.ui.fragment.primary

import android.content.Context
import android.os.Looper
import android.view.View

import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.storage.wrapper.TransferHeaderCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.Collections

import org.junit.Assert.assertEquals
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DateTheDatabaseCannotReadTest {

    companion object {

        private const val GARBAGE = "garbage"
        private const val SINGLE_DIGIT_MONTH_AND_DAY = "2026-1-5 10:00:00"
    }

    private lateinit var mContext: Context
    private lateinit var mLedger: DeletedLedger
    private var mCurrentWallet: Long = 0
    private var mCash: Long = 0
    private var mBank: Long = 0
    private var mGroceries: Long = 0
    private var mDefaultUncaughtExceptionHandler: Thread.UncaughtExceptionHandler? = null
    @Volatile
    private var mUncaughtException: Throwable? = null

    @Before
    fun setUp() {
        mDefaultUncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, exception -> mUncaughtException = exception }
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = DeletedLedger(mContext)
        mCash = mLedger.insertWallet("Cash", "EUR")
        mBank = mLedger.insertWallet("Bank", "EUR")
        mGroceries = mLedger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        mCurrentWallet = PreferenceManager.getCurrentWallet()
        PreferenceManager.setCurrentWallet(mContext, mCash)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentWallet(mContext, mCurrentWallet)
        Thread.setDefaultUncaughtExceptionHandler(mDefaultUncaughtExceptionHandler)
    }

    @Test
    fun theTransactionListShowsOnlyTheRowWhoseDateTheDatabaseCanRead() {
        val listed = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 1000L))
        val garbage = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 2000L))
        val singleDigit = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 3000L))
        mLedger.database().execSQL("UPDATE transactions SET transaction_date = ? WHERE transaction_id = ?",
                arrayOf<Any>(GARBAGE, garbage))
        mLedger.database().execSQL("UPDATE transactions SET transaction_date = ? WHERE transaction_id = ?",
                arrayOf<Any>(SINGLE_DIGIT_MONTH_AND_DAY, singleDigit))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = loadedList(activity, TransactionListFragment())
                assertEquals(2, list.adapter!!.itemCount)
                assertEquals(TransactionHeaderCursor.TYPE_HEADER, list.adapter!!.getItemViewType(0))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(1))
                assertEquals(listed, list.adapter!!.getItemId(1))
            }
        }
    }

    @Test
    fun theTransferListShowsOnlyTheRowWhoseDateTheDatabaseCanRead() {
        val listed = insertTransfer()
        val garbage = insertTransfer()
        val singleDigit = insertTransfer()
        mLedger.database().execSQL("UPDATE transfers SET transfer_date = ? WHERE transfer_id = ?",
                arrayOf<Any>(GARBAGE, garbage))
        mLedger.database().execSQL("UPDATE transfers SET transfer_date = ? WHERE transfer_id = ?",
                arrayOf<Any>(SINGLE_DIGIT_MONTH_AND_DAY, singleDigit))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = loadedList(activity, TransferListFragment())
                assertEquals(2, list.adapter!!.itemCount)
                assertEquals(TransferHeaderCursor.TYPE_HEADER, list.adapter!!.getItemViewType(0))
                assertEquals(TransferHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(1))
                assertEquals(listed, list.adapter!!.getItemId(1))
            }
        }
    }

    @Test
    fun theTransactionListShowsARowDatedAheadOnlyWhenTheAppCanReadItsDate() {
        val aYearAhead = aYearAhead()
        val listed = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 1000L))
        val garbage = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 2000L))
        val singleDigit = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 3000L))
        val datedAhead = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 4000L))
        val dateOnly = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 5000L))
        val separatorT = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 6000L))
        val noSeconds = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 7000L))
        val milliseconds = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 8000L))
        val otherWallet = mLedger.insertTransaction(mLedger.transaction(mBank, mGroceries, 9000L))
        val februaryThirty = mLedger.insertTransaction(mLedger.transaction(mCash, mGroceries, 10000L))
        setTransactionDate(garbage, GARBAGE)
        setTransactionDate(singleDigit, SINGLE_DIGIT_MONTH_AND_DAY)
        setTransactionDate(datedAhead, aYearAhead)
        setTransactionDate(dateOnly, aYearAhead.substring(0, 10))
        setTransactionDate(separatorT, aYearAhead.replace(' ', 'T'))
        setTransactionDate(noSeconds, aYearAhead.substring(0, 16))
        mLedger.database().execSQL("UPDATE transactions SET transaction_date = transaction_date || '.123' WHERE transaction_id = ?",
                arrayOf<Any>(milliseconds))
        setTransactionDate(otherWallet, aYearAhead)
        setTransactionDate(februaryThirty, aYearAhead.substring(0, 4) + "-02-30 10:00:00")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = loadedList(activity, TransactionListFragment())
                assertNoUncaughtException()
                assertEquals(5, list.adapter!!.itemCount)
                assertEquals(TransactionHeaderCursor.TYPE_HEADER, list.adapter!!.getItemViewType(0))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(1))
                assertEquals(datedAhead, list.adapter!!.getItemId(1))
                assertEquals(TransactionHeaderCursor.TYPE_HEADER, list.adapter!!.getItemViewType(2))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(3))
                assertEquals(milliseconds, list.adapter!!.getItemId(3))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(4))
                assertEquals(listed, list.adapter!!.getItemId(4))
            }
        }
    }

    @Test
    fun theTransferListShowsARowDatedAheadOnlyWhenTheAppCanReadItsDate() {
        val aYearAhead = aYearAhead()
        val savings = mLedger.insertWallet("Savings", "EUR")
        val listed = insertTransfer()
        val garbage = insertTransfer()
        val singleDigit = insertTransfer()
        val datedAhead = insertTransfer()
        val dateOnly = insertTransfer()
        val separatorT = insertTransfer()
        val noSeconds = insertTransfer()
        val milliseconds = insertTransfer()
        val otherWallets = mLedger.insertTransfer(mBank, savings, null, Collections.emptyList(), Collections.emptyList(), null)
        val februaryThirty = insertTransfer()
        setTransferDate(garbage, GARBAGE)
        setTransferDate(singleDigit, SINGLE_DIGIT_MONTH_AND_DAY)
        setTransferDate(datedAhead, aYearAhead)
        setTransferDate(dateOnly, aYearAhead.substring(0, 10))
        setTransferDate(separatorT, aYearAhead.replace(' ', 'T'))
        setTransferDate(noSeconds, aYearAhead.substring(0, 16))
        mLedger.database().execSQL("UPDATE transfers SET transfer_date = transfer_date || '.123' WHERE transfer_id = ?",
                arrayOf<Any>(milliseconds))
        setTransferDate(otherWallets, aYearAhead)
        setTransferDate(februaryThirty, aYearAhead.substring(0, 4) + "-02-30 10:00:00")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = loadedList(activity, TransferListFragment())
                assertNoUncaughtException()
                assertEquals(5, list.adapter!!.itemCount)
                assertEquals(TransferHeaderCursor.TYPE_HEADER, list.adapter!!.getItemViewType(0))
                assertEquals(TransferHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(1))
                assertEquals(datedAhead, list.adapter!!.getItemId(1))
                assertEquals(TransferHeaderCursor.TYPE_HEADER, list.adapter!!.getItemViewType(2))
                assertEquals(TransferHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(3))
                assertEquals(milliseconds, list.adapter!!.getItemId(3))
                assertEquals(TransferHeaderCursor.TYPE_ITEM, list.adapter!!.getItemViewType(4))
                assertEquals(listed, list.adapter!!.getItemId(4))
            }
        }
    }

    private fun assertNoUncaughtException() {
        if (mUncaughtException != null) {
            throw AssertionError(mUncaughtException!!.cause.toString(), mUncaughtException)
        }
    }

    private fun aYearAhead(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, 1)
        return DateUtils.getSQLDateTimeString(calendar.time)
    }

    private fun setTransactionDate(transaction: Long, date: String) {
        mLedger.database().execSQL("UPDATE transactions SET transaction_date = ? WHERE transaction_id = ?",
                arrayOf<Any>(date, transaction))
    }

    private fun setTransferDate(transfer: Long, date: String) {
        mLedger.database().execSQL("UPDATE transfers SET transfer_date = ? WHERE transfer_id = ?",
                arrayOf<Any>(date, transfer))
    }

    private fun insertTransfer(): Long {
        return mLedger.insertTransfer(mCash, mBank, null, Collections.emptyList(), Collections.emptyList(), null)
    }

    private fun loadedList(activity: BackupListActivity, fragment: Fragment): RecyclerView {
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val list = (fragment.view as AdvancedRecyclerView).getRecyclerView()!!
        var i = 0
        while (i < 200 && list.adapter!!.itemCount == 0) {
            idle()
            i++
        }
        val view = fragment.view
        view!!.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, 1080, 1920)
        idle()
        return list
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        try {
            Thread.sleep(25)
        } catch (e: InterruptedException) {
            throw AssertionError(e)
        }
    }
}
