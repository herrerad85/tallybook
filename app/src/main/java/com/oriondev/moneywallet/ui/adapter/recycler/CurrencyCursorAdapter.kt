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

import com.bumptech.glide.Glide
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract

import java.util.Locale

/**
 * Created by andrea on 09/02/18.
 */
class CurrencyCursorAdapter : AbstractCursorAdapter<CurrencyCursorAdapter.CurrencyViewHolder> {

    private var mIndexIso = 0
    private var mIndexName = 0
    private var mIndexSymbol = 0
    private var mIndexFavourite = 0

    private val mListener: CurrencyActionListener?

    constructor(listener: CurrencyActionListener?) : super(null, Contract.Currency.ISO) {
        mListener = listener
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexIso = cursor.getColumnIndex(Contract.Currency.ISO)
        mIndexName = cursor.getColumnIndex(Contract.Currency.NAME)
        mIndexSymbol = cursor.getColumnIndex(Contract.Currency.SYMBOL)
        mIndexFavourite = cursor.getColumnIndex(Contract.Currency.FAVOURITE)
    }

    override fun onBindViewHolder(holder: CurrencyViewHolder, cursor: Cursor) {
        val iso = cursor.getString(mIndexIso)
        val name = cursor.getString(mIndexName)
        val symbol = cursor.getString(mIndexSymbol)
        val context = holder.mIconView.context
        val currencyFlag = CurrencyUnit.getCurrencyFlag(context, iso)
        if (currencyFlag > 0) {
            holder.mIconView.setImageDrawable(null)
            Glide.with(holder.mIconView)
                    .load(currencyFlag)
                    .into(holder.mIconView)
        } else {
            holder.mIconView.setImageDrawable(CurrencyUnit.getCurrencyDrawable(iso))
        }
        holder.mNameView.text = name
        if (!TextUtils.isEmpty(symbol)) {
            holder.mSymbolView.text = String.format(Locale.ENGLISH, "%s (%s)", iso, symbol)
        } else {
            holder.mSymbolView.text = iso
        }
        val favorite = cursor.getInt(mIndexFavourite) == 1
        if (favorite) {
            holder.mFavoriteView.setImageResource(R.drawable.ic_star_black_24dp)
        } else {
            holder.mFavoriteView.setImageResource(R.drawable.ic_star_border_black_24dp)
        }
        holder.mFavoriteView.contentDescription = holder.itemView.context.getString(
                if (favorite) R.string.description_currency_unpin
                else R.string.description_currency_favorite, name)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CurrencyViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_currency_item, parent, false)
        return CurrencyViewHolder(itemView)
    }

    inner class CurrencyViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mIconView: ImageView = itemView.findViewById(R.id.icon_image_view)
        internal val mNameView: TextView = itemView.findViewById(R.id.name_text_view)
        internal val mSymbolView: TextView = itemView.findViewById(R.id.secondary_text_view)
        internal val mFavoriteView: ImageView = itemView.findViewById(R.id.favorite_image_view)

        init {
            itemView.setOnClickListener(this)
            // Its own listener, because a tap on the row still means what it always did:
            // pick this currency, or open it for editing.
            mFavoriteView.setOnClickListener(object : View.OnClickListener {

                override fun onClick(view: View) {
                    val cursor = getSafeCursor(adapterPosition)
                    if (cursor != null && mListener != null) {
                        val iso = cursor.getString(mIndexIso)
                        val favourite = cursor.getInt(mIndexFavourite) == 1
                        mListener.onCurrencyFavourite(iso, !favourite)
                    }
                }

            })
        }

        override fun onClick(v: View) {
            if (mListener != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    val iso = cursor.getString(mIndexIso)
                    mListener.onCurrencyClick(iso)
                }
            }
        }
    }

    interface CurrencyActionListener {

        fun onCurrencyClick(iso: String?)

        fun onCurrencyFavourite(iso: String?, newValue: Boolean)
    }
}
