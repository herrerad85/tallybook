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

package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.DefaultWallet
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.Date

/**
 * Created by andrea on 06/03/18.
 */
class NewEditSavingActivity : NewEditItemActivity(), IconPicker.Controller,
                                                    MoneyPicker.Controller,
                                                    DateTimePicker.Controller,
                                                    WalletPicker.SingleWalletController {

    companion object {

        private const val TAG_ICON_PICKER = "NewEditSavingActivity::Tag::IconPicker"
        private const val TAG_MONEY_PICKER = "NewEditSavingActivity::Tag::MoneyPicker"
        private const val TAG_START_MONEY_PICKER = "NewEditSavingActivity::Tag::StartMoneyPicker"
        private const val TAG_EXP_DATE_PICKER = "NewEditSavingActivity::Tag::ExpDatePicker"
        private const val TAG_WALLET_PICKER = "NewEditSavingActivity::Tag::WalletPicker"
    }

    private var mAvatarImageView: ImageView? = null
    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null
    private var mDescriptionEditText: MaterialEditText? = null
    private var mStartMoneyEditText: MaterialEditText? = null
    private var mExpirationDateEditText: MaterialEditText? = null
    private var mWalletEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null

    private var mIconPicker: IconPicker? = null
    private var mMoneyPicker: MoneyPicker? = null
    private var mStartMoneyPicker: MoneyPicker? = null
    private var mExpDatePicker: DateTimePicker? = null
    private var mWalletPicker: WalletPicker? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        mMoneyFormatter.setHideAmountsEnabled(false)
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_icon_money_item, parent, true)
        mAvatarImageView = view.findViewById(R.id.avatar_image_view)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
        // attach a listener to the views
        mAvatarImageView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mIconPicker!!.showPicker()
            }

        })
        mMoneyTextView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mMoneyPicker!!.showPicker()
            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_saving, parent, true)
        mDescriptionEditText = view.findViewById(R.id.description_edit_text)
        mStartMoneyEditText = view.findViewById(R.id.start_money_edit_text)
        mExpirationDateEditText = view.findViewById(R.id.expiration_date_edit_text)
        mWalletEditText = view.findViewById(R.id.wallet_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        // disable unused edit text
        mStartMoneyEditText!!.setTextViewMode(true)
        mExpirationDateEditText!!.setTextViewMode(true)
        mWalletEditText!!.setTextViewMode(true)
        // add validators
        mDescriptionEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_missing_description))
        mWalletEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_wallet)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mWalletPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        // setup listeners
        mStartMoneyEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mStartMoneyPicker!!.showPicker()
            }

        })
        mExpirationDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mExpDatePicker!!.showDatePicker()
            }

        })
        mExpirationDateEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mExpDatePicker!!.setCurrentDateTime(null)
                return true
            }

        })
        mWalletEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mWalletPicker!!.showSingleWalletPicker()
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var icon: Icon? = null
        var money = 0L
        var startMoney = 0L
        var expirationDate: Date? = null
        var wallet: Wallet? = null
        if (savedInstanceState == null) {
            val contentResolver = contentResolver
            if (getMode() == Mode.EDIT_ITEM) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, getItemId())
                val projection = arrayOf(
                        Contract.Saving.DESCRIPTION,
                        Contract.Saving.ICON,
                        Contract.Saving.START_MONEY,
                        Contract.Saving.END_MONEY,
                        Contract.Saving.WALLET_ID,
                        Contract.Saving.WALLET_NAME,
                        Contract.Saving.WALLET_ICON,
                        Contract.Saving.WALLET_CURRENCY,
                        Contract.Saving.END_DATE,
                        Contract.Saving.NOTE
                )
                val cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Saving.DESCRIPTION)))
                        icon = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Saving.ICON)))
                        startMoney = cursor.getLong(cursor.getColumnIndex(Contract.Saving.START_MONEY))
                        money = cursor.getLong(cursor.getColumnIndex(Contract.Saving.END_MONEY))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Saving.END_DATE))) {
                            expirationDate = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Saving.END_DATE)))
                        }
                        mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Saving.NOTE)))
                        wallet = Wallet(
                                cursor.getLong(cursor.getColumnIndex(Contract.Saving.WALLET_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.Saving.WALLET_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Saving.WALLET_ICON))),
                                CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Saving.WALLET_CURRENCY))),
                                0L, 0L
                        )
                    }
                    cursor.close()
                }
            } else {
                val projection = arrayOf(
                        Contract.Wallet.ID,
                        Contract.Wallet.NAME,
                        Contract.Wallet.ICON,
                        Contract.Wallet.CURRENCY,
                        Contract.Wallet.START_MONEY,
                        Contract.Wallet.TOTAL_MONEY
                )
                val currentWallet = DefaultWallet.resolveNewItemWallet(contentResolver)
                val cursor: Cursor?
                if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                    val uri = DataContentProvider.CONTENT_WALLETS
                    cursor = contentResolver.query(uri, projection,
                            Contract.Wallet.ARCHIVED + " = 0", null,
                            Contract.Wallet.INDEX + " ASC, " + Contract.Wallet.NAME + " COLLATE LOCALIZED ASC")
                } else {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, currentWallet)
                    cursor = contentResolver.query(uri, projection, null, null, null)
                }
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        wallet = Wallet(
                                cursor.getLong(cursor.getColumnIndex(Contract.Wallet.ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.Wallet.NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Wallet.ICON))),
                                CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Wallet.CURRENCY))),
                                cursor.getLong(cursor.getColumnIndex(Contract.Wallet.START_MONEY)),
                                cursor.getLong(cursor.getColumnIndex(Contract.Wallet.TOTAL_MONEY))
                        )
                    }
                    cursor.close()
                }
            }
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mIconPicker = IconPicker.createPicker(fragmentManager, TAG_ICON_PICKER, icon)
        mMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_MONEY_PICKER, null, money)
        mStartMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_START_MONEY_PICKER, null, startMoney)
        mExpDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_EXP_DATE_PICKER, expirationDate)
        mWalletPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_PICKER, wallet)
        // configure pickers
        mIconPicker!!.listenOn(mDescriptionEditText)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_saving
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_saving
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mDescriptionEditText!!.getTextAsString(),
                mIconPicker!!.getCurrentIconWithoutLetters().toString(),
                mMoneyPicker!!.getCurrentMoney().toString(),
                mStartMoneyPicker!!.getCurrentMoney().toString(),
                mExpDatePicker!!.getCurrentDateTime().toString(),
                if (mWalletPicker!!.isSelected()) mWalletPicker!!.getCurrentWallet()!!.getId().toString() else null,
                mNoteEditText!!.getTextAsString()
        )
    }

    private fun validate(): Boolean {
        return mDescriptionEditText!!.validate() && mWalletEditText!!.validate()
    }

    override fun onSaveChanges(mode: Mode?) {
        if (validate()) {
            val contentValues = ContentValues()
            contentValues.put(Contract.Saving.DESCRIPTION, mDescriptionEditText!!.getTextAsString())
            contentValues.put(Contract.Saving.ICON, mIconPicker!!.getCurrentIcon()!!.toString())
            contentValues.put(Contract.Saving.START_MONEY, mStartMoneyPicker!!.getCurrentMoney())
            contentValues.put(Contract.Saving.END_MONEY, mMoneyPicker!!.getCurrentMoney())
            contentValues.put(Contract.Saving.WALLET_ID, mWalletPicker!!.getCurrentWallet()!!.getId())
            contentValues.put(Contract.Saving.END_DATE, if (mExpDatePicker!!.isSelected()) DateUtils.getSQLDateString(mExpDatePicker!!.getCurrentDateTime()) else null)
            contentValues.put(Contract.Saving.NOTE, mNoteEditText!!.getTextAsString())
            val contentResolver = contentResolver
            try {
                when (mode!!) {
                    Mode.NEW_ITEM -> {
                        contentValues.put(Contract.Saving.COMPLETE, false)
                        contentResolver.insert(DataContentProvider.CONTENT_SAVINGS, contentValues)
                    }
                    Mode.EDIT_ITEM -> {
                        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, getItemId())
                        contentResolver.update(uri, contentValues, null, null)
                    }
                }
            } catch (e: SQLiteDataException) {
                if (e.errorCode != Contract.ErrorCode.WALLETS_NOT_CONSISTENT) {
                    throw e
                }
                ThemedDialog.buildMaterialDialog(this)
                        .setTitle(R.string.title_error)
                        .setMessage(R.string.error_wallet_currency_not_consistent)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                return
            }
            setResult(Activity.RESULT_OK)
            finish()
        }
    }

    override fun onIconChanged(tag: String?, icon: Icon?) {
        IconLoader.loadInto(icon, mAvatarImageView)
    }

    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        when (tag) {
            TAG_MONEY_PICKER -> {
                mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
                if (currency != null) {
                    mCurrencyTextView!!.setText(currency.symbol)
                } else {
                    mCurrencyTextView!!.setText("?")
                }
            }
            TAG_START_MONEY_PICKER -> {
                mMoneyFormatter.applyNotTinted(mStartMoneyEditText, currency, money)
            }
        }
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        if (date != null) {
            DateFormatter.applyDate(mExpirationDateEditText, date)
        } else {
            mExpirationDateEditText!!.setText(null)
        }
    }

    override fun onWalletChanged(tag: String?, wallet: Wallet?) {
        if (wallet != null) {
            mWalletEditText!!.setText(wallet.name)
            mMoneyPicker!!.setCurrency(wallet.currency)
            mStartMoneyPicker!!.setCurrency(wallet.currency)
        } else {
            mWalletEditText!!.setText(null)
            mMoneyPicker!!.setCurrency(null)
            mStartMoneyPicker!!.setCurrency(null)
        }
    }
}
