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

package com.oriondev.moneywallet.ui.fragment.primary

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.recyclerview.widget.LinearLayoutManager

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.BudgetPeriodCursor
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.BudgetCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.CursorListFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Date

/**
 * Created by andrea on 03/03/18.
 */
class BudgetListFragment : CursorListFragment(), BudgetCursorAdapter.ActionListener {

    companion object {

        private const val ARG_BUDGET_EXPIRED = "BudgetListFragment::Arguments::BudgetExpired"

        private const val PREVIOUS_PERIODS = 3

        @JvmStatic
        fun newInstance(expired: Boolean): BudgetListFragment {
            val arguments = Bundle()
            arguments.putBoolean(ARG_BUDGET_EXPIRED, expired)
            val fragment = BudgetListFragment()
            fragment.arguments = arguments
            return fragment
        }
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView) {
        recyclerView.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setEmptyText(R.string.message_no_budget_found)
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        return BudgetCursorAdapter(this)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        val arguments: Bundle? = arguments
        if (activity != null && arguments != null) {
            // unpack the argument bundle
            val expired = arguments.getBoolean(ARG_BUDGET_EXPIRED, true)
            // query the content provider
            val uri: Uri = DataContentProvider.CONTENT_BUDGETS
            val projection = arrayOf(
                    Contract.Budget.ID,
                    Contract.Budget.TYPE,
                    Contract.Budget.SHOWN_MONEY,
                    Contract.Budget.START_DATE,
                    Contract.Budget.END_DATE,
                    Contract.Budget.CATEGORY_ICON,
                    Contract.Budget.CATEGORY_NAME,
                    Contract.Budget.CATEGORY_TYPE,
                    Contract.Budget.CURRENCY,
                    Contract.Budget.PROGRESS,
                    Contract.Budget.RULE,
                    Contract.Budget.RULE_START,
                    Contract.Budget.CATEGORY_IDS,
                    Contract.Budget.WALLET_IDS
            )
            var selection: String
            val selectionArgs: Array<String>?
            val currentWallet = PreferenceManager.getCurrentWallet()
            if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                selection = Contract.Budget.HAS_WALLET_IN_TOTAL + " = 1 AND "
                selectionArgs = null
            } else {
                selection = Contract.Budget.WALLET_IDS + " LIKE '%<'||?||'>%' AND "
                selectionArgs = arrayOf(currentWallet.toString())
            }
            var sortOrder = Contract.Budget.END_DATE
            if (expired) {
                selection += Contract.Budget.END_DATE + " < DATE('now', 'localtime')"
                sortOrder += " DESC"
            } else {
                selection += Contract.Budget.END_DATE + " >= DATE('now', 'localtime')"
                if (PreferenceManager.isBudgetSortEndDateEnabled()) {
                    sortOrder += " ASC, " + Contract.Budget.ID + " ASC"
                } else {
                    val progress = "ABS(COALESCE(" + Contract.Budget.PROGRESS + ", 0))"
                    sortOrder = "CASE WHEN (" + Contract.Budget.TYPE + " = " + Contract.BudgetType.EXPENSES.value +
                            " OR (" + Contract.Budget.TYPE + " = " + Contract.BudgetType.CATEGORY.value + " AND " +
                            Contract.Budget.CATEGORY_TYPE + " = " + Contract.CategoryType.EXPENSE.value + ")) AND " +
                            progress + " > " + Contract.Budget.SHOWN_MONEY + " THEN 0 ELSE 1 END ASC, CASE WHEN " +
                            Contract.Budget.SHOWN_MONEY + " > 0 THEN CAST(" + progress + " AS REAL) / " +
                            Contract.Budget.SHOWN_MONEY + " END DESC, " + sortOrder + " ASC, " +
                            Contract.Budget.ID + " ASC"
                }
                if (PreferenceManager.isBudgetPreviousPeriodsEnabled()) {
                    return WrappedCursorLoader(activity, uri, projection, selection, selectionArgs, sortOrder)
                }
            }
            return CursorLoader(activity, uri, projection, selection, selectionArgs, sortOrder)
        }
        throw IllegalStateException("Activity or arguments is null")
    }

    private class WrappedCursorLoader : CursorLoader {

        companion object {

            private fun getPreviousPeriods(cursor: Cursor, indexStartDate: Int, indexRule: Int, indexRuleStart: Int,
                                           today: Date): List<Array<Date>>? {
                val rule: String? = cursor.getString(indexRule)
                if (rule == null) {
                    return null
                }
                val startDate: Date
                val ruleStart: Date
                try {
                    startDate = DateUtils.getDateFromSQLDateString(cursor.getString(indexStartDate))
                    val ruleStartString: String? = cursor.getString(indexRuleStart)
                    ruleStart = if (ruleStartString != null) DateUtils.getDateFromSQLDateString(ruleStartString) else startDate
                } catch (e: RuntimeException) {
                    Log.w("BudgetListFragment", "Budget rule start does not parse", e)
                    return null
                }
                val date = if (DateUtils.getCalendarDaysBetween(today, startDate) > 0) today else startDate
                val periods: List<Array<Date>>
                try {
                    periods = RecurrenceSetting.periodsBefore(rule, ruleStart, date, PREVIOUS_PERIODS)
                } catch (e: RuntimeException) {
                    Log.w("BudgetListFragment", "Budget rule does not give its previous periods", e)
                    return null
                }
                if (periods.size < PREVIOUS_PERIODS) {
                    return null
                }
                return periods
            }
        }

        internal constructor(context: Context, uri: Uri, projection: Array<String>?, selection: String?,
                             selectionArgs: Array<String>?, sortOrder: String?) : super(context, uri, projection, selection, selectionArgs, sortOrder)

        override fun loadInBackground(): Cursor? {
            val cursor = super.loadInBackground()
            if (cursor == null) {
                return null
            }
            val indexType = cursor.getColumnIndex(Contract.Budget.TYPE)
            val indexStartDate = cursor.getColumnIndex(Contract.Budget.START_DATE)
            val indexRule = cursor.getColumnIndex(Contract.Budget.RULE)
            val indexRuleStart = cursor.getColumnIndex(Contract.Budget.RULE_START)
            val indexCategoryIds = cursor.getColumnIndex(Contract.Budget.CATEGORY_IDS)
            val indexWalletIds = cursor.getColumnIndex(Contract.Budget.WALLET_IDS)
            val periodStartDates = arrayOfNulls<Array<Date?>>(cursor.count)
            val periodProgress = arrayOfNulls<LongArray>(cursor.count)
            val today = Date()
            var position = -1
            while (cursor.moveToPosition(++position)) {
                val periods = getPreviousPeriods(cursor, indexStartDate, indexRule, indexRuleStart, today)
                if (periods == null) {
                    continue
                }
                val progress = getPeriodProgress(cursor, periods, indexType, indexCategoryIds, indexWalletIds)
                if (progress == null) {
                    continue
                }
                val starts = arrayOfNulls<Date>(periods.size)
                for (i in 0 until periods.size) {
                    starts[i] = periods[i][0]
                }
                periodStartDates[position] = starts
                periodProgress[position] = progress
            }
            cursor.moveToPosition(-1)
            return BudgetPeriodCursor(cursor, periodStartDates, periodProgress)
        }

        private fun getPeriodProgress(cursor: Cursor, periods: List<Array<Date>>, indexType: Int, indexCategoryIds: Int,
                                      indexWalletIds: Int): LongArray? {
            val selectionArgs = arrayOfNulls<String>(3 + 2 * periods.size)
            selectionArgs[0] = cursor.getInt(indexType).toString()
            selectionArgs[1] = cursor.getString(indexCategoryIds)
            selectionArgs[2] = cursor.getString(indexWalletIds)
            for (i in 0 until periods.size) {
                selectionArgs[3 + 2 * i] = DateUtils.getSQLDateString(periods[i][0])
                selectionArgs[4 + 2 * i] = DateUtils.getSQLDateString(periods[i][1])
            }
            val progress = LongArray(periods.size)
            var counted = false
            val periodCursor: Cursor? = context.contentResolver.query(DataContentProvider.CONTENT_BUDGET_PERIOD_PROGRESS,
                    null, null, selectionArgs, null)
            if (periodCursor != null) {
                try {
                    var i = 0
                    while (i < progress.size && periodCursor.moveToNext()) {
                        progress[i] = periodCursor.getLong(periodCursor.getColumnIndexOrThrow(Contract.Budget.PROGRESS))
                        counted = counted or (progress[i] > 0L)
                        i++
                    }
                } finally {
                    periodCursor.close()
                }
            }
            return if (counted) progress else null
        }
    }

    override fun onBudgetClick(id: Long) {
        val activity: Activity? = activity
        if (activity != null) {
            val intent = Intent(LocalAction.ACTION_ITEM_CLICK)
            intent.putExtra(Message.ITEM_ID, id)
            intent.putExtra(Message.ITEM_TYPE, Message.TYPE_BUDGET)
            LocalBroadcastManager.getInstance(activity).sendBroadcast(intent)
        }
    }

    override fun shouldRefreshOnCurrentWalletChange(): Boolean {
        // this fragment content is dependant on the current
        // wallet when the loader is created, so the query
        // operation must be recreated from the beginning.
        return true
    }
}
