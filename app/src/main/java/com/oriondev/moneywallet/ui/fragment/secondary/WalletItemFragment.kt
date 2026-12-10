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


package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.os.Bundle
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.RecurrenceBroadcastReceiver
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditWalletActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 03/04/18.
 */
class WalletItemFragment : SecondaryPanelFragment(), LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val WALLET_LOADER_ID = 246390
    }

    private var mProgressLayout: View? = null
    private var mMainLayout: View? = null

    private var mAvatarImageView: ImageView? = null
    private var mNameTextView: TextView? = null
    private var mCurrencyTextView: TextView? = null
    private var mStartMoneyTextView: TextView? = null
    private var mGroupTextView: TextView? = null
    private var mNoteTextView: TextView? = null
    private var mNotExcludeTotalCheckBox: CheckBox? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_header_show_icon_name_item, parent, true)
        mAvatarImageView = view.findViewById(R.id.avatar_image_view)
        mNameTextView = view.findViewById(R.id.name_text_view)
    }

    override fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_panel_show_wallet_item, parent, true)
        mProgressLayout = view.findViewById(R.id.secondary_panel_progress_wheel)
        mMainLayout = view.findViewById(R.id.secondary_panel_layout)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mStartMoneyTextView = view.findViewById(R.id.start_money_text_view)
        mGroupTextView = view.findViewById(R.id.group_text_view)
        mNoteTextView = view.findViewById(R.id.note_text_view)
        mNotExcludeTotalCheckBox = view.findViewById(R.id.not_exclude_total_check_box)
    }

    override fun getTitle(): String? {
        return getString(R.string.title_fragment_item_wallet)
    }

    override fun onInflateMenu(): Int {
        return R.menu.menu_archive_edit_delete_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_archive_item) {
            showArchiveDialog(activity)
        } else if (menuId == R.id.action_unarchive_item) {
            showUnarchiveDialog(activity)
        } else if (menuId == R.id.action_edit_item) {
            val intent = Intent(activity, NewEditWalletActivity::class.java)
            intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
            intent.putExtra(NewEditItemActivity.ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_delete_item) {
            showDeleteDialog(activity)
        }
        return false
    }

    private fun showArchiveDialog(context: Context?) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_action_archive_wallet)
                .setPositiveButton(android.R.string.yes, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, itemId)
                            val contentValues = ContentValues()
                            contentValues.put(Contract.Wallet.ARCHIVED, true)
                            val rows = activity.contentResolver.update(uri, contentValues, null, null)
                            if (rows > 0) {
                                setMenuItemVisibility(R.id.action_archive_item, false)
                                setMenuItemVisibility(R.id.action_unarchive_item, true)
                            }
                        }
                    }

                })
                .setNegativeButton(android.R.string.no, null)
                .show()
    }

    private fun showUnarchiveDialog(context: Context?) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_action_unarchive_wallet)
                .setPositiveButton(android.R.string.yes, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, itemId)
                            val contentValues = ContentValues()
                            contentValues.put(Contract.Wallet.ARCHIVED, false)
                            val rows = activity.contentResolver.update(uri, contentValues, null, null)
                            if (rows > 0) {
                                setMenuItemVisibility(R.id.action_archive_item, true)
                                setMenuItemVisibility(R.id.action_unarchive_item, false)
                            }
                        }
                    }

                })
                .setNegativeButton(android.R.string.no, null)
                .show()
    }

    private fun showDeleteDialog(context: Context?) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_delete_wallet)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, itemId)
                        val appContext = context!!.applicationContext
                        deleteItemInBackground(uri, { e ->
                            if (e.errorCode == Contract.ErrorCode.WALLET_USED_IN_TRANSFER) {
                                ThemedDialog.buildMaterialDialog(requireActivity())
                                        .setTitle(R.string.title_error)
                                        .setMessage(R.string.message_error_delete_wallet_of_transfer)
                                        .setPositiveButton(android.R.string.ok, null)
                                        .show()
                            }
                        }, { RecurrenceBroadcastReceiver.scheduleRecurrenceTask(appContext) })
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    override fun onShowItemId(itemId: Long) {
        setLoadingScreen(true)
        LoaderManager.getInstance(this).restartLoader(WALLET_LOADER_ID, null, this)
    }

    private fun setLoadingScreen(loading: Boolean) {
        if (loading) {
            mAvatarImageView!!.setImageDrawable(null)
            mNameTextView!!.setText(null)
            mCurrencyTextView!!.setText(null)
            mStartMoneyTextView!!.setText(null)
            mGroupTextView!!.setText(null)
            mNoteTextView!!.setText(null)
            mProgressLayout!!.visibility = View.VISIBLE
            mMainLayout!!.visibility = View.GONE
            setMenuItemVisibility(R.id.action_archive_item, false)
            setMenuItemVisibility(R.id.action_unarchive_item, false)
        } else {
            mProgressLayout!!.visibility = View.GONE
            mMainLayout!!.visibility = View.VISIBLE
        }
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, itemId)
            val projection = arrayOf(
                    Contract.Wallet.NAME,
                    Contract.Wallet.ICON,
                    Contract.Wallet.CURRENCY,
                    Contract.Wallet.START_MONEY,
                    Contract.Wallet.GROUP,
                    Contract.Wallet.NOTE,
                    Contract.Wallet.COUNT_IN_TOTAL,
                    Contract.Wallet.ARCHIVED
            )
            return CursorLoader(activity, uri, projection, null, null, null)
        }
        throw IllegalStateException("Activity is null")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        if (cursor != null && cursor.moveToFirst()) {
            val icon: Icon? = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Wallet.ICON)))
            IconLoader.loadInto(icon, mAvatarImageView)
            mNameTextView!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Wallet.NAME)))
            val currencyIso: String? = cursor.getString(cursor.getColumnIndex(Contract.Wallet.CURRENCY))
            val currency: CurrencyUnit? = CurrencyManager.getCurrency(currencyIso)
            // the wallet can name a currency this installation does not have, which a restore from
            // another one leaves behind, and then the iso is the only name there is. The money
            // below already reads a null currency, this line did not
            mCurrencyTextView!!.setText(if (currency != null) currency.name else currencyIso)
            val startMoney: Long = cursor.getLong(cursor.getColumnIndex(Contract.Wallet.START_MONEY))
            mMoneyFormatter.applyNotTinted(mStartMoneyTextView, currency, startMoney)
            val group: String? = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.GROUP))
            if (!TextUtils.isEmpty(group)) {
                mGroupTextView!!.setText(group)
                mGroupTextView!!.visibility = View.VISIBLE
            } else {
                mGroupTextView!!.visibility = View.GONE
            }
            val note: String? = cursor.getString(cursor.getColumnIndex(Contract.Wallet.NOTE))
            if (!TextUtils.isEmpty(note)) {
                mNoteTextView!!.setText(note)
                mNoteTextView!!.visibility = View.VISIBLE
            } else {
                mNoteTextView!!.visibility = View.GONE
            }
            if (cursor.getInt(cursor.getColumnIndex(Contract.Wallet.ARCHIVED)) == 1) {
                setMenuItemVisibility(R.id.action_archive_item, false)
                setMenuItemVisibility(R.id.action_unarchive_item, true)
            } else {
                setMenuItemVisibility(R.id.action_archive_item, true)
                setMenuItemVisibility(R.id.action_unarchive_item, false)
            }
            mNotExcludeTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Wallet.COUNT_IN_TOTAL)) == 1)
        } else {
            showItemId(0L)
        }
        setLoadingScreen(false)
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        // nothing to release
    }
}
