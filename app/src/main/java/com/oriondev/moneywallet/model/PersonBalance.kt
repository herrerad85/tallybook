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

package com.oriondev.moneywallet.model

import android.database.Cursor

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor

/**
 * The money left on the debts of a cursor, a debt as money to pay and a credit as money to
 * receive. Each of the three amounts holds every currency with money left, at zero where it has
 * none.
 */
class PersonBalance(cursor: Cursor) {

    val toReceive = Money()
    val toPay = Money()
    val net = Money()

    init {
        val indexType = cursor.getColumnIndex(Contract.Debt.TYPE)
        val indexCurrency = cursor.getColumnIndex(Contract.Debt.WALLET_CURRENCY)
        val indexMoney = cursor.getColumnIndex(Contract.Debt.MONEY)
        val indexAdded = cursor.getColumnIndex(Contract.Debt.ADDED)
        val indexProgress = cursor.getColumnIndex(Contract.Debt.PROGRESS)
        cursor.moveToPosition(-1)
        while (cursor.moveToNext()) {
            val left = DebtHeaderCursor.getMoneyLeft(cursor.getLong(indexMoney), cursor.getLong(indexAdded), cursor.getLong(indexProgress))
            if (left > 0L) {
                val currency: String? = cursor.getString(indexCurrency)
                val credit = Contract.DebtType.fromValue(cursor.getInt(indexType)) == Contract.DebtType.CREDIT
                toReceive.addMoney(currency, if (credit) left else 0L)
                toPay.addMoney(currency, if (credit) 0L else left)
            }
        }
        net.addMoney(toReceive)
        net.removeMoney(toPay)
    }
}
