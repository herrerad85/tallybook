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
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.model.PeriodMoney
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 17/08/18.
 */
class OverviewItemAdapter : RecyclerView.Adapter<OverviewItemAdapter.ViewHolder> {

    private val mController: Controller?

    private var mData: OverviewData? = null

    private val mMoneyFormatter: MoneyFormatter

    constructor(controller: Controller?) {
        mController = controller
        mMoneyFormatter = MoneyFormatter.getInstance()
        mMoneyFormatter.setDivider("\n")
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.adapter_overview_item, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val periodMoney = mData!!.getPeriodMoney(position)
        DateFormatter.applyDateRange(holder.mNameTextView, periodMoney.getStartDate(), periodMoney.getEndDate())
        // TODO: maybe can be useful to display also incomes and expenses
        // the plain buffer, since with a SPANNABLE one the text is laid out past maxLines and
        // the view cuts it off with no ellipsis
        holder.mMoneyTextView.text = mMoneyFormatter.getTintedString(periodMoney.getNetIncomes())
        // one currency per line, and the name as tall so it stays level with the first of them
        val lines = TransactionCursorAdapter.lines(periodMoney.getNetIncomes())
        holder.mMoneyTextView.maxLines = lines
        holder.mNameTextView.minLines = lines
    }

    override fun getItemCount(): Int {
        return mData?.getPeriodCount() ?: 0
    }

    fun setData(data: OverviewData?) {
        mData = data
        notifyDataSetChanged()
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mNameTextView: TextView = itemView.findViewById(R.id.name_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)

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
