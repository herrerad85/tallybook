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

package com.oriondev.moneywallet

import android.app.Application
import android.content.res.Configuration
import android.os.LocaleList
import android.util.Log

import com.oriondev.moneywallet.broadcast.AutoBackupBroadcastReceiver
import com.oriondev.moneywallet.broadcast.DailyBroadcastReceiver
import com.oriondev.moneywallet.broadcast.RecurrenceBroadcastReceiver
import com.oriondev.moneywallet.service.ExchangeRateUpdateJobService
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedItems
import com.oriondev.moneywallet.storage.database.SystemCategoryLocalizer
import com.oriondev.moneywallet.storage.preference.BackendManager
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.notification.NotificationContract
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.widget.WalletWidgetObserver
import com.oriondev.moneywallet.utils.CurrencyManager

import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Created by andrea on 17/01/18.
 */
class App : Application() {

    companion object {

        private const val TAG = "App"

        private const val RECENTLY_DELETED_DAYS = 90L

        private val sDeleteExecutor: Executor = Executors.newSingleThreadExecutor { Thread(it, "AppDelete") }
    }

    private var mLocales: LocaleList? = null

    override fun onCreate() {
        super.onCreate()
        mLocales = resources.configuration.locales
        PreferenceManager.initialize(this)
        PreferenceManager.chooseExchangeRateServiceOnce()
        BackendManager.initialize(this)
        ThemeEngine.initialize(this)
        CurrencyManager.initialize(this)
        NotificationContract.initializeNotificationChannels(this)
        // startup, not only onConfigurationChanged, for two reasons: every install made before
        // this existed needs one repair whether or not its language ever changes again, and a
        // system language changed while the process was dead delivers no configuration callback
        SystemCategoryLocalizer.relocalize(this)
        deleteFlaggedItems()
        // Registered here because a balance is moved by writes from all over the app, and this
        // is the one place every one of them has already started. It gets its own thread and
        // folds a burst of writes into one redraw, so an import does not pay for this per row.
        WalletWidgetObserver.register(this)
        initializeScheduledTimers()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // both sides come from getResources rather than from newConfig, since that is the
        // configuration the channel names resolve against
        val locales = resources.configuration.locales
        if (locales.equals(mLocales)) {
            return
        }
        NotificationContract.initializeNotificationChannels(this)
        SystemCategoryLocalizer.relocalize(this)
        mLocales = locales
    }

    private fun deleteFlaggedItems() {
        val resolver = contentResolver
        val deletedAt = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RECENTLY_DELETED_DAYS)
        sDeleteExecutor.execute {
            try {
                resolver.delete(DeletedItems.deletedUri(DataContentProvider.CONTENT_ALL), null,
                        arrayOf(deletedAt.toString()))
            } catch (t: Throwable) {
                Log.e(TAG, "unable to delete the items deleted more than $RECENTLY_DELETED_DAYS days ago", t)
            }
        }
    }

    private fun initializeScheduledTimers() {
        // The application may be killed by the OS when resources are needed or by the user for
        // every kind of reasons. When the application is killed all the scheduled operations are
        // canceled by the OS. This is the best place where all those things can be scheduled again.
        DailyBroadcastReceiver.scheduleDailyNotification(this)
        RecurrenceBroadcastReceiver.scheduleRecurrenceTask(this)
        AutoBackupBroadcastReceiver.ensureAutoBackupTaskScheduled(this)
        ExchangeRateUpdateJobService.ensureExchangeRateUpdateTaskScheduled(this)
    }
}
