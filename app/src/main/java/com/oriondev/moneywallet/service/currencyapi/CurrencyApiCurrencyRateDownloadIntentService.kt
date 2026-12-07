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


package com.oriondev.moneywallet.service.currencyapi

import android.content.Context
import android.util.Log

import androidx.annotation.VisibleForTesting

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.service.AbstractCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.service.ExchangeRateDownloadOperation
import com.oriondev.moneywallet.utils.CurrencyManager

import org.apache.commons.io.IOUtils
import org.json.JSONException
import org.json.JSONObject

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class CurrencyApiCurrencyRateDownloadIntentService : AbstractCurrencyRateDownloadIntentService {

    companion object {

        private const val TAG = "CurrencyApiCurrencyRateDownloadIntentService"

        private const val PRIMARY_URL = "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.min.json"
        private const val FALLBACK_URL = "https://latest.currency-api.pages.dev/v1/currencies/usd.min.json"

        @VisibleForTesting
        internal var urls = listOf(PRIMARY_URL, FALLBACK_URL)

        @Throws(Exception::class)
        internal fun updateExchangeRates(context: Context, listener: ExchangeRateDownloadOperation.ProgressListener?) {
            listener?.onProgress(context.getString(R.string.notification_title_download_exchange_rates), 0)
            val (response, rates) = downloadLatestExchangeRates(context)
            storeResponse(context, response, rates, listener)
        }

        @Throws(Exception::class)
        private fun downloadLatestExchangeRates(context: Context): Pair<JSONObject, Map<CurrencyUnit, Double>> {
            var failure: Exception? = null
            for (url in urls) {
                try {
                    return download(url)
                } catch (e: IOException) {
                    failure = IOException(context.getString(R.string.message_error_network_connection))
                } catch (e: JSONException) {
                    failure = JSONException(context.getString(R.string.message_error_invalid_response))
                }
            }
            throw failure!!
        }

        @Throws(IOException::class, JSONException::class)
        private fun download(url: String): Pair<JSONObject, Map<CurrencyUnit, Double>> {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.setReadTimeout(10000)
                connection.setConnectTimeout(15000)
                connection.setRequestMethod("GET")
                connection.setDoInput(true)
                connection.connect()
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw IOException(connection.getResponseMessage())
                }
                val response = connection.getInputStream().use { JSONObject(IOUtils.toString(it, "UTF-8")) }
                val rates = response.getJSONObject("usd")
                val values = LinkedHashMap<CurrencyUnit, Double>()
                for (currency in CurrencyManager.getCurrencies()) {
                    val iso = currency.iso?.lowercase(Locale.ROOT)
                    if (iso != null && rates.has(iso)) {
                        val rate = rates.optDouble(iso)
                        if (!rate.isFinite() || rate <= 0.0) {
                            Log.w(TAG, "Skipping the rate for '" + iso + "' from " + url + ": " + rates.opt(iso))
                            continue
                        }
                        values[currency] = rate
                    }
                }
                if (values.isEmpty()) {
                    throw JSONException("usd")
                }
                return Pair(response, values)
            } finally {
                connection.disconnect()
            }
        }

        @Throws(Exception::class)
        private fun storeResponse(context: Context, response: JSONObject, rates: Map<CurrencyUnit, Double>, listener: ExchangeRateDownloadOperation.ProgressListener?) {
            val timestamp = timestampOf(response)
            var progress = 35f
            val offset = (100f - progress) / rates.size
            for ((currency, rate) in rates) {
                progress += offset
                listener?.onProgress(context.getString(R.string.notification_content_caching_data), progress.toInt())
                ExchangeRateDownloadOperation.storeExchangeRate(currency, rate, timestamp)
            }
        }

        private fun timestampOf(response: JSONObject): Long {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            format.setTimeZone(TimeZone.getTimeZone("UTC"))
            format.setLenient(false)
            val millis = try {
                format.parse(response.optString("date"))?.time
            } catch (e: ParseException) {
                null
            }
            return (millis ?: System.currentTimeMillis()) / 1000
        }
    }

    constructor() : super("CurrencyApiCurrencyRateDownloadIntentService")
}
