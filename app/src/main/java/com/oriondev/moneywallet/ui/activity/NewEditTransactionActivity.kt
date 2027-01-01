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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.Log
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
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.DebtOverpayment
import com.oriondev.moneywallet.model.Event
import com.oriondev.moneywallet.model.Person
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.AttachmentPicker
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.EventPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.PersonPicker
import com.oriondev.moneywallet.picker.PlacePicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.storage.database.SplitPartsCodec
import com.oriondev.moneywallet.storage.database.TransactionContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.suggestion.DescriptionSuggestionPopup
import com.oriondev.moneywallet.ui.view.AttachmentView
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.DefaultWallet
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.IntentExtras
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.Collections
import java.util.Date

/**
 * Created by andrea on 06/03/18.
 */
class NewEditTransactionActivity : NewEditItemActivity(), MoneyPicker.Controller,
                                                         CategoryPicker.Controller,
                                                         DateTimePicker.Controller,
                                                         WalletPicker.SingleWalletController,
                                                         EventPicker.Controller,
                                                         PersonPicker.Controller,
                                                         PlacePicker.Controller,
                                                         AttachmentPicker.Controller, AttachmentView.Controller {

    companion object {

        const val TYPE = "NewEditTransactionActivity::Type"
        const val DEBT_ID = "NewEditTransactionActivity::DebtId"
        const val DEBT_ACTION = "NewEditTransactionActivity::DebtAction"
        const val SAVING_ID = "NewEditTransactionActivity::SavingId"
        const val SAVING_ACTION = "NewEditTransactionActivity::SavingAction"
        const val PERSON_ID = "NewEditTransactionActivity::PersonId"
        const val MODEL_ID = "NewEditTransactionActivity::ModelId"

        /**
         * Id of a transaction a new one is being copied from. Only read in {@link Mode#NEW_ITEM},
         * where it fills the editor from that transaction instead of from the arguments above.
         */
        const val DUPLICATE_ID = "NewEditTransactionActivity::DuplicateId"

        /**
         * The wallet a new transaction should open on, when the caller knows one. Without it the
         * editor opens on whichever wallet the app is currently showing, which is the right answer
         * from inside the app and the wrong one from a home screen widget, where the wallet the user
         * tapped is the one they meant.
         */
        const val WALLET_ID = "NewEditTransactionActivity::WalletId"

        /**
         * The action another app sends to open a new plain transaction filled in from the extras
         * below, read on a new plain transaction only and saved only when the user taps save.
         */
        const val ACTION_ADD_TRANSACTION = "io.github.herrerad85.tallybook.action.ADD_TRANSACTION"
        const val EXTRA_WALLET = "wallet"
        const val EXTRA_AMOUNT = "amount"
        const val EXTRA_CATEGORY = "category"
        const val EXTRA_DESCRIPTION = "description"
        const val EXTRA_NOTE = "note"

        const val TYPE_STANDARD = TransactionEditorRules.TYPE_STANDARD
        const val TYPE_TRANSFER = TransactionEditorRules.TYPE_TRANSFER
        const val TYPE_DEBT = TransactionEditorRules.TYPE_DEBT
        const val TYPE_SAVING = TransactionEditorRules.TYPE_SAVING
        const val TYPE_MODEL = TransactionEditorRules.TYPE_MODEL

        const val DEBT_PAY = TransactionEditorRules.DEBT_PAY
        const val DEBT_RECEIVE = TransactionEditorRules.DEBT_RECEIVE
        const val DEBT_PAY_IN_FULL = TransactionEditorRules.DEBT_PAY_IN_FULL
        const val DEBT_RECEIVE_IN_FULL = TransactionEditorRules.DEBT_RECEIVE_IN_FULL
        const val DEBT_ADD_INTEREST_PAID = TransactionEditorRules.DEBT_ADD_INTEREST_PAID
        const val DEBT_ADD_INTEREST_RECEIVED = TransactionEditorRules.DEBT_ADD_INTEREST_RECEIVED

        const val SAVING_DEPOSIT = TransactionEditorRules.SAVING_DEPOSIT
        const val SAVING_WITHDRAW = TransactionEditorRules.SAVING_WITHDRAW
        const val SAVING_WITHDRAW_EVERYTHING =
                TransactionEditorRules.SAVING_WITHDRAW_EVERYTHING

        private const val TAG_MONEY_PICKER = "NewEditTransactionActivity::Tag::MoneyPicker"
        private const val TAG_CATEGORY_PICKER = "NewEditTransactionActivity::Tag::CategoryPicker"
        private const val TAG_DATETIME_PICKER = "NewEditTransactionActivity::Tag::DateTimePicker"
        private const val TAG_WALLET_PICKER = "NewEditTransactionActivity::Tag::WalletPicker"
        private const val TAG_EVENT_PICKER = "NewEditTransactionActivity::Tag::EventPicker"
        private const val TAG_PLACE_PICKER = "NewEditTransactionActivity::Tag::PlacePicker"
        private const val TAG_PERSON_PICKER = "NewEditTransactionActivity::Tag::PersonPicker"
        private const val TAG_ATTACHMENT_PICKER = "NewEditTransactionActivity::Tag::AttachmentPicker"
        private const val TAG_PART_CATEGORY_PICKER = "NewEditTransactionActivity::Tag::PartCategoryPicker"
        private const val TAG_PART_MONEY_PICKER = "NewEditTransactionActivity::Tag::PartMoneyPicker"

        private const val SS_RULES = "NewEditTransactionActivity::SavedState::Rules"
        private const val SS_OPEN_CALCULATOR = "NewEditTransactionActivity::SavedState::OpenCalculator"
        private const val SS_CATEGORY_FILLED_BY_RULE = "NewEditTransactionActivity::SavedState::CategoryFilledByRule"

        private const val RULE_FILL_DELAY_MILLIS = 500L

        /**
         * Whether this id names a transaction that stands on its own, which is the only kind that is
         * copied. Asked before the load above rather than read out of it, because that load reaches
         * for a leg's transfer with the id of the item being edited, which a new item does not have,
         * so it would find nothing, leave the type saying transfer, and carry on filling the editor
         * in from a half of something.
         */
        private fun isPlainTransaction(contentResolver: ContentResolver?, transactionId: Long): Boolean {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, transactionId)
            val cursor = contentResolver!!.query(uri, arrayOf(Contract.Transaction.TYPE), null, null, null)
            var plain = false
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    plain = cursor.getInt(cursor.getColumnIndex(Contract.Transaction.TYPE)) == TYPE_STANDARD
                }
                cursor.close()
            }
            return plain
        }

        /**
         * The currency of the wallet a debt is held in, which is the currency the debt is read in.
         *
         * @param contentResolver resolver to read through.
         * @param debtId id of the debt.
         * @return the currency iso, or null when the debt is not found.
         */
        private fun readDebtWalletCurrency(contentResolver: ContentResolver?, debtId: Long): String? {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debtId)
            var currencyIso: String? = null
            val cursor = contentResolver!!.query(uri, arrayOf(Contract.Debt.WALLET_CURRENCY), null, null, null)
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    currencyIso = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Debt.WALLET_CURRENCY))
                }
                cursor.close()
            }
            return currencyIso
        }

        private fun readAmountExtra(intent: Intent?, wallet: Wallet?): Long {
            val extras = intent!!.extras
            if (wallet == null || wallet.currency == null || extras == null) {
                return 0L
            }
            return IntentExtras.readAmount(extras.get(EXTRA_AMOUNT), wallet.currency.decimals)
        }

        fun insertTransactionFromModel(context: Context?, modelId: Long): Uri? {
            val contentResolver = context!!.contentResolver
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTION_MODELS, modelId)
            val projection = arrayOf(
                    Contract.TransactionModel.MONEY,
                    Contract.TransactionModel.DESCRIPTION,
                    Contract.TransactionModel.CATEGORY_ID,
                    Contract.TransactionModel.DIRECTION,
                    Contract.TransactionModel.WALLET_ID,
                    Contract.TransactionModel.PLACE_ID,
                    Contract.TransactionModel.NOTE,
                    Contract.TransactionModel.EVENT_ID,
                    Contract.TransactionModel.CONFIRMED,
                    Contract.TransactionModel.COUNT_IN_TOTAL
            )
            val cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null) {
                var resultUri: Uri? = null
                if (cursor.moveToFirst()) {
                    val contentValues = TransactionContentValuesBuilder()
                            .money(cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.MONEY)))
                            .date(DateUtils.getSQLDateTimeString(Date()))
                            .description(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.DESCRIPTION)))
                            .categoryId(cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.CATEGORY_ID)))
                            .direction(cursor.getInt(cursor.getColumnIndex(Contract.TransactionModel.DIRECTION)))
                            .type(Contract.TransactionType.STANDARD)
                            .walletId(cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.WALLET_ID)))
                            .placeId(if (cursor.isNull(cursor.getColumnIndex(Contract.TransactionModel.PLACE_ID))) null else cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.PLACE_ID)))
                            .note(cursor.getString(cursor.getColumnIndex(Contract.TransactionModel.NOTE)))
                            .eventId(if (cursor.isNull(cursor.getColumnIndex(Contract.TransactionModel.EVENT_ID))) null else cursor.getLong(cursor.getColumnIndex(Contract.TransactionModel.EVENT_ID)))
                            .confirmed(cursor.getInt(cursor.getColumnIndex(Contract.TransactionModel.CONFIRMED)))
                            .countInTotal(cursor.getInt(cursor.getColumnIndex(Contract.TransactionModel.COUNT_IN_TOTAL)))
                            .build()
                    resultUri = contentResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, contentValues)
                }
                cursor.close()
                return resultUri
            }
            return null
        }
    }

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null
    private var mDescriptionEditText: MaterialEditText? = null
    private var mCategoryEditText: MaterialEditText? = null
    private var mDateEditText: MaterialEditText? = null
    private var mTimeEditText: MaterialEditText? = null
    private var mWalletEditText: MaterialEditText? = null
    private var mEventEditText: MaterialEditText? = null
    private var mPeopleEditText: MaterialEditText? = null
    private var mDebtEditText: MaterialEditText? = null
    private var mPlaceEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null
    private var mConfirmedCheckBox: CheckBox? = null
    private var mCountInTotalCheckBox: CheckBox? = null
    private var mAttachmentView: AttachmentView? = null

    private var mMoneyPicker: MoneyPicker? = null
    private var mCategoryPicker: CategoryPicker? = null
    private var mDateTimePicker: DateTimePicker? = null
    private var mWalletPicker: WalletPicker? = null
    private var mEventPicker: EventPicker? = null
    private var mPlacePicker: PlacePicker? = null
    private var mPersonPicker: PersonPicker? = null
    private var mAttachmentPicker: AttachmentPicker? = null
    private var mPartCategoryPicker: CategoryPicker? = null
    private var mPartMoneyPicker: MoneyPicker? = null

    private var mSplitPartsEditor: SplitPartsEditor? = null

    private var mDescriptionSuggestionPopup: DescriptionSuggestionPopup? = null

    private var mRules: TransactionEditorRules = TransactionEditorRules()

    // true while the category on screen is one the rules filled in and the user has not touched.
    private var mCategoryFilledByRule: Boolean = false

    // set once on a fresh new item with no amount, when the user asked for the keypad to open by
    // itself. Kept across a rotation only while it is still waiting, for the lock screen. It is
    // cleared before the keypad opens, so a rotated editor never opens it a second time
    private var mOpenCalculatorOnResume: Boolean = false

    private val mHandler: Handler = Handler(Looper.getMainLooper())

    private val mFillCategoryFromRules: Runnable = object : Runnable {

        override fun run() {
            fillCategoryFromRules()
        }

    }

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
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_transaction, parent, true)
        mDescriptionEditText = view.findViewById(R.id.description_edit_text)
        mCategoryEditText = view.findViewById(R.id.category_edit_text)
        mDateEditText = view.findViewById(R.id.date_edit_text)
        mTimeEditText = view.findViewById(R.id.time_edit_text)
        mWalletEditText = view.findViewById(R.id.wallet_edit_text)
        mEventEditText = view.findViewById(R.id.event_edit_text)
        mPeopleEditText = view.findViewById(R.id.people_edit_text)
        mDebtEditText = view.findViewById(R.id.debt_edit_text)
        mPlaceEditText = view.findViewById(R.id.place_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        mConfirmedCheckBox = view.findViewById(R.id.confirmed_checkbox)
        mCountInTotalCheckBox = view.findViewById(R.id.count_in_total_checkbox)
        mAttachmentView = view.findViewById(R.id.attachment_view)
        mSplitPartsEditor = SplitPartsEditor(this, view.findViewById(R.id.split_parts_layout),
                view.findViewById(R.id.split_remaining_edit_text), view.findViewById(R.id.split_edit_text),
                mCategoryEditText!!)
        // disable unused edit texts
        mCategoryEditText!!.setTextViewMode(true)
        mDateEditText!!.setTextViewMode(true)
        mTimeEditText!!.setTextViewMode(true)
        mWalletEditText!!.setTextViewMode(true)
        mEventEditText!!.setTextViewMode(true)
        mPeopleEditText!!.setTextViewMode(true)
        mDebtEditText!!.setTextViewMode(true)
        mPlaceEditText!!.setTextViewMode(true)
        // add validators
        mDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_date)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mDateTimePicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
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
                mCategoryPicker!!.showPickerOfferingRule(mDescriptionEditText!!.getTextAsString())
            }

        })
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
        mWalletEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                if (mRules.limitsWalletsToDebtCurrency() && mRules.debtId != null) {
                    mWalletPicker!!.showSingleWalletPicker(readDebtWalletCurrency(contentResolver, mRules.debtId!!))
                } else {
                    mWalletPicker!!.showSingleWalletPicker()
                }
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
        mDebtEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                showDebtPicker()
            }

        })
        mDebtEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                setDebt(null)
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
        var money = 0L
        var category: Category? = null
        var datetime: Date? = null
        var wallet: Wallet? = null
        var event: Event? = null
        var people: Array<Person?>? = null
        var place: Place? = null
        var attachments: ArrayList<Attachment>? = null
        if (savedInstanceState == null) {
            val contentResolver = contentResolver
            // A copy opens on what the transaction it came from holds, so it reads that row
            // through the same block the editor reads its own. Two things it does not take: the
            // date, which starts at now because the copy is being entered now, and the
            // attachments, since removing one in this editor deletes the attachment row and its
            // file outright, with no check for anything else pointing at it, which would leave a
            // copy holding nothing.
            //
            // Only a plain transaction is copied. The others each carry a link the editor does
            // not draw: a leg belongs to a transfer, and a payment or a deposit belongs to a debt
            // or a saving whose totals a second one would move with nothing on screen saying so.
            // The action is not offered for them, and the kind is checked again here rather than
            // trusted from the caller, since this activity is exported.
            val duplicateId = if (getMode() == Mode.NEW_ITEM) intent.getLongExtra(DUPLICATE_ID, 0L) else 0L
            val duplicating = duplicateId > 0L && isPlainTransaction(contentResolver, duplicateId)
            if (duplicating) {
                datetime = Date()
            }
            if (getMode() == Mode.EDIT_ITEM || duplicating) {
                var uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS,
                        if (duplicating) duplicateId else getItemId())
                var projection = arrayOf(
                        Contract.Transaction.MONEY,
                        Contract.Transaction.DATE,
                        Contract.Transaction.DESCRIPTION,
                        Contract.Transaction.CATEGORY_ID,
                        Contract.Transaction.CATEGORY_NAME,
                        Contract.Transaction.CATEGORY_ICON,
                        Contract.Transaction.CATEGORY_TYPE,
                        Contract.Transaction.CATEGORY_TAG,
                        Contract.Transaction.CATEGORY_SHOW_REPORT,
                        Contract.Transaction.TYPE,
                        Contract.Transaction.WALLET_ID,
                        Contract.Transaction.WALLET_NAME,
                        Contract.Transaction.WALLET_ICON,
                        Contract.Transaction.WALLET_CURRENCY,
                        Contract.Transaction.PLACE_ID,
                        Contract.Transaction.PLACE_NAME,
                        Contract.Transaction.PLACE_ICON,
                        Contract.Transaction.PLACE_ADDRESS,
                        Contract.Transaction.PLACE_LATITUDE,
                        Contract.Transaction.PLACE_LONGITUDE,
                        Contract.Transaction.NOTE,
                        Contract.Transaction.EVENT_ID,
                        Contract.Transaction.EVENT_NAME,
                        Contract.Transaction.EVENT_ICON,
                        Contract.Transaction.EVENT_NOTE,
                        Contract.Transaction.EVENT_START_DATE,
                        Contract.Transaction.EVENT_END_DATE,
                        Contract.Transaction.SAVING_ID,
                        Contract.Transaction.DEBT_ID,
                        Contract.Transaction.RECURRENCE_ID,
                        Contract.Transaction.CONFIRMED,
                        Contract.Transaction.COUNT_IN_TOTAL
                )
                var cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        money = cursor.getLong(cursor.getColumnIndex(Contract.Transaction.MONEY))
                        if (!duplicating) {
                            datetime = DateUtils.getDateFromSQLDateTimeString(cursor.getString(cursor.getColumnIndex(Contract.Transaction.DATE)))
                        }
                        mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Transaction.DESCRIPTION)))
                        category = Category(
                                cursor.getLong(cursor.getColumnIndex(Contract.Transaction.CATEGORY_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.Transaction.CATEGORY_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transaction.CATEGORY_ICON))),
                                Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Transaction.CATEGORY_TYPE))),
                                cursor.getString(cursor.getColumnIndex(Contract.Transaction.CATEGORY_TAG))
                        )
                        mRules.type = cursor.getInt(cursor.getColumnIndex(Contract.Transaction.TYPE))
                        wallet = Wallet(
                                cursor.getLong(cursor.getColumnIndex(Contract.Transaction.WALLET_ID)),
                                cursor.getString(cursor.getColumnIndex(Contract.Transaction.WALLET_NAME)),
                                IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transaction.WALLET_ICON))),
                                CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Transaction.WALLET_CURRENCY))),
                                0L,0L
                        )
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Transaction.PLACE_ID))) {
                            place = Place(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Transaction.PLACE_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Transaction.PLACE_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transaction.PLACE_ICON))),
                                    cursor.getString(cursor.getColumnIndex(Contract.Transaction.PLACE_ADDRESS)),
                                    if (cursor.isNull(cursor.getColumnIndex(Contract.Transaction.PLACE_LATITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.Transaction.PLACE_LATITUDE)),
                                    if (cursor.isNull(cursor.getColumnIndex(Contract.Transaction.PLACE_LONGITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.Transaction.PLACE_LONGITUDE))
                            )
                        }
                        mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Transaction.NOTE)))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Transaction.EVENT_ID))) {
                            event = Event(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Transaction.EVENT_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Transaction.EVENT_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Transaction.EVENT_ICON))),
                                    DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Transaction.EVENT_START_DATE))),
                                    DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Transaction.EVENT_END_DATE)))
                            )
                        }
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Transaction.DEBT_ID))) {
                            mRules.debtId = cursor.getLong(cursor.getColumnIndex(Contract.Transaction.DEBT_ID))
                        }
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Transaction.SAVING_ID))) {
                            mRules.savingId = cursor.getLong(cursor.getColumnIndex(Contract.Transaction.SAVING_ID))
                        }
                        mRules.setRecurrent(!duplicating && !cursor.isNull(
                                cursor.getColumnIndexOrThrow(Contract.Transaction.RECURRENCE_ID)))
                        mConfirmedCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Transaction.CONFIRMED)) == 1)
                        mCountInTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Transaction.COUNT_IN_TOTAL)) == 1)
                    }
                    cursor.close()
                }
                // before continuing, check if the transaction is part of a transfer
                if (mRules.type == TYPE_TRANSFER) {
                    uri = DataContentProvider.CONTENT_TRANSFERS
                    projection = arrayOf(Contract.Transfer.ID)
                    val selection = Contract.Transfer.TRANSACTION_FROM_ID + " = ? OR " +
                                    Contract.Transfer.TRANSACTION_TO_ID + " = ? OR " +
                                    Contract.Transfer.TRANSACTION_TAX_ID + " = ?"
                    val selectionArgs = arrayOf(getItemId().toString(),
                            getItemId().toString(), getItemId().toString())
                    cursor = contentResolver.query(uri, projection, selection, selectionArgs, null)
                    if (cursor != null) {
                        try {
                            if (cursor.moveToFirst()) {
                                val transferId = cursor.getLong(cursor.getColumnIndex(Contract.Transfer.ID))
                                val intent = Intent(this, NewEditTransferActivity::class.java)
                                intent.putExtra(NewEditItemActivity.MODE, Mode.EDIT_ITEM)
                                intent.putExtra(NewEditItemActivity.ID, transferId)
                                startActivity(intent)
                                finish()
                                return
                            }
                        } finally {
                            cursor.close()
                        }
                    }
                }
                if (mRules.offersSplit()) {
                    readParts(contentResolver, Uri.withAppendedPath(uri, "splits"))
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
                // load all attachments
                if (!duplicating) {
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
                }
            } else {
                val intent = intent
                mRules.type = intent.getIntExtra(TYPE, TYPE_STANDARD)
                if (mRules.type == TYPE_STANDARD) {
                    val projection = arrayOf(
                            Contract.Wallet.ID,
                            Contract.Wallet.NAME,
                            Contract.Wallet.ICON,
                            Contract.Wallet.CURRENCY,
                            Contract.Wallet.START_MONEY,
                            Contract.Wallet.TOTAL_MONEY
                    )
                    val addTransaction = ACTION_ADD_TRANSACTION.equals(intent.action)
                    var currentWallet = intent.getLongExtra(WALLET_ID, DefaultWallet.resolveNewItemWallet(contentResolver))
                    val namedWallet: Long? = if (addTransaction)
                            IntentExtras.findWalletId(contentResolver, intent.getStringExtra(EXTRA_WALLET)) else null
                    if (namedWallet != null) {
                        currentWallet = namedWallet
                    }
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
                    if (addTransaction) {
                        money = readAmountExtra(intent, wallet)
                        val categoryId = IntentExtras.findCategoryId(contentResolver, intent.getStringExtra(EXTRA_CATEGORY))
                        if (categoryId != null) {
                            category = IntentExtras.readCategory(contentResolver, categoryId)
                        }
                        mDescriptionEditText!!.setText(intent.getStringExtra(EXTRA_DESCRIPTION))
                        mNoteEditText!!.setText(intent.getStringExtra(EXTRA_NOTE))
                    }
                    // opened from a person, so that person is already attached and the user only
                    // has to pick a category, which is what decides income or expense.
                    //
                    // Read here and nowhere else on purpose. An existing transaction must not have
                    // its people rewritten by an intent, and the debt and saving branches load
                    // people of their own that this would overwrite. Adding the extra to one of
                    // those launches would be silently ignored, not wrong.
                    if (intent.hasExtra(PERSON_ID)) {
                        val personUri = ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, intent.getLongExtra(PERSON_ID, 0L))
                        val personProjection = arrayOf(
                                Contract.Person.ID,
                                Contract.Person.NAME,
                                Contract.Person.ICON
                        )
                        val personCursor = contentResolver.query(personUri, personProjection, null, null, null)
                        if (personCursor != null) {
                            if (personCursor.moveToFirst()) {
                                people = arrayOf(
                                        Person(
                                                personCursor.getLong(personCursor.getColumnIndex(Contract.Person.ID)),
                                                personCursor.getString(personCursor.getColumnIndex(Contract.Person.NAME)),
                                                IconLoader.parse(personCursor.getString(personCursor.getColumnIndex(Contract.Person.ICON)))
                                        )
                                )
                            }
                            personCursor.close()
                        }
                    }
                } else if (mRules.type == TYPE_TRANSFER) {
                    // In this case the activity has been launched to insert a new transfer so we
                    // have to simply start the correct activity and finish the current one.
                    startActivity(Intent(this, NewEditTransferActivity::class.java))
                    finish()
                } else if (mRules.type == TYPE_DEBT) {
                    mRules.debtId = intent.getLongExtra(DEBT_ID, 0L)
                    var debtType: Contract.DebtType? = null
                    var uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, mRules.debtId!!)
                    var projection = arrayOf(
                            Contract.Debt.TYPE,
                            Contract.Debt.DESCRIPTION,
                            Contract.Debt.MONEY,
                            Contract.Debt.ADDED,
                            Contract.Debt.PROGRESS,
                            Contract.Debt.WALLET_ID,
                            Contract.Debt.WALLET_NAME,
                            Contract.Debt.WALLET_ICON,
                            Contract.Debt.WALLET_CURRENCY,
                            Contract.Debt.PLACE_ID,
                            Contract.Debt.PLACE_NAME,
                            Contract.Debt.PLACE_ICON,
                            Contract.Debt.PLACE_ADDRESS,
                            Contract.Debt.PLACE_LATITUDE,
                            Contract.Debt.PLACE_LONGITUDE,
                    )
                    var cursor = contentResolver.query(uri, projection, null, null, null)
                    if (cursor != null) {
                        if (cursor.moveToFirst()) {
                            debtType = Contract.DebtType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Debt.TYPE)))
                            mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Debt.DESCRIPTION)))
                            if (TransactionEditorRules.settlesInFull(intent.getIntExtra(DEBT_ACTION, 0))) {
                                money = TransactionEditorRules.settleDebtPrefill(
                                        cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.MONEY))
                                                + cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.ADDED)),
                                        cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.PROGRESS)))
                            }
                            wallet = Wallet(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Debt.WALLET_ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Debt.WALLET_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Debt.WALLET_ICON))),
                                    CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Debt.WALLET_CURRENCY))),
                                    0L,0L
                            )
                            if (!cursor.isNull(cursor.getColumnIndex(Contract.Debt.PLACE_ID))) {
                                place = Place(
                                        cursor.getLong(cursor.getColumnIndex(Contract.Debt.PLACE_ID)),
                                        cursor.getString(cursor.getColumnIndex(Contract.Debt.PLACE_NAME)),
                                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Debt.PLACE_ICON))),
                                        cursor.getString(cursor.getColumnIndex(Contract.Debt.PLACE_ADDRESS)),
                                        if (cursor.isNull(cursor.getColumnIndex(Contract.Debt.PLACE_LATITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.Debt.PLACE_LATITUDE)),
                                        if (cursor.isNull(cursor.getColumnIndex(Contract.Debt.PLACE_LONGITUDE))) null else cursor.getDouble(cursor.getColumnIndex(Contract.Debt.PLACE_LONGITUDE))
                                )
                            }
                        }
                        cursor.close()
                    }
                    // the previous cursor contains only a column with the list of ids of linked people.
                    // we need instead to buildMaterialDialog the full person object so we must perform a separated
                    // query to the database to obtain the full cursor.
                    uri = Uri.withAppendedPath(uri, "people")
                    projection = arrayOf(
                            Contract.Person.ID,
                            Contract.Person.NAME,
                            Contract.Person.ICON
                    )
                    cursor = contentResolver.query(uri, projection, null, null, null)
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
                    // load the category associated with this debt
                    uri = DataContentProvider.CONTENT_CATEGORIES
                    projection = arrayOf(
                            Contract.Category.ID,
                            Contract.Category.NAME,
                            Contract.Category.ICON,
                            Contract.Category.TYPE,
                            Contract.Category.TAG
                    )
                    val where = Contract.Category.TAG + " = ?"
                    if (debtType == null) {
                        debtType = TransactionEditorRules.debtTypeFor(intent.getIntExtra(DEBT_ACTION, 0))
                    }
                    val debtTag = TransactionEditorRules.debtCategoryTag(debtType,
                            intent.getIntExtra(DEBT_ACTION, 0))
                    if (debtTag != null) {
                        val whereArgs = arrayOf(debtTag)
                        cursor = contentResolver.query(uri, projection, where, whereArgs, null)
                        if (cursor != null) {
                            if (cursor.moveToFirst()) {
                                category = Category(
                                        cursor.getLong(cursor.getColumnIndex(Contract.Category.ID)),
                                        cursor.getString(cursor.getColumnIndex(Contract.Category.NAME)),
                                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.ICON))),
                                        Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.TYPE))),
                                        cursor.getString(cursor.getColumnIndex(Contract.Category.TAG))
                                )
                            }
                            cursor.close()
                        }
                    }
                } else if (mRules.type == TYPE_SAVING) {
                    mRules.savingId = intent.getLongExtra(SAVING_ID, 0L)
                    var startMoney = 0L
                    // getItemId is the id of the transaction being edited, and this branch only
                    // runs when there is no transaction yet, so it was always the -1 assigned for
                    // a new item. That built the uri savings/-1, which matches no route in the
                    // content provider, so the query returned null without reaching the database,
                    // wallet stayed null, and the amount keypad opened with no currency to scale
                    // against: it read the typed digits as minor units and 2000 became 20.00.
                    // Load the saving the intent names, the way the debt branch above loads its
                    // debt.
                    val savingUri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, mRules.savingId!!)
                    var projection = arrayOf(
                            Contract.Saving.START_MONEY,
                            Contract.Saving.WALLET_ID,
                            Contract.Saving.WALLET_NAME,
                            Contract.Saving.WALLET_ICON,
                            Contract.Saving.WALLET_CURRENCY
                    )
                    var cursor = contentResolver.query(savingUri, projection, null, null, null)
                    if (cursor != null) {
                        if (cursor.moveToFirst()) {
                            startMoney = cursor.getLong(cursor.getColumnIndex(Contract.Saving.START_MONEY))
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
                    val uri = DataContentProvider.CONTENT_CATEGORIES
                    projection = arrayOf(
                            Contract.Category.ID,
                            Contract.Category.NAME,
                            Contract.Category.ICON,
                            Contract.Category.TYPE,
                            Contract.Category.TAG
                    )
                    val selection = Contract.Category.TAG + " = ?"
                    val action = intent.getIntExtra(SAVING_ACTION, 0)
                    // A saving row is filed under a category this screen picks, and an action it
                    // does not know names none. There is no editor to draw: the category field is
                    // hidden on a saving, so an empty picker cannot be filled in and its own
                    // validator would refuse every save against a view the user cannot see. Close
                    // instead. No launch inside the app reaches this, since every one of
                    // SavingListFragment's three sets an action, and this activity is exported.
                    if (TransactionEditorRules.savingCategoryTag(action) == null) {
                        finish()
                        return
                    }
                    if (TransactionEditorRules.completesTheSaving(action)) {
                        // The row this writes opens dated now, so what it can actually take is
                        // the lowest the saving reaches from now onwards, which is the same
                        // figure the check applies when the save is pressed. Prefilling anything
                        // above it offers an amount this same screen then refuses.
                        val lowest = readLowestSavingBalanceFrom(contentResolver, savingUri,
                                startMoney, DateUtils.getSQLDateTimeString(Date()), -1L)
                        money = TransactionEditorRules.withdrawEverythingPrefill(lowest)
                        mRules.isSavingCompleted = true
                    }
                    val selectionArgs = arrayOf(
                            TransactionEditorRules.savingCategoryTag(action)
                    )
                    cursor = contentResolver.query(uri, projection, selection, selectionArgs, null)
                    if (cursor != null) {
                        if (cursor.moveToFirst()) {
                            category = Category(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Category.ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Category.NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.ICON))),
                                    Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.TYPE))),
                                    cursor.getString(cursor.getColumnIndex(Contract.Category.TAG))
                            )
                        }
                        cursor.close()
                    }
                } else if (mRules.type == TYPE_MODEL) {
                    val modelId = intent.getLongExtra(MODEL_ID, 0L)
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTION_MODELS, modelId)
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
                    mRules.type = TYPE_STANDARD
                }
                datetime = Date()
            }
        } else {
            val restored =
                    savedInstanceState.getSerializable(SS_RULES) as TransactionEditorRules?
            if (restored != null) {
                mRules = restored
            }
            mSplitPartsEditor!!.restoreState(savedInstanceState)
        }
        if (savedInstanceState == null && category != null) {
            mRules.isHeldToDebtCurrency = TransactionEditorRules.isHeldToDebtCurrency(category.tag)
        }
        // depending on the type we must hide pickers that are now allowed to be changed
        if (mRules.hidesCategoryField()) {
            mCategoryEditText!!.setVisibility(View.GONE)
        }
        if (mRules.hidesWalletField()) {
            mWalletEditText!!.setVisibility(View.GONE)
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_MONEY_PICKER, null, money)
        mCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_CATEGORY_PICKER, category)
        mDateTimePicker = DateTimePicker.createPicker(fragmentManager, TAG_DATETIME_PICKER, datetime)
        mWalletPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_PICKER, wallet)
        mEventPicker = EventPicker.createPicker(fragmentManager, TAG_EVENT_PICKER, event)
        mPersonPicker = PersonPicker.createPicker(fragmentManager, TAG_PERSON_PICKER, people)
        mPlacePicker = PlacePicker.createPicker(fragmentManager, TAG_PLACE_PICKER, place)
        mAttachmentPicker = AttachmentPicker.createPicker(fragmentManager, TAG_ATTACHMENT_PICKER, attachments)
        mPartCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_PART_CATEGORY_PICKER, null as Category?)
        mPartMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_PART_MONEY_PICKER, null, 0L)
        mSplitPartsEditor!!.attach(mRules, mMoneyPicker, mCategoryPicker, mPartCategoryPicker, mPartMoneyPicker)
        // here and not with the other listeners, because this one reaches the category picker and
        // the pickers are built above.
        mDescriptionEditText!!.setOnFocusChangeListener(object : View.OnFocusChangeListener {

            override fun onFocusChange(view: View, hasFocus: Boolean) {
                if (!hasFocus) {
                    fillCategoryFromRules()
                    mDescriptionSuggestionPopup!!.dismiss()
                }
            }

        })
        mDescriptionSuggestionPopup = DescriptionSuggestionPopup(this, mDescriptionEditText!!, object : Runnable {

            override fun run() {
                mHandler.removeCallbacks(mFillCategoryFromRules)
                fillCategoryFromRules()
            }

        })
        mDescriptionEditText!!.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {

            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {

            }

            override fun afterTextChanged(s: Editable?) {
                mHandler.removeCallbacks(mFillCategoryFromRules)
                mHandler.postDelayed(mFillCategoryFromRules, RULE_FILL_DELAY_MILLIS)
                mDescriptionSuggestionPopup!!.onTextChanged(s!!)
            }

        })
        // check if the intent contains some predefined value for fields
        if (savedInstanceState == null) {
            fillFieldsFromIntent(intent)
            mOpenCalculatorOnResume = getMode() == Mode.NEW_ITEM && money == 0L && !isFinishing
                    && PreferenceManager.isAutoOpenCalculatorEnabled()
        } else {
            mOpenCalculatorOnResume = savedInstanceState.getBoolean(SS_OPEN_CALCULATOR)
        }
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (savedInstanceState == null) {
            fillCategoryFromRules()
            onFieldsFilled()
        } else {
            mCategoryFilledByRule = savedInstanceState.getBoolean(SS_CATEGORY_FILLED_BY_RULE)
        }
        if (mRules.type != TYPE_DEBT && mRules.type != TYPE_SAVING) {
            mDescriptionSuggestionPopup!!.start()
        }
    }

    /**
     * Opens the keypad here and not from onViewCreated, because the picker is added with a commit
     * that has not run yet by then. It runs after super.onResume, which is where the lock screen
     * is started. While that is showing the request is kept, and the resume that follows a
     * successful unlock opens it.
     */
    override fun onResume() {
        super.onResume()
        if (mOpenCalculatorOnResume && !isActivityLocked()) {
            mOpenCalculatorOnResume = false
            mMoneyPicker!!.showPicker()
        }
    }

    /**
     * Sets the category the rules name for what the description holds. A category the user picked
     * is left alone; one an earlier run of this put there is reconsidered, so correcting the
     * description corrects the category with it, and a correction that matches no rule empties the
     * field instead of saving the row under a category the description no longer names. The pick
     * stays editable, since it is made through the picker and repaints the field the same way a
     * pick of the user's own does.
     *
     * The field has to be on screen for this to run. A debt row and a saving row are both filed
     * under a category this editor chooses and hides, and one written there could be neither seen
     * nor changed. An existing transaction is left alone, and so is a new one that already
     * carries a category, which covers both a transaction started from a model and a copy of one.
     */
    private fun fillCategoryFromRules() {
        if (getMode() != Mode.NEW_ITEM || mRules.hidesCategoryField()) {
            return
        }
        if (mCategoryPicker!!.isSelected() && !mCategoryFilledByRule) {
            return
        }
        val description = mDescriptionEditText!!.getTextAsString()
        val category = if (TextUtils.isEmpty(description)) null
                else IntentExtras.readCategoryNamedBy(contentResolver, description)
        if (category == null && !mCategoryFilledByRule) {
            return
        }
        // setCategory reaches onCategoryChanged on this thread before it returns, and that clears
        // the flag, so the flag is set after the call and not before it
        mCategoryPicker!!.setCategory(category)
        mCategoryFilledByRule = category != null
    }

    private fun queryDebtsToLink(currencyIso: String?): Cursor? {
        val projection = arrayOf(
                Contract.Debt.ID,
                Contract.Debt.DESCRIPTION,
                Contract.Debt.PEOPLE_IDS
        )
        val selection = "(" + Contract.Debt.ARCHIVED + " = 0 AND " + Contract.Debt.WALLET_CURRENCY +
                " = ?) OR " + Contract.Debt.ID + " = ?"
        val selectionArgs = arrayOf(
                currencyIso.toString(),
                (if (mRules.debtId != null) mRules.debtId!! else -1L).toString()
        )
        return contentResolver.query(DataContentProvider.CONTENT_DEBTS, projection, selection,
                selectionArgs, Contract.Debt.DESCRIPTION + " COLLATE NOCASE ASC")
    }

    private fun currentWalletCurrency(): String? {
        val wallet = mWalletPicker!!.getCurrentWallet()
        return if (wallet != null && wallet.currency != null) wallet.currency.iso else null
    }

    private fun showDebtField() {
        val splitParts = !SplitPartsCodec.encode(ArrayList<SplitPartsCodec.Part>())
                .equals(mSplitPartsEditor!!.encodeParts())
        var eligibleDebts = false
        var description: String? = null
        val cursor = queryDebtsToLink(currentWalletCurrency())
        if (cursor != null) {
            while (cursor.moveToNext()) {
                eligibleDebts = true
                if (mRules.debtId != null && mRules.debtId!! == cursor.getLong(
                                cursor.getColumnIndexOrThrow(Contract.Debt.ID))) {
                    description = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Debt.DESCRIPTION))
                }
            }
            cursor.close()
        }
        mDebtEditText!!.setText(description)
        mDebtEditText!!.setVisibility(if (mRules.offersDebtLink(splitParts, eligibleDebts)) View.VISIBLE else View.GONE)
    }

    private fun setDebt(debtId: Long?) {
        mRules.debtId = debtId
        showDebtField()
        mSplitPartsEditor!!.showParts()
    }

    private fun showDebtPicker() {
        val people: MutableList<Long> = ArrayList()
        val currentPeople = mPersonPicker!!.getCurrentPeople()
        if (currentPeople != null) {
            for (person in currentPeople) {
                if (person != null) {
                    people.add(person.getId())
                }
            }
        }
        val ids: MutableList<Long> = ArrayList()
        val names: MutableList<String?> = ArrayList()
        val otherIds: MutableList<Long> = ArrayList()
        val otherNames: MutableList<String?> = ArrayList()
        val cursor = queryDebtsToLink(currentWalletCurrency())
        if (cursor != null) {
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.ID))
                val name: String? = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Debt.DESCRIPTION))
                val debtPeople: List<Long>? = Contract.parseObjectIds(
                        cursor.getString(cursor.getColumnIndexOrThrow(Contract.Debt.PEOPLE_IDS)))
                if (debtPeople != null && !Collections.disjoint(debtPeople, people)) {
                    ids.add(id)
                    names.add(name)
                } else {
                    otherIds.add(id)
                    otherNames.add(name)
                }
            }
            cursor.close()
        }
        ids.addAll(otherIds)
        names.addAll(otherNames)
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.hint_debt)
                .setSingleChoiceItems(names.toTypedArray(), ids.indexOf(mRules.debtId),
                        object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        dialog!!.dismiss()
                        setDebt(ids.get(which))
                    }

                })
                .show()
    }

    private fun fillFieldsFromIntent(intent: Intent?) {
        // check if the activity has been started from outside the application and some
        // other app has provided an extra stream of uris to set as attachments
        if (Intent.ACTION_SEND.equals(intent!!.action)) {
            val fileUri: Uri? = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (fileUri != null) {
                mAttachmentPicker!!.addFileFromUri(fileUri)
            }
        }
        if (Intent.ACTION_SEND_MULTIPLE.equals(intent.action)) {
            val fileUris: ArrayList<Uri?>? = intent.getParcelableArrayListExtra<Uri?>(Intent.EXTRA_STREAM)
            if (fileUris != null) {
                for (uri in fileUris) {
                    if (uri != null) {
                        mAttachmentPicker!!.addFileFromUri(uri)
                    }
                }
            }
        }
    }

    public override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(SS_RULES, mRules)
        outState.putBoolean(SS_OPEN_CALCULATOR, mOpenCalculatorOnResume)
        outState.putBoolean(SS_CATEGORY_FILLED_BY_RULE, mCategoryFilledByRule)
        mSplitPartsEditor!!.saveState(outState)
        mHandler.removeCallbacks(mFillCategoryFromRules)
        mDescriptionSuggestionPopup!!.dismiss()
    }

    override fun onDestroy() {
        mHandler.removeCallbacks(mFillCategoryFromRules)
        if (mDescriptionSuggestionPopup != null) {
            mDescriptionSuggestionPopup!!.release()
        }
        super.onDestroy()
    }

    private fun readParts(contentResolver: ContentResolver?, uri: Uri) {
        val projection = arrayOf(
                Contract.TransactionSplit.CATEGORY_ID,
                Contract.TransactionSplit.CATEGORY_NAME,
                Contract.TransactionSplit.CATEGORY_ICON,
                Contract.TransactionSplit.CATEGORY_TYPE,
                Contract.TransactionSplit.MONEY,
                Contract.TransactionSplit.NOTE
        )
        val cursor = contentResolver!!.query(uri, projection, null, null, null)
        if (cursor != null) {
            while (cursor.moveToNext()) {
                val typeIndex = cursor.getColumnIndexOrThrow(Contract.TransactionSplit.CATEGORY_TYPE)
                val category = Category(
                        cursor.getLong(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.CATEGORY_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.CATEGORY_NAME)),
                        IconLoader.parse(cursor.getString(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.CATEGORY_ICON))),
                        if (cursor.isNull(typeIndex)) null else Contract.CategoryType.fromValue(cursor.getInt(typeIndex)))
                mSplitPartsEditor!!.addPart(category,
                        cursor.getLong(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.MONEY)),
                        cursor.getString(cursor.getColumnIndexOrThrow(Contract.TransactionSplit.NOTE)))
            }
            cursor.close()
        }
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_transaction
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_transaction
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
                mMoneyPicker!!.getCurrentMoney().toString(),
                mDescriptionEditText!!.getTextAsString(),
                if (mCategoryPicker!!.isSelected()) mCategoryPicker!!.getCurrentCategory()!!.getId().toString() else null,
                mDateTimePicker!!.getCurrentDateTime().toString(),
                if (mWalletPicker!!.isSelected()) mWalletPicker!!.getCurrentWallet()!!.getId().toString() else null,
                if (mEventPicker!!.isSelected()) mEventPicker!!.getCurrentEvent()!!.getId().toString() else null,
                Contract.getObjectIds(mPersonPicker!!.getCurrentPeople()),
                if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId().toString() else null,
                mNoteEditText!!.getTextAsString(),
                mConfirmedCheckBox!!.isChecked.toString(),
                mCountInTotalCheckBox!!.isChecked.toString(),
                attachments.toString(),
                mSplitPartsEditor!!.encodeParts(),
                mCategoryPicker!!.getPendingRulePattern(),
                mRules.debtId.toString()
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
        if (mDateEditText!!.validate() && mCategoryEditText!!.validate() && mWalletEditText!!.validate()) {
            if (mAttachmentPicker!!.areAllAttachmentsReady()) {
                return validateAmount() && validateSavingWithdraw()
            } else {
                // TODO show error: wait for attachment load competition
            }
        }
        return false
    }

    private fun validateAmount(): Boolean {
        if (!TransactionEditorRules.isAmountMissing(mMoneyPicker!!.getCurrentMoney(),
                        readStoredMoney(contentResolver))) {
            return true
        }
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_error)
                .setMessage(R.string.error_input_missing_amount)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        return false
    }

    private fun readStoredMoney(contentResolver: ContentResolver?): Long? {
        if (getMode() != Mode.EDIT_ITEM) {
            return null
        }
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, getItemId())
        val projection = arrayOf(
                Contract.Transaction.MONEY
        )
        val cursor = contentResolver!!.query(uri, projection, null, null, null)
        var storedMoney: Long? = null
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                storedMoney = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.MONEY))
            }
            cursor.close()
        }
        return storedMoney
    }

    /**
     * The lowest a saving's balance reaches from a moment onwards, over the rows it already
     * carries, or null when those rows do not come back at all.
     *
     * The rows are held to the two saving categories, so this reads the same rows the saving's
     * own sums count. Which of them are counted, how each is signed and what order they are
     * walked in is
     * {@link TransactionEditorRules#lowestSavingBalanceFrom(long, List, long, String)}.
     */
    private fun readLowestSavingBalanceFrom(contentResolver: ContentResolver?, savingUri: Uri?,
                                            startMoney: Long, from: String, excludedId: Long): Long? {
        val projection = arrayOf(
                Contract.Transaction.ID,
                Contract.Transaction.DATE,
                Contract.Transaction.MONEY,
                Contract.Transaction.DIRECTION,
                Contract.Transaction.CONFIRMED
        )
        val selection = Contract.Transaction.CATEGORY_TAG + " IN (?, ?)"
        val selectionArgs = arrayOf(
                Contract.CategoryTag.SAVING_DEPOSIT,
                Contract.CategoryTag.SAVING_WITHDRAW
        )
        val cursor = contentResolver!!.query(Uri.withAppendedPath(savingUri, "transactions"),
                projection, selection, selectionArgs, Contract.Transaction.DATE + " ASC")
        if (cursor == null) {
            return null
        }
        val rows: MutableList<TransactionEditorRules.SavingRow> = ArrayList()
        while (cursor.moveToNext()) {
            rows.add(TransactionEditorRules.SavingRow(
                    cursor.getLong(cursor.getColumnIndex(Contract.Transaction.ID)),
                    cursor.getString(cursor.getColumnIndex(Contract.Transaction.DATE)),
                    cursor.getLong(cursor.getColumnIndex(Contract.Transaction.MONEY)),
                    cursor.getInt(cursor.getColumnIndex(Contract.Transaction.DIRECTION)),
                    cursor.getInt(cursor.getColumnIndex(Contract.Transaction.CONFIRMED)) == 1
            ))
        }
        cursor.close()
        return TransactionEditorRules.lowestSavingBalanceFrom(startMoney, rows, excludedId, from)
    }

    /**
     * Reads the stored row this edit is replacing and asks
     * {@link TransactionEditorRules#isStoredWithdrawalKeptOrLowered(long, String, long, String)}
     * whether it is being kept or lowered.
     *
     * A new row answers false, since there is no stored row to compare with.
     */
    private fun isStoredWithdrawalKeptOrLowered(contentResolver: ContentResolver?, money: Long,
                                                date: String): Boolean {
        if (getMode() != Mode.EDIT_ITEM) {
            return false
        }
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, getItemId())
        val projection = arrayOf(
                Contract.Transaction.MONEY,
                Contract.Transaction.DATE
        )
        val cursor = contentResolver!!.query(uri, projection, null, null, null)
        var unchangedOrSmaller = false
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                unchangedOrSmaller = TransactionEditorRules.isStoredWithdrawalKeptOrLowered(
                        money, date,
                        cursor.getLong(cursor.getColumnIndex(Contract.Transaction.MONEY)),
                        cursor.getString(cursor.getColumnIndex(Contract.Transaction.DATE)))
            }
            cursor.close()
        }
        return unchangedOrSmaller
    }

    /**
     * A withdrawal must not take the saving under zero on its own date, nor on any date after
     * it. What it may take is therefore the lowest the balance reaches from its date onwards,
     * counted over the saving's rows in date order.
     *
     * That replaces the two totals this used to hold, what the saving holds today and the lowest
     * it can end up at once everything already on it has happened. A total carries no date order
     * and neither of them said anything about the dates in between, so a withdrawal dated before
     * the deposit that funds it cleared both and left the saving under zero for the days between
     * the two.
     *
     * The figures are read here and not when the editor opened, because the answer depends on
     * the date on screen and that date is still being chosen while the editor is up. It is still
     * only a check on the way in. Whatever pays for a withdrawal can be lowered, deleted,
     * unconfirmed or dated later afterwards, or from another screen while this one waits, with
     * nothing refused, and the saving's own start money is editable on its own screen.
     *
     * The check runs on a withdrawal alone, so a deposit and an ordinary transaction are
     * unaffected. It steps aside for a wallet on screen whose currency the saving's figures
     * cannot be compared with, for a saving whose own currency the app cannot resolve, which a
     * restored backup can produce, and for a saving whose rows do not come back.
     *
     * The Confirmed box does not enter into it. A withdrawal is counted against the saving
     * whether it is ticked or not, because leaving an unconfirmed one out would hand out a
     * ceiling it can then take the saving under.
     */
    private fun validateSavingWithdraw(): Boolean {
        if (mRules.savingId == null) {
            return true
        }
        val category = mCategoryPicker!!.getCurrentCategory()
        if (category == null || !Contract.CategoryTag.SAVING_WITHDRAW.equals(category.tag)) {
            return true
        }
        val contentResolver = contentResolver
        val savingUri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, mRules.savingId!!)
        val projection = arrayOf(
                Contract.Saving.START_MONEY,
                Contract.Saving.WALLET_CURRENCY
        )
        var startMoney = 0L
        var currencyIso: String? = null
        val cursor = contentResolver.query(savingUri, projection, null, null, null)
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                startMoney = cursor.getLong(cursor.getColumnIndex(Contract.Saving.START_MONEY))
                currencyIso = cursor.getString(cursor.getColumnIndex(Contract.Saving.WALLET_CURRENCY))
            }
            cursor.close()
        }
        val currency: CurrencyUnit? = if (currencyIso != null) CurrencyManager.getCurrency(currencyIso) else null
        val walletCurrency = mWalletPicker!!.getCurrentWallet()!!.currency
        if (!TransactionEditorRules.ceilingApplies(if (currency != null) currency.iso else null,
                        if (walletCurrency != null) walletCurrency.iso else null)) {
            return true
        }
        val money = mMoneyPicker!!.getCurrentMoney()
        val date = DateUtils.getSQLDateTimeString(mDateTimePicker!!.getCurrentDateTime())
        if (isStoredWithdrawalKeptOrLowered(contentResolver, money, date)) {
            return true
        }
        val lowest = readLowestSavingBalanceFrom(contentResolver, savingUri, startMoney, date,
                getItemId())
        if (lowest == null) {
            return true
        }
        // An amount of nothing is never refused, and that matters. Refusing it would refuse every
        // save of a stored withdrawal of nothing, whatever the saving holds, so its own note and
        // date could never be corrected and only deletion would be open. The old withdraw
        // everything path could write such a row.
        val limit = TransactionEditorRules.withdrawLimit(lowest)
        if (TransactionEditorRules.isWithinLimit(money, limit)) {
            return true
        }
        // The figure every time, with no separate wording for a ceiling of nothing. What a
        // saving holds today and what it has left to give are not the same number once a
        // withdraw is sitting on it unconfirmed or dated ahead, and the wording this replaced
        // said the saving was empty, which is false while the savings list still shows a
        // balance. A ceiling of 0.00 read beside that balance is still a surprise; it is at
        // least true, and it names the number the save is being held to.
        val message = getString(R.string.error_saving_withdraw_over_balance,
                MoneyFormatter.getInstance().getNotTintedString(currency, limit))
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_error)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        return false
    }

    override fun onSaveChanges(mode: Mode?) {
        // the description field may never have lost focus, so the save is the second place the
        // rules are read. The guard inside leaves a category the user picked alone
        fillCategoryFromRules()
        if (validate() && mSplitPartsEditor!!.validate()) {
            val contentValues = TransactionContentValuesBuilder()
                    .money(mMoneyPicker!!.getCurrentMoney())
                    .date(DateUtils.getSQLDateTimeString(mDateTimePicker!!.getCurrentDateTime()))
                    .description(mDescriptionEditText!!.getTextAsString())
                    .categoryId(mCategoryPicker!!.getCurrentCategory()!!.getId())
                    .direction(mCategoryPicker!!.getCurrentCategory()!!.direction)
                    .type(mRules.type)
                    .walletId(mWalletPicker!!.getCurrentWallet()!!.getId())
                    .placeId(if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId() else null)
                    .note(mNoteEditText!!.getTextAsString())
                    .eventId(if (mEventPicker!!.isSelected()) mEventPicker!!.getCurrentEvent()!!.getId() else null)
                    .savingId(mRules.savingId)
                    .debtId(mRules.debtId)
                    .confirmed(mConfirmedCheckBox!!.isChecked)
                    .countInTotal(mCountInTotalCheckBox!!.isChecked)
                    .peopleIds(Contract.getObjectIds(mPersonPicker!!.getCurrentPeople()))
                    .attachmentIds(Contract.getObjectIds(mAttachmentPicker!!.getCurrentAttachments()))
                    .build()
            if (mRules.offersSplit()) {
                contentValues.put(Contract.Transaction.SPLIT_PARTS, mSplitPartsEditor!!.encodeParts())
            }
            val extra = DebtOverpayment.readExtra(contentResolver, contentValues,
                    mCategoryPicker!!.getCurrentCategory()!!.tag, if (mode == Mode.EDIT_ITEM) getItemId() else null)
            if (extra != null) {
                askAboutOverpayment(mode, contentValues, extra)
            } else {
                writeChanges(mode, contentValues, false)
            }
        }
    }

    private fun askAboutOverpayment(mode: Mode?, contentValues: ContentValues, extra: Long) {
        val paid = contentValues.getAsInteger(Contract.Transaction.DIRECTION) == Contract.Direction.EXPENSE
        val listener = object : DialogInterface.OnClickListener {

            override fun onClick(dialog: DialogInterface?, which: Int) {
                writeChanges(mode, contentValues, which == DialogInterface.BUTTON_POSITIVE)
            }

        }
        ThemedDialog.buildMaterialDialog(this)
                .setMessage(getString(if (paid) R.string.message_debt_overpaid else R.string.message_credit_overpaid,
                        mMoneyFormatter.getNotTintedString(mWalletPicker!!.getCurrentWallet()!!.currency, extra)))
                .setPositiveButton(if (paid) R.string.action_open_credit else R.string.action_open_debt, listener)
                .setNegativeButton(R.string.action_keep_as_paid, listener)
                .show()
    }

    private fun writeChanges(mode: Mode?, contentValues: ContentValues, opensNewDebt: Boolean) {
        if (isFinishing) {
            return
        }
        val contentResolver = contentResolver
        var data: Intent? = null
        var itemUri: Uri? = null
        try {
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    itemUri = contentResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, contentValues)
                    if (itemUri != null) {
                        data = Intent()
                        data.putExtra(ID, ContentUris.parseId(itemUri))
                    }
                    if (mRules.savingId != null && mRules.isSavingCompleted) {
                        setSavingCompleted(contentResolver, mRules.savingId!!)
                    }
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, getItemId())
                    contentResolver.update(uri, contentValues, null, null)
                }
            }
        } catch (e: SQLiteDataException) {
            val message: Int
            if (e.errorCode == Contract.ErrorCode.WALLETS_NOT_CONSISTENT) {
                message = R.string.error_debt_wallet_currency_not_consistent
            } else if (e.errorCode == Contract.ErrorCode.SPLIT_NOT_VALID) {
                message = R.string.error_split_not_saved
            } else {
                throw e
            }
            Log.w("NewEditTransactionActivity", "The save was refused", e)
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_error)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            return
        }
        val rulePattern = mCategoryPicker!!.getPendingRulePattern()
        if (rulePattern != null && (mode != Mode.NEW_ITEM || itemUri != null)) {
            val extras = Bundle()
            extras.putString(DataContentProvider.KEY_PATTERN, rulePattern)
            extras.putLong(DataContentProvider.KEY_CATEGORY_ID, mCategoryPicker!!.getCurrentCategory()!!.getId())
            contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_PLACE_CATEGORY_RULE, null, extras)
        }
        mAttachmentPicker!!.cleanUp(false)
        setResult(RESULT_OK, data)
        if (opensNewDebt && (mode != Mode.NEW_ITEM || itemUri != null)) {
            val intent = Intent(this, NewEditDebtActivity::class.java)
            intent.putExtra(MODE, Mode.NEW_ITEM)
            intent.putExtra(NewEditDebtActivity.OVERPAID_TRANSACTION_ID, if (itemUri != null) ContentUris.parseId(itemUri) else getItemId())
            startActivity(intent)
        }
        finishSaveDatedAt(mDateTimePicker!!.getCurrentDateTime())
    }

    private fun setSavingCompleted(contentResolver: ContentResolver?, savingId: Long) {
        val contentValues = ContentValues()
        contentValues.put(Contract.Saving.COMPLETE, true)
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, savingId)
        contentResolver!!.update(uri, contentValues, null, null)
    }

    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        if (TAG_PART_MONEY_PICKER.equals(tag)) {
            mSplitPartsEditor!!.onPartMoneyChanged(money)
            return
        }
        if (currency != null) {
            mCurrencyTextView!!.setText(currency.symbol)
        } else {
            mCurrencyTextView!!.setText("?")
        }
        mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
        mSplitPartsEditor!!.showParts()
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        if (TAG_PART_CATEGORY_PICKER.equals(tag)) {
            mSplitPartsEditor!!.onPartCategoryChanged(category)
            showDebtField()
            return
        }
        // every pick reaches here, the user's through the picker and the rules' through
        // setCategory, so the flag is cleared here and set again only by the rule fill itself
        mCategoryFilledByRule = false
        if (category != null) {
            mCategoryEditText!!.setText(category.name)
        } else {
            mCategoryEditText!!.setText(null)
        }
        mSplitPartsEditor!!.showParts()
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
        if (wallet != null) {
            mWalletEditText!!.setText(wallet.name)
            mMoneyPicker!!.setCurrency(wallet.currency)
        } else {
            mWalletEditText!!.setText(null)
            mMoneyPicker!!.setCurrency(null)
        }
        showDebtField()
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
        Attachment.openAttachment(this, attachment)
    }

    override fun onAttachmentDelete(attachment: Attachment?) {
        mAttachmentPicker!!.remove(attachment!!)
    }
}
