/*
 * Copyright (c) 2026.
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


package com.oriondev.moneywallet.service

import android.content.Context

import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.service.currencyapi.CurrencyApiCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.service.openexchangerates.OpenExchangeRatesCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager

internal class ExchangeRateDownloadOperation {

    internal interface ProgressListener {

        fun onProgress(operation: String, percentage: Int)
    }

    companion object {

        @JvmStatic
        @Throws(Exception::class)
        internal fun download(context: Context, listener: ProgressListener?) {
            val service = PreferenceManager.getCurrentExchangeRateService()
            when (service) {
                PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE -> {
                    OpenExchangeRatesCurrencyRateDownloadIntentService.updateExchangeRates(context, listener)
                }
                PreferenceManager.SERVICE_CURRENCY_API -> {
                    CurrencyApiCurrencyRateDownloadIntentService.updateExchangeRates(context, listener)
                }
                else -> {
                    throw IllegalStateException("Unknown exchange rate service: " + service)
                }
            }
            PreferenceManager.setLastExchangeRateUpdateTimestamp(System.currentTimeMillis())
            TaskReporter(context).broadcast(LocalAction.ACTION_EXCHANGE_RATES_UPDATED)
        }

        internal fun storeExchangeRate(currency: CurrencyUnit, rate: Double, timestamp: Long) {
            CurrencyManager.getExchangeRateCache().setExchangeRate(currency.iso, rate, timestamp)
        }
    }
}
