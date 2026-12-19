/*
 * Copyright (c) 2018.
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

package com.oriondev.moneywallet.ui.activity

import com.oriondev.moneywallet.storage.database.Contract

import java.io.Serializable

/**
 * What the transaction editor decides, apart from the screen it decides it on. Plain values in
 * and plain values out, so each rule can be driven from a JVM test instead of being pinned by
 * matching the text of the activity.
 *
 * The editor keeps the loading. Every branch of it chooses which row to read and reading takes a
 * content resolver, so what lives here is only what is decided once the values are in hand.
 *
 * It carries the six pieces of state the editor holds across a recreate. They travel as one
 * object under one bundle key, so the keys cannot collide with each other.
 */
class TransactionEditorRules : Serializable {

    companion object {

        private const val serialVersionUID = 1L

        const val TYPE_STANDARD = 0
        const val TYPE_TRANSFER = 1
        const val TYPE_DEBT = 2
        const val TYPE_SAVING = 3
        const val TYPE_MODEL = 4

        const val DEBT_PAY = 1
        const val DEBT_RECEIVE = 2
        const val DEBT_PAY_IN_FULL = 3
        const val DEBT_RECEIVE_IN_FULL = 4
        const val DEBT_ADD_INTEREST_PAID = 5
        const val DEBT_ADD_INTEREST_RECEIVED = 6

        const val SAVING_DEPOSIT = 1
        const val SAVING_WITHDRAW = 2
        const val SAVING_WITHDRAW_EVERYTHING = 3

        /** Whether a category this row is filed under makes it a payment and not a debt's own row. */
        @JvmStatic
        fun isDebtPaymentTag(categoryTag: String?): Boolean {
            return Contract.CategoryTag.PAID_DEBT == categoryTag
                    || Contract.CategoryTag.PAID_CREDIT == categoryTag
        }

        /** Whether a category this row is filed under keeps it in the currency of its debt. */
        @JvmStatic
        fun isHeldToDebtCurrency(categoryTag: String?): Boolean {
            return isDebtPaymentTag(categoryTag)
                    || Contract.CategoryTag.DEBT_INTEREST == categoryTag
                    || Contract.CategoryTag.CREDIT_INTEREST == categoryTag
        }

        /**
         * The kind of debt an action names, for a launch that carries no debt row of its own. Answers
         * null for anything else, which is what a crafted intent naming no action gives.
         */
        @JvmStatic
        fun debtTypeFor(debtAction: Int): Contract.DebtType? {
            when (debtAction) {
                DEBT_PAY, DEBT_PAY_IN_FULL, DEBT_ADD_INTEREST_PAID ->
                    return Contract.DebtType.DEBT
                DEBT_RECEIVE, DEBT_RECEIVE_IN_FULL, DEBT_ADD_INTEREST_RECEIVED ->
                    return Contract.DebtType.CREDIT
                else ->
                    return null
            }
        }

        /** Only the in full actions open on an amount; pay and receive open on nothing. */
        @JvmStatic
        fun settlesInFull(debtAction: Int): Boolean {
            return debtAction == DEBT_PAY_IN_FULL || debtAction == DEBT_RECEIVE_IN_FULL
        }

        /**
         * What settling in full opens on, which is the figure the debt card shows as left to settle.
         * A debt's payments sum negative, hence the abs, and one paid past its target offers nothing.
         */
        @JvmStatic
        fun settleDebtPrefill(target: Long, progress: Long): Long {
            return Math.max(target - Math.abs(progress), 0L)
        }

        /**
         * The category a new debt row is filed under, or null when the kind is not known. The kind
         * comes from the debt row when it loads, so an interest action filed against a debt of the
         * other kind still lands under that debt's own interest category.
         */
        @JvmStatic
        fun debtCategoryTag(debtType: Contract.DebtType?, debtAction: Int): String? {
            if (debtType == null) {
                return null
            }
            val interest = debtAction == DEBT_ADD_INTEREST_PAID
                    || debtAction == DEBT_ADD_INTEREST_RECEIVED
            when (debtType) {
                Contract.DebtType.DEBT ->
                    return if (interest) Contract.CategoryTag.DEBT_INTEREST else Contract.CategoryTag.PAID_DEBT
                Contract.DebtType.CREDIT ->
                    return if (interest) Contract.CategoryTag.CREDIT_INTEREST else Contract.CategoryTag.PAID_CREDIT
                else ->
                    return null
            }
        }

        /**
         * The category a new saving row is filed under. Withdraw everything is a withdrawal, so the
         * two answer the same tag; the activity used to reach that by falling through one case into
         * the other, where a break left the tag null and the query below crashed the editor as it
         * opened.
         */
        @JvmStatic
        fun savingCategoryTag(savingAction: Int): String? {
            when (savingAction) {
                SAVING_DEPOSIT ->
                    return Contract.CategoryTag.SAVING_DEPOSIT
                SAVING_WITHDRAW, SAVING_WITHDRAW_EVERYTHING ->
                    return Contract.CategoryTag.SAVING_WITHDRAW
                else ->
                    return null
            }
        }

        /** Only withdraw everything empties the saving, so only it marks the saving complete. */
        @JvmStatic
        fun completesTheSaving(savingAction: Int): Boolean {
            return savingAction == SAVING_WITHDRAW_EVERYTHING
        }

        /**
         * The most a withdrawal may take. Held at nothing, since a saving already under zero on some
         * date from here on gives a negative figure and no amount at all would clear it.
         */
        @JvmStatic
        fun withdrawLimit(lowestBalance: Long): Long {
            return Math.max(lowestBalance, 0L)
        }

        /**
         * What withdraw everything opens on, which is the same figure the check applies when the save
         * is pressed, since the row it writes is dated now. A saving whose rows do not come back
         * offers nothing.
         */
        @JvmStatic
        fun withdrawEverythingPrefill(lowestBalance: Long?): Long {
            return if (lowestBalance != null) withdrawLimit(lowestBalance) else 0L
        }

        /** Whether an amount clears the ceiling. */
        @JvmStatic
        fun isWithinLimit(money: Long, limit: Long): Boolean {
            return money <= limit
        }

        /**
         * Whether a save is refused for having no amount: an amount of nothing on screen, unless the
         * row being edited is already stored at nothing.
         */
        @JvmStatic
        fun isAmountMissing(money: Long, storedMoney: Long?): Boolean {
            return money == 0L && (storedMoney == null || storedMoney != 0L)
        }

        /**
         * The ceiling is in the saving's own currency. A row sitting in a wallet held in another one
         * is not comparable with it as it stands and this screen converts nowhere else, so the check
         * steps aside instead of comparing amounts that do not mean the same thing. A saving that
         * gives back no row at all leaves its currency null and stops here too.
         */
        @JvmStatic
        fun ceilingApplies(savingCurrencyIso: String?, walletCurrencyIso: String?): Boolean {
            return savingCurrencyIso != null && walletCurrencyIso != null
                    && savingCurrencyIso == walletCurrencyIso
        }

        /**
         * Whether the row being edited is being kept or lowered on a date it does not move back from.
         * Such a save takes nothing the saving is not already giving, so it is never refused.
         *
         * Without this, two withdrawals that already have a saving under zero would freeze each
         * other, since neither can be lowered while the other one alone is more than the saving
         * holds, and deleting one would be the only way out. Moving a stored row earlier is a new
         * drain on the dates it moves across and is held to the ceiling like any other.
         */
        @JvmStatic
        fun isStoredWithdrawalKeptOrLowered(money: Long, date: String,
                                            storedMoney: Long, storedDate: String?): Boolean {
            return money <= storedMoney && date.compareTo(storedDate!!) >= 0
        }

        /** A withdrawal is the income half of the pair, since it pays money into the wallet. */
        @JvmStatic
        fun isWithdrawal(direction: Int): Boolean {
            return direction == Contract.Direction.INCOME
        }

        /**
         * A deposit that is not confirmed is left out, because landing takes being confirmed and
         * money that never arrives must not pay for a withdrawal that does. A withdrawal is counted
         * whether it is confirmed or not, for the mirror reason, that leaving it out hands out a
         * ceiling it can then take the saving under.
         */
        @JvmStatic
        fun countsTowardBalance(row: SavingRow): Boolean {
            return isWithdrawal(row.direction) || row.confirmed
        }

        /** A withdrawal takes the saving down and a deposit puts money in. */
        @JvmStatic
        fun signedAmount(row: SavingRow): Long {
            return if (isWithdrawal(row.direction)) -row.money else row.money
        }

        /**
         * The lowest a saving's balance reaches from a moment onwards, over the rows it already
         * carries.
         *
         * The rows are put in date order here rather than taken in the order they arrive, so the
         * answer does not depend on how the caller asked for them. A date this app writes is a fixed
         * width yyyy-MM-dd HH:mm:ss of ASCII, so comparing the strings is comparing the times, which
         * is the same order {@link Contract#lowestSavingBalanceFrom(long, String[], long[], String)}
         * compares against and the same order SQLite gives on that column.
         *
         * excludedId names the row being edited, whose own drain has to come out before the walk or
         * the row would be held against itself. A new row names nothing, since the id of a new item
         * is minus one and no row carries it.
         */
        @JvmStatic
        fun lowestSavingBalanceFrom(startMoney: Long, rows: List<SavingRow>,
                                    excludedId: Long, from: String): Long {
            val counted: MutableList<SavingRow> = ArrayList()
            for (row in rows) {
                if (row.id != excludedId && countsTowardBalance(row)) {
                    counted.add(row)
                }
            }
            counted.sortWith(object : Comparator<SavingRow> {

                override fun compare(left: SavingRow, right: SavingRow): Int {
                    return left.date!!.compareTo(right.date!!)
                }

            })
            val dates = arrayOfNulls<String>(counted.size)
            val signedMoney = LongArray(counted.size)
            for (i in 0 until counted.size) {
                dates[i] = counted[i].date
                signedMoney[i] = signedAmount(counted[i])
            }
            return Contract.lowestSavingBalanceFrom(startMoney, dates, signedMoney, from)
        }
    }

    private var mType: Int = TYPE_STANDARD
    private var mDebtId: Long? = null
    private var mSavingId: Long? = null
    private var mSavingCompleted: Boolean = false
    private var mHeldToDebtCurrency: Boolean = false
    private var mRecurrent: Boolean = false

    var type: Int
        get() {
            return mType
        }
        set(value) {
            mType = value
        }

    var debtId: Long?
        get() {
            return mDebtId
        }
        set(value) {
            mDebtId = value
        }

    var savingId: Long?
        get() {
            return mSavingId
        }
        set(value) {
            mSavingId = value
        }

    var isSavingCompleted: Boolean
        get() {
            return mSavingCompleted
        }
        set(value) {
            mSavingCompleted = value
        }

    var isHeldToDebtCurrency: Boolean
        get() {
            return mHeldToDebtCurrency
        }
        set(value) {
            mHeldToDebtCurrency = value
        }

    fun setRecurrent(recurrent: Boolean) {
        mRecurrent = recurrent
    }

    /**
     * Only a transaction standing on its own is split. A transfer leg, a debt row and a saving
     * row each carry their role in a category of their own. One a recurrence wrote is left whole
     * like the recurrence itself.
     */
    fun offersSplit(): Boolean {
        return mType == TYPE_STANDARD && mDebtId == null && mSavingId == null && !mRecurrent
    }

    /**
     * A debt row and a saving row are both filed under a category the editor picks for them, so
     * neither offers the field.
     */
    fun hidesCategoryField(): Boolean {
        return mType == TYPE_DEBT || mType == TYPE_SAVING
    }

    /**
     * A saving's progress is summed over the transactions filed against it with no currency
     * anywhere in that sum, so a row moved onto a wallet held in another currency is added at face
     * value and 500 euros count as 500 dollars.
     *
     * A debt's progress is summed the same way, but a payment keeps the field and is offered only
     * the wallets in the debt's currency instead, see limitsWalletsToDebtCurrency.
     */
    fun hidesWalletField(): Boolean {
        return mType == TYPE_SAVING
    }

    /**
     * A payment or an interest row may go to any wallet held in the currency of its debt. A debt's
     * master transaction carries the same TYPE_DEBT and is told apart only by its category, and
     * editing its wallet moves the debt itself through syncDebtOfMasterTransaction, so it is not
     * limited.
     */
    fun limitsWalletsToDebtCurrency(): Boolean {
        return (mType == TYPE_DEBT && mHeldToDebtCurrency) || (mType == TYPE_STANDARD && mDebtId != null)
    }

    /**
     * Whether the editor shows the field that links a plain transaction to a debt. A transfer leg,
     * a debt row, a saving row and a row a recurrence wrote never show it, and neither does a row
     * split into parts. Otherwise it shows while a debt is linked, or while some debt could be.
     *
     * @param splitParts whether the split editor holds any part.
     * @param eligibleDebts whether any debt can be offered for the wallet on screen.
     */
    fun offersDebtLink(splitParts: Boolean, eligibleDebts: Boolean): Boolean {
        return mType == TYPE_STANDARD && !mRecurrent && mSavingId == null && !splitParts
                && (mDebtId != null || eligibleDebts)
    }

    /** One row filed against a saving, as the walk above needs it. */
    class SavingRow(@JvmField val id: Long, @JvmField val date: String?, @JvmField val money: Long,
                    @JvmField val direction: Int, @JvmField val confirmed: Boolean)

}
