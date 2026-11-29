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

import android.database.Cursor
import androidx.recyclerview.widget.RecyclerView
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.ui.view.CardButton
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 14/03/18.
 */
class TransactionModelCursorAdapter : AbstractCursorAdapter<TransactionModelCursorAdapter.TransactionModelViewHolder> {

    private var mIndexId = 0
    private var mIndexCategoryName = 0
    private var mIndexCategoryIcon = 0
    private var mIndexWalletCurrency = 0
    private var mIndexDirection = 0
    private var mIndexMoney = 0
    private var mIndexDescription = 0

    private var mMoneyFormatter: MoneyFormatter

    private val mActionListener: ActionListener?

    constructor(actionListener: ActionListener?) : super(null, Contract.TransactionModel.ID) {
        mActionListener = actionListener
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.TransactionModel.ID)
        mIndexCategoryName = cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_NAME)
        mIndexCategoryIcon = cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_ICON)
        mIndexWalletCurrency = cursor.getColumnIndex(Contract.TransactionModel.WALLET_CURRENCY)
        mIndexDirection = cursor.getColumnIndex(Contract.TransactionModel.DIRECTION)
        mIndexMoney = cursor.getColumnIndex(Contract.TransactionModel.MONEY)
        mIndexDescription = cursor.getColumnIndex(Contract.TransactionModel.DESCRIPTION)
    }

    override fun onBindViewHolder(holder: TransactionModelViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexCategoryIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        val currency = CurrencyManager.getCurrency(cursor.getString(mIndexWalletCurrency))
        val money = cursor.getLong(mIndexMoney)
        if (cursor.getInt(mIndexDirection) == Contract.Direction.INCOME) {
            mMoneyFormatter.applyTintedIncome(holder.mMoneyTextView, currency, money)
        } else {
            mMoneyFormatter.applyTintedExpense(holder.mMoneyTextView, currency, money)
        }
        val description = cursor.getString(mIndexDescription)
        if (TextUtils.isEmpty(description)) {
            holder.mPrimaryTextView.text = cursor.getString(mIndexCategoryName)
            holder.mSecondaryTextView.text = description
        } else {
            holder.mPrimaryTextView.text = description.trim { it <= ' ' }
            holder.mSecondaryTextView.text = cursor.getString(mIndexCategoryName)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionModelViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_model_transaction_item, parent, false)
        return TransactionModelViewHolder(itemView)
    }

    inner class TransactionModelViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)
        private val mAddButton: CardButton = itemView.findViewById(R.id.add_button)
        private val mEditButton: CardButton = itemView.findViewById(R.id.edit_button)

        init {
            itemView.setOnClickListener(this)
            mAddButton.setOnClickListener(this)
            mEditButton.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    val id = cursor.getLong(mIndexId)
                    if (v === mAddButton) {
                        mActionListener.onModelAddClick(id)
                    } else if (v === mEditButton) {
                        mActionListener.onModelEditClick(id)
                    } else {
                        mActionListener.onModelClick(id)
                    }
                }
            }
        }
    }

    interface ActionListener {

        fun onModelClick(id: Long)

        fun onModelAddClick(id: Long)

        fun onModelEditClick(id: Long)
    }
}
