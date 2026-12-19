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

package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.annotation.VisibleForTesting
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.ui.activity.NewEditBudgetActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.TransactionListActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.Calendar
import java.util.Date

/**
 * Created by andrea on 03/04/18.
 */
class BudgetItemFragment : SecondaryPanelFragment(), LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val BUDGET_LOADER_ID = 53320
        private const val WALLETS_LOADER_ID = 53321
        private const val CATEGORY_BUDGETS_LOADER_ID = 53322

        @VisibleForTesting
        @JvmField
        internal var sToday: Long? = null

        private fun today(): Calendar {
            val today = Calendar.getInstance()
            if (sToday != null) {
                today.timeInMillis = sToday!!
            }
            DateUtils.setTime(today, 0, 0, 0, 0)
            return today
        }
    }

    private var mProgressLayout: View? = null
    private var mMainLayout: View? = null

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null

    private var mTypeTextView: TextView? = null
    private var mCategorySumTextView: TextView? = null
    private var mCategoryTextView: TextView? = null
    private var mStartDateTextView: TextView? = null
    private var mEndDateTextView: TextView? = null
    private var mSpentPerDayTextView: TextView? = null
    private var mWalletsTextView: TextView? = null

    private var mRecurrenceTextView: TextView? = null

    private var mCategorySumAsLimit: ContentValues? = null

    private var mCategorySum: Long? = null
    private var mUncoveredSum: Long? = null
    private var mCategorySumCurrency: CurrencyUnit? = null
    private val mCategoryBudgetNames: MutableList<String?> = ArrayList()
    private val mCategoryBudgetMoney: MutableList<Long> = ArrayList()

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_header_show_money_item, parent, true)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
    }

    override fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_panel_show_budget_item, parent, true)
        mProgressLayout = view.findViewById(R.id.secondary_panel_progress_wheel)
        mMainLayout = view.findViewById(R.id.secondary_panel_layout)
        mTypeTextView = view.findViewById(R.id.type_text_view)
        mCategorySumTextView = view.findViewById(R.id.category_sum_text_view)
        mCategoryTextView = view.findViewById(R.id.category_text_view)
        mRecurrenceTextView = view.findViewById(R.id.recurrence_text_view)
        mStartDateTextView = view.findViewById(R.id.start_date_text_view)
        mEndDateTextView = view.findViewById(R.id.end_date_text_view)
        mSpentPerDayTextView = view.findViewById(R.id.spent_per_day_text_view)
        mWalletsTextView = view.findViewById(R.id.wallets_text_view)
        mCategorySumTextView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                val activity: Activity? = activity
                if (activity != null && mCategorySumAsLimit != null) {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, itemId)
                    try {
                        activity.contentResolver.update(uri, mCategorySumAsLimit, null, null)
                    } catch (e: SQLiteDataException) {
                        ThemedDialog.buildMaterialDialog(activity)
                                .setTitle(R.string.title_error)
                                .setMessage(R.string.error_input_invalid_multiple_wallets)
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                    }
                }
            }

        })
    }

    override fun getTitle(): String? {
        return getString(R.string.title_fragment_item_budget)
    }

    override fun onInflateMenu(): Int {
        return R.menu.menu_list_edit_delete_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_show_transaction_list) {
            val intent = Intent(activity, TransactionListActivity::class.java)
            intent.putExtra(TransactionListActivity.BUDGET_ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_edit_item) {
            val intent = Intent(activity, NewEditBudgetActivity::class.java)
            intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
            intent.putExtra(NewEditItemActivity.ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_delete_item) {
            showDeleteDialog(activity)
        }
        return false
    }

    private fun showDeleteDialog(context: Context?) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_delete_budget)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, itemId)
                            val contentResolver = activity.contentResolver
                            contentResolver.delete(uri, null, null)
                            navigateBackSafely()
                            showItemId(0L)
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    override fun onShowItemId(itemId: Long) {
        setLoadingScreen(true)
        mCategorySum = null
        mUncoveredSum = null
        mCategoryBudgetNames.clear()
        mCategoryBudgetMoney.clear()
        LoaderManager.getInstance(this).restartLoader(BUDGET_LOADER_ID, null, this)
        LoaderManager.getInstance(this).restartLoader(WALLETS_LOADER_ID, null, this)
        LoaderManager.getInstance(this).restartLoader(CATEGORY_BUDGETS_LOADER_ID, null, this)
    }

    private fun setLoadingScreen(loading: Boolean) {
        if (loading) {
            mCurrencyTextView!!.setText(null)
            mMoneyTextView!!.setText(null)
            mTypeTextView!!.setText(null)
            mCategorySumTextView!!.setText(null)
            mCategoryTextView!!.setText(null)
            mStartDateTextView!!.setText(null)
            mEndDateTextView!!.setText(null)
            mSpentPerDayTextView!!.setText(null)
            mWalletsTextView!!.setText(null)
            mProgressLayout!!.visibility = View.VISIBLE
            mMainLayout!!.visibility = View.GONE
        } else {
            mProgressLayout!!.visibility = View.GONE
            mMainLayout!!.visibility = View.VISIBLE
        }
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, itemId)
            if (id == BUDGET_LOADER_ID) {
                val projection = arrayOf(
                        Contract.Budget.ID,
                        Contract.Budget.CURRENCY,
                        Contract.Budget.SHOWN_MONEY,
                        Contract.Budget.TYPE,
                        Contract.Budget.CATEGORY_NAME,
                        Contract.Budget.CATEGORY_TYPE,
                        Contract.Budget.START_DATE,
                        Contract.Budget.END_DATE,
                        Contract.Budget.PROGRESS,
                        Contract.Budget.RULE,
                        Contract.Budget.RULE_START,
                        Contract.Budget.TAG,
                        Contract.Budget.WALLET_IDS,
                        Contract.Budget.CATEGORY_SUM,
                        Contract.Budget.UNCOVERED_SUM
                )
                return CursorLoader(activity, uri, projection, null, null, null)
            } else if (id == WALLETS_LOADER_ID) {
                val projection = arrayOf(
                        "*"
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "wallets"), projection, null, null, null)
            } else if (id == CATEGORY_BUDGETS_LOADER_ID) {
                val projection = arrayOf(
                        "*"
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "category_budgets"), projection, null, null, null)
            }
        }
        throw IllegalStateException("Activity is null or the loader id is unknown")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        if (loader.id == BUDGET_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val iso: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.CURRENCY))
                val currency: CurrencyUnit? = CurrencyManager.getCurrency(iso)
                if (currency != null) {
                    mCurrencyTextView!!.setText(currency.symbol)
                } else {
                    mCurrencyTextView!!.setText("?")
                }
                val money: Long = cursor.getLong(cursor.getColumnIndex(Contract.Budget.SHOWN_MONEY))
                mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
                val sumIndex: Int = cursor.getColumnIndexOrThrow(Contract.Budget.CATEGORY_SUM)
                mCategorySumAsLimit = null
                if (cursor.isNull(sumIndex)) {
                    mCategorySum = null
                } else {
                    val sum: Long = cursor.getLong(sumIndex)
                    mCategorySum = sum
                    val tag: String? = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.TAG))
                    if (Contract.Budget.TAG_FOLLOWS_CATEGORIES != tag && sum != money) {
                        mCategorySumAsLimit = ContentValues()
                        mCategorySumAsLimit!!.put(Contract.Budget.TYPE, cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Budget.TYPE)))
                        mCategorySumAsLimit!!.put(Contract.Budget.START_DATE, cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.START_DATE)))
                        mCategorySumAsLimit!!.put(Contract.Budget.END_DATE, cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.END_DATE)))
                        mCategorySumAsLimit!!.put(Contract.Budget.WALLET_IDS, cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.WALLET_IDS)))
                        mCategorySumAsLimit!!.put(Contract.Budget.MONEY, sum)
                    }
                }
                val uncoveredIndex: Int = cursor.getColumnIndexOrThrow(Contract.Budget.UNCOVERED_SUM)
                mUncoveredSum = if (cursor.isNull(uncoveredIndex)) null else cursor.getLong(uncoveredIndex)
                mCategorySumCurrency = currency
                showCategoryBudgets()
                mCategorySumTextView!!.setClickable(mCategorySumAsLimit != null)
                val budgetType: Contract.BudgetType? = Contract.BudgetType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Budget.TYPE)))
                if (budgetType != null) {
                    when (budgetType) {
                        Contract.BudgetType.INCOMES -> {
                            mTypeTextView!!.setText(R.string.hint_incomes)
                            mCategoryTextView!!.visibility = View.GONE
                        }
                        Contract.BudgetType.EXPENSES -> {
                            mTypeTextView!!.setText(R.string.hint_expenses)
                            mCategoryTextView!!.visibility = View.GONE
                        }
                        Contract.BudgetType.CATEGORY -> {
                            mTypeTextView!!.setText(R.string.hint_category)
                            mCategoryTextView!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Budget.CATEGORY_NAME)))
                            mCategoryTextView!!.visibility = View.VISIBLE
                        }
                    }
                }
                val startDate: Date = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Budget.START_DATE)))
                val endDate: Date = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Budget.END_DATE)))
                DateFormatter.applyDate(mStartDateTextView, startDate)
                DateFormatter.applyDate(mEndDateTextView, endDate)
                val expenses: Boolean = budgetType == Contract.BudgetType.EXPENSES || (budgetType == Contract.BudgetType.CATEGORY
                        && Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Budget.CATEGORY_TYPE))) == Contract.CategoryType.EXPENSE)
                val today: Date = today().time
                var days: Long = 0L
                if (expenses && !DateUtils.isBefore(today, startDate)) {
                    val to: Date = if (DateUtils.isBefore(endDate, today)) endDate else today
                    days = (DateUtils.getCalendarDaysBetween(startDate, to) + 1).toLong()
                }
                if (days > 0) {
                    val progress: Long = Math.abs(cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.PROGRESS)))
                    mSpentPerDayTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, progress / days))
                    mSpentPerDayTextView!!.visibility = View.VISIBLE
                } else {
                    mSpentPerDayTextView!!.visibility = View.GONE
                }
                val rule: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.RULE))
                val ruleStartString: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.RULE_START))
                val anchor: Date = if (ruleStartString != null) DateUtils.getDateFromSQLDateString(ruleStartString) else startDate
                if (rule != null && RecurrenceSetting.periodEnd(rule, anchor, anchor) != null) {
                    mRecurrenceTextView!!.setText(RecurrenceSetting(anchor, rule).getUserReadableString(activity))
                    mRecurrenceTextView!!.visibility = View.VISIBLE
                } else {
                    mRecurrenceTextView!!.visibility = View.GONE
                }
            } else {
                showItemId(0L)
            }
            setLoadingScreen(false)
        } else if (loader.id == WALLETS_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val builder = StringBuilder()
                var i = 0
                while (cursor.moveToPosition(i) && i < cursor.count) {
                    if (i != 0) {
                        builder.append(", ")
                    }
                    val name: String? = cursor.getString(cursor.getColumnIndex(Contract.Wallet.NAME))
                    builder.append(name)
                    i++
                }
                mWalletsTextView!!.setText(builder)
                mWalletsTextView!!.visibility = View.VISIBLE
            } else {
                mWalletsTextView!!.visibility = View.GONE
            }
        } else if (loader.id == CATEGORY_BUDGETS_LOADER_ID) {
            mCategoryBudgetNames.clear()
            mCategoryBudgetMoney.clear()
            if (cursor != null) {
                var i = 0
                while (cursor.moveToPosition(i)) {
                    mCategoryBudgetNames.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.CATEGORY_NAME)))
                    mCategoryBudgetMoney.add(cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.MONEY)))
                    i++
                }
            }
            showCategoryBudgets()
        }
    }

    private fun showCategoryBudgets() {
        if (mCategorySum == null) {
            mCategorySumTextView!!.visibility = View.GONE
        } else {
            val builder = StringBuilder(mMoneyFormatter.getNotTintedString(mCategorySumCurrency, mCategorySum!!))
            var i = 0
            while (i < mCategoryBudgetNames.size) {
                val money: String = mMoneyFormatter.getNotTintedString(mCategorySumCurrency, mCategoryBudgetMoney[i])
                builder.append("\n").append(getString(R.string.hint_category_budget_limit, mCategoryBudgetNames[i], money))
                i++
            }
            if (mUncoveredSum != null && mUncoveredSum!! > 0) {
                val money: String = mMoneyFormatter.getNotTintedString(mCategorySumCurrency, mUncoveredSum!!)
                builder.append("\n").append(getString(R.string.hint_category_budgets_uncovered, money))
            }
            builder.append("\n").append(getString(R.string.hint_category_budgets_counted))
            mCategorySumTextView!!.setText(builder)
            mCategorySumTextView!!.visibility = View.VISIBLE
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        // nothing to release
    }
}
