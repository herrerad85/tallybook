package com.oriondev.moneywallet.storage.database.legacy

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.collection.LongSparseArray
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

import java.io.File
import java.util.Calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class LegacyRecurrenceImportTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
    }

    @Test
    fun aRepeatThatHasNotPostedYetIsNextDueOnItsStartDate() {
        assertEquals(listOf(day(5), day(5)), importDaily(day(5), null))
    }

    @Test
    fun aRepeatThatHasPostedIsNextDueTheDayAfterItsLastRow() {
        assertEquals(listOf(day(-1), day(0)), importDaily(day(-3), day(-1)))
    }

    @Test
    fun aRepeatWhoseRowsWereDeletedIsNextDueTheDayAfterItsLastRow() {
        assertEquals(listOf(day(-1), day(0)), importDaily(day(-3), day(-1), 1))
    }

    @Test
    fun aRepeatWhoseFirstDateIsAfterItsStartIsStoredAsNotPosted() {
        val next = DateUtils.addDays(Calendar.getInstance(), 6)
        val weekday = DateUtils.getCalendar(next).get(Calendar.DAY_OF_WEEK) - 1
        assertEquals(listOf(day(6), day(6)), importRepeat("1;1;0;$weekday;2;0;${day(5)};${day(5)}", null, 0))
    }

    @Test
    fun aMonthlyRepeatIsGregorianWithTheJalaliCalendarChosen() = JalaliInTehran.run {
        importRepeat("2;1;0;;2;0;2025-09-22;2025-09-22", "2025-10-22", 0)
        assertStoredRepeat("FREQ=MONTHLY;BYMONTHDAY=22", "2025-09-22", "2025-11-22")
    }

    @Test
    fun aMonthlyRepeatOnThe31stIsGregorianWithTheJalaliCalendarChosen() = JalaliInTehran.run {
        importRepeat("2;2;0;;1;5;2025-10-31;2025-10-31", "2025-12-31", 0)
        assertStoredRepeat("FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=31,-1;BYSETPOS=1;COUNT=5", "2025-10-31", "2026-02-28")
    }

    private fun assertStoredRepeat(rule: String, start: String, next: String) {
        val columns = arrayOf(Contract.RecurrentTransaction.RULE, Contract.RecurrentTransaction.START_DATE,
                Contract.RecurrentTransaction.NEXT_OCCURRENCE)
        mContext.contentResolver.query(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, columns, null, null, null)!!.use {
            assertTrue(it.moveToFirst())
            assertEquals(listOf(rule, start, next), listOf(it.getString(0), it.getString(1), it.getString(2)))
        }
    }

    private fun importDaily(start: String, posted: String?, deleted: Int = 0): List<String?> {
        return importRepeat("0;1;0;;2;0;$start;$start", posted, deleted)
    }

    private fun importRepeat(encodedInfo: String, posted: String?, deleted: Int): List<String?> {
        val file = File(folder.root, "legacy.db")
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        legacy.execSQL("CREATE TABLE recurring_table (recurring_id INTEGER, recurring_description TEXT, " +
                "recurring_wallet_id INTEGER, recurring_category INTEGER, recurring_import INTEGER, " +
                "recurring_encoded_info TEXT, recurring_UUID TEXT, recurring_deleted INTEGER)")
        legacy.execSQL("CREATE TABLE transaction_table (transaction_date TEXT, transaction_recurrent INTEGER, " +
                "transaction_deleted INTEGER)")
        legacy.execSQL("INSERT INTO recurring_table VALUES (7, 'Rent', 1, 1, 1000, '$encodedInfo', 'r7', 0)")
        if (posted != null) {
            legacy.execSQL("INSERT INTO transaction_table VALUES ('$posted', 7, $deleted)")
        }
        legacy.close()
        val importer = LegacyDatabaseImporter(file)
        ReflectionHelpers.getField<LongSparseArray<Long>>(importer, "mCacheWallet").put(1L, insertWallet())
        ReflectionHelpers.getField<LongSparseArray<Long>>(importer, "mCacheCategory").put(1L, insertCategory())
        importer.importRecurrentTransactions(mContext.contentResolver)
        importer.close()
        val columns = arrayOf(Contract.RecurrentTransaction.LAST_OCCURRENCE, Contract.RecurrentTransaction.NEXT_OCCURRENCE)
        mContext.contentResolver.query(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, columns, null, null, null)!!.use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.count)
            return listOf(it.getString(0), it.getString(1))
        }
    }

    private fun insertWallet(): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "A")
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mContext.contentResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, "Groceries")
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(mContext.contentResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun day(days: Int): String {
        return DateUtils.getSQLDateString(DateUtils.addDays(Calendar.getInstance(), days))
    }

    private companion object {
        const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }
}
