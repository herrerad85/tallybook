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
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.DialogInterface
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.DebtOverpayment
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.Person
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.PersonPicker
import com.oriondev.moneywallet.picker.PlacePicker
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

import java.util.Calendar
import java.util.Date

/**
 * Created by andrea on 06/03/18.
 */
class NewEditDebtActivity : NewEditItemActivity(), IconPicker.Controller,
                                                  MoneyPicker.Controller,
                                                  DateTimePicker.Controller,
                                                  WalletPicker.SingleWalletController,
                                                  PersonPicker.Controller,
                                                  PlacePicker.Controller {

    companion object {

        private const val TAG_ICON_PICKER = "NewEditDebtActivity::Tag::IconPicker"
        private const val TAG_MONEY_PICKER = "NewEditDebtActivity::Tag::MoneyPicker"
        private const val TAG_DATE_PICKER = "NewEditDebtActivity::Tag::DatePicker"
        private const val TAG_EXP_DATE_PICKER = "NewEditDebtActivity::Tag::ExpDatePicker"
        private const val TAG_WALLET_PICKER = "NewEditDebtActivity::Tag::WalletPicker"
        private const val TAG_PERSON_PICKER = "NewEditDebtActivity::Tag::PersonPicker"
        private const val TAG_PLACE_PICKER = "NewEditDebtActivity::Tag::PlacePicker"

        const val TYPE = "NewEditDebtActivity::Argument::Type"
        const val PERSON_ID = "NewEditDebtActivity::Argument::PersonId"

        /**
         * Id of a payment that took its debt past its total. Only read in {@link Mode#NEW_ITEM},
         * where it fills the editor for a debt of the other kind that takes the extra out of that
         * payment when it is saved.
         */
        const val OVERPAID_TRANSACTION_ID = "NewEditDebtActivity::Argument::OverpaidTransactionId"
        const val SS_TYPE = "NewEditDebtActivity::SavedState::Type"

        private const val SS_TAKES_OVERPAYMENT = "NewEditDebtActivity::SavedState::TakesOverpayment"
    }

    private var mAvatarImageView: ImageView? = null
    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null
    private var mDescriptionEditText: MaterialEditText? = null
    private var mDateEditText: MaterialEditText? = null
    private var mExpirationDateEditText: MaterialEditText? = null
    private var mWalletEditText: MaterialEditText? = null
    private var mPeopleEditText: MaterialEditText? = null
    private var mPlaceEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null

    private var mIconPicker: IconPicker? = null
    private var mMoneyPicker: MoneyPicker? = null
    private var mDatePicker: DateTimePicker? = null
    private var mExpDatePicker: DateTimePicker? = null
    private var mWalletPicker: WalletPicker? = null
    private var mPersonPicker: PersonPicker? = null
    private var mPlacePicker: PlacePicker? = null

    private var mDebtType: Contract.DebtType? = null
    private var mTakesOverpayment = false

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
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_debt, parent, true)
        mDescriptionEditText = view.findViewById(R.id.description_edit_text)
        mDateEditText = view.findViewById(R.id.date_edit_text)
        mExpirationDateEditText = view.findViewById(R.id.expiration_date_edit_text)
        mWalletEditText = view.findViewById(R.id.wallet_edit_text)
        mPeopleEditText = view.findViewById(R.id.people_edit_text)
        mPlaceEditText = view.findViewById(R.id.place_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        // disable unused edit text
        mDateEditText!!.setTextViewMode(true)
        mExpirationDateEditText!!.setTextViewMode(true)
        mWalletEditText!!.setTextViewMode(true)
        mPeopleEditText!!.setTextViewMode(true)
        mPlaceEditText!!.setTextViewMode(true)
        // setup validators
        mDescriptionEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_missing_description))
        mDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_date)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mDatePicker!!.isSelected()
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
        // setup listeners
        mDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mDatePicker!!.showDatePicker()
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
        mPeopleEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mPersonPicker!!.showPicker()
            }

        })
        mPeopleEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mPersonPicker!!.setPeople(null)
                return true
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
                return true
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var icon: Icon? = null
        var money = 0L
        val calendar = Calendar.getInstance()
        var date = calendar.time
        var expirationDate: Date? = null
        var wallet: Wallet? = null
        var people: Array<Person?>? = null
        var place: Place? = null
        if (savedInstanceState == null) {
            val contentResolver = contentResolver
            val overpaidTransactionId = intent.getLongExtra(OVERPAID_TRANSACTION_ID, 0L)
            val overpayment = if (intent.hasExtra(OVERPAID_TRANSACTION_ID)) DebtOverpayment.read(contentResolver, overpaidTransactionId) else null
            if (getMode() == Mode.EDIT_ITEM) {
                var uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, getItemId())
                val projection = arrayOf(
                        Contract.Debt.ICON,
                        Contract.Debt.DESCRIPTION,
                        Contract.Debt.TYPE,
                        Contract.Debt.MONEY,
                        Contract.Debt.DATE,
                        Contract.Debt.EXPIRATION_DATE,
                        Contract.Debt.WALLET_ID,
                        Contract.Debt.WALLET_NAME,
                        Contract.Debt.WALLET_ICON,
                        Contract.Debt.WALLET_CURRENCY,
                        Contract.Debt.NOTE,
                        Contract.Debt.PLACE_ID,
                        Contract.Debt.PLACE_NAME,
                        Contract.Debt.PLACE_ICON,
                        Contract.Debt.PLACE_ADDRESS,
                        Contract.Debt.PLACE_LATITUDE,
                        Contract.Debt.PLACE_LONGITUDE,
                )
                val cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        mDebtType = Contract.DebtType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Debt.TYPE)))
                        mDescriptionEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Debt.DESCRIPTION)))
                        mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Debt.NOTE)))
                        icon = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Debt.ICON)))
                        money = cursor.getLong(cursor.getColumnIndex(Contract.Debt.MONEY))
                        date = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Debt.DATE)))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Debt.EXPIRATION_DATE))) {
                            expirationDate = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Debt.EXPIRATION_DATE)))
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
                people = readPeople(uri)
            } else if (overpayment != null) {
                mDebtType = overpayment.type
                mTakesOverpayment = true
                mDescriptionEditText!!.setText(overpayment.description)
                mNoteEditText!!.setText(overpayment.note)
                icon = overpayment.icon
                money = overpayment.extra
                date = overpayment.date
                wallet = overpayment.wallet
                place = overpayment.place
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, overpaidTransactionId)
                people = readPeople(Uri.withAppendedPath(uri, "people"))
            } else {
                mDebtType = intent.getSerializableExtra(TYPE) as Contract.DebtType?
                if (mDebtType == null && intent.hasExtra(OVERPAID_TRANSACTION_ID)) {
                    mDebtType = Contract.DebtType.DEBT
                }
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
                if (intent.hasExtra(PERSON_ID)) {
                    people = readPeople(ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, intent.getLongExtra(PERSON_ID, 0L)))
                }
            }
        } else {
            mDebtType = savedInstanceState.getSerializable(SS_TYPE) as Contract.DebtType?
            mTakesOverpayment = savedInstanceState.getBoolean(SS_TAKES_OVERPAYMENT)
        }
        if (mTakesOverpayment) {
            mWalletEditText!!.isClickable = false
            mDateEditText!!.isClickable = false
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mIconPicker = IconPicker.createPicker(fragmentManager, TAG_ICON_PICKER, icon)
        mMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_MONEY_PICKER, null, money)
        mDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_DATE_PICKER, date)
        mExpDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_EXP_DATE_PICKER, expirationDate)
        mWalletPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_PICKER, wallet)
        mPersonPicker = PersonPicker.createPicker(fragmentManager, TAG_PERSON_PICKER, people)
        mPlacePicker = PlacePicker.createPicker(fragmentManager, TAG_PLACE_PICKER, place)
        // configure pickers
        mIconPicker!!.listenOn(mDescriptionEditText)
    }

    private fun readPeople(uri: Uri): Array<Person?>? {
        var people: Array<Person?>? = null
        val projection = arrayOf(
                Contract.Person.ID,
                Contract.Person.NAME,
                Contract.Person.ICON
        )
        val cursor = contentResolver.query(uri, projection, null, null, null)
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
        return people
    }

    public override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(SS_TYPE, mDebtType)
        outState.putBoolean(SS_TAKES_OVERPAYMENT, mTakesOverpayment)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_debt
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_debt
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mDescriptionEditText!!.getTextAsString(),
                mIconPicker!!.getCurrentIconWithoutLetters().toString(),
                mMoneyPicker!!.getCurrentMoney().toString(),
                mDatePicker!!.getCurrentDateTime().toString(),
                mExpDatePicker!!.getCurrentDateTime().toString(),
                if (mWalletPicker!!.isSelected()) mWalletPicker!!.getCurrentWallet()!!.getId().toString() else null,
                Contract.getObjectIds(mPersonPicker!!.getCurrentPeople()),
                if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId().toString() else null,
                mNoteEditText!!.getTextAsString()
        )
    }

    private fun validate(): Boolean {
        return mDescriptionEditText!!.validate() && mWalletEditText!!.validate() && validateAmount()
                && validateOverpaidAmount()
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

    private fun validateOverpaidAmount(): Boolean {
        if (!mTakesOverpayment) {
            return true
        }
        val extra = DebtOverpayment.read(contentResolver, intent.getLongExtra(OVERPAID_TRANSACTION_ID, 0L))?.extra ?: 0L
        if (TransactionEditorRules.isWithinLimit(mMoneyPicker!!.getCurrentMoney(), extra)) {
            return true
        }
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_error)
                .setMessage(getString(R.string.error_debt_over_overpaid_extra,
                        mMoneyFormatter.getNotTintedString(mMoneyPicker!!.getCurrentCurrency(), extra)))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        return false
    }

    private fun readStoredMoney(contentResolver: ContentResolver?): Long? {
        if (getMode() != Mode.EDIT_ITEM) {
            return null
        }
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, getItemId())
        val projection = arrayOf(
                Contract.Debt.MONEY
        )
        val cursor = contentResolver!!.query(uri, projection, null, null, null)
        var storedMoney: Long? = null
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                storedMoney = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.MONEY))
            }
            cursor.close()
        }
        return storedMoney
    }

    override fun onSaveChanges(mode: Mode?) {
        if (!isFinishing && validate()) {
            if (mode == Mode.NEW_ITEM && !mTakesOverpayment) {
                // yes and no both save, and the answer only decides whether a master transaction
                // comes with it, as the onAny callback this replaces did
                val listener = object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        updateDatabase(mode, which == DialogInterface.BUTTON_POSITIVE)
                        setResult(Activity.RESULT_OK)
                        finish()
                    }

                }
                ThemedDialog.buildMaterialDialog(this)
                        .setTitle(R.string.title_debt_insert_master_transaction)
                        .setMessage(R.string.message_debt_insert_master_transaction)
                        .setPositiveButton(android.R.string.yes, listener)
                        .setNegativeButton(android.R.string.no, listener)
                        .show()
            } else {
                updateDatabase(mode, false)
            }

        }
    }

    private fun updateDatabase(mode: Mode?, addMasterTransaction: Boolean) {
        val contentValues = ContentValues()
        contentValues.put(Contract.Debt.TYPE, mDebtType!!.value)
        contentValues.put(Contract.Debt.ICON, mIconPicker!!.getCurrentIcon()!!.toString())
        contentValues.put(Contract.Debt.DESCRIPTION, mDescriptionEditText!!.getTextAsString())
        contentValues.put(Contract.Debt.DATE, DateUtils.getSQLDateString(mDatePicker!!.getCurrentDateTime()))
        contentValues.put(Contract.Debt.EXPIRATION_DATE, if (mExpDatePicker!!.isSelected()) DateUtils.getSQLDateString(mExpDatePicker!!.getCurrentDateTime()) else null)
        contentValues.put(Contract.Debt.WALLET_ID, mWalletPicker!!.getCurrentWallet()!!.getId())
        contentValues.put(Contract.Debt.NOTE, mNoteEditText!!.getTextAsString())
        contentValues.put(Contract.Debt.PLACE_ID, if (mPlacePicker!!.isSelected()) mPlacePicker!!.getCurrentPlace()!!.getId() else null)
        contentValues.put(Contract.Debt.MONEY, mMoneyPicker!!.getCurrentMoney())
        contentValues.put(Contract.Debt.PEOPLE_IDS, Contract.getObjectIds(mPersonPicker!!.getCurrentPeople()))
        contentValues.put(Contract.Debt.INSERT_MASTER_TRANSACTION, addMasterTransaction)
        val contentResolver = contentResolver
        try {
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    contentValues.put(Contract.Debt.ARCHIVED, false)
                    if (mTakesOverpayment) {
                        contentValues.put(Contract.Debt.OVERPAID_TRANSACTION_ID, intent.getLongExtra(OVERPAID_TRANSACTION_ID, 0L))
                    }
                    contentResolver.insert(DataContentProvider.CONTENT_DEBTS, contentValues)
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, getItemId())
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

    override fun onIconChanged(tag: String?, icon: Icon?) {
        IconLoader.loadInto(icon, mAvatarImageView)
    }

    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        if (currency != null) {
            mCurrencyTextView!!.setText(currency.symbol)
        } else {
            mCurrencyTextView!!.setText("?")
        }
        mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        when (tag) {
            TAG_DATE_PICKER -> {
                DateFormatter.applyDate(mDateEditText, date)
            }
            TAG_EXP_DATE_PICKER -> {
                if (date != null) {
                    DateFormatter.applyDate(mExpirationDateEditText, date)
                } else {
                    mExpirationDateEditText!!.setText(null)
                }
            }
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
}
