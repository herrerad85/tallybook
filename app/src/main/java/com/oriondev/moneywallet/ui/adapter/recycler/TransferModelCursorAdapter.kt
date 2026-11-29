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

import java.util.Locale

/**
 * Created by andrea on 14/03/18.
 */
class TransferModelCursorAdapter : AbstractCursorAdapter<TransferModelCursorAdapter.TransferModelViewHolder> {

    private var mIndexId = 0
    private var mIndexWalletFromName = 0
    private var mIndexWalletFromCurrency = 0
    private var mIndexWalletToName = 0
    private var mIndexWalletToIcon = 0
    private var mIndexMoneyFrom = 0
    private var mIndexMoneyTax = 0

    private var mMoneyFormatter: MoneyFormatter

    private val mActionListener: ActionListener?

    constructor(actionListener: ActionListener?) : super(null, Contract.TransferModel.ID) {
        mActionListener = actionListener
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.TransferModel.ID)
        mIndexWalletFromName = cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_NAME)
        mIndexWalletFromCurrency = cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_CURRENCY)
        mIndexWalletToName = cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_NAME)
        mIndexWalletToIcon = cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_ICON)
        mIndexMoneyFrom = cursor.getColumnIndex(Contract.TransferModel.MONEY_FROM)
        mIndexMoneyTax = cursor.getColumnIndex(Contract.TransferModel.MONEY_TAX)
    }

    override fun onBindViewHolder(holder: TransferModelViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexWalletToIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        holder.mPrimaryTextView.setText(R.string.system_category_transfer)
        val moneyFrom = cursor.getLong(mIndexMoneyFrom)
        val moneyTax = cursor.getLong(mIndexMoneyTax)
        val currencyFrom = CurrencyManager.getCurrency(cursor.getString(mIndexWalletFromCurrency))
        mMoneyFormatter.applyNotTinted(holder.mMoneyTextView, currencyFrom, moneyFrom)
        val walletFrom = cursor.getString(mIndexWalletFromName)
        val walletTo = cursor.getString(mIndexWalletToName)
        holder.mSecondaryTextView.text = String.format(Locale.ENGLISH, "%s -> %s", walletFrom, walletTo)
        if (moneyTax != 0L) {
            holder.mTaxLayout.visibility = View.VISIBLE
            mMoneyFormatter.applyNotTinted(holder.mTaxTextView, currencyFrom, moneyTax)
        } else {
            holder.mTaxLayout.visibility = View.GONE
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransferModelViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_model_transfer_item, parent, false)
        return TransferModelViewHolder(itemView)
    }

    inner class TransferModelViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)
        internal val mTaxLayout: ViewGroup = itemView.findViewById(R.id.tax_layout)
        internal val mTaxTextView: TextView = itemView.findViewById(R.id.tax_body_text_view)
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
