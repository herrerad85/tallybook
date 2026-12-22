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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.annotation.MenuRes
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView

import com.bumptech.glide.Glide
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.MoneyScale
import com.oriondev.moneywallet.picker.CurrencyPicker
import com.oriondev.moneywallet.service.AbstractCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter
import com.oriondev.moneywallet.utils.SystemBars

import java.math.BigDecimal

/**
 * Created by andre on 23/03/2018.
 */
class CurrencyConverterActivity : SinglePanelActivity(), View.OnClickListener, CurrencyPicker.Controller {

    companion object {

        private const val TAG_CURRENCY_FROM_PICKER = "CurrencyConverterActivity::Tag::CurrencyFrom"
        private const val TAG_CURRENCY_TO_PICKER = "CurrencyConverterActivity::Tag::CurrencyTo"
        private const val SS_MONEY = "CurrencyConverterActivity::SavedState::money"

        private const val EUR = "EUR"
        private const val USD = "USD"
    }

    private var mImageCurrencyFrom: ImageView? = null
    private var mImageCurrencyTo: ImageView? = null
    private var mTextCurrencyFrom: TextView? = null
    private var mTextCurrencyTo: TextView? = null
    private var mTextMoneyFrom: TextView? = null
    private var mTextMoneyTo: TextView? = null

    private var mCurrencyFromPicker: CurrencyPicker? = null
    private var mCurrencyToPicker: CurrencyPicker? = null

    private var mMoneyFormatter: MoneyFormatter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intentFilter = IntentFilter(LocalAction.ACTION_EXCHANGE_RATES_UPDATED)
        LocalBroadcastManager.getInstance(this).registerReceiver(mBroadcastReceiver, intentFilter)
        mMoneyFormatter = MoneyFormatter.getInstance()
        mMoneyFormatter!!.setShowSymbolEnabled(false)
        mMoneyFormatter!!.setHideAmountsEnabled(false)
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_currency_converter
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.refresh_rate) {
            startService(AbstractCurrencyRateDownloadIntentService.buildIntent(this))
        }
        return false
    }

    /**
     * The keypad fills the bottom of this screen and carries the primary background, so that is what is
     * behind the navigation bar here, not the list background the base class assumes.
     */
    override fun getColorBehindNavigationBar(theme: ITheme): Int {
        return theme.colorPrimaryBackground
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_currency_converter, parent, true)
        // The bottom row of keys reaches the bottom of the window and cannot be scrolled out of the
        // way of the navigation bar. It carries the primary color, so the color keeps running under
        // the bar and only the keys move up.
        SystemBars.pad(view.findViewById(R.id.currency_converter_panel),
                false, resources.getBoolean(R.bool.panel_fills_window), false)
        SystemBars.pad(view.findViewById(R.id.keypad_last_row), false, false, true)
        mImageCurrencyFrom = view.findViewById(R.id.image_currency_from)
        mImageCurrencyTo = view.findViewById(R.id.image_currency_to)
        mTextCurrencyFrom = view.findViewById(R.id.text_currency_from)
        mTextCurrencyTo = view.findViewById(R.id.text_currency_to)
        mTextMoneyFrom = view.findViewById(R.id.money_currency_from)
        mTextMoneyTo = view.findViewById(R.id.money_currency_to)
        findViewById<View>(R.id.floating_action_button).setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                val temp = mCurrencyFromPicker!!.getCurrentCurrency()
                mCurrencyFromPicker!!.setCurrency(mCurrencyToPicker!!.getCurrentCurrency())
                mCurrencyToPicker!!.setCurrency(temp)
                makeConversion(mTextMoneyFrom!!.text.toString())
            }

        })
        findViewById<View>(R.id.keyboard_button_0).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_1).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_2).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_3).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_4).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_5).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_6).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_7).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_8).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_9).setOnClickListener(this)
        findViewById<View>(R.id.keyboard_button_point).setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                val decimalSeparator = "."
                var currentText = mTextMoneyFrom!!.text.toString()
                if (!TextUtils.isEmpty(currentText) && !currentText.contains(decimalSeparator)) {
                    currentText = currentText + decimalSeparator
                    mTextMoneyFrom!!.text = currentText
                }
            }

        })
        findViewById<View>(R.id.keyboard_button_cancel).setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                var currentText = mTextMoneyFrom!!.text.toString()
                if (currentText.length > 1) {
                    currentText = currentText.substring(0, currentText.length - 1)
                } else {
                    currentText = "0"
                }
                mTextMoneyFrom!!.text = currentText
                makeConversion(currentText)
            }

        })
        findViewById<View>(R.id.keyboard_button_cancel).setOnLongClickListener(object : View.OnLongClickListener {

            override fun onLongClick(view: View): Boolean {
                mTextMoneyFrom!!.text = "0"
                makeConversion("0")
                return false
            }

        })
        findViewById<View>(R.id.currency_from).setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mCurrencyFromPicker!!.showPicker()
            }

        })
        findViewById<View>(R.id.currency_to).setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mCurrencyToPicker!!.showPicker()
            }

        })
        val currency1 = getCurrency(true)
        val currency2 = getCurrency(false)
        val fragmentManager = supportFragmentManager
        mCurrencyFromPicker = CurrencyPicker.createPicker(fragmentManager, TAG_CURRENCY_FROM_PICKER, currency1)
        mCurrencyToPicker = CurrencyPicker.createPicker(fragmentManager, TAG_CURRENCY_TO_PICKER, currency2)
        mTextMoneyFrom!!.text = if (savedInstanceState != null) savedInstanceState.getString(SS_MONEY) else "0"
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SS_MONEY, mTextMoneyFrom!!.text.toString())
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(mBroadcastReceiver)
    }

    private fun getCurrency(primary: Boolean): CurrencyUnit? {
        val currencyUnit: CurrencyUnit?
        if (primary) {
            currencyUnit = CurrencyManager.getCurrency(PreferenceManager.getCurrencyConverterLastCurrency1())
        } else {
            currencyUnit = CurrencyManager.getCurrency(PreferenceManager.getCurrencyConverterLastCurrency2())
        }
        if (currencyUnit == null) {
            // if no default currency is found, return the system default currency
            return getDefaultCurrencyUnit(primary)
        }
        return currencyUnit
    }

    private fun getDefaultCurrencyUnit(primary: Boolean): CurrencyUnit? {
        val currencyUnit = CurrencyManager.getDefaultCurrency()
        if (!primary) {
            return if (currencyUnit != null && EUR == currencyUnit.iso)
                    CurrencyManager.getCurrency(USD) else CurrencyManager.getCurrency(EUR)
        }
        return currencyUnit
    }

    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_currency_converter
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    private fun makeConversion(text: String) {
        val exchangeRate = CurrencyManager.getExchangeRate(
                mCurrencyFromPicker!!.getCurrentCurrency(),
                mCurrencyToPicker!!.getCurrentCurrency()
        )
        if (exchangeRate != null) {
            val currencyUnit = mCurrencyToPicker!!.getCurrentCurrency()
            val money = MoneyScale.toMinorUnits(
                    BigDecimal(text).multiply(BigDecimal.valueOf(exchangeRate.getRate())),
                    currencyUnit!!.decimals)
            mTextMoneyTo!!.text = mMoneyFormatter!!.getNotTintedString(currencyUnit, money, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN)
        } else {
            mTextMoneyTo!!.setText(R.string.hint_unknown)
        }
    }

    override fun onClick(view: View) {
        var currentText = mTextMoneyFrom!!.text.toString()
        val button = (view as Button).text.toString()
        if (currentText == "0") {
            currentText = button
        } else {
            currentText = currentText + button
        }
        try {
            makeConversion(currentText)
            mTextMoneyFrom!!.text = currentText
        } catch (e: NumberFormatException) {
            e.printStackTrace()
        }
    }

    override fun onCurrencyChanged(tag: String?, currency: CurrencyUnit?) {
        if (currency == null) {
            // nothing is selected, which CurrencyPicker allows and this screen did not
            if (TAG_CURRENCY_FROM_PICKER == tag) {
                clearCurrencyRow(mImageCurrencyFrom, mTextCurrencyFrom)
            } else if (TAG_CURRENCY_TO_PICKER == tag) {
                clearCurrencyRow(mImageCurrencyTo, mTextCurrencyTo)
            }
            // either side missing makes the result unconvertible, so say so for both
            mTextMoneyTo!!.setText(R.string.hint_unknown)
            // the last used preference is deliberately left pointing at the last real choice,
            // so reopening the screen offers that rather than nothing
            return
        }
        when (tag) {
            TAG_CURRENCY_FROM_PICKER -> {
                loadCurrencyFlag(mImageCurrencyFrom, currency.iso)
                mTextCurrencyFrom!!.text = currency.iso
                PreferenceManager.setCurrencyConverterLastCurrency1(currency.iso)
            }
            TAG_CURRENCY_TO_PICKER -> {
                loadCurrencyFlag(mImageCurrencyTo, currency.iso)
                mTextCurrencyTo!!.text = currency.iso
                PreferenceManager.setCurrencyConverterLastCurrency2(currency.iso)
            }
        }
        if (mCurrencyFromPicker!!.isSelected() && mCurrencyToPicker!!.isSelected()) {
            makeConversion(mTextMoneyFrom!!.text.toString())
        }
    }

    /**
     * Empty one of the two currency rows. Both calls are needed: clear cancels a flag load that
     * has not landed yet, and only loadCurrencyFlag's Glide branch tags a request for it to find,
     * while the branch for a currency with no flag drawable leaves the drawable set by hand.
     */
    private fun clearCurrencyRow(imageView: ImageView?, textView: TextView?) {
        Glide.with(this).clear(imageView!!)
        imageView.setImageDrawable(null)
        textView!!.setText(null)
    }

    private fun loadCurrencyFlag(imageView: ImageView?, iso: String?) {
        val flag = CurrencyUnit.getCurrencyFlag(this, iso)
        if (flag > 0) {
            imageView!!.setImageDrawable(null)
            Glide.with(this)
                    .load(flag)
                    .into(imageView)
        } else {
            // into() cancels a pending load for us on the branch above, this branch has to ask
            Glide.with(this).clear(imageView!!)
            imageView.setImageDrawable(CurrencyUnit.getCurrencyDrawable(iso))
        }
    }

    private val mBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            if (mCurrencyFromPicker!!.isSelected() && mCurrencyToPicker!!.isSelected()) {
                makeConversion(mTextMoneyFrom!!.text.toString())
            }
        }

    }
}
