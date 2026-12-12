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

package com.oriondev.moneywallet.ui.adapter.recycler

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView

import androidx.recyclerview.widget.RecyclerView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.data.csv.ImportReview
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

class ImportReviewAdapter : RecyclerView.Adapter<ImportReviewAdapter.ViewHolder> {

    interface Controller {

        fun isTicked(row: ImportReview.Row): Boolean

        fun onRowTicked(row: ImportReview.Row, ticked: Boolean)
    }

    private val mController: Controller
    private val mMoneyFormatter = MoneyFormatter.getInstance()
    private var mRows: List<ImportReview.Row> = emptyList()

    constructor(controller: Controller) {
        mController = controller
    }

    fun setRows(rows: List<ImportReview.Row>) {
        notifyItemRangeRemoved(0, mRows.size)
        mRows = rows
        notifyItemRangeInserted(0, mRows.size)
    }

    fun onTicksChanged() {
        notifyItemRangeChanged(0, mRows.size)
    }

    override fun getItemCount(): Int = mRows.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.adapter_import_review_item, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val row = mRows[position]
        val resources = holder.itemView.resources
        val tickable = row.status == ImportReview.Status.NEW
        holder.mCheckBox.setOnCheckedChangeListener(null)
        holder.mCheckBox.isChecked = tickable && mController.isTicked(row)
        holder.mCheckBox.isEnabled = tickable
        holder.mCheckBox.setOnCheckedChangeListener { _, ticked -> mController.onRowTicked(row, ticked) }
        if (row.status == ImportReview.Status.UNREADABLE) {
            holder.mDescriptionTextView.text = null
            holder.mDetailTextView.visibility = View.GONE
            holder.mDateTextView.visibility = View.GONE
            holder.mMoneyTextView.text = null
            holder.mStatusTextView.visibility = View.VISIBLE
            holder.mStatusTextView.text = row.reason
            return
        }
        holder.mDescriptionTextView.text = row.description
        val category = row.category ?: resources.getString(R.string.csv_import_default_category)
        holder.mDetailTextView.visibility = View.VISIBLE
        holder.mDetailTextView.text = if (row.wallet != null) {
            resources.getString(R.string.import_review_wallet_category, row.wallet, category)
        } else {
            category
        }
        holder.mDateTextView.visibility = View.VISIBLE
        DateFormatter.applyDate(holder.mDateTextView, row.date)
        val currency = CurrencyManager.getCurrency(row.currency)
        if (row.money < 0L) {
            mMoneyFormatter.applyTintedExpense(holder.mMoneyTextView, currency, -row.money)
        } else {
            mMoneyFormatter.applyTintedIncome(holder.mMoneyTextView, currency, row.money)
        }
        if (row.status == ImportReview.Status.ALREADY_SAVED) {
            holder.mStatusTextView.visibility = View.VISIBLE
            holder.mStatusTextView.setText(R.string.import_review_row_already_saved)
        } else {
            holder.mStatusTextView.visibility = View.GONE
        }
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        val mCheckBox: CheckBox = itemView.findViewById(R.id.import_review_row_check_box)
        val mDescriptionTextView: TextView = itemView.findViewById(R.id.import_review_row_description_text_view)
        val mDetailTextView: TextView = itemView.findViewById(R.id.import_review_row_detail_text_view)
        val mDateTextView: TextView = itemView.findViewById(R.id.import_review_row_date_text_view)
        val mStatusTextView: TextView = itemView.findViewById(R.id.import_review_row_status_text_view)
        val mMoneyTextView: TextView = itemView.findViewById(R.id.import_review_row_money_text_view)
    }
}
