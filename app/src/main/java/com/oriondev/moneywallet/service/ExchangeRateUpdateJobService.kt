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

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ExchangeRateUpdateJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        val context = applicationContext
        if (!sUpdateInProgress.compareAndSet(false, true)) {
            Log.d(TAG, "Exchange rate update already in progress, skipping this run")
            return false
        }
        Thread(object : Runnable {

            override fun run() {
                var retry = false
                try {
                    retry = runUpdate(context)
                } catch (throwable: Throwable) {
                    Log.e(TAG, "Exchange rate update failed", throwable)
                } finally {
                    sUpdateInProgress.set(false)
                    jobFinished(params, retry)
                }
            }

        }, "exchange-rate-update").start()
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        return true
    }

    companion object {

        private const val TAG = "ExchangeRateUpdate"
        private const val JOB_ID = 3566
        private val INTERVAL_MILLIS = TimeUnit.HOURS.toMillis(24)
        private val MINIMUM_AGE_MILLIS = TimeUnit.HOURS.toMillis(12)
        private val BACKOFF_MILLIS = TimeUnit.MINUTES.toMillis(30)

        private val sUpdateInProgress = AtomicBoolean(false)

        @JvmStatic
        fun scheduleExchangeRateUpdateTask(context: Context) {
            scheduleExchangeRateUpdateTask(context, true)
        }

        /**
         * For callers that only want a job to exist, not to move one that already does.
         */
        @JvmStatic
        fun ensureExchangeRateUpdateTaskScheduled(context: Context) {
            scheduleExchangeRateUpdateTask(context, false)
        }

        private fun scheduleExchangeRateUpdateTask(context: Context, replaceExisting: Boolean) {
            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler?
            if (jobScheduler == null) {
                return
            }
            if (!PreferenceManager.isExchangeRateDailyUpdateEnabled()) {
                jobScheduler.cancel(JOB_ID)
                return
            }
            if (!replaceExisting && jobScheduler.getPendingJob(JOB_ID) != null) {
                return
            }
            val builder = JobInfo.Builder(JOB_ID, ComponentName(context, ExchangeRateUpdateJobService::class.java))
                    .setPeriodic(INTERVAL_MILLIS)
                    .setPersisted(true)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setBackoffCriteria(BACKOFF_MILLIS, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setRequiresBatteryNotLow(true)
            }
            jobScheduler.schedule(builder.build())
        }

        /**
         * Downloads the rates when the switch is on, the wallets and the main currency hold more
         * than one currency and the last update is at least 12 hours old. Runs on the calling
         * thread and returns whether the job should be retried, which is only after a failed
         * download.
         */
        @JvmStatic
        fun runUpdate(context: Context): Boolean {
            if (!PreferenceManager.isExchangeRateDailyUpdateEnabled()) {
                return false
            }
            if (countCurrenciesInUse(context) < 2) {
                return false
            }
            if (System.currentTimeMillis() - PreferenceManager.getLastExchangeRateUpdateTimestamp() < MINIMUM_AGE_MILLIS) {
                return false
            }
            try {
                ExchangeRateDownloadOperation.download(context, null)
            } catch (e: Exception) {
                Log.w(TAG, "Exchange rate update failed: " + e.message)
                return true
            }
            return false
        }

        private fun countCurrenciesInUse(context: Context): Int {
            val currencies = HashSet<String?>()
            context.contentResolver.query(DataContentProvider.CONTENT_WALLETS, arrayOf(Contract.Wallet.CURRENCY), null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    currencies.add(cursor.getString(0))
                }
            }
            val mainCurrency = PreferenceManager.getMainCurrency()
            if (CurrencyManager.getCurrency(mainCurrency) != null) {
                currencies.add(mainCurrency)
            }
            return currencies.size
        }
    }
}
