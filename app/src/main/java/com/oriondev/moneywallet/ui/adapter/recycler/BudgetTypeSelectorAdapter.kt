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

import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract

/**
 * Created by andre on 20/03/2018.
 */
class BudgetTypeSelectorAdapter : RecyclerView.Adapter<BudgetTypeSelectorAdapter.ViewHolder> {

    companion object {

        private val BUDGET_TYPES: Array<Contract.BudgetType> = arrayOf(
                Contract.BudgetType.INCOMES,
                Contract.BudgetType.EXPENSES,
                Contract.BudgetType.CATEGORY
        )
    }

    private val mController: Controller?

    constructor(controller: Controller?) {
        mController = controller
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_budget_type_selector_item, parent, false)
        return ViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val budgetType = BUDGET_TYPES[position]
        when (budgetType) {
            Contract.BudgetType.INCOMES -> {
                holder.mAvatarImageView.setImageResource(R.drawable.ic_bank_transfer_in_24dp)
                holder.mPrimaryTextView.setText(R.string.hint_incomes)
            }
            Contract.BudgetType.EXPENSES -> {
                holder.mAvatarImageView.setImageResource(R.drawable.ic_bank_transfer_out_24dp)
                holder.mPrimaryTextView.setText(R.string.hint_expenses)
            }
            Contract.BudgetType.CATEGORY -> {
                holder.mAvatarImageView.setImageResource(R.drawable.ic_table_large_24dp)
                holder.mPrimaryTextView.setText(R.string.hint_category)
            }
        }
        val selected = mController!!.isBudgetTypeSelected(budgetType)
        holder.mSelectorImageView.visibility = if (selected) View.VISIBLE else View.GONE
        ViewCompat.setAccessibilityDelegate(holder.itemView, SelectableRowAccessibilityDelegate(selected))
    }

    override fun getItemCount(): Int {
        return BUDGET_TYPES.size
    }

    /*package-local*/ inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mSelectorImageView: ImageView = itemView.findViewById(R.id.selector_image_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                mController.onBudgetTypeSelected(BUDGET_TYPES[adapterPosition])
            }
        }
    }

    interface Controller {

        fun onBudgetTypeSelected(budgetType: Contract.BudgetType)

        fun isBudgetTypeSelected(budgetType: Contract.BudgetType): Boolean
    }
}
