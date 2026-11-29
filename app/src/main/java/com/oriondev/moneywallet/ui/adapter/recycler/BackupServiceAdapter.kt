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
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.BackupService
import com.oriondev.moneywallet.storage.database.backup.BackupManager

/**
 * Created by andre on 21/03/2018.
 */
class BackupServiceAdapter : RecyclerView.Adapter<BackupServiceAdapter.ViewHolder> {

    private val mBackupServices: List<BackupService>
    private val mController: Controller?

    constructor(controller: Controller?) {
        mBackupServices = BackupManager.getBackupServices()
        mController = controller
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_backup_service_item, parent, false)
        return ViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val backupService = mBackupServices[position]
        holder.mAvatarImageView.setImageResource(backupService.getIconRes())
        holder.mPrimaryTextView.setText(backupService.getNameRes())
    }

    override fun getItemCount(): Int {
        return mBackupServices.size
    }

    /*package-local*/ inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                mController.onBackupServiceClick(mBackupServices[adapterPosition])
            }
        }
    }

    interface Controller {

        fun onBackupServiceClick(service: BackupService)
    }
}
