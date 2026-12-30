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
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.RecurrenceBroadcastReceiver
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.BudgetTypePicker
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.RecurrencePicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.storage.database.SyncContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CalendarPeriods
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
class NewEditBudgetActivity : NewEditItemActivity(), MoneyPicker.Controller,
                                                    BudgetTypePicker.Controller,
                                                    CategoryPicker.MultiCategoryController,
                                                    DateTimePicker.Controller,
                                                    RecurrencePicker.Controller,
                                                    WalletPicker.MultiWalletController {

    companion object {

        private const val TAG_MONEY_PICKER = "NewEditBudgetActivity::Tag::MoneyPicker"
        private const val TAG_BUDGET_TYPE_PICKER = "NewEditBudgetActivity::Tag::BudgetTypePicker"
        private const val TAG_CATEGORY_PICKER = "NewEditBudgetActivity::Tag::CategoryPicker"
        private const val TAG_START_DATE_PICKER = "NewEditBudgetActivity::Tag::StartDatePicker"
        private const val TAG_END_DATE_PICKER = "NewEditBudgetActivity::Tag::EndDatePicker"
        private const val TAG_WALLETS_PICKER = "NewEditBudgetActivity::Tag::WalletsPicker"
        private const val TAG_RECURRENCE_PICKER = "NewEditBudgetActivity::Tag::RecurrencePicker"

        private const val SS_ANCHORED = "NewEditBudgetActivity::SavedState::Anchored"

        private const val SS_CLOSED_PERIOD = "NewEditBudgetActivity::SavedState::ClosedPeriod"

        private const val SS_LIMIT_BEFORE_FOLLOW = "NewEditBudgetActivity::SavedState::LimitBeforeFollow"

        private const val DIMMED_ALPHA = 0.5f

        private const val AVERAGE_PERIODS = 3

        /**
         * The given text with the characters LIKE reads as wildcards taken literally, against the
         * backslash escape {@link Contract#LATER_PERIOD_OF_CHAIN_SELECTION} names.
         */
        private fun likeLiteral(text: String): String {
            return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        }

        /**
         * A monthly schedule anchored to the given day, built the way the recurrence dialog builds
         * one. The plain constructor writes a bare FREQ=MONTHLY, which names no day and so skips
         * every month too short to have the one it started on.
         */
        private fun monthlyOn(startDate: Date?): RecurrenceSetting {
            val isJalali = PreferenceManager.getCurrentCalendar() == PreferenceManager.CALENDAR_JALALI
            val builder = RecurrenceSetting.Builder(startDate, RecurrenceSetting.TYPE_MONTHLY, isJalali)
            builder.setRepeatSameMonthDay()
            return builder.build()
        }
    }

    private var mCurrencyTextView: TextView? = null
    private var mMoneyTextView: TextView? = null
    private var mAverageLimitTextView: TextView? = null
    private var mTypeEditText: MaterialEditText? = null
    private var mCategoryEditText: MaterialEditText? = null
    private var mRepeatCheckBox: CheckBox? = null
    private var mFollowCheckBox: CheckBox? = null
    private var mRecurrenceEditText: MaterialEditText? = null
    private var mStartDateEditText: MaterialEditText? = null
    private var mEndDateEditText: MaterialEditText? = null
    private var mWalletsEditText: MaterialEditText? = null

    private var mMoneyPicker: MoneyPicker? = null
    private var mBudgetTypePicker: BudgetTypePicker? = null
    private var mCategoryPicker: CategoryPicker? = null
    private var mRecurrencePicker: RecurrencePicker? = null
    private var mStartDatePicker: DateTimePicker? = null
    private var mEndDatePicker: DateTimePicker? = null
    private var mWalletsPicker: WalletPicker? = null

    private var mAnchored: Boolean = false

    private var mClosedPeriod: Boolean = false

    private var mLimitBeforeFollow: Long? = null

    private var mAverageLimit: Long = 0L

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
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_budget, parent, true)
        mAverageLimitTextView = view.findViewById(R.id.average_limit_text_view)
        mTypeEditText = view.findViewById(R.id.type_edit_text)
        mCategoryEditText = view.findViewById(R.id.category_edit_text)
        mRepeatCheckBox = view.findViewById(R.id.repeat_checkbox)
        mFollowCheckBox = view.findViewById(R.id.follow_category_budgets_checkbox)
        mRecurrenceEditText = view.findViewById(R.id.recurrence_edit_text)
        mStartDateEditText = view.findViewById(R.id.start_date_edit_text)
        mEndDateEditText = view.findViewById(R.id.end_date_edit_text)
        mWalletsEditText = view.findViewById(R.id.wallets_edit_text)
        // disable unused edit text
        mTypeEditText!!.setTextViewMode(true)
        mCategoryEditText!!.setTextViewMode(true)
        mRecurrenceEditText!!.setTextViewMode(true)
        mStartDateEditText!!.setTextViewMode(true)
        mEndDateEditText!!.setTextViewMode(true)
        mWalletsEditText!!.setTextViewMode(true)
        // a repeating budget works out its own end date, and a new one its start date too, so the
        // two date fields are replaced by the recurrence. The listener also runs when the
        // framework restores the check box.
        mRepeatCheckBox!!.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                mRecurrenceEditText!!.setVisibility(if (isChecked) View.VISIBLE else View.GONE)
                mStartDateEditText!!.setVisibility(if (isChecked) View.GONE else View.VISIBLE)
                mEndDateEditText!!.setVisibility(if (isChecked) View.GONE else View.VISIBLE)
                if (mFollowCheckBox!!.isChecked) {
                    showCategorySum()
                }
                showAverageLimit()
            }

        })
        mRepeatCheckBox!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                // The day the schedule is anchored to is taken from the start date field only
                // when nothing else has named one. A budget that arrived with an anchor keeps it,
                // because the field beside this box shows the start of whichever period the
                // budget has rolled into, and anchoring to that would move a budget that repeats
                // on the 31st onto the 28th the moment it had been through February. A day
                // already chosen in the recurrence dialog is kept for the same reason.
                val startDate = mStartDatePicker!!.getCurrentDateTime()
                if (mRepeatCheckBox!!.isChecked && startDate != null
                        && !mAnchored && !mRecurrencePicker!!.isChosen()) {
                    mRecurrencePicker!!.setCurrentSettings(rebuiltOn(startDate))
                }
            }

        })
        mFollowCheckBox!!.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                mMoneyTextView!!.setEnabled(!isChecked)
                mMoneyTextView!!.setAlpha(if (isChecked) DIMMED_ALPHA else 1f)
                mCurrencyTextView!!.setAlpha(if (isChecked) DIMMED_ALPHA else 1f)
                if (isChecked) {
                    if (mLimitBeforeFollow == null) {
                        mLimitBeforeFollow = mMoneyPicker!!.getCurrentMoney()
                    }
                    showCategorySum()
                } else if (mLimitBeforeFollow != null) {
                    mMoneyPicker!!.setMoney(mLimitBeforeFollow!!)
                    mLimitBeforeFollow = null
                }
                showAverageLimit()
            }

        })
        mAverageLimitTextView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mMoneyPicker!!.setMoney(mAverageLimit)
            }

        })
        // setup validators
        mTypeEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_budget_type)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mBudgetTypePicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mWalletsEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_multiple_wallets)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mWalletsPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        // before the one below, because a wallet naming a currency this installation does not
        // have has no currency to compare and the comparison there would pass it through.
        // Validators run in order and stop at the first refusal, so this is also what decides the
        // message the user is shown
        mWalletsEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_currency_not_valid)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                for (wallet in mWalletsPicker!!.getCurrentWallets()!!) {
                    if (wallet!!.currency == null) {
                        return false
                    }
                }
                return true
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mWalletsEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_invalid_multiple_wallets)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                var currencyUnit: CurrencyUnit? = null
                val wallets = mWalletsPicker!!.getCurrentWallets()
                for (wallet in wallets!!) {
                    if (currencyUnit == null) {
                        currencyUnit = wallet!!.currency
                    } else if (!currencyUnit.equals(wallet!!.currency)) {
                        return false
                    }
                }
                return true
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mRecurrenceEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_invalid_budget_recurrence)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return getRepeatingPeriod() != null
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mStartDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_start_date)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mStartDatePicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mEndDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_end_date)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mEndDatePicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mStartDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_invalid_date_range)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                val start = mStartDatePicker!!.getCurrentDateTime()
                val end = mEndDatePicker!!.getCurrentDateTime()
                return start != null && end != null && start.time <= end.time
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mCategoryEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_categories)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mCategoryPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        // setup listeners
        mTypeEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mBudgetTypePicker!!.showPicker()
            }

        })
        mCategoryEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mCategoryPicker!!.showMultiPicker()
            }

        })
        mRecurrenceEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mRecurrencePicker!!.showPicker()
            }

        })
        mStartDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mStartDatePicker!!.showDatePicker()
            }

        })
        mEndDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEndDatePicker!!.showDatePicker()
            }

        })
        mWalletsEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mWalletsPicker!!.showMultiWalletPicker()
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var money = 0L
        var storedMoney = 0L
        var type: Contract.BudgetType? = null
        var categories: Array<Category?>? = null
        var startDate: Date? = null
        var endDate: Date? = null
        var rule: String? = null
        var ruleStart: Date? = null
        var wallets: Array<Wallet?>? = null
        var follows = false
        if (savedInstanceState == null) {
            val contentResolver = contentResolver
            if (getMode() == Mode.EDIT_ITEM) {
                var uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, getItemId())
                var projection = arrayOf(
                        Contract.Budget.TYPE,
                        Contract.Budget.CATEGORY_ID,
                        Contract.Budget.CATEGORY_NAME,
                        Contract.Budget.CATEGORY_ICON,
                        Contract.Budget.CATEGORY_TYPE,
                        Contract.Budget.START_DATE,
                        Contract.Budget.END_DATE,
                        Contract.Budget.MONEY,
                        Contract.Budget.SHOWN_MONEY,
                        Contract.Budget.RULE,
                        Contract.Budget.RULE_START,
                        Contract.Budget.TAG
                )
                var cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        type = Contract.BudgetType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Budget.TYPE)))
                        money = cursor.getLong(cursor.getColumnIndex(Contract.Budget.SHOWN_MONEY))
                        storedMoney = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.MONEY))
                        startDate = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Budget.START_DATE)))
                        endDate = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Budget.END_DATE)))
                        rule = cursor.getString(cursor.getColumnIndex(Contract.Budget.RULE))
                        val ruleStartString: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.RULE_START))
                        if (ruleStartString != null) {
                            ruleStart = DateUtils.getDateFromSQLDateString(ruleStartString)
                        }
                        follows = Contract.Budget.TAG_FOLLOWS_CATEGORIES.equals(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.TAG)))
                    }
                    cursor.close()
                }
                // The budget row names its categories in one column of ids and one of joined
                // names, neither of which rebuilds the objects the picker holds, so they are
                // asked for on their own. This is the same reason the wallets are queried again
                // below.
                if (type == Contract.BudgetType.CATEGORY) {
                    val categoriesUri = Uri.withAppendedPath(uri, "categories")
                    val categoryProjection = arrayOf(
                            Contract.Category.ID,
                            Contract.Category.NAME,
                            Contract.Category.ICON,
                            Contract.Category.TYPE
                    )
                    // lowest id first, which is the order a budget row hands its categories
                    // over in, so the one that ends up back in Contract.Budget.CATEGORY_ID on a
                    // save is the same one that was there before the edit
                    val categoryCursor = contentResolver.query(categoriesUri, categoryProjection, null, null, Contract.Category.ID + " ASC")
                    if (categoryCursor != null) {
                        categories = arrayOfNulls<Category>(categoryCursor.count)
                        var i = 0
                        while (categoryCursor.moveToPosition(i)) {
                            categories[i] = Category(
                                    categoryCursor.getLong(categoryCursor.getColumnIndex(Contract.Category.ID)),
                                    categoryCursor.getString(categoryCursor.getColumnIndex(Contract.Category.NAME)),
                                    IconLoader.parse(categoryCursor.getString(categoryCursor.getColumnIndex(Contract.Category.ICON))),
                                    Contract.CategoryType.fromValue(categoryCursor.getInt(categoryCursor.getColumnIndex(Contract.Category.TYPE)))
                            )
                            i++
                        }
                        categoryCursor.close()
                    }
                }
                // the previous cursor contains only a column with the list of ids of linked wallets.
                // we need instead to buildMaterialDialog the full wallet object so we must perform a separated
                // query to the database to obtain the full cursor.
                uri = Uri.withAppendedPath(uri, "wallets")
                projection = arrayOf(
                        Contract.Wallet.ID,
                        Contract.Wallet.NAME,
                        Contract.Wallet.ICON,
                        Contract.Wallet.CURRENCY,
                        Contract.Wallet.START_MONEY
                )
                cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        wallets = arrayOfNulls<Wallet>(cursor.count)
                        var i = 0
                        while (cursor.moveToPosition(i) && i < cursor.count) {
                            wallets[i] = Wallet(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Wallet.ID)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Wallet.NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Wallet.ICON))),
                                    CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Wallet.CURRENCY))),
                                    cursor.getLong(cursor.getColumnIndex(Contract.Wallet.START_MONEY)), 0L)
                            i++
                        }
                    }
                    cursor.close()
                }
            } else {
                type = Contract.BudgetType.EXPENSES
                val calendar = Calendar.getInstance()
                startDate = calendar.time
                endDate = CalendarPeriods.getSameDayOfNextMonth(startDate)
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
                        wallets = arrayOf(
                                Wallet(
                                        cursor.getLong(cursor.getColumnIndex(Contract.Wallet.ID)),
                                        cursor.getString(cursor.getColumnIndex(Contract.Wallet.NAME)),
                                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Wallet.ICON))),
                                        CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Wallet.CURRENCY))),
                                        cursor.getLong(cursor.getColumnIndex(Contract.Wallet.START_MONEY)),
                                        cursor.getLong(cursor.getColumnIndex(Contract.Wallet.TOTAL_MONEY))
                                )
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
        mBudgetTypePicker = BudgetTypePicker.createPicker(fragmentManager, TAG_BUDGET_TYPE_PICKER, type)
        mCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_CATEGORY_PICKER, categories)
        mStartDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_START_DATE_PICKER, startDate)
        mEndDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_END_DATE_PICKER, endDate)
        mWalletsPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLETS_PICKER, wallets)
        val recurrenceStartDate = if (ruleStart != null) ruleStart else (if (startDate != null) startDate else Date())
        val repeats = rule != null && RecurrenceSetting.periodEnd(rule, recurrenceStartDate, recurrenceStartDate) != null
        val recurrenceSetting = if (repeats)
                RecurrenceSetting(recurrenceStartDate, rule)
        else
                monthlyOn(recurrenceStartDate)
        // a budget period ends the day before the next repeat, so a recurrence that stops after a
        // date or a number of times would leave the last period with no end at all
        mRecurrencePicker = RecurrencePicker.createPicker(fragmentManager, TAG_RECURRENCE_PICKER, recurrenceSetting, false, true)
        if (savedInstanceState == null) {
            mAnchored = ruleStart != null
            mRepeatCheckBox!!.setChecked(repeats)
            if (follows) {
                mLimitBeforeFollow = storedMoney
            }
            mFollowCheckBox!!.setChecked(follows)
            mClosedPeriod = !repeats && isSupersededPeriod()
        } else {
            mAnchored = savedInstanceState.getBoolean(SS_ANCHORED, false)
            mClosedPeriod = savedInstanceState.getBoolean(SS_CLOSED_PERIOD, false)
            mLimitBeforeFollow = if (savedInstanceState.containsKey(SS_LIMIT_BEFORE_FOLLOW)) savedInstanceState.getLong(SS_LIMIT_BEFORE_FOLLOW) else null
        }
        // A period a repeating budget has already moved past is history. Offering to repeat this
        // one either puts a second schedule on the same chain, so that from the next period on the
        // roll walks both and opens every period twice, or asks the roll to open a period the
        // chain already holds, which the unique name of that period refuses without saying so and
        // which leaves the schedule on nothing at all. A chain is restarted from the period it got
        // to. This is applied on every start and not only the first, because a view does not carry
        // whether it was hidden across a rotation, and the box would come back visible.
        if (mClosedPeriod) {
            mRepeatCheckBox!!.setVisibility(View.GONE)
        }
    }

    /**
     * Whether this budget is a period its chain has already moved past, meaning another budget of
     * the same chain comes after it. A row flagged deleted counts too, though deleting a budget in
     * the app takes the row away rather than flagging it.
     *
     * Which period comes after which is read from the uuids, the order
     * {@link Contract#LATER_PERIOD_OF_CHAIN_SELECTION} explains, and not from the dates the rows
     * carry.
     *
     * @return true when another budget of this chain comes later.
     */
    private fun isSupersededPeriod(): Boolean {
        if (getMode() != Mode.EDIT_ITEM) {
            return false
        }
        val uuid = storedColumn(Contract.BUDGET_UUID)
        if (uuid == null) {
            return false
        }
        val chain = Contract.budgetChainOf(uuid)
        val selectionArgs = arrayOf<String?>(getItemId().toString(),
                likeLiteral(chain) + ":%", uuid)
        val cursor = contentResolver.query(SyncContentProvider.CONTENT_BUDGET,
                arrayOf(Contract.Budget.ID), Contract.LATER_PERIOD_OF_CHAIN_SELECTION, selectionArgs, null)
        if (cursor != null) {
            try {
                return cursor.moveToFirst()
            } finally {
                cursor.close()
            }
        }
        return false
    }

    /**
     * The schedule that will be saved: the frequency the picker holds, anchored to the day this
     * budget is anchored to. The two have to be built together, because a monthly schedule writes
     * the day it comes round on into the rule itself. Taking the rule from the picker and the
     * anchor from the row would let a budget anchored to the 1st be saved with a rule that says
     * the 8th, and it would move onto the 8th while the anchor said otherwise.
     */
    private fun scheduleToSave(): RecurrenceSetting {
        return rebuiltOn(anchorToSave())
    }

    /**
     * The day the schedule being saved is anchored to. A budget that already has one keeps it: the
     * anchor is what its whole chain is counted from, and moving it takes the budget off the
     * period it is keeping and everything filed against that period with it.
     *
     * Turning repeat off is what lets a budget be anchored somewhere else. It gives the two date
     * fields back and drops the anchor with the schedule, so the day the budget is set to start on
     * while it is off is the day its next schedule is anchored to.
     *
     * That is why a budget being given its first schedule is anchored to its own start date and
     * not to the day the recurrence dialog offers. A schedule anchored later than the budget
     * starts would leave one period running from the budget to the day the schedule begins,
     * however many months that is, carrying the whole amount and holding no occurrence of the
     * schedule saved beside it. Only a budget being created from nothing takes its anchor from
     * the dialog, and there the period it lands on is worked out from the schedule itself.
     */
    private fun anchorToSave(): Date? {
        if (getMode() == Mode.EDIT_ITEM) {
            val stored = storedColumn(Contract.Budget.RULE_START)
            if (stored != null) {
                return DateUtils.getDateFromSQLDateString(stored)
            }
            val fieldStart = mStartDatePicker!!.getCurrentDateTime()
            if (fieldStart != null) {
                return fieldStart
            }
        }
        return mRecurrencePicker!!.getCurrentSettings()!!.getStartDate()
    }

    /**
     * One column of this budget as stored right now, read from the table rather than from the
     * editor's own fields, because the roll may have moved this budget on since it opened.
     */
    private fun storedColumn(column: String?): String? {
        val cursor = contentResolver.query(SyncContentProvider.CONTENT_BUDGET,
                arrayOf(column), Contract.Budget.ID + " = ?",
                arrayOf(getItemId().toString()), null)
        if (cursor != null) {
            try {
                if (cursor.moveToFirst()) {
                    return cursor.getString(cursor.getColumnIndex(column))
                }
            } finally {
                cursor.close()
            }
        }
        return null
    }

    /**
     * The period the recurrence the picker currently holds is in today, as the pair {start, end},
     * or null when that recurrence produces no period at all. A schedule anchored in the past
     * saves the period it is in now, so nothing is left for the roll forward to catch up on.
     */
    private fun getRepeatingPeriod(): Array<Date>? {
        val recurrenceSetting = mRecurrencePicker!!.getCurrentSettings()
        return RecurrenceSetting.periodOn(recurrenceSetting!!.getRule(), recurrenceSetting.getStartDate(), Date())
    }

    /**
     * The schedule the picker holds, built again from {@code startDate}. Only the day it is
     * anchored to moves; how often it repeats is carried over. The parts that name a day of the
     * month are worked out from the new day, so a schedule built on the 24th and then anchored to
     * the 1st repeats on the 1st, instead of reading as the 1st and repeating on the 24th.
     */
    private fun rebuiltOn(startDate: Date?): RecurrenceSetting {
        val current = mRecurrencePicker!!.getCurrentSettings()
        val builder = RecurrenceSetting.Builder(startDate, current!!.getType(), current.isJalali())
        builder.setOffset(current.getOffsetValue())
        if (current.getType() == RecurrenceSetting.TYPE_MONTHLY) {
            builder.setRepeatSameMonthDay()
        } else if (current.getType() == RecurrenceSetting.TYPE_YEARLY) {
            builder.setRepeatSameYearDay()
        }
        return builder.build()
    }

    /**
     * The dates a repeating budget is saved with. A new one takes the period its schedule is in
     * today, so a schedule anchored in the past does not open a period that finished long ago.
     *
     * An existing one keeps both of its dates exactly as stored unless its schedule moves, so an
     * edit to its amount, or to the wallets it covers, leaves it where it is, and a budget whose
     * period has ended and has not been rolled yet does not lose a day to being saved. Only then
     * does it start where its start date field says and end where its schedule says.
     *
     * The dates are held because they are half of the period's identity and the other half cannot
     * follow them. A period is named after its chain and the day it begins on, and updateBudget
     * never rewrites that name, so a period whose dates move under an unchanged schedule is left
     * named after a day it no longer begins on. Move it back before the day in its own name and
     * the next roll is worse than misleading: the first period it works out from the schedule is
     * the one this row is still named after, the unique index refuses that insert, nothing reads
     * the result, and the rule has already been taken off this row by then, so the chain stops
     * with nothing shown. What made those dates movable was the start date field: it comes back
     * on screen the moment repeat is unticked, and a day typed into it there was honored on the
     * save that followed even when repeat was ticked again and the schedule was never touched.
     *
     * Re-anchoring a budget still moves it, because that is a schedule moving. Turning repeat off
     * drops the anchor with the schedule, and the day the budget is left starting on is what its
     * next schedule is anchored to, which is a schedule the row does not hold yet.
     *
     * Landing an existing budget on the period its schedule is in today would rewrite a budget
     * that has finished, and everything filed against it, onto another month: ticking repeat on
     * last June's budget would leave its owner with a budget for this month and no record of
     * June. Landing it anywhere else its schedule reaches is the same loss in the other
     * direction, and a period that moves back over one the roll has already closed counts every
     * transaction in the overlap against both.
     */
    private fun periodToSave(mode: Mode?): Array<out Date?>? {
        val schedule = scheduleToSave()
        val rule = schedule.getRule()
        val anchor = schedule.getStartDate()
        if (mode == Mode.EDIT_ITEM) {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, getItemId())
            val projection = arrayOf(Contract.Budget.START_DATE, Contract.Budget.END_DATE,
                    Contract.Budget.RULE, Contract.Budget.RULE_START)
            val cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        val storedStart: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.START_DATE))
                        val storedEnd: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.END_DATE))
                        val storedRule: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.RULE))
                        val storedRuleStart: String? = cursor.getString(cursor.getColumnIndex(Contract.Budget.RULE_START))
                        val scheduleHeld = TextUtils.equals(rule, storedRule)
                                && TextUtils.equals(DateUtils.getSQLDateString(anchor), storedRuleStart)
                        if (scheduleHeld) {
                            return arrayOf(
                                    DateUtils.getDateFromSQLDateString(storedStart),
                                    DateUtils.getDateFromSQLDateString(storedEnd)
                            )
                        }
                        val fieldStart = mStartDatePicker!!.getCurrentDateTime()
                        val periodStart = if (fieldStart != null) fieldStart else DateUtils.getDateFromSQLDateString(storedStart)
                        // Changing how often a budget repeats leaves one period between the old
                        // schedule and the new: it runs from the day the budget already starts on
                        // to the day before the new schedule first comes round, and carries the
                        // whole amount however long that is. Only a full period after it is on the
                        // new schedule.
                        val periodEnd = if (periodStart != null) RecurrenceSetting.periodEnd(rule, anchor, periodStart) else null
                        if (periodEnd != null) {
                            return arrayOf(periodStart, periodEnd)
                        }
                        // nothing here can say where this period should end, so it keeps the dates
                        // it has. Falling through would land it on the period the schedule is in
                        // today, which is the one thing an existing budget must never be given.
                        return arrayOf(
                                DateUtils.getDateFromSQLDateString(storedStart),
                                DateUtils.getDateFromSQLDateString(storedEnd)
                        )
                    }
                } finally {
                    cursor.close()
                }
            }
        }
        return getRepeatingPeriod()
    }

    private fun showCategorySum() {
        if (mRepeatCheckBox!!.isChecked && mRecurrencePicker!!.getCurrentSettings() == null) {
            return
        }
        val period: Array<out Date?>? = if (mRepeatCheckBox!!.isChecked) periodToSave(getMode()) else arrayOf(
                mStartDatePicker!!.getCurrentDateTime(), mEndDatePicker!!.getCurrentDateTime())
        if (period == null || period[0] == null || period[1] == null) {
            return
        }
        val selectionArgs = arrayOf<String?>(DateUtils.getSQLDateString(period[0]),
                DateUtils.getSQLDateString(period[1]), Contract.getObjectIds(mWalletsPicker!!.getCurrentWallets()))
        val cursor = contentResolver.query(DataContentProvider.CONTENT_BUDGET_CATEGORY_SUM,
                null, null, selectionArgs, null)
        if (cursor != null) {
            try {
                if (cursor.moveToFirst() && !cursor.isNull(0)) {
                    mMoneyPicker!!.setMoney(cursor.getLong(0))
                } else if (mLimitBeforeFollow != null) {
                    mMoneyPicker!!.setMoney(mLimitBeforeFollow!!)
                }
            } finally {
                cursor.close()
            }
        }
    }

    private fun showAverageLimit() {
        mAverageLimitTextView!!.setVisibility(View.GONE)
        if (!mRepeatCheckBox!!.isChecked || mFollowCheckBox!!.isChecked || mRecurrencePicker == null
                || mRecurrencePicker!!.getCurrentSettings() == null || mBudgetTypePicker!!.getCurrentType() == null) {
            return
        }
        val wallets = mWalletsPicker!!.getCurrentWallets()
        if (wallets == null || wallets.size == 0) {
            return
        }
        val period = periodToSave(getMode())
        if (period == null || period[0] == null) {
            return
        }
        val today = Date()
        val date = if (DateUtils.getCalendarDaysBetween(today, period[0]) > 0) today else period[0]
        val schedule = scheduleToSave()
        val periods = RecurrenceSetting.periodsBefore(schedule.getRule(), schedule.getStartDate(),
                date, AVERAGE_PERIODS)
        if (periods.isEmpty()) {
            return
        }
        val selectionArgs = arrayOfNulls<String>(3 + 2 * periods.size)
        selectionArgs[0] = mBudgetTypePicker!!.getCurrentType()!!.value.toString()
        selectionArgs[1] = Contract.getObjectIds(mCategoryPicker!!.getCurrentCategories())
        selectionArgs[2] = Contract.getObjectIds(wallets)
        for (i in 0 until periods.size) {
            selectionArgs[3 + 2 * i] = DateUtils.getSQLDateString(periods.get(i)[0])
            selectionArgs[4 + 2 * i] = DateUtils.getSQLDateString(periods.get(i)[1])
        }
        var progress = 0L
        val cursor = contentResolver.query(DataContentProvider.CONTENT_BUDGET_PERIOD_PROGRESS,
                null, null, selectionArgs, null)
        if (cursor != null) {
            try {
                while (cursor.moveToNext()) {
                    progress += cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.PROGRESS))
                }
            } finally {
                cursor.close()
            }
        }
        mAverageLimit = (progress + AVERAGE_PERIODS / 2) / AVERAGE_PERIODS
        if (mAverageLimit > 0L) {
            mAverageLimitTextView!!.setText(getString(R.string.hint_budget_average_limit,
                    MoneyFormatter.getInstance().getNotTintedString(wallets[0]!!.currency, mAverageLimit,
                            MoneyFormatter.CurrencyMode.ALWAYS_SHOWN)))
            mAverageLimitTextView!!.setVisibility(View.VISIBLE)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SS_ANCHORED, mAnchored)
        outState.putBoolean(SS_CLOSED_PERIOD, mClosedPeriod)
        if (mLimitBeforeFollow != null) {
            outState.putLong(SS_LIMIT_BEFORE_FOLLOW, mLimitBeforeFollow!!)
        }
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_budget
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_budget
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        val recurrenceSetting = mRecurrencePicker!!.getCurrentSettings()
        return arrayOf(
                mMoneyPicker!!.getCurrentMoney().toString(),
                mBudgetTypePicker!!.getCurrentType().toString(),
                Contract.getObjectIds(mCategoryPicker!!.getCurrentCategories()),
                mRepeatCheckBox!!.isChecked.toString(),
                mFollowCheckBox!!.isChecked.toString(),
                if (recurrenceSetting != null) recurrenceSetting.getRule() else null,
                if (recurrenceSetting != null) recurrenceSetting.getStartDate().toString() else null,
                mStartDatePicker!!.getCurrentDateTime().toString(),
                mEndDatePicker!!.getCurrentDateTime().toString(),
                Contract.getObjectIds(mWalletsPicker!!.getCurrentWallets())
        )
    }

    private fun validate(): Boolean {
        val datesValid = if (mRepeatCheckBox!!.isChecked) mRecurrenceEditText!!.validate()
                else mStartDateEditText!!.validate() && mEndDateEditText!!.validate()
        return mTypeEditText!!.validate() && mWalletsEditText!!.validate() && datesValid &&
                (mBudgetTypePicker!!.getCurrentType() != Contract.BudgetType.CATEGORY ||
                        mCategoryEditText!!.validate())
    }

    override fun onSaveChanges(mode: Mode?) {
        if (validate()) {
            val contentValues = ContentValues()
            contentValues.put(Contract.Budget.TYPE, mBudgetTypePicker!!.getCurrentType()!!.value)
            if (mBudgetTypePicker!!.getCurrentType() == Contract.BudgetType.CATEGORY) {
                contentValues.put(Contract.Budget.CATEGORY_IDS, Contract.getObjectIds(mCategoryPicker!!.getCurrentCategories()))
            } else {
                contentValues.putNull(Contract.Budget.CATEGORY_IDS)
                contentValues.putNull(Contract.Budget.CATEGORY_ID)
            }
            if (mRepeatCheckBox!!.isChecked && isSupersededPeriod()) {
                // the roll opened a later period of this chain while the editor was open, so this
                // budget is history now. Writing a schedule onto it would put a second one on the
                // chain, and every period after this would open twice.
                ThemedDialog.buildMaterialDialog(this)
                        .setTitle(R.string.title_warning)
                        .setMessage(R.string.message_budget_period_superseded)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                return
            }
            if (mRepeatCheckBox!!.isChecked) {
                val period = periodToSave(mode)
                contentValues.put(Contract.Budget.START_DATE, DateUtils.getSQLDateString(period!![0]))
                contentValues.put(Contract.Budget.END_DATE, DateUtils.getSQLDateString(period[1]))
                val schedule = scheduleToSave()
                contentValues.put(Contract.Budget.RULE, schedule.getRule())
                contentValues.put(Contract.Budget.RULE_START, DateUtils.getSQLDateString(schedule.getStartDate()))
            } else {
                contentValues.put(Contract.Budget.START_DATE, DateUtils.getSQLDateString(mStartDatePicker!!.getCurrentDateTime()))
                contentValues.put(Contract.Budget.END_DATE, DateUtils.getSQLDateString(mEndDatePicker!!.getCurrentDateTime()))
                contentValues.putNull(Contract.Budget.RULE)
                // updateBudget writes a column whose key is present even when null, so this nulled
                // the day the chain was counted from on a period the chain had already moved past
                if (!isSupersededPeriod()) {
                    contentValues.putNull(Contract.Budget.RULE_START)
                }
            }
            if (mFollowCheckBox!!.isChecked && mLimitBeforeFollow != null && mLimitBeforeFollow != 0L) {
                contentValues.put(Contract.Budget.MONEY, mLimitBeforeFollow)
            } else {
                contentValues.put(Contract.Budget.MONEY, mMoneyPicker!!.getCurrentMoney())
            }
            contentValues.put(Contract.Budget.TAG, if (mFollowCheckBox!!.isChecked) Contract.Budget.TAG_FOLLOWS_CATEGORIES else null)
            contentValues.put(Contract.Budget.WALLET_IDS, Contract.getObjectIds(mWalletsPicker!!.getCurrentWallets()))
            val contentResolver = contentResolver
            try {
                when (mode!!) {
                    Mode.NEW_ITEM -> {
                        contentResolver.insert(DataContentProvider.CONTENT_BUDGETS, contentValues)
                    }
                    Mode.EDIT_ITEM -> {
                        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, getItemId())
                        contentResolver.update(uri, contentValues, null, null)
                    }
                }
            } catch (e: SQLiteDataException) {
                var contentRes = 0
                when (e.errorCode) {
                    Contract.ErrorCode.WALLETS_NOT_FOUND -> {
                        contentRes = R.string.error_input_missing_multiple_wallets
                    }
                    Contract.ErrorCode.WALLETS_NOT_CONSISTENT -> {
                        contentRes = R.string.error_input_invalid_multiple_wallets
                    }
                }
                if (contentRes != 0) {
                    ThemedDialog.buildMaterialDialog(this)
                            .setTitle(R.string.title_error)
                            .setMessage(contentRes)
                            .setPositiveButton(android.R.string.ok, null)
                            .show()
                }
                return
            }
            RecurrenceBroadcastReceiver.scheduleRecurrenceTask(this)
            setResult(Activity.RESULT_OK)
            finish()
        }
    }

    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        mMoneyTextView!!.setText(mMoneyFormatter.getNotTintedString(currency, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN))
        if (currency != null) {
            mCurrencyTextView!!.setText(currency.symbol)
        } else {
            mCurrencyTextView!!.setText("?")
        }
    }

    override fun onTypeChanged(tag: String?, type: Contract.BudgetType?) {
        when (type!!) {
            Contract.BudgetType.INCOMES -> {
                mTypeEditText!!.setText(R.string.hint_incomes)
                mCategoryEditText!!.setVisibility(View.GONE)
                mFollowCheckBox!!.setChecked(false)
                mFollowCheckBox!!.setVisibility(View.GONE)
            }
            Contract.BudgetType.EXPENSES -> {
                mTypeEditText!!.setText(R.string.hint_expenses)
                mCategoryEditText!!.setVisibility(View.GONE)
                mFollowCheckBox!!.setVisibility(View.VISIBLE)
            }
            Contract.BudgetType.CATEGORY -> {
                mTypeEditText!!.setText(R.string.hint_category)
                mCategoryEditText!!.setVisibility(View.VISIBLE)
                mFollowCheckBox!!.setChecked(false)
                mFollowCheckBox!!.setVisibility(View.GONE)
            }
        }
        showAverageLimit()
    }

    override fun onCategoryListChanged(tag: String?, categories: Array<Category?>?) {
        if (categories != null && categories.size > 0) {
            val builder = StringBuilder()
            for (category in categories) {
                if (builder.length > 0) {
                    builder.append(", ")
                }
                builder.append(category!!.name)
            }
            mCategoryEditText!!.setText(builder.toString())
        } else {
            mCategoryEditText!!.setText(null)
        }
        showAverageLimit()
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        when (tag) {
            TAG_START_DATE_PICKER -> {
                if (date != null) {
                    DateFormatter.applyDate(mStartDateEditText, date)
                } else {
                    mStartDateEditText!!.setText(null)
                }
            }
            TAG_END_DATE_PICKER -> {
                if (date != null) {
                    DateFormatter.applyDate(mEndDateEditText, date)
                } else {
                    mEndDateEditText!!.setText(null)
                }
            }
        }
        if (mFollowCheckBox!!.isChecked) {
            showCategorySum()
        }
        showAverageLimit()
    }

    override fun onRecurrenceSettingChanged(tag: String?, recurrenceSetting: RecurrenceSetting?) {
        // what the schedule will be once it is saved, which is not always what the dialog just
        // handed back: a budget that is already anchored keeps the day it is anchored to
        mRecurrenceEditText!!.setText(scheduleToSave().getUserReadableString(this))
        if (mFollowCheckBox!!.isChecked) {
            showCategorySum()
        }
        showAverageLimit()
    }

    override fun onWalletListChanged(tag: String?, wallets: Array<Wallet?>?) {
        if (wallets != null && wallets.size > 0) {
            val builder = StringBuilder()
            for (i in 0 until wallets.size) {
                if (i != 0) {
                    builder.append(", ")
                }
                builder.append(wallets[i]!!.name)
            }
            mWalletsEditText!!.setText(builder)
            mMoneyPicker!!.setCurrency(wallets[0]!!.currency)
        } else {
            mWalletsEditText!!.setText(null)
            mMoneyPicker!!.setCurrency(null)
        }
        if (mFollowCheckBox!!.isChecked) {
            showCategorySum()
        }
        showAverageLimit()
    }
}
