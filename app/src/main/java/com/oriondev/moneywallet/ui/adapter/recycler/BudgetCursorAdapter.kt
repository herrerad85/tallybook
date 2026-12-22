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

package com.oriondev.moneywallet.ui.adapter.recycler

import android.content.Context
import android.database.Cursor
import android.graphics.Color
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.appcompat.widget.TooltipCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.BudgetPeriodCursor
import com.oriondev.moneywallet.ui.view.MaterialProgressBar
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.Calendar
import java.util.Date

/**
 * Created by andrea on 06/03/18.
 */
class BudgetCursorAdapter : AbstractCursorAdapter<BudgetCursorAdapter.ViewHolder> {

    companion object {

        private const val COLOR_INCOMES = "#43A047"
        private const val COLOR_EXPENSES = "#D32F2F"
        private const val COLOR_AMBER = "#FFA000"

        @VisibleForTesting
        @JvmField
        internal var sToday: Long? = null

        private fun getPeriodHeight(amount: Long, areaHeight: Int, scale: Long): Int {
            if (amount <= 0) {
                return 0
            }
            return Math.max(amount * areaHeight / scale, 1L).toInt()
        }

        private fun getPeriodColumnWidth(dateView: TextView): Int {
            val resources = dateView.resources
            val minWidth = resources.getDimensionPixelSize(R.dimen.budget_period_column_min_width)
            if (PreferenceManager.getCurrentCalendar() != PreferenceManager.CALENDAR_JALALI) {
                return minWidth
            }
            val longestWord = dateView.text.split(' ').maxOf { dateView.paint.measureText(it) }
            return Math.ceil(longestWord.toDouble()).toInt().coerceIn(minWidth,
                    resources.getDimensionPixelSize(R.dimen.budget_period_column_max_width))
        }

        private fun today(): Calendar {
            val today = Calendar.getInstance()
            if (sToday != null) {
                today.timeInMillis = sToday!!
            }
            DateUtils.setTime(today, 0, 0, 0, 0)
            return today
        }
    }

    private var mIndexId = 0
    private var mIndexType = 0
    private var mIndexTarget = 0
    private var mIndexStartDate = 0
    private var mIndexEndDate = 0
    private var mIndexCategoryIcon = 0
    private var mIndexCategoryType = 0
    private var mIndexCategoryName = 0
    private var mIndexCurrency = 0
    private var mIndexProgress = 0

    private var mMoneyFormatter: MoneyFormatter

    private val mActionListener: ActionListener?

    constructor(actionListener: ActionListener?) : super(null, Contract.Budget.ID) {
        mActionListener = actionListener
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.Budget.ID)
        mIndexType = cursor.getColumnIndex(Contract.Budget.TYPE)
        mIndexTarget = cursor.getColumnIndex(Contract.Budget.SHOWN_MONEY)
        mIndexStartDate = cursor.getColumnIndex(Contract.Budget.START_DATE)
        mIndexEndDate = cursor.getColumnIndex(Contract.Budget.END_DATE)
        mIndexCategoryIcon = cursor.getColumnIndex(Contract.Budget.CATEGORY_ICON)
        mIndexCategoryType = cursor.getColumnIndex(Contract.Budget.CATEGORY_TYPE)
        mIndexCategoryName = cursor.getColumnIndex(Contract.Budget.CATEGORY_NAME)
        mIndexCurrency = cursor.getColumnIndex(Contract.Budget.CURRENCY)
        mIndexProgress = cursor.getColumnIndex(Contract.Budget.PROGRESS)
    }

    override fun onBindViewHolder(holder: ViewHolder, cursor: Cursor) {
        val type = Contract.BudgetType.fromValue(cursor.getInt(mIndexType))
        if (type != null) {
            when (type) {
                Contract.BudgetType.INCOMES -> {
                    val incomes = holder.getContext().getString(R.string.hint_incomes)
                    holder.mDescriptionTextView.text = incomes
                    IconLoader.loadInto(ColorIcon(COLOR_INCOMES, incomes.substring(0, 1)), holder.mAvatarImageView)
                }
                Contract.BudgetType.EXPENSES -> {
                    val expenses = holder.getContext().getString(R.string.hint_expenses)
                    holder.mDescriptionTextView.text = expenses
                    IconLoader.loadInto(ColorIcon(COLOR_EXPENSES, expenses.substring(0, 1)), holder.mAvatarImageView)
                }
                Contract.BudgetType.CATEGORY -> {
                    val icon = IconLoader.parse(cursor.getString(mIndexCategoryIcon))
                    IconLoader.loadInto(icon, holder.mAvatarImageView)
                    holder.mDescriptionTextView.text = cursor.getString(mIndexCategoryName)
                }
            }
        }
        val currency = CurrencyManager.getCurrency(cursor.getString(mIndexCurrency))
        val target = cursor.getLong(mIndexTarget)
        val progress = Math.abs(cursor.getLong(mIndexProgress))
        mMoneyFormatter.applyNotTinted(holder.mMoneyTextView, currency, target)
        // calculate difference
        holder.mProgressBar.setMaxValue(target)
        holder.mProgressBar.setProgressValue(progress)
        val difference = Math.max(target - progress, 0L)
        val expenses = type == Contract.BudgetType.EXPENSES || (type == Contract.BudgetType.CATEGORY
                && Contract.CategoryType.fromValue(cursor.getInt(mIndexCategoryType)) == Contract.CategoryType.EXPENSE)
        val overrun = expenses && progress > target
        // fill the views
        mMoneyFormatter.applyNotTinted(holder.mUsedTextView, currency, progress)
        if (overrun) {
            holder.mAvailableHeaderTextView.setText(R.string.adapter_over_money)
            holder.mProgressBar.setReachedBarColor(ThemeEngine.getTheme().getVisibleColor(
                    PreferenceManager.getCurrentExpenseColor(), PreferenceManager.getDefaultColorExpense()))
            mMoneyFormatter.applyNotTinted(holder.mAvailableTextView, currency, progress - target)
        } else {
            holder.mAvailableHeaderTextView.setText(R.string.adapter_available_money)
            if (expenses && target > 0 && progress * 100 >= target * 80) {
                holder.mProgressBar.setReachedBarColor(Color.parseColor(COLOR_AMBER))
            } else {
                ThemeEngine.applyTheme(holder.mProgressBar, false)
            }
            mMoneyFormatter.applyNotTinted(holder.mAvailableTextView, currency, difference)
        }
        // check if budget is expired
        val context = holder.mDateTextView.context
        val today = today().time
        val endDate = DateUtils.getDateFromSQLDateString(cursor.getString(mIndexEndDate))
        val formattedEndDate = DateFormatter.getFormattedDate(endDate)
        val expired = DateUtils.isBefore(endDate, today)
        if (expired) {
            holder.mDateTextView.text = context.getString(R.string.relative_string_ended_on, formattedEndDate)
        } else {
            holder.mDateTextView.text = context.getString(R.string.relative_string_will_end_on, formattedEndDate)
        }
        var leftPerDay = 0L
        if (expenses && !overrun && !expired) {
            var startDate: Date? = null
            try {
                startDate = DateUtils.getDateFromSQLDateString(cursor.getString(mIndexStartDate))
            } catch (e: RuntimeException) {
                Log.w("BudgetCursorAdapter", "Budget start date does not parse", e)
            }
            if (startDate != null) {
                val from = if (DateUtils.isAfter(startDate, today)) startDate else today
                val days = (DateUtils.getCalendarDaysBetween(from, endDate) + 1).toLong()
                if (days > 0) {
                    leftPerDay = difference / days
                }
            }
        }
        if (leftPerDay > 0) {
            mMoneyFormatter.applyNotTinted(holder.mLeftPerDayTextView, currency, leftPerDay)
            holder.mLeftPerDayHeaderTextView.visibility = View.VISIBLE
            holder.mLeftPerDayTextView.visibility = View.VISIBLE
        } else {
            holder.mLeftPerDayHeaderTextView.visibility = View.GONE
            holder.mLeftPerDayTextView.visibility = View.GONE
        }
        bindPeriods(holder, cursor, context, currency, target, expenses)
    }

    private fun bindPeriods(holder: ViewHolder, cursor: Cursor, context: Context, currency: CurrencyUnit?, target: Long,
                            expenses: Boolean) {
        var periodStartDates: Array<Date>? = null
        var periodProgress: LongArray? = null
        if (cursor is BudgetPeriodCursor) {
            periodStartDates = cursor.getPeriodStartDates()
            periodProgress = cursor.getPeriodProgress()
        }
        if (periodStartDates != null && periodProgress != null) {
            val theme = ThemeEngine.getTheme()
            val barColor = theme.getVisibleColor(theme.colorAccent, theme.getBestColor(theme.colorCardBackground))
            val overrunColor = theme.getVisibleColor(PreferenceManager.getCurrentExpenseColor(),
                    PreferenceManager.getDefaultColorExpense())
            val areaHeight = (holder.mPeriodBarViews[0].parent as View).layoutParams.height
            var scale = target
            for (amount in periodProgress) {
                scale = Math.max(scale, amount)
            }
            val descriptionId = if (expenses) R.string.description_budget_period_spent
                    else R.string.description_budget_period_earned
            for (i in 0 until holder.mPeriodBarViews.size) {
                val barView = holder.mPeriodBarViews[i]
                val params = barView.layoutParams
                params.height = getPeriodHeight(periodProgress[i], areaHeight, scale)
                barView.layoutParams = params
                barView.setBackgroundColor(if (expenses && periodProgress[i] > target) overrunColor else barColor)
                val date = DateFormatter.getShortDay(context, periodStartDates[i])
                holder.mPeriodDateTextViews[i].text = date
                val columnParams = holder.mPeriodColumnViews[i].layoutParams
                columnParams.width = getPeriodColumnWidth(holder.mPeriodDateTextViews[i])
                holder.mPeriodColumnViews[i].layoutParams = columnParams
                val description = context.getString(descriptionId, date,
                        mMoneyFormatter.getNotTintedString(currency, periodProgress[i]))
                holder.mPeriodColumnViews[i].contentDescription = description
                TooltipCompat.setTooltipText(holder.mPeriodColumnViews[i], description)
            }
            if (target > 0) {
                val params = holder.mPeriodLimitView.layoutParams as ViewGroup.MarginLayoutParams
                params.topMargin = areaHeight - getPeriodHeight(target, areaHeight, scale)
                holder.mPeriodLimitView.layoutParams = params
                holder.mPeriodLimitView.visibility = View.VISIBLE
            } else {
                holder.mPeriodLimitView.visibility = View.GONE
            }
            holder.mPeriodLimitView.setBackgroundColor(theme.textColorSecondary)
            holder.mPeriodLayout.visibility = View.VISIBLE
        } else {
            holder.mPeriodLayout.visibility = View.GONE
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_budget_item, parent, false)
        return ViewHolder(itemView)
    }

    inner class ViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mDescriptionTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mProgressBar: MaterialProgressBar = itemView.findViewById(R.id.progress_bar)
        internal val mUsedTextView: TextView = itemView.findViewById(R.id.used_body_text_view)
        internal val mAvailableHeaderTextView: TextView = itemView.findViewById(R.id.available_header_text_view)
        internal val mAvailableTextView: TextView = itemView.findViewById(R.id.available_body_text_view)
        internal val mLeftPerDayHeaderTextView: TextView = itemView.findViewById(R.id.left_per_day_header_text_view)
        internal val mLeftPerDayTextView: TextView = itemView.findViewById(R.id.left_per_day_body_text_view)
        internal val mDateTextView: TextView = itemView.findViewById(R.id.date_text_view)
        internal val mPeriodLayout: View = itemView.findViewById(R.id.period_layout)
        internal val mPeriodColumnViews: Array<View> = arrayOf(
                itemView.findViewById(R.id.period_column_layout_1),
                itemView.findViewById(R.id.period_column_layout_2),
                itemView.findViewById(R.id.period_column_layout_3)
        )
        internal val mPeriodBarViews: Array<View> = arrayOf(
                itemView.findViewById(R.id.period_bar_view_1),
                itemView.findViewById(R.id.period_bar_view_2),
                itemView.findViewById(R.id.period_bar_view_3)
        )
        internal val mPeriodDateTextViews: Array<TextView> = arrayOf(
                itemView.findViewById(R.id.period_date_text_view_1),
                itemView.findViewById(R.id.period_date_text_view_2),
                itemView.findViewById(R.id.period_date_text_view_3)
        )
        internal val mPeriodLimitView: View = itemView.findViewById(R.id.period_limit_view)

        init {
            itemView.setOnClickListener(this)
            for (columnView in mPeriodColumnViews) {
                columnView.setOnClickListener(this)
            }
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    mActionListener.onBudgetClick(cursor.getLong(mIndexId))
                }
            }
        }

        internal fun getContext(): Context {
            return itemView.context
        }
    }

    interface ActionListener {

        fun onBudgetClick(id: Long)
    }
}
