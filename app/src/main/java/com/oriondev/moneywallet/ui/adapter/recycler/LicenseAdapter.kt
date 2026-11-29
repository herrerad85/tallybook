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
import com.oriondev.moneywallet.model.License

/**
 * Created by andrea on 31/03/18.
 */
class LicenseAdapter : RecyclerView.Adapter<LicenseAdapter.ViewHolder> {

    private val mController: Controller?
    private var mLicenses: List<License>? = null

    constructor(controller: Controller?) {
        mController = controller
    }

    fun setLicenses(licenses: List<License>?) {
        mLicenses = licenses
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val view = inflater.inflate(R.layout.adapter_license_item, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val license = mLicenses!![position]
        holder.mPrimaryTextView.text = license.getName()
        holder.mSecondaryTextView.text = license.getTypeName()
    }

    override fun getItemCount(): Int {
        return if (mLicenses != null) mLicenses!!.size else 0
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                mController.onLicenseClick(mLicenses!![adapterPosition])
            }
        }
    }

    interface Controller {

        fun onLicenseClick(license: License)
    }
}
