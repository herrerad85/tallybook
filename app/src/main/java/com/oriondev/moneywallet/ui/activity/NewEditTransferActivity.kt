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

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.annotation.MenuRes
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.camera.CameraCapture
import com.oriondev.moneywallet.model.Attachment
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Event
import com.oriondev.moneywallet.model.MoneyScale
import com.oriondev.moneywallet.model.Person
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.AttachmentPicker
import com.oriondev.moneywallet.picker.CurrencyConverterPicker
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.EventPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.PersonPicker
import com.oriondev.moneywallet.picker.PlacePicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.AttachmentView
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.DefaultWallet
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.Date
import java.util.Locale

/**
 * Created by andrea on 16/03/18.
 */
class NewEditTransferActivity : NewEditItemActivity(), CurrencyConverterPicker.Controller,
                                                      MoneyPicker.Controller,
                                                      DateTimePicker.Controller,
                                                      WalletPicker.SingleWalletController,
                                                      EventPicker.Controller,
                                                      PersonPicker.Controller,
                                                      PlacePicker.Controller,
                                                      AttachmentPicker.Controller, AttachmentView.Controller {

    companion object {

        const val TYPE = "NewEditTransferActivity::Type"
        const val MODEL_ID = "NewEditTransferActivity::ModelId"

        const val TYPE_STANDARD = 0
        const val TYPE_MODEL = 1

        private const val TAG_CONVERTER_PICKER = "NewEditTransferModelActivity::Tag::ConverterPicker"
        private const val TAG_MONEY_PICKER = "NewEditTransferModelActivity::Tag::MoneyPicker"
        private const val TAG_DATETIME_PICKER = "NewEditTransferModelActivity::Tag::DateTimePicker"
        private const val TAG_WALLET_FROM_PICKER = "NewEditTransferModelActivity::Tag::WalletFromPicker"
        private const val TAG_WALLET_TO_PICKER = "NewEditTransferModelActivity::Tag::WalletToPicker"
        private const val TAG_TAX_PICKER = "NewEditTransferModelActivity::Tag::TaxPicker"
        private const val TAG_EVENT_PICKER = "NewEditTransferModelActivity::Tag::EventPicker"
        private const val TAG_PLACE_PICKER = "NewEditTransferModelActivity::Tag::PlacePicker"
        private const val TAG_PERSON_PICKER = "NewEditTransferModelActivity::Tag::PersonPicker"
        private const val TAG_ATTACHMENT_PICKER = "NewEditTransferModelActivity::Tag::AttachmentPicker"

        @JvmStatic
        fun insertTransferFromModel(context: Context?, modelId: Long): Uri? {
            val contentResolver = context!!.contentResolver
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFER_MODELS, modelId)
            val projection = arrayOf(
                    Contract.TransferModel.DESCRIPTION,
                    Contract.TransferModel.WALLET_FROM_ID,
                    Contract.TransferModel.WALLET_TO_ID,
                    Contract.TransferModel.MONEY_FROM,
                    Contract.TransferModel.MONEY_TO,
                    Contract.TransferModel.MONEY_TAX,
                    Contract.TransferModel.NOTE,
                    Contract.TransferModel.EVENT_ID,
                    Contract.TransferModel.PLACE_ID,
                    Contract.TransferModel.CONFIRMED,
                    Contract.TransferModel.COUNT_IN_TOTAL
            )
            val cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null) {
                var resultUri: Uri? = null
                if (cursor.moveToFirst()) {
                    val contentValues = TransferContentValuesBuilder()
                            .description(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.DESCRIPTION)))
                            .date(DateUtils.getSQLDateTimeString(Date()))
                            .fromWalletId(cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)))
                            .toWalletId(cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_ID)))
                            .taxWalletId(cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)))
                            .fromMoney(cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_FROM)))
                            .toMoney(cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_TO)))
                            .taxMoney(cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_TAX)))
                            .note(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.NOTE)))
                            .placeId(if (cursor.isNull(cursor.getColumnIndex(Contract.TransferModel.PLACE_ID))) null else cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.PLACE_ID)))
                            .eventId(if (cursor.isNull(cursor.getColumnIndex(Contract.TransferModel.EVENT_ID))) null else cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.EVENT_ID)))
                            .confirmed(cursor.getInt(cursor.getColumnIndex(Contract.TransferModel.CONFIRMED)))
                            .countInTotal(cursor.getInt(cursor.getColumnIndex(Contract.TransferModel.COUNT_IN_TOTAL)))
                            .build()
                    resultUri = contentResolver.insert(DataContentProvider.CONTENT_TRANSFERS, contentValues)
                }
                cursor.close()
                return resultUri
            }
            return null
        }

        @JvmStatic
        fun modelNeedsExchangeRate(context: Context?, modelId: Long): Boolean {
            val selection = Contract.TransferModel.ID + " = ? AND (" + Contract.TRANSFER_MODEL_NEEDS_EXCHANGE_RATE_SELECTION + ")"
            val selectionArgs = arrayOf(modelId.toString())
            val cursor = context!!.contentResolver.query(DataContentProvider.CONTENT_TRANSFER_MODELS, arrayOf(Contract.TransferModel.ID), selection, selectionArgs, null)
            if (cursor != null) {
                val needsRate = cursor.moveToFirst()
                cursor.close()
                return needsRate
            }
            return false
        }
    }

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null
    private var mExchangeRateTextView: TextView? = null
    private var mSecondaryMoneyTextView: TextView? = null
    private var mDescriptionEditText: MaterialEditText? = null
    private var mDateEditText: MaterialEditText? = null
    private var mTimeEditText: MaterialEditText? = null
    private var mWalletFromEditText: MaterialEditText? = null
    private var mWalletToEditText: MaterialEditText? = null
    private var mTaxEditText: MaterialEditText? = null
    private var mEventEditText: MaterialEditText? = null
    private var mPeopleEditText: MaterialEditText? = null
    private var mPlaceEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null
    private var mConfirmedCheckBox: CheckBox? = null
    private var mCountInTotalCheckBox: CheckBox? = null
    private var mAttachmentView: AttachmentView? = null

    private var mConverterPicker: CurrencyConverterPicker? = null
    private var mMoneyPicker: MoneyPicker? = null
    private var mDateTimePicker: DateTimePicker? = null
    private var mWalletFromPicker: WalletPicker? = null
    private var mWalletToPicker: WalletPicker? = null
    private var mTaxPicker: MoneyPicker? = null
    private var mEventPicker: EventPicker? = null
    private var mPlacePicker: PlacePicker? = null
    private var mPersonPicker: PersonPicker? = null
    private var mAttachmentPicker: AttachmentPicker? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        mMoneyFormatter.setHideAmountsEnabled(false)
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_money_multiple_currencies_item, parent, true)
        mCurrencyTextView = view.findViewById(R.id.currency_text_view)
        mMoneyTextView = view.findViewById(R.id.money_text_view)
        mExchangeRateTextView = view.findViewById(R.id.exchange_rate_text_view)
        mSecondaryMoneyTextView = view.findViewById(R.id.secondary_money_text_view)
        // attach a listener to the views
        mMoneyTextView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mMoneyPicker!!.showPicker()
            }

        })
        mExchangeRateTextView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mConverterPicker!!.showPicker(mMoneyPicker!!.getCurrentMoney())
            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_transfer, parent, true)
        mDescriptionEditText = view.findViewById(R.id.description_edit_text)
        mDateEditText = view.findViewById(R.id.date_edit_text)
        mTimeEditText = view.findViewById(R.id.time_edit_text)
        mWalletFromEditText = view.findViewById(R.id.wallet_from_edit_text)
        mWalletToEditText = view.findViewById(R.id.wallet_to_edit_text)
        mTaxEditText = view.findViewById(R.id.money_tax_edit_text)
        mEventEditText = view.findViewById(R.id.event_edit_text)
        mPeopleEditText = view.findViewById(R.id.people_edit_text)
        mPlaceEditText = view.findViewById(R.id.place_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        mConfirmedCheckBox = view.findViewById(R.id.confirmed_checkbox)
        mCountInTotalCheckBox = view.findViewById(R.id.count_in_total_checkbox)
        mAttachmentView = view.findViewById(R.id.attachment_view)
        // disable unused edit texts
        mDateEditText!!.setTextViewMode(true)
        mTimeEditText!!.setTextViewMode(true)
        mWalletFromEditText!!.setTextViewMode(true)
        mWalletToEditText!!.setTextViewMode(true)
        mTaxEditText!!.setTextViewMode(true)
        mEventEditText!!.setTextViewMode(true)
        mPeopleEditText!!.setTextViewMode(true)
        mPlaceEditText!!.setTextViewMode(true)
        // add validators
        mWalletFromEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_wallet)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mWalletFromPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mWalletToEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_wallet)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mWalletToPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        // setup listeners
        mDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mDateTimePicker!!.showDatePicker()
            }

        })
        mTimeEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mDateTimePicker!!.showTimePicker()
            }

        })
        mWalletFromEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mWalletFromPicker!!.showSingleWalletPicker()
            }

        })
        mWalletToEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mWalletToPicker!!.showSingleWalletPicker()
            }

        })
        mTaxEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mTaxPicker!!.showPicker()
            }

        })
        mEventEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEventPicker!!.showPicker(mDateTimePicker!!.getCurrentDateTime())
            }

        })
        mEventEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mEventPicker!!.setCurrentEvent(null)
                return false
            }

        })
        mPeopleEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mPersonPicker!!.showPicker()
            }

        })
        mPeopleEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mPersonPicker!!.setPeople(null)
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
        mAttachmentView!!.setController(this)
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var moneyFrom = 0L
        var conversionRate = 0.0
        var tax = 0L
        var datetime: Date? = null
        var walletFrom: Wallet? = null
        var walletTo: Wallet? = null
        var event: Event? = null
        var place: Place? = null
        var people: Array<Person?>? = null
        var attachments: ArrayList<Attachment>? = null
        if (savedInstanceState == null) {
            val contentResolver = contentResolver
            if (getMode() == Mode.EDIT_ITEM) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFERS, getItemId())
                var projection = arrayOf(
                        Contract.Transfer.DESCRIPTION,
                        Contract.Transfer.DATE,
                        Contract.Transfer.TRANSACTION_FROM_WALLET_ID,
                        Contract.Transfer.TRANSACTION_FROM_WALLET_NAME,
                        Contract.Transfer.TRANSACTION_FROM_WALLET_ICON,
                        Contract.Transfer.TRANSACTION_FROM_WALLET_CURRENCY,
                        Contract.Transfer.TRANSACTION_TO_WALLET_ID,
                        Contract.Transfer.TRANSACTION_TO_WALLET_NAME,
                        Contract.Transfer.TRANSACTION_TO_WALLET_ICON,
                        Contract.Transfer.TRANSACTION_TO_WALLET_CURRENCY,
                        Contract.Transfer.TRANSACTION_FROM_MONEY,
                        Contract.Transfer.TRANSACTION_TO_MONEY,
                        Contract.Transfer.TRANSACTION_TAX_MONEY,
                        Contract.Transfer.NOTE,
                        Contract.Transfer.EVENT_ID,
                        Contract.Transfer.EVENT_NAME,
                        Contract.Transfer.EVENT_ICON,
                        Contract.Transfer.EVENT_START_DATE,
                        Contract.Transfer.EVENT_END_DATE,
                        Contract.Transfer.PLACE_ID,
                        Contract.Transfer.PLACE_NAME,
                        Contract.Transfer.PLACE_ICON,
                        Contract.Transfer.PLACE_ADDRESS,
                        Contract.Transfer.PLACE_LATITUDE,
                        Contract.Transfer.PLACE_LONGITUDE,
                        Contract.Transfer.CONFIRMED,
                        Contract.Transfer.COUNT_IN_TOTAL
                )
                var cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Transfer.DESCRIPTION)))
                        datetime = DateUtils.getDateFromSQLDateTimeString(cursor.getString(cursor.getColumnIndex(Contract.Transfer.DATE)))
                        walletFrom = Wallet(
                                cursor.getLong(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_ICON))),
                                CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_WALLET_CURRENCY))),
                                0L, 0L
                        )
                        walletTo = Wallet(
                                cursor.getLong(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_ICON))),
                                CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_WALLET_CURRENCY))),
                                0L, 0L
                        )
                        moneyFrom = cursor.getLong(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_MONEY))
                        val moneyTo = cursor.getLong(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TO_MONEY))
                        tax = cursor.getLong(cursor.getColumnIndex(Contract.Transfer.TRANSACTION_TAX_MONEY))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Transfer.PLACE_ID))) {
                            place = Place(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Transfer.PLACE_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Transfer.PLACE_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transfer.PLACE_ICON))),
                                    cursor.getString(cursor.getColumnIndex(Contract.Transfer.PLACE_ADDRESS)),
                                    if (cursor.isNull(cursor.getColumnIndex(Contract.Transfer.PLACE_LATITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.Transfer.PLACE_LATITUDE)),
                                    if (cursor.isNull(cursor.getColumnIndex(Contract.Transfer.PLACE_LONGITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.Transfer.PLACE_LONGITUDE))
                            )
                        }
                        mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Transfer.NOTE)))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Transfer.EVENT_ID))) {
                            event = Event(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Transfer.EVENT_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Transfer.EVENT_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transfer.EVENT_ICON))),
                                    DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Transfer.EVENT_START_DATE))),
                                    DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Transfer.EVENT_END_DATE)))
                            )
                        }
                        conversionRate = MoneyScale.deriveRate(moneyFrom, moneyTo,
                                CurrencyManager.getDecimals(walletFrom.currency),
                                CurrencyManager.getDecimals(walletTo.currency))
                        mConfirmedCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Transfer.CONFIRMED)) == 1)
                        mCountInTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Transfer.COUNT_IN_TOTAL)) == 1)
                    }
                    cursor.close()
                }
                // the previous cursor contains only a column with the list of ids of linked people.
                // we need instead to buildMaterialDialog the full person object so we must perform a separated
                // query to the database to obtain the full cursor.
                val peopleUri = Uri.withAppendedPath(uri, "people")
                projection = arrayOf(
                        Contract.Person.ID,
                        Contract.Person.NAME,
                        Contract.Person.ICON
                )
                cursor = contentResolver.query(peopleUri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        people = arrayOfNulls<Person>(cursor.count)
                        var i = 0
                        while (cursor.moveToPosition(i) && i < cursor.count) {
                            people[i] = Person(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Person.ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Person.NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Person.ICON)))
                            )
                            i++
                        }
                    }
                    cursor.close()
                }
                attachments = ArrayList()
                val attachmentsUri = Uri.withAppendedPath(uri, "attachments")
                projection = arrayOf(
                        Contract.Attachment.ID,
                        Contract.Attachment.FILE,
                        Contract.Attachment.NAME,
                        Contract.Attachment.TYPE,
                        Contract.Attachment.SIZE
                )
                cursor = contentResolver.query(attachmentsUri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        var i = 0
                        while (cursor.moveToPosition(i) && i < cursor.count) {
                            val attachment = Attachment(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Attachment.ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Attachment.FILE)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Attachment.NAME)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Attachment.TYPE)),
                                    cursor.getLong(cursor.getColumnIndex(Contract.Attachment.SIZE))
                            )
                            attachments.add(attachment)
                            i++
                        }
                    }
                    cursor.close()
                }
            } else {
                val intent = intent
                if (intent.getIntExtra(TYPE, TYPE_STANDARD) == TYPE_MODEL) {
                    val modelId = intent.getLongExtra(MODEL_ID, 0L)
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFER_MODELS, modelId)
                    val projection = arrayOf(
                            Contract.TransferModel.DESCRIPTION,
                            Contract.TransferModel.WALLET_FROM_ID,
                            Contract.TransferModel.WALLET_FROM_NAME,
                            Contract.TransferModel.WALLET_FROM_ICON,
                            Contract.TransferModel.WALLET_FROM_CURRENCY,
                            Contract.TransferModel.WALLET_TO_ID,
                            Contract.TransferModel.WALLET_TO_ID,
                            Contract.TransferModel.WALLET_TO_NAME,
                            Contract.TransferModel.WALLET_TO_ICON,
                            Contract.TransferModel.WALLET_TO_CURRENCY,
                            Contract.TransferModel.MONEY_FROM,
                            Contract.TransferModel.MONEY_TO,
                            Contract.TransferModel.MONEY_TAX,
                            Contract.TransferModel.NOTE,
                            Contract.TransferModel.EVENT_ID,
                            Contract.TransferModel.EVENT_NAME,
                            Contract.TransferModel.EVENT_ICON,
                            Contract.TransferModel.EVENT_START_DATE,
                            Contract.TransferModel.EVENT_END_DATE,
                            Contract.TransferModel.PLACE_ID,
                            Contract.TransferModel.PLACE_NAME,
                            Contract.TransferModel.PLACE_ICON,
                            Contract.TransferModel.PLACE_ADDRESS,
                            Contract.TransferModel.PLACE_LATITUDE,
                            Contract.TransferModel.PLACE_LONGITUDE,
                            Contract.TransferModel.CONFIRMED,
                            Contract.TransferModel.COUNT_IN_TOTAL
                    )
                    val cursor = contentResolver.query(uri, projection, null, null, null)
                    if (cursor != null) {
                        if (cursor.moveToFirst()) {
                            mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.DESCRIPTION)))
                            walletFrom = Wallet(
                                    cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_ICON))),
                                    CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_FROM_CURRENCY))),
                                    0L, 0L
                            )
                            walletTo = Wallet(
                                    cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_ICON))),
                                    CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.WALLET_TO_CURRENCY))),
                                    0L, 0L
                            )
                            moneyFrom = cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_FROM))
                            val moneyTo = cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_TO))
                            tax = cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.MONEY_TAX))
                            if (!cursor.isNull(cursor.getColumnIndex(Contract.TransferModel.PLACE_ID))) {
                                place = Place(
                                        cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.PLACE_ID)),
                                        cursor.getString(cursor.getColumnIndex(Contract.TransferModel.PLACE_NAME)),
                                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.PLACE_ICON))),
                                        cursor.getString(cursor.getColumnIndex(Contract.TransferModel.PLACE_ADDRESS)),
                                        if (cursor.isNull(cursor.getColumnIndex(Contract.TransferModel.PLACE_LATITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.TransferModel.PLACE_LATITUDE)),
                                        if (cursor.isNull(cursor.getColumnIndex(Contract.TransferModel.PLACE_LONGITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.TransferModel.PLACE_LONGITUDE))
                                )
                            }
                            mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.NOTE)))
                            if (!cursor.isNull(cursor.getColumnIndex(Contract.TransferModel.EVENT_ID))) {
                                event = Event(
                                        cursor.getLong(cursor.getColumnIndex(Contract.TransferModel.EVENT_ID)),
                                        cursor.getString(cursor.getColumnIndex(Contract.TransferModel.EVENT_NAME)),
                                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.EVENT_ICON))),
                                        DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.EVENT_START_DATE))),
                                        DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.TransferModel.EVENT_END_DATE)))
                                )
                            }
                            conversionRate = MoneyScale.deriveRate(moneyFrom, moneyTo,
                                    CurrencyManager.getDecimals(walletFrom.currency),
                                    CurrencyManager.getDecimals(walletTo.currency))
                            mConfirmedCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.TransferModel.CONFIRMED)) == 1)
                            mCountInTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.TransferModel.COUNT_IN_TOTAL)) == 1)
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
                            walletFrom = Wallet(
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
                datetime = Date()
            }
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mConverterPicker = CurrencyConverterPicker.createPicker(fragmentManager, TAG_CONVERTER_PICKER, null, null, conversionRate)
        mMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_MONEY_PICKER, null, moneyFrom)
        mTaxPicker = MoneyPicker.createPicker(fragmentManager, TAG_TAX_PICKER, null, tax)
        mDateTimePicker = DateTimePicker.createPicker(fragmentManager, TAG_DATETIME_PICKER, datetime)
        mWalletFromPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_FROM_PICKER, walletFrom)
        mWalletToPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_TO_PICKER, walletTo)
        mEventPicker = EventPicker.createPicker(fragmentManager, TAG_EVENT_PICKER, event)
        mPersonPicker = PersonPicker.createPicker(fragmentManager, TAG_PERSON_PICKER, people)
        mPlacePicker = PlacePicker.createPicker(fragmentManager, TAG_PLACE_PICKER, place)
        mAttachmentPicker = AttachmentPicker.createPicker(fragmentManager, TAG_ATTACHMENT_PICKER, attachments)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_transfer
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_transfer
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        val attachments = StringBuilder()
        for (attachment in mAttachmentPicker!!.getCurrentAttachments()) {
            attachments.append(attachment.getFile()).append(',')
        }
        return arrayOf(
                mDescriptionEditText!!.getTextAsString(),
                mDateTimePicker!!.getCurrentDateTime().toString(),
                if (mWalletFromPicker!!.isSelected()) mWalletFromPicker!!.getCurrentWallet()!!.getId().toString() else null,
                if (mWalletToPicker!!.isSelected()) mWalletToPicker!!.getCurrentWallet()!!.getId().toString() else null,
                mMoneyPicker!!.getCurrentMoney().toString(),
                if (mConverterPicker!!.isReady()) mConverterPicker!!.convert(mMoneyPicker!!.getCurrentMoney()).toString() else null,
                mTaxPicker!!.getCurrentMoney().toString(),
                if (mEventPicker!!.isSelected()) mEventPicker!!.getCurrentEvent()!!.getId().toString() else null,
                Contract.getObjectIds(mPersonPicker!!.getCurrentPeople()),
                if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId().toString() else null,
                mNoteEditText!!.getTextAsString(),
                mConfirmedCheckBox!!.isChecked.toString(),
                mCountInTotalCheckBox!!.isChecked.toString(),
                attachments.toString()
        )
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_new_edit_item_with_attachment
    }

    override fun onMenuCreated(menu: Menu) {
        super.onMenuCreated(menu)
        menu.findItem(R.id.action_take_photo).setVisible(CameraCapture.isCameraAvailable(this))
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_attach_file) {
            mAttachmentPicker!!.showPicker()
            return false
        } else if (itemId == R.id.action_take_photo) {
            mAttachmentPicker!!.takePhoto()
            return false
        } else {
            return super.onMenuItemClick(item)
        }
    }

    override fun onDiscardChanges() {
        mAttachmentPicker!!.cleanUp(true)
    }

    private fun validate(): Boolean {
        if (mWalletFromEditText!!.validate() && mWalletToEditText!!.validate()) {
            if (!mConverterPicker!!.isReady()) {
                ThemedDialog.buildMaterialDialog(this)
                        .setTitle(R.string.title_error)
                        .setMessage(R.string.error_input_missing_exchange_rate)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                return false
            }
            if (mAttachmentPicker!!.areAllAttachmentsReady()) {
                return true
            } else {
                // TODO show error attachments not ready
            }
        }
        return false
    }

    override fun onSaveChanges(mode: Mode?) {
        if (validate()) {
            val contentValues = TransferContentValuesBuilder()
                    .description(mDescriptionEditText!!.getTextAsString())
                    .date(DateUtils.getSQLDateTimeString(mDateTimePicker!!.getCurrentDateTime()))
                    .fromWalletId(mWalletFromPicker!!.getCurrentWallet()!!.getId())
                    .toWalletId(mWalletToPicker!!.getCurrentWallet()!!.getId())
                    .taxWalletId(mWalletFromPicker!!.getCurrentWallet()!!.getId())
                    .fromMoney(mMoneyPicker!!.getCurrentMoney())
                    .toMoney(mConverterPicker!!.convert(mMoneyPicker!!.getCurrentMoney()))
                    .taxMoney(mTaxPicker!!.getCurrentMoney())
                    .note(mNoteEditText!!.getTextAsString())
                    .placeId(if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId() else null)
                    .eventId(if (mEventPicker!!.isSelected()) mEventPicker!!.getCurrentEvent()!!.getId() else null)
                    .confirmed(mConfirmedCheckBox!!.isChecked)
                    .countInTotal(mCountInTotalCheckBox!!.isChecked)
                    .peopleIds(Contract.getObjectIds(mPersonPicker!!.getCurrentPeople()))
                    .attachmentIds(Contract.getObjectIds(mAttachmentPicker!!.getCurrentAttachments()))
                    .build()
            val contentResolver = contentResolver
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    contentResolver.insert(DataContentProvider.CONTENT_TRANSFERS, contentValues)
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFERS, getItemId())
                    contentResolver.update(uri, contentValues, null, null)
                }
            }
            mAttachmentPicker!!.cleanUp(false)
            setResult(RESULT_OK)
            finishSaveDatedAt(mDateTimePicker!!.getCurrentDateTime())
        }
    }

    override fun onConversionRateChanged(tag: String?, currencyUnit1: CurrencyUnit?, currencyUnit2: CurrencyUnit?, conversionRate: Double?) {
        if (currencyUnit1 != null && currencyUnit2 != null && !currencyUnit1.equals(currencyUnit2)) {
            // we have two different currencies, its time to show the secondary currency line and do
            // a conversion on the fly with the provided conversion rate.
            val shown1 = currencyUnit1.withIsoSymbolIfSymbolsMatch(currencyUnit2)
            val shown2 = currencyUnit2.withIsoSymbolIfSymbolsMatch(currencyUnit1)
            mExchangeRateTextView!!.setText(String.format(Locale.getDefault(), "%s -> %s: %.2f", shown1.symbolOrIso, shown2.symbolOrIso, conversionRate))
            val convertedAmount = mConverterPicker!!.convert(mMoneyPicker!!.getCurrentMoney())
            mMoneyFormatter.applyNotTinted(mSecondaryMoneyTextView, shown2, convertedAmount)
            mExchangeRateTextView!!.setVisibility(View.VISIBLE)
            mSecondaryMoneyTextView!!.setVisibility(View.VISIBLE)
        } else {
            mExchangeRateTextView!!.setVisibility(View.GONE)
            mSecondaryMoneyTextView!!.setVisibility(View.GONE)
        }
    }

    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        when (tag!!) {
            TAG_MONEY_PICKER -> {
                if (currency != null) {
                    mCurrencyTextView!!.setText(currency.symbol)
                } else {
                    mCurrencyTextView!!.setText("?")
                }
                mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
                mConverterPicker!!.notifyMoneyChanged()
            }
            TAG_TAX_PICKER -> {
                mMoneyFormatter.applyNotTinted(mTaxEditText, currency, money)
            }
        }
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        if (date != null) {
            DateFormatter.applyDate(mDateEditText, date)
            DateFormatter.applyTime(mTimeEditText, date)
        } else {
            mDateEditText!!.setText(null)
            mTimeEditText!!.setText(null)
        }
    }

    override fun onWalletChanged(tag: String?, wallet: Wallet?) {
        when (tag!!) {
            TAG_WALLET_FROM_PICKER -> {
                if (wallet != null) {
                    mWalletFromEditText!!.setText(wallet.name)
                    mMoneyPicker!!.setCurrency(wallet.currency)
                    mTaxPicker!!.setCurrency(wallet.currency)
                    mConverterPicker!!.setCurrency1(wallet.currency)
                } else {
                    mWalletFromEditText!!.setText(null)
                    mMoneyPicker!!.setCurrency(null)
                    mTaxPicker!!.setCurrency(null)
                    mConverterPicker!!.setCurrency1(null)
                }
            }
            TAG_WALLET_TO_PICKER -> {
                if (wallet != null) {
                    mWalletToEditText!!.setText(wallet.name)
                    mConverterPicker!!.setCurrency2(wallet.currency)
                } else {
                    mWalletToEditText!!.setText(null)
                    mConverterPicker!!.setCurrency2(null)
                }
            }
        }
    }

    override fun onEventChanged(tag: String?, event: Event?) {
        if (event != null) {
            mEventEditText!!.setText(event.getName())
        } else {
            mEventEditText!!.setText(null)
        }
    }

    override fun onPeopleChanged(tag: String?, people: Array<Person?>?) {
        if (people != null) {
            val builder = StringBuilder()
            for (i in 0 until people.size) {
                if (i != 0) {
                    builder.append(", ")
                }
                builder.append(people[i]!!.getName())
            }
            mPeopleEditText!!.setText(builder)
        } else {
            mPeopleEditText!!.setText(null)
        }
    }

    override fun onPlaceChanged(tag: String?, place: Place?) {
        if (place != null) {
            mPlaceEditText!!.setText(place.getName())
        } else {
            mPlaceEditText!!.setText(null)
        }
    }

    override fun onAttachmentListChanged(attachments: List<Attachment>?) {
        mAttachmentView!!.setVisibility(if (attachments!!.isEmpty()) View.GONE else View.VISIBLE)
        mAttachmentView!!.setAttachments(attachments)
    }

    override fun onAttachmentClick(attachment: Attachment?) {
        try {
            startActivity(attachment!!.getActionViewIntent(this))
        } catch (e: ActivityNotFoundException) {
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_error)
                    .setMessage(R.string.message_error_activity_not_found)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
        }
    }

    override fun onAttachmentDelete(attachment: Attachment?) {
        mAttachmentPicker!!.remove(attachment!!)
    }
}
