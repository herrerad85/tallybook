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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Activity
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import android.view.View
import android.widget.EditText
import android.widget.ImageView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.ExchangeRate
import com.oriondev.moneywallet.service.AbstractCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager

/**
 * Created by andre on 19/03/2018.
 */
class CurrencyConverterDialog : DialogFragment() {

    companion object {

        private const val SS_CURRENCY_1 = "CurrencyConverterDialog::SavedState::Currency1"
        private const val SS_CURRENCY_2 = "CurrencyConverterDialog::SavedState::Currency2"
        private const val SS_RATE = "CurrencyConverterDialog::SavedState::Rate"

        @JvmStatic
        fun newInstance(): CurrencyConverterDialog {
            return CurrencyConverterDialog()
        }
    }

    private var mCallback: Callback? = null

    private var mCurrency1: CurrencyUnit? = null
    private var mCurrency2: CurrencyUnit? = null
    private var mExchangeRate: Double = 0.0

    private var mExchangeRateEditText: EditText? = null
    private var mRefreshButton: ImageView? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        val broadcastManager = LocalBroadcastManager.getInstance(context)
        val intentFilter = IntentFilter(LocalAction.ACTION_EXCHANGE_RATES_UPDATED)
        broadcastManager.registerReceiver(mExchangeRateUpdateBroadcastReceiver, intentFilter)
    }

    override fun onDetach() {
        val activity: Activity? = activity
        if (activity != null) {
            val broadcastManager = LocalBroadcastManager.getInstance(activity)
            broadcastManager.unregisterReceiver(mExchangeRateUpdateBroadcastReceiver)
        }
        super.onDetach()
    }

    private val mExchangeRateUpdateBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            if (LocalAction.ACTION_EXCHANGE_RATES_UPDATED == intent!!.action) {
                val exchangeRate: ExchangeRate? = CurrencyManager.getExchangeRate(mCurrency1, mCurrency2)
                if (exchangeRate != null) {
                    mExchangeRate = exchangeRate.getRate()
                    updateDisplay()
                    mRefreshButton!!.isClickable = true
                }
            }
        }

    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mCurrency1 = savedInstanceState.getParcelable(SS_CURRENCY_1)
            mCurrency2 = savedInstanceState.getParcelable(SS_CURRENCY_2)
            mExchangeRate = savedInstanceState.getDouble(SS_RATE)
        }
        val customView = ThemedDialog.inflateScrollableView(activity, R.layout.dialog_currency_exchange_rate)
        val dialog = ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.title_currency_exchange_rate)
                .setView(customView)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        try {
                            mExchangeRate = mExchangeRateEditText!!.text.toString().toDouble()
                        } catch (ignore: NumberFormatException) {}
                        if (mCallback != null) {
                            mCallback!!.onExchangeRateChanged(mExchangeRate)
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        mExchangeRateEditText = customView.findViewById(R.id.exchange_rate_edit_text)
        mRefreshButton = customView.findViewById(R.id.refresh_button)
        updateDisplay()
        mRefreshButton!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                val activity: Activity? = getActivity()
                val intent = AbstractCurrencyRateDownloadIntentService.buildIntent(activity)
                activity!!.startService(intent)
                // temporary disable the refresh button until the load is completed
                // to avoid launching multiple serial services
                mRefreshButton!!.isClickable = false
            }

        })
        return dialog
    }

    private fun updateDisplay() {
        mExchangeRateEditText!!.setText(mExchangeRate.toString())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(SS_CURRENCY_1, mCurrency1)
        outState.putParcelable(SS_CURRENCY_2, mCurrency2)
        outState.putDouble(SS_RATE, mExchangeRate)
    }

    fun setCallback(callback: Callback?) {
        mCallback = callback
    }

    fun showPicker(fragmentManager: FragmentManager, tag: String?, currency1: CurrencyUnit?, currency2: CurrencyUnit?, exchangeRate: Double) {
        mCurrency1 = currency1
        mCurrency2 = currency2
        mExchangeRate = exchangeRate
        show(fragmentManager, tag)
    }

    interface Callback {

        fun onExchangeRateChanged(exchangeRate: Double)
    }
}
