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

package com.oriondev.moneywallet.ui.fragment.base

import android.content.Intent
import android.database.Cursor
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView

import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.fragment.app.Fragment
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.PersonBalance
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor
import com.oriondev.moneywallet.ui.activity.DebtListActivity
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * What a person owes or is owed, in an inflated view_person_balance. The view is gone until the
 * figures of the person are loaded and while there is nothing left to pay or receive.
 */
class PersonBalanceStrip(private val mFragment: Fragment, private val mView: View) : LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val PERSON_BALANCE_LOADER_ID = 60003

        private const val DIVIDER_TEXT = " · "

        private val PROJECTION = arrayOf(
                Contract.Debt.TYPE,
                Contract.Debt.WALLET_CURRENCY,
                Contract.Debt.MONEY,
                Contract.Debt.ADDED,
                Contract.Debt.PROGRESS
        )
    }

    private val mNetTextView: TextView = mView.findViewById(R.id.person_balance_net_text_view)
    private val mBothSidesTextView: TextView = mView.findViewById(R.id.person_balance_both_sides_text_view)

    private var mPersonId = 0L
    private var mDebtType = Contract.DebtType.DEBT

    init {
        mView.setOnClickListener { openDebts() }
        ViewCompat.setAccessibilityDelegate(mView, object : AccessibilityDelegateCompat() {

            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.setClassName(Button::class.java.name)
                info.addAction(AccessibilityActionCompat(AccessibilityNodeInfoCompat.ACTION_CLICK, host.resources.getString(R.string.action_open)))
            }

        })
    }

    fun showPerson(personId: Long) {
        mPersonId = personId
        mView.visibility = View.GONE
        LoaderManager.getInstance(mFragment).restartLoader(PERSON_BALANCE_LOADER_ID, null, this)
    }

    private fun openDebts() {
        val intent = Intent(mFragment.activity, DebtListActivity::class.java)
        intent.putExtra(DebtListActivity.PERSON_ID, mPersonId)
        intent.putExtra(DebtListActivity.DEBT_TYPE, mDebtType)
        mFragment.startActivity(intent)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val selection = Contract.Debt.PEOPLE_IDS + " LIKE ? AND " +
                DebtHeaderCursor.SQL_GROUP + " = " + DebtHeaderCursor.HEADER_CURRENT
        return CursorLoader(mFragment.requireActivity(), DataContentProvider.CONTENT_DEBTS, PROJECTION,
                selection, arrayOf("%<$mPersonId>%"), null)
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        val balance = if (cursor != null) PersonBalance(cursor) else null
        if (balance == null || balance.net.numberOfCurrencies == 0) {
            mView.visibility = View.GONE
        } else {
            bind(balance)
            mView.visibility = View.VISIBLE
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        mView.visibility = View.GONE
    }

    private fun bind(balance: PersonBalance) {
        val formatter = MoneyFormatter.getInstance()
        formatter.setShowSymbolEnabled(false)
        val netLines = getNetLines(balance, formatter)
        val bothSides = getBothSides(balance, formatter)
        mNetTextView.text = netLines.joinToString("\n")
        mBothSidesTextView.text = bothSides.joinToString("\n") { it.joinToString(DIVIDER_TEXT) }
        mBothSidesTextView.visibility = if (bothSides.isEmpty()) View.GONE else View.VISIBLE
        mView.contentDescription = (netLines + bothSides.flatten() + mFragment.getString(R.string.all_wallets)).joinToString()
        mDebtType = if (balance.net.currencyMoneys.values.any { it < 0L }) Contract.DebtType.DEBT else Contract.DebtType.CREDIT
    }

    private fun getNetLines(balance: PersonBalance, formatter: MoneyFormatter): List<String> {
        val net = balance.net.currencyMoneys
        val unsigned = Money()
        for ((currency, money) in net) {
            unsigned.addMoney(currency, Math.abs(money))
        }
        val amounts = formatter.getNotTintedStrings(unsigned)
        return net.filterValues { it != 0L }
                .map { (currency, money) ->
                    mFragment.getString(if (money > 0L) R.string.person_balance_owes_you else R.string.person_balance_you_owe, amounts[currency])
                }
                .ifEmpty { listOf(mFragment.getString(R.string.person_balance_even)) }
    }

    private fun getBothSides(balance: PersonBalance, formatter: MoneyFormatter): List<List<String>> {
        val toReceive = formatter.getNotTintedStrings(balance.toReceive)
        val toPay = formatter.getNotTintedStrings(balance.toPay)
        return balance.net.currencies
                .filter { balance.toReceive.getMoney(it) > 0L && balance.toPay.getMoney(it) > 0L }
                .map {
                    listOf(mFragment.getString(R.string.header_debts_to_receive) + " " + toReceive[it],
                            mFragment.getString(R.string.header_debts_to_pay) + " " + toPay[it])
                }
    }
}
