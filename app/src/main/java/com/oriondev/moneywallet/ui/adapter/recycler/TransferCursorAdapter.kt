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
import com.oriondev.moneywallet.storage.wrapper.TransferHeaderCursor
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.Date
import java.util.Locale

/**
 * Created by andrea on 03/03/18.
 */
class TransferCursorAdapter : AbstractCursorAdapter<RecyclerView.ViewHolder> {

    private val mActionListener: ActionListener?

    private var mIndexType = 0
    private var mIndexHeaderStartDate = 0
    private var mIndexHeaderEndDate = 0
    private var mIndexHeaderGroupType = 0
    private var mIndexTransferId = 0
    private var mIndexWalletFromName = 0
    private var mIndexWalletFromIcon = 0
    private var mIndexWalletFromCurrency = 0
    private var mIndexWalletToName = 0
    private var mIndexWalletToIcon = 0
    private var mIndexWalletToCurrency = 0
    private var mIndexMoneyFrom = 0
    private var mIndexMoneyTo = 0
    private var mIndexMoneyTax = 0
    private var mIndexDate = 0
    private var mIndexDescription = 0

    private var mMoneyFormatter: MoneyFormatter

    constructor(actionListener: ActionListener?) : super(null, Contract.Transfer.ID) {
        mActionListener = actionListener
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexType = cursor.getColumnIndex(TransferHeaderCursor.COLUMN_ITEM_TYPE)
        mIndexHeaderStartDate = cursor.getColumnIndex(TransferHeaderCursor.COLUMN_HEADER_START_DATE)
        mIndexHeaderEndDate = cursor.getColumnIndex(TransferHeaderCursor.COLUMN_HEADER_END_DATE)
        mIndexHeaderGroupType = cursor.getColumnIndex(TransferHeaderCursor.COLUMN_HEADER_GROUP_TYPE)
        mIndexTransferId = cursor.getColumnIndex(Contract.Transfer.ID)
        mIndexWalletFromName = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_NAME)
        mIndexWalletFromIcon = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_ICON)
        mIndexWalletFromCurrency = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_CURRENCY)
        mIndexWalletToName = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_NAME)
        mIndexWalletToIcon = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_ICON)
        mIndexWalletToCurrency = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_CURRENCY)
        mIndexMoneyFrom = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_MONEY)
        mIndexMoneyTo = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_MONEY)
        mIndexMoneyTax = cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TAX_MONEY)
        mIndexDate = cursor.getColumnIndex(Contract.Transfer.DATE)
        mIndexDescription = cursor.getColumnIndex(Contract.Transfer.DESCRIPTION)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, cursor: Cursor) {
        if (holder is HeaderViewHolder) {
            onBindHeaderViewHolder(holder, cursor)
        } else if (holder is TransferViewHolder) {
            onBindItemViewHolder(holder, cursor)
        }
    }

    private fun onBindItemViewHolder(holder: TransferViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexWalletToIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        val walletFrom = cursor.getString(mIndexWalletFromName)
        val walletTo = cursor.getString(mIndexWalletToName)
        holder.mPrimaryTextView.text = String.format(Locale.ENGLISH, "%s -> %s", walletFrom, walletTo)
        holder.mSecondaryTextView.text = cursor.getString(mIndexDescription)
        if (DateUtils.isDatedAhead(cursor.getString(mIndexDate), DateUtils.getSQLDateTimeString(Date()))) {
            holder.mFutureImageView.visibility = View.VISIBLE
            holder.mFutureImageView.contentDescription =
                    holder.itemView.resources.getString(R.string.description_dated_ahead)
        } else {
            holder.mFutureImageView.visibility = View.GONE
            holder.mFutureImageView.contentDescription = null
        }
        val currency = CurrencyManager.getCurrency(cursor.getString(mIndexWalletFromCurrency))
        val money = cursor.getLong(mIndexMoneyFrom)
        mMoneyFormatter.applyNotTinted(holder.mMoneyTextView, currency, money)
        val date = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexDate))
        DateFormatter.applyDate(holder.mDateTextView, date)
    }

    private fun onBindHeaderViewHolder(holder: HeaderViewHolder, cursor: Cursor) {
        val start = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexHeaderStartDate))
        val end = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexHeaderEndDate))
        DateFormatter.applyDateRange(holder.mLeftTextView, start, end)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        if (viewType == TransferHeaderCursor.TYPE_HEADER) {
            val itemView = inflater.inflate(R.layout.adapter_header_item, parent, false)
            return HeaderViewHolder(itemView)
        } else if (viewType == TransferHeaderCursor.TYPE_ITEM) {
            val itemView = inflater.inflate(R.layout.adapter_transfer_item, parent, false)
            return TransferViewHolder(itemView)
        } else {
            throw IllegalArgumentException("Invalid view type: " + viewType)
        }
    }

    override fun getItemViewType(position: Int): Int {
        return getSafeCursor(position)!!.getInt(mIndexType)
    }

    inner class HeaderViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mLeftTextView: TextView = itemView.findViewById(R.id.left_text_view)
        private val mRightTextView: TextView = itemView.findViewById(R.id.right_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                mActionListener.onHeaderClick()
            }
        }
    }

    inner class TransferViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mFutureImageView: ImageView = itemView.findViewById(R.id.future_image_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)
        internal val mDateTextView: TextView = itemView.findViewById(R.id.date_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    mActionListener.onTransferClick(cursor.getLong(mIndexTransferId))
                }
            }
        }
    }

    interface ActionListener {

        fun onHeaderClick()

        fun onTransferClick(id: Long)
    }
}
