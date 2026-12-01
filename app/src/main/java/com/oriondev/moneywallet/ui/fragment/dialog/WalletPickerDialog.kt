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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Activity
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.collection.LongSparseArray
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.view.View
import android.widget.TextView

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.NewEditWalletActivity
import com.oriondev.moneywallet.ui.adapter.recycler.WalletSelectorCursorAdapter
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Created by andre on 18/03/2018.
 */
class WalletPickerDialog : DialogFragment(), LoaderManager.LoaderCallbacks<Cursor>, WalletSelectorCursorAdapter.Controller {

    companion object {

        private const val SS_SINGLE_PICKER = "WalletPickerDialog::SavedState::SinglePicker"
        private const val SS_SELECTED_WALLETS = "WalletPickerDialog::SavedState::SelectedWallets"
        private const val SS_CURRENCY_ISO = "WalletPickerDialog::SavedState::CurrencyIso"

        private const val DEFAULT_LOADER_ID = 1

        @JvmStatic
        fun newInstance(): WalletPickerDialog {
            return WalletPickerDialog()
        }
    }

    private var mCallback: Callback? = null

    private var mSinglePicker: Boolean = false
    private var mSelectedWallets: LongSparseArray<Wallet>? = null
    private var mCurrencyIso: String? = null

    private var mRecyclerView: RecyclerView? = null
    private var mMessageTextView: TextView? = null

    private var mCursorAdapter: WalletSelectorCursorAdapter? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mSelectedWallets = LongSparseArray()
            mSinglePicker = savedInstanceState.getBoolean(SS_SINGLE_PICKER)
            mCurrencyIso = savedInstanceState.getString(SS_CURRENCY_ISO)
            val parcelables: Array<Parcelable?>? = savedInstanceState.getParcelableArray(SS_SELECTED_WALLETS)
            if (parcelables != null) {
                for (parcelable in parcelables) {
                    val wallet = parcelable as Wallet?
                    mSelectedWallets!!.append(wallet!!.getId(), wallet)
                }
            }
        }
        val view = layoutInflater.inflate(R.layout.dialog_advanced_list, null)
        val builder: MaterialAlertDialogBuilder = ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.dialog_wallet_picker_title)
                .setView(view)
        if (mSinglePicker) {
            builder.setPositiveButton(R.string.action_new, object : DialogInterface.OnClickListener {

                        override fun onClick(dialog: DialogInterface?, which: Int) {
                            startActivity(Intent(getActivity(), NewEditWalletActivity::class.java))
                        }

                    })
                    .setNegativeButton(android.R.string.cancel, null)
        } else {
            builder.setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                        override fun onClick(dialog: DialogInterface?, which: Int) {
                            if (mCallback != null) {
                                val wallets = arrayOfNulls<Wallet>(mSelectedWallets!!.size())
                                for (i in 0 until mSelectedWallets!!.size()) {
                                    wallets[i] = mSelectedWallets!!.valueAt(i)
                                }
                                mCallback!!.onWalletsSelected(wallets)
                            }
                        }

                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .setNeutralButton(R.string.action_new, object : DialogInterface.OnClickListener {

                        override fun onClick(dialog: DialogInterface?, which: Int) {
                            startActivity(Intent(getActivity(), NewEditWalletActivity::class.java))
                        }

                    })
        }
        val dialog = builder.create()
        mCursorAdapter = WalletSelectorCursorAdapter(this)
        mRecyclerView = view.findViewById(R.id.recycler_view)
        mMessageTextView = view.findViewById(R.id.message_text_view)
        mRecyclerView!!.layoutManager = LinearLayoutManager(activity)
        mRecyclerView!!.adapter = mCursorAdapter
        mMessageTextView!!.setText(R.string.message_no_wallet_found)
        mRecyclerView!!.visibility = View.GONE
        mMessageTextView!!.visibility = View.GONE
        LoaderManager.getInstance(this).restartLoader(DEFAULT_LOADER_ID, null, this)
        return dialog
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val wallets = arrayOfNulls<Wallet>(mSelectedWallets!!.size())
        for (i in 0 until mSelectedWallets!!.size()) {
            wallets[i] = mSelectedWallets!!.valueAt(i)
        }
        outState.putBoolean(SS_SINGLE_PICKER, mSinglePicker)
        outState.putParcelableArray(SS_SELECTED_WALLETS, wallets)
        outState.putString(SS_CURRENCY_ISO, mCurrencyIso)
    }

    fun setCallback(callback: Callback?) {
        mCallback = callback
    }

    fun showSinglePicker(fragmentManager: FragmentManager, tag: String?, wallet: Wallet?) {
        showSinglePicker(fragmentManager, tag, wallet, null)
    }

    fun showSinglePicker(fragmentManager: FragmentManager, tag: String?, wallet: Wallet?, currencyIso: String?) {
        mSinglePicker = true
        mCurrencyIso = currencyIso
        mSelectedWallets = LongSparseArray()
        if (wallet != null) {
            mSelectedWallets!!.append(wallet.getId(), wallet)
        }
        show(fragmentManager, tag)
    }

    fun showMultiPicker(fragmentManager: FragmentManager, tag: String?, wallets: Array<Wallet?>?) {
        mSinglePicker = false
        mSelectedWallets = LongSparseArray()
        if (wallets != null && wallets.size > 0) {
            for (wallet in wallets) {
                mSelectedWallets!!.append(wallet!!.getId(), wallet)
            }
        }
        show(fragmentManager, tag)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri: Uri = DataContentProvider.CONTENT_WALLETS
            val projection = arrayOf(
                    Contract.Wallet.ID,
                    Contract.Wallet.NAME,
                    Contract.Wallet.ICON,
                    Contract.Wallet.CURRENCY,
                    Contract.Wallet.COUNT_IN_TOTAL,
                    Contract.Wallet.START_MONEY,
                    Contract.Wallet.TOTAL_MONEY
            )
            var selection = Contract.Wallet.ARCHIVED + " = 0"
            var selectionArgs: Array<String?>? = null
            if (mCurrencyIso != null) {
                selection += " AND " + Contract.Wallet.CURRENCY + " = ?"
                selectionArgs = arrayOf(mCurrencyIso)
            }
            val sortOrder = Contract.Wallet.INDEX + " ASC, " + Contract.Wallet.NAME + " COLLATE LOCALIZED ASC"
            return CursorLoader(activity, uri, projection, selection, selectionArgs, sortOrder)
        }
        throw RuntimeException("Activity is null")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        mCursorAdapter!!.swapCursor(cursor)
        if (cursor != null && cursor.count > 0) {
            mRecyclerView!!.visibility = View.VISIBLE
            mMessageTextView!!.visibility = View.GONE
        } else {
            mRecyclerView!!.visibility = View.GONE
            mMessageTextView!!.visibility = View.VISIBLE
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        mCursorAdapter!!.swapCursor(null)
    }

    override fun onWalletClick(wallet: Wallet) {
        if (mSinglePicker) {
            mCallback!!.onWalletSelected(wallet)
            dismiss()
        } else {
            if (mSelectedWallets!!.indexOfKey(wallet.getId()) >= 0) {
                mSelectedWallets!!.remove(wallet.getId())
            } else {
                mSelectedWallets!!.append(wallet.getId(), wallet)
            }
            mCursorAdapter!!.notifyDataSetChanged()
        }
    }

    override fun isWalletSelected(id: Long): Boolean {
        return mSelectedWallets!!.indexOfKey(id) >= 0
    }

    interface Callback {

        fun onWalletSelected(wallet: Wallet?)

        fun onWalletsSelected(wallets: Array<Wallet?>?)
    }
}
