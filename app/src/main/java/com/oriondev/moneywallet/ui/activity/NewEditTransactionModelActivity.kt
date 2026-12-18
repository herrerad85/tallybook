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

import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Event
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.EventPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.PlacePicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.DefaultWallet
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

/**
 * Created by andrea on 14/03/18.
 */
class NewEditTransactionModelActivity : NewEditItemActivity(), MoneyPicker.Controller,
                                                              CategoryPicker.Controller,
                                                              WalletPicker.SingleWalletController,
                                                              EventPicker.Controller,
                                                              PlacePicker.Controller {

    companion object {

        private const val TAG_MONEY_PICKER = "NewEditTransactionModelActivity::Tag::MoneyPicker"
        private const val TAG_CATEGORY_PICKER = "NewEditTransactionModelActivity::Tag::CategoryPicker"
        private const val TAG_WALLET_PICKER = "NewEditTransactionModelActivity::Tag::WalletPicker"
        private const val TAG_EVENT_PICKER = "NewEditTransactionModelActivity::Tag::EventPicker"
        private const val TAG_PLACE_PICKER = "NewEditTransactionModelActivity::Tag::PlacePicker"
    }

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null
    private var mDescriptionEditText: MaterialEditText? = null
    private var mCategoryEditText: MaterialEditText? = null
    private var mWalletEditText: MaterialEditText? = null
    private var mEventEditText: MaterialEditText? = null
    private var mPlaceEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null
    private var mConfirmedCheckBox: CheckBox? = null
    private var mCountInTotalCheckBox: CheckBox? = null

    private var mMoneyPicker: MoneyPicker? = null
    private var mCategoryPicker: CategoryPicker? = null
    private var mWalletPicker: WalletPicker? = null
    private var mEventPicker: EventPicker? = null
    private var mPlacePicker: PlacePicker? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        mMoneyFormatter.setHideAmountsEnabled(false)
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_money_item, parent, true)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
        // attach a listener to the views
        mMoneyTextView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mMoneyPicker!!.showPicker()
            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_model_transaction, parent, true)
        mDescriptionEditText = view.findViewById(R.id.description_edit_text)
        mCategoryEditText = view.findViewById(R.id.category_edit_text)
        mWalletEditText = view.findViewById(R.id.wallet_edit_text)
        mEventEditText = view.findViewById(R.id.event_edit_text)
        mPlaceEditText = view.findViewById(R.id.place_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        mConfirmedCheckBox = view.findViewById(R.id.confirmed_checkbox)
        mCountInTotalCheckBox = view.findViewById(R.id.count_in_total_checkbox)
        // disable unused edit texts
        mCategoryEditText!!.setTextViewMode(true)
        mWalletEditText!!.setTextViewMode(true)
        mEventEditText!!.setTextViewMode(true)
        mPlaceEditText!!.setTextViewMode(true)
        // add validators
        mCategoryEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_category)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mCategoryPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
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
        // attach listeners
        mCategoryEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mCategoryPicker!!.showPicker()
            }

        })
        mWalletEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mWalletPicker!!.showSingleWalletPicker()
            }

        })
        mEventEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEventPicker!!.showPicker(null)
            }

        })
        mEventEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mEventPicker!!.setCurrentEvent(null)
                return false
            }

        })
        mPlaceEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mPlacePicker!!.showPicker()
            }

        })
        mPlaceEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mPlacePicker!!.setCurrentPlace(null)
                return false
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var money = 0L
        var category: Category? = null
        var wallet: Wallet? = null
        var event: Event? = null
        var place: Place? = null
        if (savedInstanceState == null) {
            val contentResolver = contentResolver
            if (getMode() == Mode.EDIT_ITEM) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTION_MODELS, getItemId())
                val projection = arrayOf(
                        Contract.TransactionModel.MONEY,
                        Contract.TransactionModel.DESCRIPTION,
                        Contract.TransactionModel.CATEGORY_ID,
                        Contract.TransactionModel.CATEGORY_NAME,
                        Contract.TransactionModel.CATEGORY_ICON,
                        Contract.TransactionModel.CATEGORY_TYPE,
                        Contract.TransactionModel.CATEGORY_SHOW_REPORT,
                        Contract.TransactionModel.DIRECTION,
                        Contract.TransactionModel.WALLET_ID,
                        Contract.TransactionModel.WALLET_NAME,
                        Contract.TransactionModel.WALLET_ICON,
                        Contract.TransactionModel.WALLET_CURRENCY,
                        Contract.TransactionModel.PLACE_ID,
                        Contract.TransactionModel.PLACE_NAME,
                        Contract.TransactionModel.PLACE_ICON,
                        Contract.TransactionModel.PLACE_ADDRESS,
                        Contract.TransactionModel.PLACE_LATITUDE,
                        Contract.TransactionModel.PLACE_LONGITUDE,
                        Contract.TransactionModel.NOTE,
                        Contract.TransactionModel.EVENT_ID,
                        Contract.TransactionModel.EVENT_NAME,
                        Contract.TransactionModel.EVENT_ICON,
                        Contract.TransactionModel.EVENT_START_DATE,
                        Contract.TransactionModel.EVENT_END_DATE,
                        Contract.TransactionModel.CONFIRMED,
                        Contract.TransactionModel.COUNT_IN_TOTAL
                )
                val cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        money = cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.MONEY))
                        mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.DESCRIPTION)))
                        category = Category(
                                cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_ICON))),
                                Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_TYPE)))
                        )
                        wallet = Wallet(
                                cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.WALLET_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.WALLET_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.WALLET_ICON))),
                                CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.WALLET_CURRENCY))),
                                0L, 0L
                        )
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.TransactionModel.PLACE_ID))) {
                            place = Place(
                                    cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.PLACE_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.PLACE_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.PLACE_ICON))),
                                    cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.PLACE_ADDRESS)),
                                    if (cursor.isNull(cursor.getColumnIndex(Contract.TransactionModel.PLACE_LATITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.TransactionModel.PLACE_LATITUDE)),
                                    if (cursor.isNull(cursor.getColumnIndex(Contract.TransactionModel.PLACE_LONGITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.TransactionModel.PLACE_LONGITUDE))
                            )
                        }
                        mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.NOTE)))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.TransactionModel.EVENT_ID))) {
                            event = Event(
                                    cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.EVENT_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.EVENT_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.EVENT_ICON))),
                                    DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.EVENT_START_DATE))),
                                    DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.EVENT_END_DATE)))
                            )
                        }
                        mConfirmedCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.TransactionModel.CONFIRMED)) == 1)
                        mCountInTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.TransactionModel.COUNT_IN_TOTAL)) == 1)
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
        mMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_MONEY_PICKER, null, money)
        mCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_CATEGORY_PICKER, category)
        mWalletPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_PICKER, wallet)
        mEventPicker = EventPicker.createPicker(fragmentManager, TAG_EVENT_PICKER, event)
        mPlacePicker = PlacePicker.createPicker(fragmentManager, TAG_PLACE_PICKER, place)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_model
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_model
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mMoneyPicker!!.getCurrentMoney().toString(),
                mDescriptionEditText!!.getTextAsString(),
                if (mCategoryPicker!!.isSelected()) mCategoryPicker!!.getCurrentCategory()!!.getId().toString() else null,
                if (mWalletPicker!!.isSelected()) mWalletPicker!!.getCurrentWallet()!!.getId().toString() else null,
                if (mEventPicker!!.isSelected()) mEventPicker!!.getCurrentEvent()!!.getId().toString() else null,
                if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId().toString() else null,
                mNoteEditText!!.getTextAsString(),
                mConfirmedCheckBox!!.isChecked.toString(),
                mCountInTotalCheckBox!!.isChecked.toString()
        )
    }

    private fun validate(): Boolean {
        return mCategoryEditText!!.validate() && mWalletEditText!!.validate()
    }

    override fun onSaveChanges(mode: Mode?) {
        if (validate()) {
            val contentValues = ContentValues()
            contentValues.put(Contract.TransactionModel.MONEY, mMoneyPicker!!.getCurrentMoney())
            contentValues.put(Contract.TransactionModel.DESCRIPTION, mDescriptionEditText!!.getTextAsString())
            contentValues.put(Contract.TransactionModel.CATEGORY_ID, mCategoryPicker!!.getCurrentCategory()!!.getId())
            contentValues.put(Contract.TransactionModel.DIRECTION, mCategoryPicker!!.getCurrentCategory()!!.direction)
            contentValues.put(Contract.TransactionModel.WALLET_ID, mWalletPicker!!.getCurrentWallet()!!.getId())
            contentValues.put(Contract.TransactionModel.PLACE_ID, if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId() else null)
            contentValues.put(Contract.TransactionModel.EVENT_ID, if (mEventPicker!!.isSelected()) mEventPicker!!.getCurrentEvent()!!.getId() else null)
            contentValues.put(Contract.TransactionModel.NOTE, mNoteEditText!!.getTextAsString())
            contentValues.put(Contract.TransactionModel.CONFIRMED, mConfirmedCheckBox!!.isChecked)
            contentValues.put(Contract.TransactionModel.COUNT_IN_TOTAL, mCountInTotalCheckBox!!.isChecked)
            val contentResolver = contentResolver
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    contentResolver.insert(DataContentProvider.CONTENT_TRANSACTION_MODELS, contentValues)
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTION_MODELS, getItemId())
                    contentResolver.update(uri, contentValues, null, null)
                }
            }
            setResult(RESULT_OK)
            finish()
        }
    }

    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        if (currency != null) {
            mCurrencyTextView!!.setText(currency.symbol)
        } else {
            mCurrencyTextView!!.setText("?")
        }
        mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        if (category != null) {
            mCategoryEditText!!.setText(category.name)
        } else {
            mCategoryEditText!!.setText(null)
        }
    }

    override fun onWalletChanged(tag: String?, wallet: Wallet?) {
        if (wallet != null) {
            mWalletEditText!!.setText(wallet.name)
            mMoneyPicker!!.setCurrency(wallet.currency)
        } else {
            mWalletEditText!!.setText(null)
            mMoneyPicker!!.setCurrency(null)
        }
    }

    override fun onEventChanged(tag: String?, event: Event?) {
        if (event != null) {
            mEventEditText!!.setText(event.getName())
        } else {
            mEventEditText!!.setText(null)
        }
    }

    override fun onPlaceChanged(tag: String?, place: Place?) {
        if (place != null) {
            mPlaceEditText!!.setText(place.getName())
        } else {
            mPlaceEditText!!.setText(null)
        }
    }
}
