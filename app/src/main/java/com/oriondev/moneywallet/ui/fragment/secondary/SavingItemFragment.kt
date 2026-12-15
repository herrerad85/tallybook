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
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditSavingActivity
import com.oriondev.moneywallet.ui.activity.TransactionListActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 03/04/18.
 */
class SavingItemFragment : SecondaryPanelFragment(), LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val SAVING_LOADER_ID = 53324
    }

    private var mProgressLayout: View? = null
    private var mMainLayout: View? = null

    private var mAvatarImageView: ImageView? = null
    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null

    private var mDescriptionTextView: TextView? = null
    private var mStartMoneyTextView: TextView? = null
    private var mExpirationDateTextView: TextView? = null
    private var mWalletTextView: TextView? = null
    private var mNoteTextView: TextView? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_header_show_icon_money_item, parent, true)
        mAvatarImageView = view.findViewById(R.id.avatar_image_view)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
    }

    override fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_panel_show_saving_item, parent, true)
        mProgressLayout = view.findViewById(R.id.secondary_panel_progress_wheel)
        mMainLayout = view.findViewById(R.id.secondary_panel_layout)
        mDescriptionTextView = view.findViewById(R.id.description_text_view)
        mStartMoneyTextView = view.findViewById(R.id.start_money_text_view)
        mExpirationDateTextView = view.findViewById(R.id.expiration_date_text_view)
        mWalletTextView = view.findViewById(R.id.wallet_text_view)
        mNoteTextView = view.findViewById(R.id.note_text_view)
    }

    override fun getTitle(): String? {
        return getString(R.string.title_fragment_item_saving)
    }

    override fun onInflateMenu(): Int {
        return R.menu.menu_list_archive_edit_delete_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_show_transaction_list) {
            val intent = Intent(activity, TransactionListActivity::class.java)
            intent.putExtra(TransactionListActivity.SAVING_ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_archive_item) {
            showArchiveDialog(activity)
        } else if (menuId == R.id.action_unarchive_item) {
            showUnarchiveDialog(activity)
        } else if (menuId == R.id.action_edit_item) {
            val intent = Intent(activity, NewEditSavingActivity::class.java)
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
                .setMessage(R.string.message_action_archive_saving)
                .setPositiveButton(android.R.string.yes, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, itemId)
                            val contentValues = ContentValues()
                            contentValues.put(Contract.Saving.COMPLETE, true)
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
                .setMessage(R.string.message_action_unarchive_saving)
                .setPositiveButton(android.R.string.yes, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, itemId)
                            val contentValues = ContentValues()
                            contentValues.put(Contract.Saving.COMPLETE, false)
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
                .setMessage(R.string.message_delete_saving)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, itemId)
                            val contentResolver = activity.contentResolver
                            contentResolver.delete(uri, null, null)
                            navigateBackSafely()
                            showItemId(0L)
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    override fun onShowItemId(itemId: Long) {
        setLoadingScreen(true)
        LoaderManager.getInstance(this).restartLoader(SAVING_LOADER_ID, null, this)
    }

    private fun setLoadingScreen(loading: Boolean) {
        if (loading) {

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
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, itemId)
            val projection = arrayOf(
                    Contract.Saving.ID,
                    Contract.Saving.ICON,
                    Contract.Saving.WALLET_CURRENCY,
                    Contract.Saving.DESCRIPTION,
                    Contract.Saving.START_MONEY,
                    Contract.Saving.END_MONEY,
                    Contract.Saving.END_DATE,
                    Contract.Saving.WALLET_NAME,
                    Contract.Saving.NOTE,
                    Contract.Saving.COMPLETE
            )
            return CursorLoader(activity, uri, projection, null, null, null)
        }
        throw IllegalStateException("Activity is null")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        if (loader.id == SAVING_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val icon: Icon? = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Saving.ICON)))
                IconLoader.loadInto(icon, mAvatarImageView)
                val iso: String? = cursor.getString(cursor.getColumnIndex(Contract.Saving.WALLET_CURRENCY))
                val currency: CurrencyUnit? = CurrencyManager.getCurrency(iso)
                if (currency != null) {
                    mCurrencyTextView!!.setText(currency.symbol)
                } else {
                    mCurrencyTextView!!.setText("?")
                }
                val money: Long = cursor.getLong(cursor.getColumnIndex(Contract.Saving.END_MONEY))
                mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
                val description: String? = cursor.getString(cursor.getColumnIndex(Contract.Saving.DESCRIPTION))
                if (!TextUtils.isEmpty(description)) {
                    mDescriptionTextView!!.setText(description)
                    mDescriptionTextView!!.visibility = View.VISIBLE
                } else {
                    mDescriptionTextView!!.visibility = View.GONE
                }
                val startMoney: Long = cursor.getLong(cursor.getColumnIndex(Contract.Saving.START_MONEY))
                mStartMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, startMoney, MoneyFormatter.CurrencyMode.ALWAYS_SHOWN))
                val expirationDate: String? = cursor.getString(cursor.getColumnIndex(Contract.Saving.END_DATE))
                if (!TextUtils.isEmpty(expirationDate)) {
                    DateFormatter.applyDate(mExpirationDateTextView, DateUtils.getDateFromSQLDateString(expirationDate))
                    mExpirationDateTextView!!.visibility = View.VISIBLE
                } else {
                    mExpirationDateTextView!!.visibility = View.GONE
                }
                val wallet: String? = cursor.getString(cursor.getColumnIndex(Contract.Saving.WALLET_NAME))
                mWalletTextView!!.setText(wallet)
                val note: String? = cursor.getString(cursor.getColumnIndex(Contract.Saving.NOTE))
                if (!TextUtils.isEmpty(note)) {
                    mNoteTextView!!.setText(note)
                    mNoteTextView!!.visibility = View.VISIBLE
                } else {
                    mNoteTextView!!.visibility = View.GONE
                }
                if (cursor.getInt(cursor.getColumnIndex(Contract.Saving.COMPLETE)) == 1) {
                    setMenuItemVisibility(R.id.action_archive_item, false)
                    setMenuItemVisibility(R.id.action_unarchive_item, true)
                } else {
                    setMenuItemVisibility(R.id.action_archive_item, true)
                    setMenuItemVisibility(R.id.action_unarchive_item, false)
                }
            } else {
                showItemId(0L)
            }
            setLoadingScreen(false)
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        // nothing to release
    }
}
