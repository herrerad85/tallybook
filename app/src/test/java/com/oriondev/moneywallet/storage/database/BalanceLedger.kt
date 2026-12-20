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

package com.oriondev.moneywallet.storage.database

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context

import com.oriondev.moneywallet.utils.DateUtils

import java.util.Calendar
import java.util.Date

import org.junit.Assert.assertTrue

class BalanceLedger(private val context: Context) {

    companion object {

        fun dayStart(daysAgo: Int): Date {
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.DAY_OF_MONTH, -daysAgo)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            return calendar.time
        }

        fun noon(daysAgo: Int): String {
            val calendar = Calendar.getInstance()
            calendar.time = dayStart(daysAgo)
            calendar.set(Calendar.HOUR_OF_DAY, 12)
            return DateUtils.getSQLDateTimeString(calendar.time)
        }

        fun twoHoursAhead(): String {
            return DateUtils.getSQLDateTimeString(Date(System.currentTimeMillis() + 2 * 60 * 60 * 1000L))
        }
    }

    private val resolver: ContentResolver = context.contentResolver

    val salary = insertCategory("Salary", Contract.CategoryType.INCOME)
    val food = insertCategory("Food", Contract.CategoryType.EXPENSE)
    val fuel = insertCategory("Fuel", Contract.CategoryType.EXPENSE)

    fun insertWallet(name: String, startMoney: Long): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, SplitLedger.ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, startMoney)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String, type: Contract.CategoryType): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, SplitLedger.ICON)
        values.put(Contract.Category.TYPE, type.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    fun income(wallet: Long, money: Long, date: String, description: String): Long {
        return insertTransaction(wallet, salary, Contract.Direction.INCOME, money, date, description, true, true)
    }

    fun expense(wallet: Long, money: Long, date: String, description: String): Long {
        return insertTransaction(wallet, food, Contract.Direction.EXPENSE, money, date, description, true, true)
    }

    fun insertTransaction(wallet: Long, category: Long, direction: Int, money: Long, date: String,
                          description: String, confirmed: Boolean, countInTotal: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, date)
        values.put(Contract.Transaction.DESCRIPTION, description)
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, Contract.TransactionType.STANDARD)
        values.put(Contract.Transaction.WALLET_ID, wallet)
        values.put(Contract.Transaction.CONFIRMED, confirmed)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, countInTotal)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }

    fun insertSplitPart(transaction: Long, category: Long, money: Long) {
        SplitLedger.database(context).execSQL("INSERT INTO transaction_splits (_transaction, split_category, " +
                "split_money, uuid, last_edit, deleted) VALUES (?, ?, ?, ?, 0, 0)",
                arrayOf<Any>(transaction, category, money, "split-$transaction-$category"))
    }

    fun insertTransfer(from: Long, to: Long, money: Long, fee: Long, date: String, description: String) {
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

    fun drawerBalance(wallet: Long): Long {
        val projection = arrayOf(Contract.Wallet.START_MONEY, Contract.Wallet.TOTAL_MONEY)
        resolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, wallet), projection,
                null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getLong(0) + cursor.getLong(1)
        }
    }
}
