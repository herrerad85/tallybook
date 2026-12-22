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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Calendar
import java.util.Date

class CompareMonthsLedger(context: Context) {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        fun periodStart(monthsBack: Int, firstDayOfMonth: Int): Date {
            val calendar = Calendar.getInstance()
            if (calendar.get(Calendar.DAY_OF_MONTH) < firstDayOfMonth) {
                calendar.add(Calendar.MONTH, -1)
            }
            calendar.set(Calendar.DAY_OF_MONTH, firstDayOfMonth)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            calendar.add(Calendar.MONTH, -monthsBack)
            return calendar.time
        }

        fun periodEnd(monthsBack: Int, firstDayOfMonth: Int): Date {
            return Date(periodStart(monthsBack - 1, firstDayOfMonth).time - 1)
        }

        fun day(monthsBack: Int, day: Int, firstDayOfMonth: Int, hour: Int): Date {
            val calendar = Calendar.getInstance()
            calendar.time = periodStart(monthsBack, firstDayOfMonth)
            calendar.add(Calendar.DAY_OF_MONTH, day - 1)
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            return calendar.time
        }
    }

    private val mResolver: ContentResolver = context.contentResolver

    fun wallet(name: String, currency: String, countInTotal: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, countInTotal)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    fun category(name: String, parent: Long?, type: Contract.CategoryType): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, type.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        if (parent != null) {
            values.put(Contract.Category.PARENT, parent)
        }
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    fun expense(wallet: Long, category: Long, money: Long, date: Date) {
        row(wallet, category, Contract.Direction.EXPENSE, money, date)
    }

    fun income(wallet: Long, category: Long, money: Long, date: Date) {
        row(wallet, category, Contract.Direction.INCOME, money, date)
    }

    fun transfer(from: Long, to: Long, money: Long, date: Date) {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(DateUtils.getSQLDateTimeString(date))
                .fromWalletId(from)
                .toWalletId(to)
                .taxWalletId(from)
                .fromMoney(money)
                .toMoney(money)
                .taxMoney(0L)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)
    }

    private fun row(wallet: Long, category: Long, direction: Int, money: Long, date: Date) {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(date))
        values.put(Contract.Transaction.DESCRIPTION, "Row")
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, wallet)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
    }
}
