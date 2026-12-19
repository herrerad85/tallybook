package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentValues
import android.content.DialogInterface
import android.net.Uri
import android.os.Bundle
import androidx.annotation.CallSuper
import androidx.annotation.MenuRes
import android.text.InputFilter
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.MoneyScale
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.ui.activity.base.SinglePanelScrollActivity
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager

/**
 * Created by andrea on 05/01/19.
 */
class NewEditCurrencyActivity : SinglePanelScrollActivity() {

    companion object {

        const val MODE = "NewEditCurrencyActivity::Mode"
        const val ISO = "NewEditCurrencyActivity::Iso"
    }

    enum class Mode {

        /**
         * This mode indicates that a new item must be created.
         */
        NEW_ITEM,

        /**
         *  When the mode is EDIT_ITEM, the caller MUST set a valid item id or a RuntimeException
         *  is thrown.
         */
        EDIT_ITEM
    }

    private var mMode: Mode? = null
    private var mIso: String? = null

    private var mNameEditText: MaterialEditText? = null
    private var mISOEditText: MaterialEditText? = null
    private var mSymbolEditText: MaterialEditText? = null
    private var mDecimalsEditText: MaterialEditText? = null

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_name_item, parent, true)
        mNameEditText = view.findViewById(R.id.name_edit_text)
        // add validator
        mNameEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_name_not_valid))
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_currency, parent, true)
        mISOEditText = view.findViewById(R.id.iso_edit_text)
        mSymbolEditText = view.findViewById(R.id.symbol_edit_text)
        mDecimalsEditText = view.findViewById(R.id.decimal_number_edit_text)
        // add validators
        mISOEditText!!.filters = arrayOf<InputFilter>(InputFilter.AllCaps())
        mISOEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_iso_not_valid)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return charSequence.length == 3
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mDecimalsEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_decimals_not_valid)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                try {
                    val decimals = Integer.parseInt(charSequence.toString())
                    return decimals >= 0 && decimals <= 8
                } catch (ignore: NumberFormatException) {}
                return false
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
    }

    @CallSuper
    override fun onViewCreated(savedInstanceState: Bundle?) {
        val intent = intent
        if (intent != null) {
            mMode = intent.getSerializableExtra(MODE) as Mode?
            if (mMode != null) {
                if (mMode == Mode.EDIT_ITEM) {
                    mIso = intent.getStringExtra(ISO)
                    if (TextUtils.isEmpty(mIso)) {
                        throw RuntimeException("Trying to edit a currency with an invalid iso")
                    }
                } else if (mMode == Mode.NEW_ITEM) {
                    mIso = null
                }
            } else {
                mMode = Mode.NEW_ITEM
                mIso = null
            }
        }
        if (savedInstanceState == null && mMode == Mode.EDIT_ITEM) {
            // always load data from the database, the currency manager can be not up-to-date
            val uri = Uri.withAppendedPath(DataContentProvider.CONTENT_CURRENCIES, mIso)
            val projections = arrayOf(
                    Contract.Currency.NAME,
                    Contract.Currency.ISO,
                    Contract.Currency.SYMBOL,
                    Contract.Currency.DECIMALS
            )
            val cursor = contentResolver.query(uri, projections, null, null, null)
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    mNameEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Currency.NAME)))
                    mISOEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Currency.ISO)))
                    mSymbolEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Currency.SYMBOL)))
                    mDecimalsEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Currency.DECIMALS)))
                }
                cursor.close()
            }
        }
        // disable the iso fields in editing mode
        if (mMode == Mode.EDIT_ITEM) {
            mISOEditText!!.setTextViewMode(true)
        }
    }

    override fun getActivityTitleRes(): Int {
        when (mMode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_currency
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_currency
            else ->
                return -1
        }
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_new_edit_delete_item
    }

    override fun onMenuCreated(menu: Menu) {
        if (mMode == Mode.NEW_ITEM) {
            menu.findItem(R.id.action_delete_item).isVisible = false
        }
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_save_changes) {
            onSaveChanges()
        } else if (itemId == R.id.action_delete_item) {
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_warning)
                    .setMessage(R.string.message_delete_currency)
                    .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                        override fun onClick(dialog: DialogInterface?, which: Int) {
                            onDelete()
                        }

                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
        }
        return false
    }

    private fun validate(): Boolean {
        return mNameEditText!!.validate() && mISOEditText!!.validate() && mDecimalsEditText!!.validate()
    }

    private fun onSaveChanges() {
        if (validate()) {
            val decimalCount = Integer.parseInt(mDecimalsEditText!!.getTextAsString())
            val contentResolver = contentResolver
            val contentValues = ContentValues()
            contentValues.put(Contract.Currency.NAME, mNameEditText!!.getTextAsString().trim { it <= ' ' })
            contentValues.put(Contract.Currency.SYMBOL, if (TextUtils.isEmpty(mSymbolEditText!!.getTextAsString().trim { it <= ' ' })) null else mSymbolEditText!!.getTextAsString().trim { it <= ' ' })
            contentValues.put(Contract.Currency.DECIMALS, decimalCount)
            when (mMode!!) {
                Mode.NEW_ITEM -> {
                    contentValues.put(Contract.Currency.ISO, mISOEditText!!.getTextAsString().trim { it <= ' ' })
                    contentResolver.insert(DataContentProvider.CONTENT_CURRENCIES, contentValues)
                    CurrencyManager.invalidateCache(this)
                }
                Mode.EDIT_ITEM -> {
                    // check if the database should be normalized when updating the currency
                    val currencyUnit: CurrencyUnit? = CurrencyManager.getCurrency(mIso)
                    if (currencyUnit != null) {
                        val uri = Uri.withAppendedPath(DataContentProvider.CONTENT_CURRENCIES, mIso)
                        if (currencyUnit.decimals != decimalCount) {
                            val builder = ThemedDialog.buildMaterialDialog(this)
                                    .setTitle(R.string.title_warning)
                                    .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                                        override fun onClick(dialog: DialogInterface?, which: Int) {
                                            contentValues.put(Contract.Currency.FIX_MONEY_DECIMALS, true)
                                            contentResolver.update(uri, contentValues, null, null)
                                            CurrencyManager.invalidateCache(this@NewEditCurrencyActivity)
                                            setResult(Activity.RESULT_OK)
                                            finish()
                                        }

                                    })
                                    .setNegativeButton(android.R.string.cancel, null)
                                    .setNeutralButton(R.string.action_skip, object : DialogInterface.OnClickListener {

                                        override fun onClick(dialog: DialogInterface?, which: Int) {
                                            contentValues.put(Contract.Currency.FIX_MONEY_DECIMALS, false)
                                            contentResolver.update(uri, contentValues, null, null)
                                            CurrencyManager.invalidateCache(this@NewEditCurrencyActivity)
                                            setResult(Activity.RESULT_OK)
                                            finish()
                                        }

                                    })
                            if (currencyUnit.decimals < decimalCount) {
                                // in this case we have to multiply the current values
                                val exponent = decimalCount - currencyUnit.decimals
                                val multiplier = MoneyScale.rescale(1L, exponent).toInt()
                                builder.setMessage(getString(R.string.message_multiply_currency_decimals, multiplier))
                            } else {
                                // in this case we have to divide the current values
                                val exponent = currencyUnit.decimals - decimalCount
                                val divider = MoneyScale.rescale(1L, exponent).toInt()
                                builder.setMessage(getString(R.string.message_divide_currency_decimals, divider))
                            }
                            builder.show()
                            return
                        } else {
                            // no normalization is needed, directly update the database
                            contentResolver.update(uri, contentValues, null, null)
                            CurrencyManager.invalidateCache(this)
                        }
                    }
                }
            }
            setResult(Activity.RESULT_OK)
            finish()
        }
    }

    private fun onDelete() {
        if (mMode == Mode.EDIT_ITEM) {
            val uri = Uri.withAppendedPath(DataContentProvider.CONTENT_CURRENCIES, mIso)
            val contentResolver = contentResolver
            try {
                contentResolver.delete(uri, null, null)
                CurrencyManager.invalidateCache(this)
                setResult(Activity.RESULT_OK)
                finish()
            } catch (e: SQLiteDataException) {
                if (e.errorCode == Contract.ErrorCode.CURRENCY_IN_USE) {
                    ThemedDialog.buildMaterialDialog(this)
                            .setTitle(R.string.title_error)
                            .setMessage(R.string.message_error_delete_currency)
                            .setPositiveButton(android.R.string.ok, null)
                            .show()
                }
            }
        }
    }
}
