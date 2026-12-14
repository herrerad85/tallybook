package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Calendar
import java.util.Date

class ReportLedger(private val context: Context) {

    companion object {

        const val CHECKING_START = 10000L
        const val SAVINGS_START = 5000L
        const val YEN_START = 700L

        const val SALARY = "salary"
        const val UNCONFIRMED = "unconfirmed"
        const val NOT_COUNTED = "not counted"
        const val HIDDEN_CATEGORY = "hidden category"
        const val HIDDEN_PARENT = "hidden parent"
        const val MOVE = "move"
        const val MOVE_WITH_FEE = "move with fee"
        const val SPLIT = "split"
        const val AFTER_NOW = "after now"
        const val SAVINGS_LUNCH = "savings lunch"
        const val TODAY_COFFEE = "today coffee"
        const val YEN_SALARY = "yen salary"

        val LEFT_OUT = setOf(UNCONFIRMED, NOT_COUNTED, HIDDEN_CATEGORY, HIDDEN_PARENT, AFTER_NOW)

        fun dayStart(daysAgo: Int): Date {
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.DAY_OF_MONTH, -daysAgo)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            return calendar.time
        }

        fun dayEnd(daysAgo: Int): Date {
            val calendar = Calendar.getInstance()
            calendar.time = dayStart(daysAgo)
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 59)
            calendar.set(Calendar.SECOND, 59)
            calendar.set(Calendar.MILLISECOND, 999)
            return calendar.time
        }

        private fun noon(daysAgo: Int): String {
            val calendar = Calendar.getInstance()
            calendar.time = dayStart(daysAgo)
            calendar.set(Calendar.HOUR_OF_DAY, 12)
            return DateUtils.getSQLDateTimeString(calendar.time)
        }
    }

    private val resolver: ContentResolver = context.contentResolver

    val checking = insertWallet("Checking", "EUR", CHECKING_START)
    val savings = insertWallet("Savings", "EUR", SAVINGS_START)
    val yen = insertWallet("Yen", "JPY", YEN_START)

    private val salary = insertCategory("Salary", Contract.CategoryType.INCOME, true, null)
    private val food = insertCategory("Food", Contract.CategoryType.EXPENSE, true, null)
    private val fuel = insertCategory("Fuel", Contract.CategoryType.EXPENSE, true, null)
    private val hidden = insertCategory("Hidden", Contract.CategoryType.EXPENSE, false, null)
    private val hiddenParent = insertCategory("Hidden parent", Contract.CategoryType.EXPENSE, false, null)
    private val shownChild = insertCategory("Shown child", Contract.CategoryType.EXPENSE, true, hiddenParent)

    init {
        insertTransaction(checking, salary, Contract.Direction.INCOME, 30000L, noon(10), SALARY, true, true)
        insertTransaction(checking, food, Contract.Direction.EXPENSE, 1500L, noon(5), UNCONFIRMED, false, true)
        insertTransaction(checking, food, Contract.Direction.EXPENSE, 1200L, noon(5), NOT_COUNTED, true, false)
        insertTransaction(checking, hidden, Contract.Direction.EXPENSE, 800L, noon(5), HIDDEN_CATEGORY, true, true)
        val split = insertTransaction(checking, food, Contract.Direction.EXPENSE, 4000L, noon(5), SPLIT, true, true)
        insertSplitPart(split, food, 1500L)
        insertSplitPart(split, fuel, 2500L)
        insertTransaction(checking, shownChild, Contract.Direction.EXPENSE, 600L, noon(3), HIDDEN_PARENT, true, true)
        insertTransfer(checking, savings, 2000L, 0L, noon(3), MOVE)
        insertTransaction(yen, salary, Contract.Direction.INCOME, 5000L, noon(3), YEN_SALARY, true, true)
        insertTransfer(checking, savings, 1000L, 100L, noon(1), MOVE_WITH_FEE)
        insertTransaction(savings, food, Contract.Direction.EXPENSE, 300L, noon(1), SAVINGS_LUNCH, true, true)
        insertTransaction(checking, food, Contract.Direction.EXPENSE, 250L, DateUtils.getSQLDateTimeString(dayStart(0)),
                TODAY_COFFEE, true, true)
        insertTransaction(checking, food, Contract.Direction.EXPENSE, 900L,
                DateUtils.getSQLDateTimeString(Date(System.currentTimeMillis() + 2 * 60 * 60 * 1000L)), AFTER_NOW, true, true)
    }

    private fun insertWallet(name: String, currency: String, startMoney: Long): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, SplitLedger.ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, startMoney)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String, type: Contract.CategoryType, showReport: Boolean, parent: Long?): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, SplitLedger.ICON)
        values.put(Contract.Category.TYPE, type.value)
        values.put(Contract.Category.SHOW_REPORT, showReport)
        if (parent != null) {
            values.put(Contract.Category.PARENT, parent)
        }
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun insertTransaction(wallet: Long, category: Long, direction: Int, money: Long, date: String,
                                  description: String, confirmed: Boolean, countInTotal: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, date)
        values.put(Contract.Transaction.DESCRIPTION, description)
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, wallet)
        values.put(Contract.Transaction.CONFIRMED, confirmed)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, countInTotal)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }

    private fun insertSplitPart(transaction: Long, category: Long, money: Long) {
        SplitLedger.database(context).execSQL("INSERT INTO transaction_splits (_transaction, split_category, " +
                "split_money, uuid, last_edit, deleted) VALUES (?, ?, ?, ?, 0, 0)",
                arrayOf<Any>(transaction, category, money, "split-$transaction-$category"))
    }

    private fun insertTransfer(from: Long, to: Long, money: Long, fee: Long, date: String, description: String) {
        val values = TransferContentValuesBuilder()
                .description(description)
                .date(date)
                .fromWalletId(from)
                .toWalletId(to)
                .taxWalletId(from)
                .fromMoney(money)
                .toMoney(money)
                .taxMoney(fee)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        resolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)
    }
}
