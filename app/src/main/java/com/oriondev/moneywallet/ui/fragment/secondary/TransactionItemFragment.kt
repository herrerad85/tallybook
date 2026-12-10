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
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.text.BidiFormatter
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
import com.oriondev.moneywallet.model.Attachment
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.view.AttachmentView
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.Date

/**
 * Created by andrea on 03/04/18.
 */
class TransactionItemFragment : SecondaryPanelFragment(), LoaderManager.LoaderCallbacks<Cursor>, AttachmentView.Controller {

    companion object {

        private const val TRANSACTION_LOADER_ID = 54347
        private const val PEOPLE_LOADER_ID = 54348
        private const val ATTACHMENTS_LOADER_ID = 54349
        private const val SPLITS_LOADER_ID = 54350
    }

    private var mProgressLayout: View? = null
    private var mMainLayout: View? = null

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null

    private var mDescriptionTextView: TextView? = null
    private var mCategoryTextView: TextView? = null
    private var mSplitTextView: TextView? = null
    private var mDateTimeTextView: TextView? = null
    private var mWalletTextView: TextView? = null
    private var mEventTextView: TextView? = null
    private var mPeopleTextView: TextView? = null
    private var mPlaceTextView: TextView? = null
    private var mNoteTextView: TextView? = null
    private var mConfirmedCheckBox: CheckBox? = null
    private var mCountInTotalCheckBox: CheckBox? = null
    private var mAttachmentView: AttachmentView? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    private var mParts: MutableList<Part>? = null
    private var mMainLine: Part? = null
    private var mCurrency: CurrencyUnit? = null
    private var mSplitCounted: Boolean = false

    private var mDuplicateLauncher: ActivityResultLauncher<Intent>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mDuplicateLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult(),
                object : ActivityResultCallback<ActivityResult> {

                    override fun onActivityResult(result: ActivityResult) {
                        val data: Intent? = result.data
                        if (result.resultCode == Activity.RESULT_OK && data != null) {
                            val id: Long = data.getLongExtra(NewEditItemActivity.ID, 0L)
                            if (id > 0L) {
                                showItemId(id)
                            }
                        }
                    }

                })
    }

    override fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_header_show_money_item, parent, true)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
    }

    override fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_panel_show_transaction_item, parent, true)
        mProgressLayout = view.findViewById(R.id.secondary_panel_progress_wheel)
        mMainLayout = view.findViewById(R.id.secondary_panel_layout)
        mDescriptionTextView = view.findViewById(R.id.description_text_view)
        mCategoryTextView = view.findViewById(R.id.category_text_view)
        mSplitTextView = view.findViewById(R.id.split_text_view)
        mDateTimeTextView = view.findViewById(R.id.date_time_text_view)
        mWalletTextView = view.findViewById(R.id.wallet_text_view)
        mEventTextView = view.findViewById(R.id.event_text_view)
        mPeopleTextView = view.findViewById(R.id.people_text_view)
        mPlaceTextView = view.findViewById(R.id.place_text_view)
        mNoteTextView = view.findViewById(R.id.note_text_view)
        mConfirmedCheckBox = view.findViewById(R.id.confirmed_checkbox)
        mCountInTotalCheckBox = view.findViewById(R.id.count_in_total_checkbox)
        mAttachmentView = view.findViewById(R.id.attachment_view)
        mAttachmentView!!.setAllowRemove(false)
        mAttachmentView!!.setController(this)
    }

    override fun getTitle(): String? {
        return getString(R.string.title_fragment_item_transaction)
    }

    override fun onInflateMenu(): Int {
        return R.menu.menu_duplicate_edit_delete_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_edit_item) {
            val intent = Intent(activity, NewEditTransactionActivity::class.java)
            intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
            intent.putExtra(NewEditItemActivity.ID, itemId)
            startActivity(intent)
        } else if (menuId == R.id.action_duplicate_item) {
            val intent = Intent(activity, NewEditTransactionActivity::class.java)
            intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
            intent.putExtra(NewEditTransactionActivity.DUPLICATE_ID, itemId)
            mDuplicateLauncher!!.launch(intent)
        } else if (menuId == R.id.action_delete_item) {
            deleteTransaction()
        }
        return false
    }

    private fun deleteTransaction() {
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, itemId)
        deleteItemWithUndoInBackground(uri, R.string.snackbar_message_transaction_deleted, { e ->
            if (e.errorCode == Contract.ErrorCode.TRANSACTION_USED_IN_TRANSFER) {
                ThemedDialog.buildMaterialDialog(requireActivity())
                        .setTitle(R.string.title_error)
                        .setMessage(R.string.message_error_delete_transaction_of_transfer)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
            }
        })
    }

    override fun onShowItemId(itemId: Long) {
        setLoadingScreen(true)
        LoaderManager.getInstance(this).restartLoader(TRANSACTION_LOADER_ID, null, this)
        LoaderManager.getInstance(this).restartLoader(PEOPLE_LOADER_ID, null, this)
        LoaderManager.getInstance(this).restartLoader(ATTACHMENTS_LOADER_ID, null, this)
        LoaderManager.getInstance(this).restartLoader(SPLITS_LOADER_ID, null, this)
    }

    private fun setLoadingScreen(loading: Boolean) {
        if (loading) {
            // The toolbar sits above the part this hides, so it stays tappable. Whether a copy
            // is offered is only known once the row has been read.
            setMenuItemVisibility(R.id.action_duplicate_item, false)
            mMoneyTextView!!.setText(null)
            mCurrencyTextView!!.setText(null)
            mDescriptionTextView!!.setText(null)
            mCategoryTextView!!.setText(null)
            mSplitTextView!!.setText(null)
            mSplitTextView!!.visibility = View.GONE
            mParts = null
            mMainLine = null
            mDateTimeTextView!!.setText(null)
            mWalletTextView!!.setText(null)
            mEventTextView!!.setText(null)
            mPeopleTextView!!.setText(null)
            mPlaceTextView!!.setText(null)
            mNoteTextView!!.setText(null)
            mConfirmedCheckBox!!.setText(null)
            mCountInTotalCheckBox!!.setText(null)
            mAttachmentView!!.setAttachments(null)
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
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, itemId)
            if (id == TRANSACTION_LOADER_ID) {
                val projection = arrayOf(
                        "*"
                )
                return CursorLoader(activity, uri, projection, null, null, null)
            } else if (id == PEOPLE_LOADER_ID) {
                val projection = arrayOf(
                        "*"
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "people"), projection, null, null, null)
            } else if (id == ATTACHMENTS_LOADER_ID) {
                val projection = arrayOf(
                        Contract.Attachment.ID,
                        Contract.Attachment.FILE,
                        Contract.Attachment.NAME,
                        Contract.Attachment.TYPE,
                        Contract.Attachment.SIZE
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "attachments"), projection, null, null, null)
            } else if (id == SPLITS_LOADER_ID) {
                val projection = arrayOf(
                        Contract.TransactionSplit.CATEGORY_NAME,
                        Contract.TransactionSplit.MONEY,
                        Contract.TransactionSplit.NOTE
                )
                return CursorLoader(activity, Uri.withAppendedPath(uri, "splits"), projection, null, null, null)
            }
        }
        throw IllegalStateException("Activity is null or the loader id is unknown")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        if (loader.id == TRANSACTION_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val iso: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.WALLET_CURRENCY))
                val currency: CurrencyUnit? = CurrencyManager.getCurrency(iso)
                if (currency != null) {
                    mCurrencyTextView!!.setText(currency.symbol)
                } else {
                    mCurrencyTextView!!.setText("?")
                }
                // Only a plain transaction is offered a copy, and the toolbar is tappable while
                // this loads, so the item is hidden until the row says which kind this is.
                setMenuItemVisibility(R.id.action_duplicate_item, cursor.getInt(
                        cursor.getColumnIndex(Contract.Transaction.TYPE)) == NewEditTransactionActivity.TYPE_STANDARD)
                val money: Long = cursor.getLong(cursor.getColumnIndex(Contract.Transaction.MONEY))
                mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
                val description: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.DESCRIPTION))
                if (!TextUtils.isEmpty(description)) {
                    mDescriptionTextView!!.setText(description)
                    mDescriptionTextView!!.visibility = View.VISIBLE
                } else {
                    mDescriptionTextView!!.visibility = View.GONE
                }
                val category: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.CATEGORY_NAME))
                val transferWallet: String? = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.TRANSFER_WALLET_NAME))
                if (transferWallet != null) {
                    val direction: Int = cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.TRANSFER_DIRECTION))
                    mCategoryTextView!!.setText(getString(if (direction == Contract.Direction.EXPENSE)
                            R.string.title_transfer_to_wallet else R.string.title_transfer_from_wallet,
                            BidiFormatter.getInstance().unicodeWrap(transferWallet)))
                } else {
                    mCategoryTextView!!.setText(category)
                }
                mCurrency = currency
                mMainLine = Part(category, money, null)
                mSplitCounted = cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.SPLIT_CATEGORIES)) > 0
                showSplit()
                val datetime: Date = DateUtils.getDateFromSQLDateTimeString(cursor.getString(cursor.getColumnIndex(Contract.Transaction.DATE)))
                DateFormatter.applyDateTime(mDateTimeTextView, datetime)
                val wallet: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.WALLET_NAME))
                mWalletTextView!!.setText(wallet)
                val event: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.EVENT_NAME))
                if (!TextUtils.isEmpty(event)) {
                    mEventTextView!!.setText(event)
                    mEventTextView!!.visibility = View.VISIBLE
                } else {
                    mEventTextView!!.visibility = View.GONE
                }
                val place: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.PLACE_NAME))
                if (!TextUtils.isEmpty(place)) {
                    mPlaceTextView!!.setText(place)
                    mPlaceTextView!!.visibility = View.VISIBLE
                } else {
                    mPlaceTextView!!.visibility = View.GONE
                }
                val note: String? = cursor.getString(cursor.getColumnIndex(Contract.Transaction.NOTE))
                if (!TextUtils.isEmpty(note)) {
                    mNoteTextView!!.setText(note)
                    mNoteTextView!!.visibility = View.VISIBLE
                } else {
                    mNoteTextView!!.visibility = View.GONE
                }
                mConfirmedCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Transaction.CONFIRMED)) == 1)
                mCountInTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Transaction.COUNT_IN_TOTAL)) == 1)
            } else {
                showItemId(0L)
            }
            setLoadingScreen(false)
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
        } else if (loader.id == SPLITS_LOADER_ID) {
            mParts = ArrayList()
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    mParts!!.add(Part(
                            cursor.getString(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.CATEGORY_NAME)),
                            cursor.getLong(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.MONEY)),
                            cursor.getString(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.NOTE))))
                } while (cursor.moveToNext())
            }
            showSplit()
        } else if (loader.id == ATTACHMENTS_LOADER_ID) {
            if (cursor != null && cursor.moveToFirst()) {
                val attachments: MutableList<Attachment> = ArrayList()
                var i = 0
                while (cursor.moveToPosition(i) && i < cursor.count) {
                    attachments.add(Attachment(
                            cursor.getLong(cursor.getColumnIndex(Contract.Attachment.ID)),
                            cursor.getString(cursor.getColumnIndex(Contract.Attachment.FILE)),
                            cursor.getString(cursor.getColumnIndex(Contract.Attachment.NAME)),
                            cursor.getString(cursor.getColumnIndex(Contract.Attachment.TYPE)),
                            cursor.getLong(cursor.getColumnIndex(Contract.Attachment.SIZE))
                    ))
                    i++
                }
                mAttachmentView!!.setAttachments(attachments)
                mAttachmentView!!.visibility = View.VISIBLE
            } else {
                mAttachmentView!!.visibility = View.GONE
            }
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        // nothing to release
    }

    /**
     * Lists every live part and what the parts leave under the main category. Parts that read as
     * nothing are listed too, so the user can see what the editor will ask to fix, with a line
     * saying no total counts them.
     */
    private fun showSplit() {
        if (mParts == null || mMainLine == null) {
            return
        }
        if (mParts!!.isEmpty()) {
            mSplitTextView!!.visibility = View.GONE
            return
        }
        val builder = StringBuilder()
        var remainder: Long = mMainLine!!.mMoney
        for (part in mParts!!) {
            builder.append(if (builder.length > 0) "\n" else "").append(describe(part))
            remainder -= part.mMoney
        }
        if (!mSplitCounted) {
            builder.append("\n").append(getString(R.string.split_not_counted))
        } else if (remainder > 0L) {
            builder.append("\n").append(getString(R.string.split_remainder, mMainLine!!.mCategory,
                    mMoneyFormatter.getNotTintedString(mCurrency, remainder)))
        }
        mSplitTextView!!.setText(builder)
        mSplitTextView!!.visibility = View.VISIBLE
    }

    private fun describe(part: Part): String {
        val category: String = if (part.mCategory != null) part.mCategory else "?"
        val money: String = mMoneyFormatter.getNotTintedString(mCurrency, part.mMoney)
        return if (TextUtils.isEmpty(part.mNote)) getString(R.string.split_part, category, money)
                else getString(R.string.split_part_with_note, category, money, part.mNote)
    }

    private class Part(val mCategory: String?, val mMoney: Long, val mNote: String?)

    override fun onAttachmentClick(attachment: Attachment?) {
        Attachment.openAttachment(activity, attachment)
    }

    override fun onAttachmentDelete(attachment: Attachment?) {
        // attachment removal is not allowed here
    }
}
