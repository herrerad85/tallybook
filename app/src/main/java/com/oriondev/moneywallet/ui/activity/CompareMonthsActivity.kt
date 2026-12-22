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

package com.oriondev.moneywallet.ui.activity

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.RotateDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.DrawableCompat
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader

import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.CompareMonthsLoader
import com.oriondev.moneywallet.model.CompareMonthsData
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.text.NumberFormat

class CompareMonthsActivity : SinglePanelActivity(), LoaderManager.LoaderCallbacks<CompareMonthsData> {

    companion object {

        private const val SS_MONTHS_BACK = "CompareMonthsActivity::SavedState::MonthsBack"
        private const val SS_EXPANDED = "CompareMonthsActivity::SavedState::Expanded"

        private const val LOADER_ID = 1
        private const val DIMMED_ALPHA = 128
        private const val CHILD_INDENT_DP = 24
        private const val NAME_TEXT_DP = 18
        private const val ARROW_TURNED_LEVEL = 10000
    }

    private lateinit var mProgressBar: View
    private lateinit var mEmptyTextView: View
    private lateinit var mWindowTextView: TextView
    private lateinit var mCountTextView: TextView
    private lateinit var mEarlierButton: ImageView
    private lateinit var mLaterButton: ImageView
    private lateinit var mFewerButton: ImageView
    private lateinit var mMoreButton: ImageView
    private lateinit var mHorizontalScrollView: HorizontalScrollView
    private lateinit var mTableLayout: TableLayout
    private lateinit var mMoneyFormatter: MoneyFormatter
    private lateinit var mChangeFormatter: MoneyFormatter
    private val mPercentFormat: NumberFormat = NumberFormat.getPercentInstance()

    private var mData: CompareMonthsData? = null
    private var mMonthsBack = 0
    private var mCount = 0
    private var mIncomes = false
    private val mExpanded: MutableSet<Long> = HashSet()

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_compare_months, parent, true)
        mProgressBar = view.findViewById(R.id.compare_months_progress_bar)
        mEmptyTextView = view.findViewById(R.id.compare_months_empty_text_view)
        mWindowTextView = view.findViewById(R.id.compare_months_window_text_view)
        mCountTextView = view.findViewById(R.id.compare_months_count_text_view)
        mEarlierButton = view.findViewById(R.id.compare_months_earlier_button)
        mLaterButton = view.findViewById(R.id.compare_months_later_button)
        mFewerButton = view.findViewById(R.id.compare_months_fewer_button)
        mMoreButton = view.findViewById(R.id.compare_months_more_button)
        mHorizontalScrollView = view.findViewById(R.id.compare_months_horizontal_scroll_view)
        mHorizontalScrollView.isSaveEnabled = false
        mTableLayout = view.findViewById(R.id.compare_months_table_layout)
        mTableLayout.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            keepScrolledFromStart(right - left, oldRight - oldLeft)
        }
        mMoneyFormatter = MoneyFormatter.getInstance()
        mChangeFormatter = MoneyFormatter.getInstance()
        mChangeFormatter.setShowSymbolEnabled(true)
        mCount = PreferenceManager.getCompareMonthsCount()
        mIncomes = PreferenceManager.isCompareMonthsIncomes()
        if (savedInstanceState != null) {
            mMonthsBack = savedInstanceState.getInt(SS_MONTHS_BACK)
            savedInstanceState.getLongArray(SS_EXPANDED)?.forEach { mExpanded.add(it) }
        }
        mEarlierButton.setOnClickListener {
            mMonthsBack++
            reload()
        }
        mLaterButton.setOnClickListener {
            if (mMonthsBack > 0) {
                mMonthsBack--
                reload()
            }
        }
        mFewerButton.setOnClickListener {
            if (mCount > PreferenceManager.COMPARE_MONTHS_MIN_COUNT) {
                mCount--
                PreferenceManager.setCompareMonthsCount(mCount)
                reload()
            }
        }
        mMoreButton.setOnClickListener {
            if (mCount < PreferenceManager.COMPARE_MONTHS_MAX_COUNT) {
                mCount++
                PreferenceManager.setCompareMonthsCount(mCount)
                reload()
            }
        }
        val directionChipGroup: ChipGroup = view.findViewById(R.id.compare_months_direction_chip_group)
        directionChipGroup.check(if (mIncomes) R.id.compare_months_incomes_chip else R.id.compare_months_expenses_chip)
        ThemedDialog.tintChoiceChips(directionChipGroup, resources.displayMetrics.density)
        directionChipGroup.setOnCheckedStateChangeListener { group, _ ->
            val incomes = group.checkedChipId == R.id.compare_months_incomes_chip
            if (incomes != mIncomes) {
                mIncomes = incomes
                PreferenceManager.setCompareMonthsIncomes(mIncomes)
                reload()
            }
        }
        updateControls()
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        LoaderManager.getInstance(this).initLoader(LOADER_ID, null, this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SS_MONTHS_BACK, mMonthsBack)
        outState.putLongArray(SS_EXPANDED, mExpanded.toLongArray())
    }

    override fun getActivityTitleRes(): Int = R.string.title_activity_compare_months

    override fun isFloatingActionButtonEnabled(): Boolean = false

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<CompareMonthsData> {
        return CompareMonthsLoader(this, mMonthsBack, mCount, mIncomes)
    }

    override fun onLoadFinished(loader: Loader<CompareMonthsData>, data: CompareMonthsData?) {
        mData = data
        mProgressBar.visibility = View.GONE
        showTable()
    }

    override fun onLoaderReset(loader: Loader<CompareMonthsData>) {

    }

    private fun reload() {
        updateControls()
        if (mData == null) {
            mProgressBar.visibility = View.VISIBLE
        }
        LoaderManager.getInstance(this).restartLoader(LOADER_ID, null, this)
    }

    private fun updateControls() {
        setEnabled(mLaterButton, mMonthsBack > 0)
        setEnabled(mFewerButton, mCount > PreferenceManager.COMPARE_MONTHS_MIN_COUNT)
        setEnabled(mMoreButton, mCount < PreferenceManager.COMPARE_MONTHS_MAX_COUNT)
        mCountTextView.text = resources.getQuantityString(R.plurals.compare_months_count, mCount, mCount)
    }

    private fun setEnabled(button: ImageView, enabled: Boolean) {
        button.isEnabled = enabled
        button.imageAlpha = if (enabled) 255 else DIMMED_ALPHA
    }

    private fun showTable() {
        mTableLayout.removeAllViews()
        val data = mData ?: return
        mWindowTextView.text = DateFormatter.getDateRange(this, data.months.last().start, data.months.first().end)
        mEmptyTextView.visibility = if (data.sections.isEmpty()) View.VISIBLE else View.GONE
        for (section in data.sections) {
            val currency = CurrencyManager.getCurrency(section.currency)
            mTableLayout.addView(headerRow(data, section))
            for (row in section.rows) {
                mTableLayout.addView(categoryRow(data, currency, row, false))
                if (row.id in mExpanded) {
                    for (child in row.children) {
                        mTableLayout.addView(categoryRow(data, currency, child, true))
                    }
                }
            }
            mTableLayout.addView(totalRow(data, currency, section.total))
        }
    }

    private fun keepScrolledFromStart(width: Int, oldWidth: Int) {
        if (width == oldWidth || !mHorizontalScrollView.isLaidOut
                || resources.configuration.layoutDirection != View.LAYOUT_DIRECTION_RTL) {
            return
        }
        val visible = mHorizontalScrollView.width - mHorizontalScrollView.paddingLeft - mHorizontalScrollView.paddingRight
        val fromStart = maxOf(0, oldWidth - visible) - mHorizontalScrollView.scrollX
        mHorizontalScrollView.scrollTo(maxOf(0, width - visible) - fromStart, mHorizontalScrollView.scrollY)
    }

    private fun headerRow(data: CompareMonthsData, section: CompareMonthsData.Section): TableRow {
        val tableRow = TableRow(this)
        header(nameCell(tableRow, section.currency))
        header(cell(tableRow, getString(R.string.compare_months_change)))
        header(cell(tableRow, averageHeader(data)))
        for (month in data.months) {
            header(cell(tableRow, monthLabel(month))).setOnClickListener { openPeriod(month) }
        }
        return tableRow
    }

    private fun categoryRow(data: CompareMonthsData, currency: CurrencyUnit?, row: CompareMonthsData.Row,
                            child: Boolean): TableRow {
        val tableRow = TableRow(this)
        val name = nameCell(tableRow, row.name)
        if (child) {
            val indent = (CHILD_INDENT_DP * resources.displayMetrics.density).toInt()
            if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                name.setPadding(name.paddingLeft, name.paddingTop, name.paddingRight + indent, name.paddingBottom)
            } else {
                name.setPadding(name.paddingLeft + indent, name.paddingTop, name.paddingRight, name.paddingBottom)
            }
        } else if (row.children.isNotEmpty()) {
            val expanded = row.id in mExpanded
            name.contentDescription = getString(if (expanded) R.string.description_hide_subcategories
                    else R.string.description_show_subcategories, row.name)
            if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                name.setCompoundDrawablesWithIntrinsicBounds(expandArrow(expanded), null, null, null)
            } else {
                name.setCompoundDrawablesWithIntrinsicBounds(null, null, expandArrow(expanded), null)
            }
            name.setOnClickListener { toggleChildren(data, row.id) }
        }
        addFigures(tableRow, data, currency, row, row.name)
        for (index in data.months.indices) {
            val month = data.months[index]
            val amount = describe(cell(tableRow, mMoneyFormatter.getNotTintedString(currency, row.amounts[index])),
                    row.name, monthLabel(month))
            amount.setOnClickListener { openTransactions(row.id, month) }
        }
        return tableRow
    }

    private fun totalRow(data: CompareMonthsData, currency: CurrencyUnit?, total: CompareMonthsData.Row): TableRow {
        val tableRow = TableRow(this)
        val name = getString(R.string.compare_months_total)
        header(nameCell(tableRow, name))
        addFigures(tableRow, data, currency, total, name)
        for (index in data.months.indices) {
            describe(cell(tableRow, mMoneyFormatter.getNotTintedString(currency, total.amounts[index])),
                    name, monthLabel(data.months[index]))
        }
        return tableRow
    }

    private fun addFigures(tableRow: TableRow, data: CompareMonthsData, currency: CurrencyUnit?,
                           row: CompareMonthsData.Row, name: String?) {
        val change = mChangeFormatter.getNotTintedString(currency, row.change)
        val percent = row.percent
        describe(cell(tableRow, if (percent != null) {
            getString(R.string.compare_months_change_percent, change, mPercentFormat.format(percent))
        } else {
            change
        }), name, getString(R.string.compare_months_change))
        describe(cell(tableRow, mMoneyFormatter.getNotTintedString(currency, row.average)), name, averageHeader(data))
    }

    private fun averageHeader(data: CompareMonthsData): String {
        return if (data.sameDays > 0) {
            resources.getQuantityString(R.plurals.compare_months_average_same_days, data.sameDays, data.sameDays)
        } else {
            getString(R.string.compare_months_average)
        }
    }

    private fun describe(textView: TextView, name: String?, header: String): TextView {
        textView.contentDescription = getString(R.string.compare_months_cell_description, name, header, textView.text)
        return textView
    }

    private fun expandArrow(expanded: Boolean): Drawable {
        val arrow = DrawableCompat.wrap(AppCompatResources.getDrawable(this, R.drawable.ic_expand_more_black_24dp)!!).mutate()
        DrawableCompat.setTint(arrow, ThemeEngine.getTheme().iconColor)
        val turnable = RotateDrawable()
        turnable.drawable = arrow
        turnable.fromDegrees = 0f
        turnable.toDegrees = 180f
        turnable.level = if (expanded) ARROW_TURNED_LEVEL else 0
        return turnable
    }

    private fun nameCell(tableRow: TableRow, text: String?): TextView {
        val textView = layoutInflater.inflate(R.layout.layout_compare_months_name_cell, tableRow, false) as TextView
        textView.gravity = Gravity.getAbsoluteGravity(Gravity.START or Gravity.CENTER_VERTICAL, resources.configuration.layoutDirection)
        textView.maxWidth = maxOf(textView.maxWidth,
                (textView.maxWidth * textView.textSize / (NAME_TEXT_DP * resources.displayMetrics.density)).toInt())
        textView.text = text
        tableRow.addView(textView)
        return textView
    }

    private fun cell(tableRow: TableRow, text: String): TextView {
        val textView = layoutInflater.inflate(R.layout.layout_compare_months_cell, tableRow, false) as TextView
        textView.text = text
        tableRow.addView(textView)
        return textView
    }

    private fun header(textView: TextView): TextView {
        textView.setTypeface(textView.typeface, Typeface.BOLD)
        return textView
    }

    private fun monthLabel(month: CompareMonthsData.Month): String {
        val label = DateFormatter.getDateRange(this, month.start, month.end)
        return if (month.running) getString(R.string.compare_months_so_far, label) else label
    }

    private fun toggleChildren(data: CompareMonthsData, categoryId: Long) {
        val expanded = !mExpanded.remove(categoryId)
        if (expanded) {
            mExpanded.add(categoryId)
        }
        var index = 0
        for (section in data.sections) {
            val currency = CurrencyManager.getCurrency(section.currency)
            index++
            for (row in section.rows) {
                index++
                if (row.id == categoryId && row.children.isNotEmpty()) {
                    if (expanded) {
                        for ((offset, child) in row.children.withIndex()) {
                            mTableLayout.addView(categoryRow(data, currency, child, true), index + offset)
                        }
                    } else {
                        mTableLayout.removeViews(index, row.children.size)
                    }
                    val name = (mTableLayout.getChildAt(index - 1) as TableRow).getChildAt(0) as TextView
                    val arrow = name.compoundDrawables[if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) 0 else 2]
                    arrow.level = if (expanded) ARROW_TURNED_LEVEL else 0
                    name.contentDescription = getString(if (expanded) R.string.description_hide_subcategories
                            else R.string.description_show_subcategories, row.name)
                }
                if (row.id in mExpanded) {
                    index += row.children.size
                }
            }
            index++
        }
    }

    private fun openTransactions(categoryId: Long, month: CompareMonthsData.Month) {
        val intent = Intent(this, TransactionListActivity::class.java)
        intent.putExtra(TransactionListActivity.CATEGORY_ID, categoryId)
        intent.putExtra(TransactionListActivity.START_DATE, month.start)
        intent.putExtra(TransactionListActivity.END_DATE, month.end)
        startActivity(intent)
    }

    private fun openPeriod(month: CompareMonthsData.Month) {
        val intent = Intent(this, PeriodDetailActivity::class.java)
        intent.putExtra(PeriodDetailActivity.START_DATE, month.start)
        intent.putExtra(PeriodDetailActivity.END_DATE, month.end)
        startActivity(intent)
    }
}
