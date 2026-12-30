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

package com.oriondev.moneywallet.ui.activity

import android.content.ContentValues
import android.content.Context
import android.widget.EditText

import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

/**
 * The search field keeps what was typed, spaces and all, but the currencies are looked up
 * without the spaces a keyboard adds around a suggested word.
 */
@RunWith(RobolectricTestRunner::class)
class CurrencyListSearchTrimTest {

    private var mController: ActivityController<CurrencyListActivity>? = null

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
    }

    /**
     * ThemeEngine keeps its observers in a static list for the whole run, so a screen left alive
     * here would be recreated by a later test's mode change.
     */
    @After
    fun tearDown() {
        if (mController != null && !mController!!.get().isDestroyed) {
            mController!!.destroy()
        }
    }

    @Test
    fun spacesAroundTheQueryAreLeftOutOfTheLookup() {
        val loader = loaderFor(" euro ")
        assertArrayEquals(arrayOf("euro", "euro"), loader.selectionArgs)
    }

    @Test
    fun aQueryOfOnlySpacesListsEveryCurrency() {
        val loader = loaderFor("   ")
        assertNull(loader.selection)
    }

    @Test
    fun aCustomCurrencyNamedInLowercaseIsListedAmongTheBuiltInNamesByItsFirstLetter() {
        val values = ContentValues()
        values.put(Contract.Currency.ISO, "XEC")
        values.put(Contract.Currency.NAME, "euro coin")
        values.put(Contract.Currency.SYMBOL, "ec")
        values.put(Contract.Currency.DECIMALS, 2)
        ApplicationProvider.getApplicationContext<Context>().contentResolver
                .insert(DataContentProvider.CONTENT_CURRENCIES, values)
        val listed: MutableList<String> = ArrayList()
        loaderFor("").loadInBackground()!!.use { cursor ->
            while (cursor.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Currency.NAME)))
            }
        }
        val custom = listed.indexOf("euro coin")
        assertEquals(listOf("Euro", "euro coin", "Falkland Islands Pound"),
                listed.subList(custom - 1, custom + 2))
    }

    private fun loaderFor(typed: String): CursorLoader {
        mController = Robolectric.buildActivity(CurrencyListActivity::class.java).setup()
        val activity = mController!!.get()
        val search = activity.findViewById<EditText>(R.id.search_edit_text)
        search.setText(typed)
        return activity.onCreateLoader(0, null) as CursorLoader
    }
}
