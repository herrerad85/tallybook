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

import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.PeriodDetailSummaryData
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 14/08/18.
 */
class PeriodDetailSummaryAdapter : RecyclerView.Adapter<PeriodDetailSummaryAdapter.ViewHolder> {

    private val mController: Controller?

    private var mData: PeriodDetailSummaryData? = null

    private val mMoneyFormatter: MoneyFormatter

    constructor(controller: Controller?) {
        mController = controller
        mMoneyFormatter = MoneyFormatter.getInstance()
        mMoneyFormatter.setDivider("\n")
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.adapter_period_summary_item, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val periodMoney = mData!!.getPeriodMoney(position)
        if (!periodMoney.isTimeRange()) {
            DateFormatter.applyDateRange(holder.mNameTextView, periodMoney.getStartDate(), periodMoney.getEndDate())
        } else {
            DateFormatter.applyTimeRange(holder.mNameTextView, periodMoney.getStartDate(), periodMoney.getEndDate())
        }
        // TODO: maybe can be useful to display also incomes and expenses
        // Untinted, because a tinted amount drops its sign with the plus and minus setting
        // off, which is the default, so a period that ended down printed as a positive number
        // with only the color saying otherwise. Same call the transactions list header makes.
        mMoneyFormatter.applyNotTinted(holder.mMoneyTextView, periodMoney.getNetIncomes())
        // One currency per line. The name is made as tall as the amount, because the Transfers
        // line hangs off the name's last line and an amount taller than the name is drawn over it
        val lines = TransactionCursorAdapter.lines(periodMoney.getNetIncomes())
        holder.mMoneyTextView.maxLines = lines
        holder.mNameTextView.minLines = lines
        holder.mTransferTextView.maxLines = TransactionCursorAdapter.lines(periodMoney.getTransfers())
        // The figure above counts money moved between the user's own wallets and the two bar
        // series do not, so a period that only moved money shows a net with both bars at
        // nothing. Naming what moved is what closes that, and a period that moved none says
        // nothing at all. Untinted and signed for the reason the transactions list header is,
        // the word Transfers does not say which way the money went.
        if (TransactionCursorAdapter.isZero(periodMoney.getTransfers())) {
            holder.mTransferTextView.visibility = View.GONE
        } else {
            holder.mTransferTextView.visibility = View.VISIBLE
            holder.mTransferTextView.text = holder.itemView.context.getString(
                    R.string.hint_transfers) + " " +
                    mMoneyFormatter.getNotTintedString(periodMoney.getTransfers())
        }
    }

    override fun getItemCount(): Int {
        return mData?.getPeriodCount() ?: 0
    }

    fun setData(data: PeriodDetailSummaryData?) {
        mData = data
        notifyDataSetChanged()
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mNameTextView: TextView = itemView.findViewById(R.id.name_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mTransferTextView: TextView = itemView.findViewById(R.id.transfer_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                val index = adapterPosition
                val data = mData
                if (data != null) {
                    val periodMoney = data.getPeriodMoney(index)
                    mController.onPeriodClick(periodMoney)
                }
            }
        }
    }

    interface Controller {

        fun onPeriodClick(periodMoney: PeriodMoney)
    }
}
