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

package com.oriondev.moneywallet.background

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.Date

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class PeriodDetailChildOrderTest {

    @Test
    fun periodDetailListsTheChildrenOfACategoryByNameIgnoringCaseSoAppleComesBeforeBanana() {
        val context: Context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        val ledger = CompareMonthsLedger(context)
        val wallet = ledger.wallet("Euros", "EUR", true)
        PreferenceManager.setCurrentWallet(context, wallet)
        val food = ledger.category("Food", null, Contract.CategoryType.EXPENSE)
        val banana = ledger.category("Banana", food, Contract.CategoryType.EXPENSE)
        val apple = ledger.category("apple", food, Contract.CategoryType.EXPENSE)
        ledger.expense(wallet, banana, 300L, midJanuary())
        ledger.expense(wallet, apple, 200L, midJanuary())

        val data = PeriodDetailFlowLoader(context, firstOfJanuary(), Date(), false).loadInBackground()!!

        assertEquals(listOf("apple", "Banana"), data.getCategory(0).getChildren().map { it.getName() })
    }

    private fun firstOfJanuary(): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 1, 0, 0, 0)
        return calendar.time
    }

    private fun midJanuary(): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.JANUARY, 15, 12, 0, 0)
        return calendar.time
    }
}
