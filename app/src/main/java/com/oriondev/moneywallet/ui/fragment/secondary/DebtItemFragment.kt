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
import android.net.Uri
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
import com.oriondev.moneywallet.ui.activity.NewEditDebtActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.TransactionListActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.Date

/**
 * Created by andrea on 03/04/18.
 */
class DebtItemFragment : SecondaryPanelFragment(), LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val DEBT_LOADER_ID = 53321
        private const val PEOPLE_LOADER_ID = 53322
        private const val LINKED_TRANSACTIONS_LOADER_ID = 53323
    }

    private var mProgressLayout: View? = null
    private var mMainLayout: View? = null

    private var mAvatarImageView: ImageView? = null
    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null

    private var mDescriptionTextView: TextView? = null
    private var mDateTextView: TextView? = null
    private var mExpirationDateTextView: TextView? = null
    private var mWalletTextView: TextView? = null
    private var mPeopleTextView: TextView? = null
    private var mPlaceTextView: TextView? = null
    private var mNoteTextView: TextView? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_header_show_icon_money_item, parent, true)
        mAvatarImageView = view.findViewById(R.id.avatar_image_view)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
    }

    override fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_panel_show_debt_item, parent, true)
        mProgressLayout = view.findViewById(R.id.secondary_panel_progress_wheel)
        mMainLayout = view.findViewById(R.id.secondary_panel_layout)
        mDescriptionTextView = view.findViewById(R.id.description_text_view)
        mDateTextView = view.findViewById(R.id.date_text_view)
        mExpirationDateTextView = view.findViewById(R.id.expiration_date_text_view)
        mWalletTextView = view.findViewById(R.id.wallet_text_view)
        mPeopleTextView = view.findViewById(R.id.people_text_view)
        mPlaceTextView = view.findViewById(R.id.place_text_view)
        mNoteTextView = view.findViewById(R.id.note_text_view)
    }

    override fun getTitle(): String? {
        return getString(R.string.title_fragment_item_debt)
    }

    override fun onInflateMenu(): Int {
        return R.menu.menu_list_archive_edit_delete_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_show_transaction_list) {
            val intent = Intent(activity, TransactionListActivity::class.java)
            intent.putExtra(TransactionListActivity.DEBT_ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_archive_item) {
            showArchiveDialog(activity)
        } else if (menuId == R.id.action_unarchive_item) {
            showUnarchiveDialog(activity)
        } else if (menuId == R.id.action_edit_item) {
            val intent = Intent(activity, NewEditDebtActivity::class.java)
            intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
            intent.putExtra(NewEditItemActivity.ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_delete_item) {
            LoaderManager.getInstance(this).restartLoader(LINKED_TRANSACTIONS_LOADER_ID, null, this)
        }
        return false
    }

    private fun showArchiveDialog(context: Context?) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_action_archive_debt)
                .setPositiveButton(android.R.string.yes, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, itemId)
                            val contentValues = ContentValues()
                            contentValues.put(Contract.Debt.ARCHIVED, true)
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
                .setMessage(R.string.message_action_unarchive_debt)
                .setPositiveButton(android.R.string.yes, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, itemId)
                            val contentValues = ContentValues()
                            contentValues.put(Contract.Debt.ARCHIVED, false)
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

    private fun showDeleteDialog(context: Context?, linkedTransactions: Int) {
        var message: String = getString(R.string.message_delete_debt)
        if (linkedTransactions > 0) {
            message += "\n\n" + resources.getQuantityString(
                    R.plurals.message_delete_debt_linked_transactions, linkedTransactions, linkedTransactions)
        }
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val activity: Activity? = activity
                        if (activity != null) {
                            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, itemId)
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
        LoaderManager.getInstance(this).restartLoader(DEBT_LOADER_ID, null, this)
        LoaderManager.getInstance(this).restartLoader(PEOPLE_LOADER_ID, null, this)
    }

    private fun setLoadingScreen(loading: Boolean) {
        if (loading) {
            mAvatarImageView!!.setImageDrawable(null)
            mCurrencyTextView!!.setText(null)
            mMoneyTextView!!.setText(null)
            mDescriptionTextView!!.setText(null)
            mDateTextView!!.setText(null)
            mExpirationDateTextView!!.setText(null)
            mWalletTextView!!.setText(null)
            mPeopleTextView!!.setText(null)
            mPlaceTextView!!.setText(null)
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
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, itemId)
            if (id == DEBT_LOADER_ID) {
                val projection = arrayOf(
                        Contract.Debt.ID,
                        Contract.Debt.ICON,
                        Contract.Debt.WALLET_CURRENCY,
                        Contract.Debt.MONEY,
                        Contract.Debt.ADDED,
                        Contract.Debt.DESCRIPTION,
                        Contract.Debt.DATE,
                        Contract.Debt.EXPIRATION_DATE,
                        Contract.Debt.WALLET_NAME,
                        Contract.Debt.PLACE_NAME,
                        Contract.Debt.NOTE,
                        Contract.Debt.ARCHIVED
                )
                return CursorLoader(activity, uri, projection, null, null, null)
            } else if (id == PEOPLE_LOADER_ID) {
                val projection = arrayOf(
                        "*"
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "people"), projection, null, null, null)
            } else if (id == LINKED_TRANSACTIONS_LOADER_ID) {
                val projection = arrayOf(
                        Contract.Transaction.ID
                )
                val selection = Contract.Transaction.TYPE + " = ?"
                val selectionArgs = arrayOf(
                        Contract.TransactionType.STANDARD.toString()
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "transactions"), projection, selection, selectionArgs, null)
            }
        }
        throw IllegalStateException("Activity is null or the loader id is unknown")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        if (loader.id == DEBT_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val icon: Icon? = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Debt.ICON)))
                IconLoader.loadInto(icon, mAvatarImageView)
                val iso: String? = cursor.getString(cursor.getColumnIndex(Contract.Debt.WALLET_CURRENCY))
                val currency: CurrencyUnit? = CurrencyManager.getCurrency(iso)
                if (currency != null) {
                    mCurrencyTextView!!.setText(currency.symbol)
                } else {
                    mCurrencyTextView!!.setText("?")
                }
                val money: Long = cursor.getLong(cursor.getColumnIndex(Contract.Debt.MONEY)) +
                        cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.ADDED))
                mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
                val description: String? = cursor.getString(cursor.getColumnIndex(Contract.Debt.DESCRIPTION))
                if (!TextUtils.isEmpty(description)) {
                    mDescriptionTextView!!.setText(description)
                    mDescriptionTextView!!.visibility = View.VISIBLE
                } else {
                    mDescriptionTextView!!.visibility = View.GONE
                }
                val date: Date = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Debt.DATE)))
                DateFormatter.applyDate(mDateTextView, date)
                val expirationDate: String? = cursor.getString(cursor.getColumnIndex(Contract.Debt.EXPIRATION_DATE))
                if (!TextUtils.isEmpty(expirationDate)) {
                    DateFormatter.applyDate(mExpirationDateTextView, DateUtils.getDateFromSQLDateString(expirationDate))
                    mExpirationDateTextView!!.visibility = View.VISIBLE
                } else {
                    mExpirationDateTextView!!.visibility = View.GONE
                }
                val wallet: String? = cursor.getString(cursor.getColumnIndex(Contract.Debt.WALLET_NAME))
                mWalletTextView!!.setText(wallet)
                val place: String? = cursor.getString(cursor.getColumnIndex(Contract.Debt.PLACE_NAME))
                if (!TextUtils.isEmpty(place)) {
                    mPlaceTextView!!.setText(place)
                    mPlaceTextView!!.visibility = View.VISIBLE
                } else {
                    mPlaceTextView!!.visibility = View.GONE
                }
                val note: String? = cursor.getString(cursor.getColumnIndex(Contract.Debt.NOTE))
                if (!TextUtils.isEmpty(note)) {
                    mNoteTextView!!.setText(note)
                    mNoteTextView!!.visibility = View.VISIBLE
                } else {
                    mNoteTextView!!.visibility = View.GONE
                }
                if (cursor.getInt(cursor.getColumnIndex(Contract.Debt.ARCHIVED)) == 1) {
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
        } else if (loader.id == LINKED_TRANSACTIONS_LOADER_ID) {
            val linkedTransactions: Int = if (cursor != null) cursor.count else 0
            LoaderManager.getInstance(this).destroyLoader(LINKED_TRANSACTIONS_LOADER_ID)
            showDeleteDialog(activity, linkedTransactions)
        } else if (loader.id == PEOPLE_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val builder = StringBuilder()
                var i = 0
                while (cursor.moveToPosition(i) && i < cursor.count) {
                    if (i != 0) {
                        builder.append(", ")
                    }
                    val name: String? = cursor.getString(cursor.getColumnIndex(Contract.Person.NAME))
                    builder.append(name)
                    i++
                }
                mPeopleTextView!!.setText(builder)
                mPeopleTextView!!.visibility = View.VISIBLE
            } else {
                mPeopleTextView!!.visibility = View.GONE
            }
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        // nothing to release
    }
}
