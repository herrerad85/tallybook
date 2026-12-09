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
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransferModelActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 03/04/18.
 */
class TransferModelItemFragment : SecondaryPanelFragment(), LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val TRANSFER_MODEL_LOADER_ID = 53326
    }

    private var mProgressLayout: View? = null
    private var mMainLayout: View? = null

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null

    private var mDescriptionTextView: TextView? = null
    private var mWalletFromTextView: TextView? = null
    private var mWalletToTextView: TextView? = null
    private var mTaxTextView: TextView? = null
    private var mEventTextView: TextView? = null
    private var mPlaceTextView: TextView? = null
    private var mNoteTextView: TextView? = null
    private var mConfirmedCheckBox: CheckBox? = null
    private var mCountInTotalCheckBox: CheckBox? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_header_show_money_item, parent, true)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
    }

    override fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_panel_show_transfer_model_item, parent, true)
        mProgressLayout = view.findViewById(R.id.secondary_panel_progress_wheel)
        mMainLayout = view.findViewById(R.id.secondary_panel_layout)
        mDescriptionTextView = view.findViewById(R.id.description_text_view)
        mWalletFromTextView = view.findViewById(R.id.wallet_from_text_view)
        mWalletToTextView = view.findViewById(R.id.wallet_to_text_view)
        mTaxTextView = view.findViewById(R.id.tax_text_view)
        mEventTextView = view.findViewById(R.id.event_text_view)
        mPlaceTextView = view.findViewById(R.id.place_text_view)
        mNoteTextView = view.findViewById(R.id.note_text_view)
        mConfirmedCheckBox = view.findViewById(R.id.confirmed_checkbox)
        mCountInTotalCheckBox = view.findViewById(R.id.count_in_total_checkbox)
    }

    override fun getTitle(): String? {
        return getString(R.string.title_fragment_item_model)
    }

    override fun onInflateMenu(): Int {
        return R.menu.menu_edit_delete_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_edit_item) {
            val intent = Intent(activity, NewEditTransferModelActivity::class.java)
            intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
            intent.putExtra(NewEditItemActivity.ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_delete_item) {
            showDeleteDialog(activity)
        }
        return false
    }

    private fun showDeleteDialog(context: Context?) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_delete_transfer_model)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFER_MODELS, itemId)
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
        LoaderManager.getInstance(this).restartLoader(TRANSFER_MODEL_LOADER_ID, null, this)
    }

    private fun setLoadingScreen(loading: Boolean) {
        if (loading) {
            mMoneyTextView!!.setText(null)
            mCurrencyTextView!!.setText(null)
            mDescriptionTextView!!.setText(null)
            mWalletFromTextView!!.setText(null)
            mWalletToTextView!!.setText(null)
            mTaxTextView!!.setText(null)
            mEventTextView!!.setText(null)
            mPlaceTextView!!.setText(null)
            mNoteTextView!!.setText(null)
            mConfirmedCheckBox!!.setText(null)
            mCountInTotalCheckBox!!.setText(null)
            mProgressLayout!!.visibility = View.VISIBLE
            mMainLayout!!.visibility = View.GONE
        } else {
            mProgressLayout!!.visibility = View.GONE
            mMainLayout!!.visibility = View.VISIBLE
        }
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFER_MODELS, itemId)
            val projection = arrayOf(
                    "*"
            )
            return CursorLoader(activity, uri, projection, null, null, null)
        }
        throw IllegalStateException("Activity is null")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        if (cursor != null && cursor.moveToFirst()) {
            val iso: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_CURRENCY))
            val currency: CurrencyUnit? = CurrencyManager.getCurrency(iso)
            if (currency != null) {
                mCurrencyTextView!!.setText(currency.symbol)
            } else {
                mCurrencyTextView!!.setText("?")
            }
            val money: Long = cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_FROM))
            mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
            val description: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.DESCRIPTION))
            if (!TextUtils.isEmpty(description)) {
                mDescriptionTextView!!.setText(description)
                mDescriptionTextView!!.visibility = View.VISIBLE
            } else {
                mDescriptionTextView!!.visibility = View.GONE
            }
            val walletFrom: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_NAME))
            val walletTo: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_NAME))
            mWalletFromTextView!!.setText(walletFrom)
            mWalletToTextView!!.setText(walletTo)
            if (cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_TAX)) > 0L) {
                val tax: Long = cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_TAX))
                mTaxTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, tax))
                mTaxTextView!!.visibility = View.VISIBLE
            } else {
                mTaxTextView!!.visibility = View.GONE
            }
            val event: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.EVENT_NAME))
            if (!TextUtils.isEmpty(event)) {
                mEventTextView!!.setText(event)
                mEventTextView!!.visibility = View.VISIBLE
            } else {
                mEventTextView!!.visibility = View.GONE
            }
            val place: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.PLACE_NAME))
            if (!TextUtils.isEmpty(place)) {
                mPlaceTextView!!.setText(place)
                mPlaceTextView!!.visibility = View.VISIBLE
            } else {
                mPlaceTextView!!.visibility = View.GONE
            }
            val note: String? = cursor.getString(cursor.getColumnIndex(Contract.TransferModel.NOTE))
            if (!TextUtils.isEmpty(note)) {
                mNoteTextView!!.setText(note)
                mNoteTextView!!.visibility = View.VISIBLE
            } else {
                mNoteTextView!!.visibility = View.GONE
            }
            mConfirmedCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.TransferModel.CONFIRMED)) == 1)
            mCountInTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.TransferModel.COUNT_IN_TOTAL)) == 1)
        } else {
            showItemId(0L)
        }
        setLoadingScreen(false)
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        // nothing to release
    }
}
