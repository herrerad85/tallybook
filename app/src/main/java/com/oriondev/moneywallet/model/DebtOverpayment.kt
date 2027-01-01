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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.TransactionEditorRules
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader

import java.util.Date

/**
 * The extra of a payment that takes its debt past its total, with what a new debt of the other
 * kind for that money starts with. The name and the icon are the ones of the debt, the rest is the
 * payment's own.
 */
class DebtOverpayment private constructor(val extra: Long, val type: Contract.DebtType, val description: String?,
                                          val icon: Icon?, val date: Date, val wallet: Wallet, val place: Place?,
                                          val note: String?) {

    companion object {

        /**
         * The extra of a payment about to be saved.
         *
         * @param contentValues values the transaction editor writes.
         * @param categoryTag tag of the category in those values.
         * @param storedId id of the stored row the values replace, null for a new one.
         * @return the extra, or null when the row is not a payment that counts today or the debt is
         *         not over once it is saved.
         */
        fun readExtra(contentResolver: ContentResolver, contentValues: ContentValues, categoryTag: String?,
                      storedId: Long?): Long? {
            val debtId = contentValues.getAsLong(Contract.Transaction.DEBT_ID) ?: return null
            val payment = Payment(
                    debtId,
                    contentValues.getAsLong(Contract.Transaction.MONEY),
                    contentValues.getAsInteger(Contract.Transaction.DIRECTION),
                    contentValues.getAsInteger(Contract.Transaction.TYPE),
                    categoryTag,
                    contentValues.getAsBoolean(Contract.Transaction.CONFIRMED),
                    contentValues.getAsString(Contract.Transaction.DATE)
            )
            val stored = if (storedId == null) null else queryPayment(contentResolver, storedId)?.use { cursor ->
                if (cursor.moveToFirst()) readPayment(cursor) else null
            }
            return queryDebt(contentResolver, debtId)?.use { debt ->
                if (debt.moveToFirst()) extraOf(debt, payment, stored) else null
            }
        }

        /**
         * The extra of a stored payment.
         *
         * @return the overpayment, or null when the payment or its debt is not found, or when there
         *         is no extra.
         */
        fun read(contentResolver: ContentResolver, paymentId: Long): DebtOverpayment? {
            return queryPayment(contentResolver, paymentId)?.use { cursor ->
                if (cursor.moveToFirst()) readOverpayment(contentResolver, cursor) else null
            }
        }

        private fun readOverpayment(contentResolver: ContentResolver, cursor: Cursor): DebtOverpayment? {
            val payment = readPayment(cursor)
            val debtId = payment.debtId ?: return null
            return queryDebt(contentResolver, debtId)?.use { debt ->
                val extra = if (debt.moveToFirst()) extraOf(debt, payment, payment) else null
                if (extra == null) null else DebtOverpayment(
                        extra,
                        if (payment.direction == Contract.Direction.EXPENSE) Contract.DebtType.CREDIT else Contract.DebtType.DEBT,
                        debt.getString(debt.getColumnIndexOrThrow(Contract.Debt.DESCRIPTION)),
                        IconLoader.parse(debt.getString(debt.getColumnIndexOrThrow(Contract.Debt.ICON))),
                        DateUtils.getDateFromSQLDateTimeString(payment.date),
                        readWallet(cursor),
                        readPlace(cursor),
                        cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.NOTE))
                )
            }
        }

        private fun extraOf(debt: Cursor, payment: Payment, stored: Payment?): Long? {
            val debtType = debt.getInt(debt.getColumnIndexOrThrow(Contract.Debt.TYPE))
            val now = DateUtils.getSQLDateTimeString(Date())
            if (!payment.isPaid(debtType) || !payment.counts(now)) {
                return null
            }
            var paid = debt.getLong(debt.getColumnIndexOrThrow(Contract.Debt.PROGRESS)) + payment.signedMoney
            var total = debt.getLong(debt.getColumnIndexOrThrow(Contract.Debt.MONEY)) +
                    debt.getLong(debt.getColumnIndexOrThrow(Contract.Debt.ADDED))
            if (stored != null && stored.debtId == payment.debtId && stored.counts(now)) {
                if (stored.isPaid(debtType)) {
                    paid -= stored.signedMoney
                }
                if (stored.isAdded(debtType)) {
                    total -= stored.money
                }
            }
            val extra = Math.min(payment.money, Math.abs(paid) - Math.abs(total))
            return if (total != 0L && extra > 0L) extra else null
        }

        private fun queryDebt(contentResolver: ContentResolver, debtId: Long): Cursor? {
            val projection = arrayOf(
                    Contract.Debt.TYPE,
                    Contract.Debt.DESCRIPTION,
                    Contract.Debt.ICON,
                    Contract.Debt.MONEY,
                    Contract.Debt.ADDED,
                    Contract.Debt.PROGRESS
            )
            return contentResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debtId),
                    projection, null, null, null)
        }

        private fun queryPayment(contentResolver: ContentResolver, paymentId: Long): Cursor? {
            val projection = arrayOf(
                    Contract.Transaction.DEBT_ID,
                    Contract.Transaction.MONEY,
                    Contract.Transaction.DIRECTION,
                    Contract.Transaction.TYPE,
                    Contract.Transaction.CATEGORY_TAG,
                    Contract.Transaction.CONFIRMED,
                    Contract.Transaction.DATE,
                    Contract.Transaction.WALLET_ID,
                    Contract.Transaction.WALLET_NAME,
                    Contract.Transaction.WALLET_ICON,
                    Contract.Transaction.WALLET_CURRENCY,
                    Contract.Transaction.PLACE_ID,
                    Contract.Transaction.PLACE_NAME,
                    Contract.Transaction.PLACE_ICON,
                    Contract.Transaction.PLACE_ADDRESS,
                    Contract.Transaction.PLACE_LATITUDE,
                    Contract.Transaction.PLACE_LONGITUDE,
                    Contract.Transaction.NOTE
            )
            return contentResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, paymentId),
                    projection, null, null, null)
        }

        private fun readPayment(cursor: Cursor): Payment {
            val indexDebt = cursor.getColumnIndexOrThrow(Contract.Transaction.DEBT_ID)
            return Payment(
                    if (cursor.isNull(indexDebt)) null else cursor.getLong(indexDebt),
                    cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.MONEY)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.DIRECTION)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.TYPE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.CATEGORY_TAG)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.CONFIRMED)) == 1,
                    cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.DATE))
            )
        }

        private fun readWallet(cursor: Cursor): Wallet {
            return Wallet(
                    cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_ID)),
                    cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_NAME)),
                    IconLoader.parse(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_ICON))),
                    CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_CURRENCY))),
                    0L, 0L
            )
        }

        private fun readPlace(cursor: Cursor): Place? {
            val indexPlace = cursor.getColumnIndexOrThrow(Contract.Transaction.PLACE_ID)
            if (cursor.isNull(indexPlace)) {
                return null
            }
            val indexLatitude = cursor.getColumnIndexOrThrow(Contract.Transaction.PLACE_LATITUDE)
            val indexLongitude = cursor.getColumnIndexOrThrow(Contract.Transaction.PLACE_LONGITUDE)
            return Place(
                    cursor.getLong(indexPlace),
                    cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.PLACE_NAME)),
                    IconLoader.parse(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.PLACE_ICON))),
                    cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.PLACE_ADDRESS)),
                    if (cursor.isNull(indexLatitude)) null else cursor.getDouble(indexLatitude),
                    if (cursor.isNull(indexLongitude)) null else cursor.getDouble(indexLongitude)
            )
        }
    }

    private class Payment(val debtId: Long?, val money: Long, val direction: Int, val type: Int,
                          val categoryTag: String?, val confirmed: Boolean, val date: String) {

        val signedMoney: Long
            get() = if (direction == Contract.Direction.INCOME) money else -money

        fun counts(now: String): Boolean {
            return confirmed && !DateUtils.isDatedAhead(date, now)
        }

        fun isPaid(debtType: Int): Boolean {
            return TransactionEditorRules.isDebtPaymentTag(categoryTag)
                    || (type == Contract.TransactionType.STANDARD && direction == debtType)
        }

        fun isAdded(debtType: Int): Boolean {
            return type == Contract.TransactionType.STANDARD && direction != debtType
        }
    }
}
