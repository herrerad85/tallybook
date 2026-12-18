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
import android.os.Bundle
import android.text.TextUtils
import androidx.annotation.StringRes
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.picker.CurrencyPicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.TreeSet

/**
 * This class is buildMaterialDialog on top of {@link NewEditItemActivity} and let the user to create a new wallet
 * or edit an existing one inside the database storage through the use of the {@link DataContentProvider}.
 * The activity uses the following pickers to retrieve information from the user:
 * - {@link IconPicker} to create or select an icon for the wallet.
 * - {@link CurrencyPicker} to select the currency of the wallet.
 * - {@link MoneyPicker} to insert the starting amount of money for the wallet.
 */
class NewEditWalletActivity : NewEditItemActivity(), IconPicker.Controller, CurrencyPicker.Controller, MoneyPicker.Controller {

    companion object {

        private const val TAG_ICON_PICKER = "NewEditWalletActivity::Tag::IconPicker"
        private const val TAG_CURRENCY_PICKER = "NewEditWalletActivity::Tag::CurrencyPicker"
        private const val TAG_MONEY_PICKER = "NewEditWalletActivity::Tag::MoneyPicker"

        /**
         * @return the offered name that differs from the typed one only by case, or the typed one.
         *         Somebody typing "savings" for a wallet that already sits beside "Savings" means the
         *         group they can see, and the drawer draws those two names as two headings.
         */
        private fun matching(names: List<String>, typed: String): String {
            for (name in names) {
                if (name.equals(typed, ignoreCase = true)) {
                    return name
                }
            }
            return typed
        }
    }

    private var mIconView: ImageView? = null
    private var mNameEditText: MaterialEditText? = null
    private var mCurrencyEditText: MaterialEditText? = null
    private var mStartMoneyEditText: MaterialEditText? = null
    private var mGroupEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null
    private var mNotExcludeTotalCheckBox: CheckBox? = null

    private var mIconPicker: IconPicker? = null
    private var mCurrencyPicker: CurrencyPicker? = null
    private var mMoneyPicker: MoneyPicker? = null

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        mMoneyFormatter.setHideAmountsEnabled(false)
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_icon_name_item, parent, true)
        mIconView = view.findViewById(R.id.icon_image_view)
        mNameEditText = view.findViewById(R.id.name_edit_text)
        mNameEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_name_not_valid))
        // attach a listener to the views
        mIconView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mIconPicker!!.showPicker()
            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_wallet, parent, true)
        mCurrencyEditText = view.findViewById(R.id.currency_edit_text)
        mStartMoneyEditText = view.findViewById(R.id.start_money_edit_text)
        mGroupEditText = view.findViewById(R.id.group_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        mNotExcludeTotalCheckBox = view.findViewById(R.id.not_exclude_total_check_box)
        mCurrencyEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_currency_not_valid)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mCurrencyPicker!!.getCurrentCurrency() != null
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        // disable edit text capabilities when not needed
        mCurrencyEditText!!.setTextViewMode(true)
        mStartMoneyEditText!!.setTextViewMode(true)
        mGroupEditText!!.setTextViewMode(true)
        mGroupEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                showGroupPicker()
            }

        })
        // attach a click listener to the picker views
        mCurrencyEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mCurrencyPicker!!.showPicker()
            }

        })
        mStartMoneyEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mMoneyPicker!!.showPicker()
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        // initialize or load all item parameters
        val name: String? = null
        var icon: Icon? = null
        var currencyUnit: CurrencyUnit? = CurrencyManager.getDefaultCurrency()
        var startMoney = 0L
        val countInTotal = true
        // load item state
        if (savedInstanceState == null && getMode() == Mode.EDIT_ITEM) {
            // retrieve the item from the content provider
            var loadComplete = false
            val projection = arrayOf(
                    Contract.Wallet.NAME,
                    Contract.Wallet.ICON,
                    Contract.Wallet.CURRENCY,
                    Contract.Wallet.START_MONEY,
                    Contract.Wallet.COUNT_IN_TOTAL,
                    Contract.Wallet.NOTE,
                    Contract.Wallet.GROUP
            )
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, getItemId())
            val cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                if (cursor.moveToFirst()) {
                    mNameEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Wallet.NAME)))
                    icon = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Wallet.ICON)))
                    currencyUnit = CurrencyManager.getCurrency(cursor.getString(cursor.getColumnIndex(Contract.Wallet.CURRENCY)))
                    startMoney = cursor.getLong(cursor.getColumnIndex(Contract.Wallet.START_MONEY))
                    mNotExcludeTotalCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Wallet.COUNT_IN_TOTAL)) == 1)
                    mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Wallet.NOTE)))
                    mGroupEditText!!.setText(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.GROUP)))
                    loadComplete = true
                }
                cursor.close()
            }
            if (!loadComplete) {
                // the id has not been found in the content provider, this can be a bug inside the
                // application logic or an attempt from another component to let the user modify
                // a wallet that not exists or has been deleted. Simply log it and close the activity.
                // TODO log this as 'probably runtime bug'
                setResult(Activity.RESULT_CANCELED)
                finish()
                return
            }
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mIconPicker = IconPicker.createPicker(fragmentManager, TAG_ICON_PICKER, icon)
        mCurrencyPicker = CurrencyPicker.createPicker(fragmentManager, TAG_CURRENCY_PICKER, currencyUnit)
        // A wallet is the one place a negative belongs: a credit card or an overdrawn account
        // starts below zero, and the balance is drawn with its sign.
        mMoneyPicker = MoneyPicker.createPicker(fragmentManager, TAG_MONEY_PICKER, currencyUnit, startMoney, true)
        // configure pickers
        mIconPicker!!.listenOn(mNameEditText)
    }

    @StringRes
    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_wallet
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_wallet
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        val currency = mCurrencyPicker!!.getCurrentCurrency()
        return arrayOf(
                mNameEditText!!.getTextAsString(),
                mIconPicker!!.getCurrentIconWithoutLetters().toString(),
                if (currency != null) currency.iso else null,
                mMoneyPicker!!.getCurrentMoney().toString(),
                mGroupEditText!!.getTextAsString(),
                mNoteEditText!!.getTextAsString(),
                mNotExcludeTotalCheckBox!!.isChecked.toString()
        )
    }

    /**
     * Offers the group names already in use, plus an entry that puts the wallet in no group and
     * one that asks for a new name. A name is typed once, on the wallet that first uses it, and
     * every later wallet picks it from this list.
     */
    private fun showGroupPicker() {
        val current = mGroupEditText!!.getTextAsString()
        val stored = getGroupNamesInUse()
        val offered: MutableSet<String> = TreeSet(MainActivity.GROUP_NAME_ORDER)
        offered.addAll(stored)
        if (!TextUtils.isEmpty(current)) {
            // a name typed a moment ago, or this wallet's own when no other wallet shares it,
            // sits on no other wallet, and the picker still has to be able to show it as the one
            // that is set
            offered.add(current)
        }
        val names: List<String> = ArrayList(offered)
        val items = arrayOfNulls<String>(names.size + 2)
        items[0] = getString(R.string.wallet_group_none)
        for (i in 0 until names.size) {
            items[i + 1] = names[i]
        }
        items[items.size - 1] = getString(R.string.action_new_wallet_group)
        val checked = if (TextUtils.isEmpty(current)) 0 else names.indexOf(current) + 1
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.hint_wallet_group)
                .setSingleChoiceItems(items, checked) { dialog, which ->
                    dialog.dismiss()
                    if (which == items.size - 1) {
                        showNewGroupDialog(stored)
                    } else {
                        mGroupEditText!!.setText(if (which == 0) null else items[which])
                    }
                }
                .show()
    }

    private fun showNewGroupDialog(names: List<String>) {
        val inputView = LayoutInflater.from(this).inflate(R.layout.dialog_input, null)
        val inputEditText = inputView.findViewById<EditText>(R.id.dialog_input_edit_text)
        inputEditText.setHint(R.string.hint_wallet_group)
        val dialog = ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.action_new_wallet_group)
                .setView(inputView)
                .setPositiveButton(android.R.string.ok) { dialogInterface, which ->
                    val name = inputEditText.text.toString().trim { it <= ' ' }
                    // OK stays live on a field holding only spaces, and creating a group is never
                    // a way to leave one, so a name that trims away leaves the field alone
                    if (!TextUtils.isEmpty(name)) {
                        mGroupEditText!!.setText(matching(names, name))
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        ThemedDialog.showWithInput(dialog, inputEditText, false)
    }

    /**
     * @return every group name a wallet other than this one currently carries, without repeats
     *         and in the order the drawer lists them. A new wallet's id is -1, which no row has.
     */
    private fun getGroupNamesInUse(): List<String> {
        val names: MutableSet<String> = TreeSet(MainActivity.GROUP_NAME_ORDER)
        val projection = arrayOf(Contract.Wallet.GROUP)
        val cursor = contentResolver.query(DataContentProvider.CONTENT_WALLETS,
                projection, Contract.Wallet.ID + " != ?",
                arrayOf(getItemId().toString()), null)
        if (cursor != null) {
            try {
                val index = cursor.getColumnIndexOrThrow(Contract.Wallet.GROUP)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(index)
                    if (!TextUtils.isEmpty(name)) {
                        names.add(name)
                    }
                }
            } finally {
                cursor.close()
            }
        }
        return ArrayList(names)
    }

    /**
     * This method checks if everything has been correctly provided by the user.
     * It is responsible to show error messages if something is wrong or missing.
     * @return true if everything is ok, false otherwise.
     */
    private fun validate(): Boolean {
        return mNameEditText!!.validate() && mCurrencyEditText!!.validate()
    }

    /**
     * This method is called by the superclass whenever the user clicks on the toolbar icon to save
     * the changes to the current wallet.
     * @param mode current mode of the activity.
     */
    override fun onSaveChanges(mode: Mode?) {
        if (validate()) {
            val contentValues = ContentValues()
            contentValues.put(Contract.Wallet.NAME, mNameEditText!!.getTextAsString())
            contentValues.put(Contract.Wallet.ICON, mIconPicker!!.getCurrentIcon()!!.toString())
            contentValues.put(Contract.Wallet.CURRENCY, mCurrencyPicker!!.getCurrentCurrency()!!.iso)
            contentValues.put(Contract.Wallet.START_MONEY, mMoneyPicker!!.getCurrentMoney())
            contentValues.put(Contract.Wallet.COUNT_IN_TOTAL, mNotExcludeTotalCheckBox!!.isChecked)
            contentValues.put(Contract.Wallet.NOTE, mNoteEditText!!.getTextAsString())
            val group = mGroupEditText!!.getTextAsString()
            contentValues.put(Contract.Wallet.GROUP, if (TextUtils.isEmpty(group)) null else group)
            val contentResolver = contentResolver
            try {
                when (mode!!) {
                    Mode.NEW_ITEM -> {
                        contentResolver.insert(DataContentProvider.CONTENT_WALLETS, contentValues)
                    }
                    Mode.EDIT_ITEM -> {
                        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, getItemId())
                        contentResolver.update(uri, contentValues, null, null)
                    }
                }
            } catch (e: SQLiteDataException) {
                if (e.errorCode != Contract.ErrorCode.WALLETS_NOT_CONSISTENT
                        && e.errorCode != Contract.ErrorCode.SAVING_IN_OTHER_WALLET) {
                    throw e
                }
                ThemedDialog.buildMaterialDialog(this)
                        .setTitle(R.string.title_error)
                        .setMessage(if (e.errorCode == Contract.ErrorCode.SAVING_IN_OTHER_WALLET)
                                R.string.error_wallet_currency_has_split_saving
                        else
                                R.string.error_wallet_currency_has_split_repayment)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                return
            }
            setResult(RESULT_OK)
            finish()
        }
    }

    /**
     * This method is called whenever the {@link #mIconPicker} detects a change of the
     * selected icon. It is automatically triggered when the picker is firstly
     * created or restored from a fragment recreation.
     * @param tag of the picker that called this method.
     * @param icon current icon set for this picker.
     */
    override fun onIconChanged(tag: String?, icon: Icon?) {
        IconLoader.loadInto(icon, mIconView)
    }

    /**
     * This method is called whenever the {@link #mCurrencyPicker} detects a change of the
     * selected currency. It is automatically triggered when the picker is firstly
     * created or restored from a fragment recreation.
     * @param tag of the picker that called this method.
     * @param currency current currency set for this picker.
     */
    override fun onCurrencyChanged(tag: String?, currency: CurrencyUnit?) {
        if (currency != null) {
            mCurrencyEditText!!.setText(currency.name)
        } else {
            mCurrencyEditText!!.setText(null)
        }
        mMoneyPicker!!.setCurrency(currency)
    }

    /**
     * This method is called whenever the {@link #mMoneyPicker} detects a change of the
     * currency or the current money. It is automatically triggered when the picker is firstly
     * created or restored from a fragment recreation.
     * @param tag of the picker that called this method.
     * @param currency current currency set for this picker.
     * @param money current money selected for this picker.
     */
    override fun onMoneyChanged(tag: String?, currency: CurrencyUnit?, money: Long) {
        mMoneyFormatter.applyNotTinted(mStartMoneyEditText, currency, money)
    }
}
