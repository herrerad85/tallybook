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

import android.content.Context

import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.MoneyScale
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Date

/**
 * The balance of the wallet, or of the wallets counted in the total, at the end of each period,
 * one line per currency of those wallets. It counts the rows the drawer counts, whatever the
 * Overview mode and wherever its start date falls, so the last point equals the drawer.
 * A period that starts after now gets no point, and with no period started there is no data.
 */
class OverviewBalanceHistory(private val mContext: Context, private val mWalletId: Long, private val mPeriodMoneyList: List<PeriodMoney>) {

    fun load(): LineData? {
        val now = Date()
        val startedPeriods = mPeriodMoneyList.takeWhile { DateUtils.isBeforeEqual(it.getStartDate(), now) }
        if (startedPeriods.isEmpty()) {
            return null
        }
        val walletSelection: String
        val selectionArgs: Array<String>?
        if (mWalletId == PreferenceManager.TOTAL_WALLET_ID) {
            walletSelection = Contract.Wallet.COUNT_IN_TOTAL + " = 1"
            selectionArgs = null
        } else {
            walletSelection = Contract.Wallet.ID + " = ?"
            selectionArgs = arrayOf(mWalletId.toString())
        }
        val balance = Money()
        val walletProjection = arrayOf(Contract.Wallet.CURRENCY, Contract.Wallet.START_MONEY)
        mContext.contentResolver.query(DataContentProvider.CONTENT_WALLETS, walletProjection, walletSelection, selectionArgs, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                balance.addMoney(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.CURRENCY)),
                        cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Wallet.START_MONEY)))
            }
        }
        val currencies = balance.currencies.toList()
        val entryLists = currencies.map { ArrayList<Entry>() }
        val cursor = mContext.contentResolver.query(DataContentProvider.CONTENT_TRANSACTION_DAY_SUMS, null, null, arrayOf(mWalletId.toString()), null)
                ?: return null
        cursor.use {
            cursor.moveToFirst()
            for ((index, period) in startedPeriods.withIndex()) {
                while (!cursor.isAfterLast) {
                    val date = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.DATE)))
                    if (!DateUtils.isBeforeEqual(date, period.getEndDate())) {
                        break
                    }
                    val currency = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_CURRENCY))
                    val money = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.MONEY))
                    balance.addMoney(currency, money)
                    cursor.moveToNext()
                }
                for (k in currencies.indices) {
                    val decimals = CurrencyManager.getDecimals(CurrencyManager.getCurrency(currencies[k]))
                    val value = MoneyScale.toHumanAmount(balance.getMoney(currencies[k]), decimals).toFloat()
                    entryLists[k].add(Entry(index.toFloat(), value))
                }
            }
        }
        val dataSets: MutableList<ILineDataSet> = ArrayList()
        for (k in currencies.indices) {
            val dataSet = LineDataSet(entryLists[k], mContext.getString(R.string.hint_balance_currency, currencies[k]))
            val color = OverviewDataLoader.COLOR_PALETTE[(k + 1) % OverviewDataLoader.COLOR_PALETTE.size]
            dataSet.setColor(color)
            dataSet.setCircleColor(color)
            dataSet.setCircleRadius(0.3f)
            dataSet.setLineWidth(1f)
            dataSets.add(dataSet)
        }
        if (dataSets.isEmpty()) {
            return null
        }
        return LineData(dataSets)
    }
}
