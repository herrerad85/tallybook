package com.oriondev.moneywallet.background

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.utils.DateUtils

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

/**
 * The period summary sorts each row by its category tag. A transfer leg reaches the net and the
 * transfer figure but neither bar, while a transfer fee is money spent. Seen from one wallet, the
 * transfer figure is signed by the leg's direction.
 */
@RunWith(RobolectricTestRunner::class)
class PeriodDetailSummaryLoaderTest {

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
    fun transferLegsAndTheirFeeLandInTheirOwnFigures() {
        val wallet = insertWallet("Checking")
        val other = insertWallet("Savings")
        PreferenceManager.setCurrentWallet(mContext, wallet)
        insertIncome(wallet, 50L)
        insertTransfer(other, wallet, 300L, 0L)
        insertTransfer(wallet, other, 100L, 10L)

        val data = PeriodDetailSummaryLoader(mContext,
                at(1, 0, 0, 0, 0), at(31, 23, 59, 59, 999),
                PeriodDetailSummaryLoader.GROUP_BY_YEAR).loadInBackground()!!

        assertEquals(1, data.getPeriodCount())
        val period = data.getPeriodMoney(0)
        assertEquals("only the ordinary income is earned", 50L, period.getIncomes().getMoney("EUR"))
        assertEquals("only the fee is spent", 10L, period.getExpenses().getMoney("EUR"))
        assertEquals("300 in and 100 out", 200L, period.getTransfers().getMoney("EUR"))
        assertEquals(240L, period.getNetIncomes().getMoney("EUR"))
        assertEquals(240L, data.getNetIncomes().getMoney("EUR"))
    }

    @Test
    fun theYearlyBarsBreakAtTheFirstOfJanuaryAcrossALeapYear() {
        assertEquals(listOf(
                "2023-06-01 00:00:00.000 2023-12-31 23:59:59.999",
                "2024-01-01 00:00:00.000 2024-12-31 23:59:59.999",
                "2025-01-01 00:00:00.000 2025-05-10 23:59:59.000"
        ), periods(PeriodDetailSummaryLoader.GROUP_BY_YEAR, "2023-06-01 00:00:00", "2025-05-10 23:59:59"))
    }

    @Test
    fun withJalaliARangeNotAlignedToItsMonthsOpensAndClosesWithAShortBar() = JalaliInTehran.run {
        PreferenceManager.setCurrentFirstDayOfMonth(1)
        assertEquals(listOf(
                "2026-02-01 00:00:00.000 2026-02-19 23:59:59.999",
                "2026-02-20 00:00:00.000 2026-03-20 23:59:59.999",
                "2026-03-21 00:00:00.000 2026-04-20 23:59:59.999",
                "2026-04-21 00:00:00.000 2026-05-10 23:59:59.000"
        ), periods(PeriodDetailSummaryLoader.GROUP_BY_MONTH, "2026-02-01 00:00:00", "2026-05-10 23:59:59"))
    }

    @Test
    fun withJalaliOnTheFifteenthEachBarStartsOnThe15thOfTheJalaliMonth() = JalaliInTehran.run {
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        assertEquals(listOf(
                "2026-02-01 00:00:00.000 2026-02-03 23:59:59.999",
                "2026-02-04 00:00:00.000 2026-03-05 23:59:59.999",
                "2026-03-06 00:00:00.000 2026-04-03 23:59:59.999",
                "2026-04-04 00:00:00.000 2026-05-04 23:59:59.999",
                "2026-05-05 00:00:00.000 2026-05-10 23:59:59.000"
        ), periods(PeriodDetailSummaryLoader.GROUP_BY_MONTH, "2026-02-01 00:00:00", "2026-05-10 23:59:59"))
    }

    @Test
    fun withJalaliTheYearlyBarsBreakAtNowruz() = JalaliInTehran.run {
        assertEquals(listOf(
                "2024-06-01 00:00:00.000 2025-03-20 23:59:59.999",
                "2025-03-21 00:00:00.000 2026-03-20 23:59:59.999",
                "2026-03-21 00:00:00.000 2026-05-10 23:59:59.000"
        ), periods(PeriodDetailSummaryLoader.GROUP_BY_YEAR, "2024-06-01 00:00:00", "2026-05-10 23:59:59"))
    }

    @Test
    fun inNuukAGregorianMonthWhoseLastHourIsSkippedEndsBeforeOneOClockOfTheNextDay() = JalaliInTehran.run {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        PreferenceManager.setCurrentFirstDayOfMonth(28)
        TimeZone.setDefault(TimeZone.getTimeZone("America/Nuuk"))
        assertEquals(listOf(
                "2027-02-28 00:00:00.000 2027-03-28 00:59:59.999",
                "2027-03-28 01:00:00.000 2027-04-27 23:59:59.000"
        ), periods(PeriodDetailSummaryLoader.GROUP_BY_MONTH, "2027-02-28 00:00:00", "2027-04-27 23:59:59"))
    }

    private fun periods(groupType: Int, start: String, end: String): List<String> {
        val data = PeriodDetailSummaryLoader(mContext, DateUtils.getDateFromSQLDateTimeString(start),
                DateUtils.getDateFromSQLDateTimeString(end), groupType).loadInBackground()!!
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH)
        return (0 until data.getPeriodCount()).map {
            val period = data.getPeriodMoney(it)
            format.format(period.getStartDate()) + " " + format.format(period.getEndDate())
        }
    }

    private fun at(day: Int, hour: Int, minute: Int, second: Int, millisecond: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, day, hour, minute, second)
        calendar.set(Calendar.MILLISECOND, millisecond)
        return calendar.time
    }

    private fun midMonth(): String {
        return DateUtils.getSQLDateTimeString(at(15, 12, 0, 0, 0))
    }

    private fun insertWallet(name: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertIncome(walletId: Long, money: Long) {
        val category = ContentValues()
        category.put(Contract.Category.NAME, "Salary")
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, Contract.CategoryType.INCOME.value)
        category.put(Contract.Category.SHOW_REPORT, true)
        val categoryId = ContentUris.parseId(
                mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, midMonth())
        values.put(Contract.Transaction.DESCRIPTION, "Pay")
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.INCOME)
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
