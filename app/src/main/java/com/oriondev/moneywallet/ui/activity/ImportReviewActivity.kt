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
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView

import androidx.annotation.PluralsRes
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.ImportReviewLoader
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.storage.database.data.csv.CsvImportMapping
import com.oriondev.moneywallet.storage.database.data.csv.ImportReview
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.adapter.recycler.ImportReviewAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.ImportReviewHeaderAdapter
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.io.File

/**
 * Lists the rows a staged import file would add before anything is saved. It is handed the path
 * of the file and the mapping to read it with, or none for a file this app wrote, and reads the
 * rows itself. It hands back only the indices of the rows to leave out, or that the file is to
 * be imported without review.
 */
class ImportReviewActivity : SinglePanelActivity(), LoaderManager.LoaderCallbacks<Result<ImportReview>>,
        ImportReviewAdapter.Controller {

    companion object {

        const val FILE = "ImportReviewActivity::Arguments::File"
        const val MAPPING = "ImportReviewActivity::Arguments::Mapping"

        const val SKIPPED_ROWS = "ImportReviewActivity::Results::SkippedRows"
        const val WITHOUT_REVIEW = "ImportReviewActivity::Results::WithoutReview"

        private const val SS_EXPANDED = "ImportReviewActivity::SavedState::Expanded"
        private const val SS_FILTER = "ImportReviewActivity::SavedState::Filter"
        private const val SS_UNTICKED = "ImportReviewActivity::SavedState::Unticked"

        private const val LOADER_ID = 1
        private const val ALL_ROWS = -1
        private const val DIMMED_ALPHA = 128
    }

    private lateinit var mProgressBar: View
    private lateinit var mTooLargeLayout: View
    private lateinit var mTooLargeTextView: TextView
    private lateinit var mSummaryAdapter: ImportReviewHeaderAdapter
    private lateinit var mFilterAdapter: ImportReviewHeaderAdapter
    private lateinit var mAdapter: ImportReviewAdapter
    private lateinit var mMoneyFormatter: MoneyFormatter

    private var mSaveItem: MenuItem? = null
    private var mReview: ImportReview? = null
    private var mLoaded = false
    private var mExpanded = false
    private var mFilter: ImportReview.Status? = null
    private val mUnticked: MutableSet<Int> = HashSet()

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_import_review, parent, true)
        mProgressBar = view.findViewById(R.id.import_review_progress_bar)
        mTooLargeLayout = view.findViewById(R.id.import_review_too_large_layout)
        mTooLargeTextView = view.findViewById(R.id.import_review_too_large_text_view)
        mMoneyFormatter = MoneyFormatter.getInstance()
        mMoneyFormatter.setDivider("\n")
        mSummaryAdapter = ImportReviewHeaderAdapter(R.layout.adapter_import_review_summary, ::bindSummary)
        mFilterAdapter = ImportReviewHeaderAdapter(R.layout.adapter_import_review_filter, ::bindFilter)
        mAdapter = ImportReviewAdapter(this)
        mSummaryAdapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        val recyclerView: RecyclerView = view.findViewById(R.id.import_review_recycler_view)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = ConcatAdapter(mSummaryAdapter, mFilterAdapter, mAdapter)
        view.findViewById<View>(R.id.import_review_without_review_button).setOnClickListener {
            confirm(Intent().putExtra(WITHOUT_REVIEW, true))
        }
        if (savedInstanceState != null) {
            mExpanded = savedInstanceState.getBoolean(SS_EXPANDED)
            val filter = savedInstanceState.getInt(SS_FILTER, ALL_ROWS)
            mFilter = if (filter == ALL_ROWS) null else ImportReview.Status.values()[filter]
            savedInstanceState.getIntArray(SS_UNTICKED)?.forEach { mUnticked.add(it) }
        }
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        LoaderManager.getInstance(this).initLoader(LOADER_ID, null, this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SS_EXPANDED, mExpanded)
        outState.putInt(SS_FILTER, mFilter?.ordinal ?: ALL_ROWS)
        outState.putIntArray(SS_UNTICKED, mUnticked.toIntArray())
    }

    override fun getActivityTitleRes(): Int = R.string.title_activity_import_review

    override fun onInflateMenu(): Int = R.menu.menu_import_review

    override fun onMenuCreated(menu: Menu) {
        mSaveItem = menu.findItem(R.id.action_save_import)
        updateSaveItem()
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_save_import) {
            confirm(Intent().putExtra(SKIPPED_ROWS, skippedRows()))
            return true
        }
        return false
    }

    override fun isFloatingActionButtonEnabled(): Boolean = false

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Result<ImportReview>> {
        return ImportReviewLoader(this, File(intent.getStringExtra(FILE)!!),
                intent.getSerializableExtra(MAPPING) as CsvImportMapping?)
    }

    override fun onLoadFinished(loader: Loader<Result<ImportReview>>, data: Result<ImportReview>?) {
        if (mLoaded) {
            return
        }
        mLoaded = true
        mProgressBar.visibility = View.GONE
        val review = data?.getOrNull()
        if (review == null) {
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_failed)
                    .setMessage(getString(R.string.message_data_import_failed, data?.exceptionOrNull()?.message))
                    .setPositiveButton(android.R.string.ok) { _, _ -> finish() }
                    .setOnCancelListener { finish() }
                    .show()
            return
        }
        mReview = review
        if (review.isTooLarge) {
            mTooLargeTextView.text = getString(R.string.import_review_too_large, ImportReview.ROW_LIMIT)
            mTooLargeLayout.visibility = View.VISIBLE
        } else {
            mSummaryAdapter.setShown(true)
            updateRows()
        }
        updateSaveItem()
    }

    override fun onLoaderReset(loader: Loader<Result<ImportReview>>) {

    }

    override fun isTicked(row: ImportReview.Row): Boolean = row.index !in mUnticked

    override fun onRowTicked(row: ImportReview.Row, ticked: Boolean) {
        if (ticked) {
            mUnticked.remove(row.index)
        } else {
            mUnticked.add(row.index)
        }
        mSummaryAdapter.onStateChanged()
        updateSaveItem()
    }

    private fun onTicksChanged() {
        mSummaryAdapter.onStateChanged()
        mAdapter.onTicksChanged()
        updateSaveItem()
    }

    private fun showRows(filter: ImportReview.Status?) {
        mExpanded = true
        mFilter = filter
        updateRows()
    }

    private fun bindSummary(itemView: View) {
        val rows = mReview!!.rows
        val ticked = rows.filter { it.status == ImportReview.Status.NEW && it.index !in mUnticked }
        val toImportTextView: TextView = itemView.findViewById(R.id.import_review_to_import_text_view)
        toImportTextView.text = resources.getQuantityString(R.plurals.import_review_to_import, ticked.size, ticked.size)
        toImportTextView.setOnClickListener { showRows(ImportReview.Status.NEW) }
        val unreadableTextView: TextView = itemView.findViewById(R.id.import_review_unreadable_text_view)
        showCount(unreadableTextView, R.plurals.import_review_unreadable,
                rows.count { it.status == ImportReview.Status.UNREADABLE })
        unreadableTextView.setOnClickListener { showRows(ImportReview.Status.UNREADABLE) }
        val alreadySavedTextView: TextView = itemView.findViewById(R.id.import_review_already_saved_text_view)
        showCount(alreadySavedTextView, R.plurals.import_review_already_saved,
                rows.count { it.status == ImportReview.Status.ALREADY_SAVED })
        alreadySavedTextView.setOnClickListener { showRows(ImportReview.Status.ALREADY_SAVED) }
        val net = Money()
        for (row in ticked) {
            net.addMoney(row.currency, row.money)
        }
        mMoneyFormatter.applyNotTinted(itemView.findViewById(R.id.import_review_net_text_view), net)
        val showRowsButton: Button = itemView.findViewById(R.id.import_review_show_rows_button)
        showRowsButton.setText(if (mExpanded) R.string.import_review_hide_rows else R.string.import_review_show_rows)
        showRowsButton.setOnClickListener {
            mExpanded = !mExpanded
            updateRows()
        }
    }

    private fun bindFilter(itemView: View) {
        val filterChipGroup: ChipGroup = itemView.findViewById(R.id.import_review_filter_chip_group)
        filterChipGroup.setOnCheckedStateChangeListener(null)
        filterChipGroup.check(when (mFilter) {
            ImportReview.Status.NEW -> R.id.import_review_filter_new_chip
            ImportReview.Status.UNREADABLE -> R.id.import_review_filter_unreadable_chip
            ImportReview.Status.ALREADY_SAVED -> R.id.import_review_filter_already_saved_chip
            null -> R.id.import_review_filter_all_chip
        })
        ThemedDialog.tintChoiceChips(filterChipGroup, resources.displayMetrics.density)
        filterChipGroup.setOnCheckedStateChangeListener { group, _ ->
            val filter = when (group.checkedChipId) {
                R.id.import_review_filter_new_chip -> ImportReview.Status.NEW
                R.id.import_review_filter_unreadable_chip -> ImportReview.Status.UNREADABLE
                R.id.import_review_filter_already_saved_chip -> ImportReview.Status.ALREADY_SAVED
                else -> null
            }
            if (filter != mFilter) {
                mFilter = filter
                updateRows()
            }
        }
        itemView.findViewById<View>(R.id.import_review_select_all_button).setOnClickListener {
            mUnticked.clear()
            onTicksChanged()
        }
        itemView.findViewById<View>(R.id.import_review_select_none_button).setOnClickListener {
            mReview?.rows?.filter { it.status == ImportReview.Status.NEW }?.forEach { mUnticked.add(it.index) }
            onTicksChanged()
        }
    }

    private fun showCount(textView: TextView, @PluralsRes plural: Int, count: Int) {
        textView.visibility = if (count > 0) View.VISIBLE else View.GONE
        textView.text = resources.getQuantityString(plural, count, count)
    }

    private fun updateRows() {
        mSummaryAdapter.onStateChanged()
        mFilterAdapter.setShown(mExpanded)
        mFilterAdapter.onStateChanged()
        val rows = mReview?.rows ?: return
        val filter = mFilter
        mAdapter.setRows(if (!mExpanded) {
            emptyList()
        } else if (filter == null) {
            rows.sortedBy { it.status == ImportReview.Status.NEW }
        } else {
            rows.filter { it.status == filter }
        })
    }

    private fun updateSaveItem() {
        val review = mReview
        val enabled = review != null && !review.isTooLarge && review.rows.any { it.status == ImportReview.Status.NEW && it.index !in mUnticked }
        mSaveItem?.icon?.alpha = if (enabled) 255 else DIMMED_ALPHA
        mSaveItem?.isEnabled = enabled
    }

    private fun skippedRows(): IntArray {
        return mReview!!.rows.filter {
            it.status == ImportReview.Status.UNREADABLE || (it.status == ImportReview.Status.NEW && it.index in mUnticked)
        }.map { it.index }.toIntArray()
    }

    private fun confirm(result: Intent) {
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_data_import_without_backup)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    setResult(RESULT_OK, result)
                    finish()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }
}
