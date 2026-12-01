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

package com.oriondev.moneywallet.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Looper
import android.widget.TextView

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAppWidgetManager

import java.time.Duration

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class HiddenAmountsWidgetTest {

    private fun balance(manager: ShadowAppWidgetManager, widget: Int, expected: String): String {
        val view = manager.getViewFor(widget).findViewById<TextView>(R.id.widget_wallet_balance)
        for (attempt in 0 until 200) {
            if (view.text.toString() == expected) {
                break
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            Thread.sleep(25)
        }
        return view.text.toString()
    }

    @Test
    fun theWidgetRedrawsItsBalanceHiddenOnceAmountsAreHidden() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Cash")
        values.put(Contract.Wallet.ICON, "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}")
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 1250L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        val wallet = ContentUris.parseId(context.contentResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        val widget = manager.createWidget(WalletWidgetProvider::class.java, R.layout.widget_wallet)
        WalletWidgetPreferences.save(context, widget, wallet, false)
        WalletWidgetObserver.requestUpdate()
        assertEquals("€ 12.50", balance(manager, widget, "€ 12.50"))
        PreferenceManager.setHideAmountsEnabled(true)
        assertEquals("€ ••••", balance(manager, widget, "€ ••••"))
    }
}
