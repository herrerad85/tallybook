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
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andre on 18/03/2018.
 */
class WalletSelectorCursorAdapter : AbstractCursorAdapter<WalletSelectorCursorAdapter.ViewHolder> {

    private var mIndexId = 0
    private var mIndexName = 0
    private var mIndexIcon = 0
    private var mIndexCurrency = 0
    private var mIndexStartMoney = 0
    private var mIndexTotalMoney = 0

    private var mMoneyFormatter: MoneyFormatter

    private val mController: Controller?

    constructor(controller: Controller?) : super(null, Contract.Wallet.ID) {
        mController = controller
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.Wallet.ID)
        mIndexName = cursor.getColumnIndex(Contract.Wallet.NAME)
        mIndexIcon = cursor.getColumnIndex(Contract.Wallet.ICON)
        mIndexCurrency = cursor.getColumnIndex(Contract.Wallet.CURRENCY)
        mIndexStartMoney = cursor.getColumnIndex(Contract.Wallet.START_MONEY)
        mIndexTotalMoney = cursor.getColumnIndex(Contract.Wallet.TOTAL_MONEY)
    }

    override fun onBindViewHolder(holder: ViewHolder, cursor: Cursor) {
        IconLoader.parseAndLoad(cursor.getString(mIndexIcon), holder.mIconView)
        holder.mNameView.text = cursor.getString(mIndexName)
        val currency = CurrencyManager.getCurrency(cursor.getString(mIndexCurrency))
        val money = cursor.getLong(mIndexStartMoney) + cursor.getLong(mIndexTotalMoney)
        mMoneyFormatter.applyNotTinted(holder.mMoneyView, currency, money)
        if (mController != null) {
            val id = cursor.getLong(mIndexId)
            val selected = mController.isWalletSelected(id)
            val visibility = if (selected) View.VISIBLE else View.INVISIBLE
            holder.mSelectorImageView.visibility = visibility
            ViewCompat.setAccessibilityDelegate(holder.itemView, SelectableRowAccessibilityDelegate(selected))
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_wallet_selector_item, parent, false)
        return ViewHolder(itemView)
    }

    inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mIconView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mNameView: TextView = itemView.findViewById(R.id.name_text_view)
        internal val mMoneyView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mSelectorImageView: ImageView = itemView.findViewById(R.id.selector_image_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    val wallet = Wallet(
                            cursor.getLong(mIndexId),
                            cursor.getString(mIndexName),
                            IconLoader.parse(cursor.getString(mIndexIcon)),
                            CurrencyManager.getCurrency(cursor.getString(mIndexCurrency)),
                            cursor.getLong(mIndexStartMoney),
                            cursor.getLong(mIndexTotalMoney)
                    )
                    mController.onWalletClick(wallet)
                }
            }
        }
    }

    interface Controller {

        fun onWalletClick(wallet: Wallet)

        fun isWalletSelected(id: Long): Boolean
    }
}
