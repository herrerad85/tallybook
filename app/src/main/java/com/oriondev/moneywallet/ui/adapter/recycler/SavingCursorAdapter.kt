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
import com.oriondev.moneywallet.ui.view.MaterialProgressBar
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 06/03/18.
 */
class SavingCursorAdapter : AbstractCursorAdapter<SavingCursorAdapter.ViewHolder> {

    private var mIndexId = 0
    private var mIndexIcon = 0
    private var mIndexDescription = 0
    private var mIndexComplete = 0
    private var mIndexStartMoney = 0
    private var mIndexEndMoney = 0
    private var mIndexCurrency = 0
    private var mIndexProgress = 0

    private var mMoneyFormatter: MoneyFormatter

    private val mActionListener: ActionListener?

    constructor(actionListener: ActionListener?) : super(null, Contract.Saving.ID) {
        mActionListener = actionListener
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.Saving.ID)
        mIndexIcon = cursor.getColumnIndex(Contract.Saving.ICON)
        mIndexDescription = cursor.getColumnIndex(Contract.Saving.DESCRIPTION)
        mIndexComplete = cursor.getColumnIndex(Contract.Saving.COMPLETE)
        mIndexStartMoney = cursor.getColumnIndex(Contract.Saving.START_MONEY)
        mIndexEndMoney = cursor.getColumnIndex(Contract.Saving.END_MONEY)
        mIndexCurrency = cursor.getColumnIndex(Contract.Saving.WALLET_CURRENCY)
        mIndexProgress = cursor.getColumnIndex(Contract.Saving.PROGRESS)
    }

    override fun onBindViewHolder(holder: SavingCursorAdapter.ViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        holder.mDescriptionTextView.text = cursor.getString(mIndexDescription)
        val currency = CurrencyManager.getCurrency(cursor.getString(mIndexCurrency))
        val target = cursor.getLong(mIndexEndMoney)
        mMoneyFormatter.applyNotTinted(holder.mMoneyTextView, currency, target)
        if (cursor.getInt(mIndexComplete) == 0) {
            holder.mProgressLayout.visibility = View.VISIBLE
            holder.mButtonLayoutFix.visibility = View.GONE
            holder.mButtonLayout.visibility = View.VISIBLE
            val startMoney = cursor.getLong(mIndexStartMoney)
            val progress = cursor.getLong(mIndexProgress)
            val current = startMoney + progress
            val needed = Math.max(target - current, 0L)
            holder.mProgressBar.setMaxValue(target)
            holder.mProgressBar.setProgressValue(current)
            mMoneyFormatter.applyNotTinted(holder.mCurrentMoneyTextView, currency, current)
            mMoneyFormatter.applyNotTinted(holder.mNeededMoneyTextView, currency, needed)
            holder.mWithdrawEverythingButton.visibility = if (needed == 0L) View.VISIBLE else View.GONE
            holder.mWithdrawButton.visibility = if (needed == 0L) View.GONE else View.VISIBLE
            holder.mDepositButton.visibility = if (needed == 0L) View.GONE else View.VISIBLE
        } else {
            holder.mProgressLayout.visibility = View.GONE
            holder.mButtonLayoutFix.visibility = View.VISIBLE
            holder.mButtonLayout.visibility = View.GONE
            holder.mProgressBar.setMaxValue(target)
            holder.mProgressBar.setProgressValue(target)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SavingCursorAdapter.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_saving_item, parent, false)
        return ViewHolder(itemView)
    }

    inner class ViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mDescriptionTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mProgressBar: MaterialProgressBar = itemView.findViewById(R.id.progress_bar)
        internal val mProgressLayout: View = itemView.findViewById(R.id.progress_layout)
        internal val mCurrentMoneyTextView: TextView = itemView.findViewById(R.id.current_body_text_view)
        internal val mNeededMoneyTextView: TextView = itemView.findViewById(R.id.needed_body_text_view)
        internal val mButtonLayoutFix: View = itemView.findViewById(R.id.button_bar_empty_fix)
        internal val mButtonLayout: ViewGroup = itemView.findViewById(R.id.button_bar_layout)
        internal val mWithdrawEverythingButton: CardButton = itemView.findViewById(R.id.withdraw_everything_button)
        internal val mWithdrawButton: CardButton = itemView.findViewById(R.id.withdraw_button)
        internal val mDepositButton: CardButton = itemView.findViewById(R.id.deposit_button)

        init {
            itemView.setOnClickListener(this)
            mWithdrawEverythingButton.setOnClickListener(this)
            mWithdrawButton.setOnClickListener(this)
            mDepositButton.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    val savingId = cursor.getLong(mIndexId)
                    if (v === itemView) {
                        mActionListener.onSavingClick(savingId)
                    } else if (v === mWithdrawEverythingButton) {
                        mActionListener.onWithdrawEverything(savingId)
                    } else if (v === mWithdrawButton) {
                        mActionListener.onWithdraw(savingId)
                    } else if (v === mDepositButton) {
                        mActionListener.onDeposit(savingId)
                    }
                }
            }
        }
    }

    interface ActionListener {

        fun onSavingClick(id: Long)

        fun onWithdrawEverything(id: Long)

        fun onWithdraw(id: Long)

        fun onDeposit(id: Long)
    }
}
