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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context

import androidx.appcompat.app.AppCompatActivity
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlaceListOrderTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"P\"}"
    }

    @Test
    fun thePlacesAreListedFromAToZ() {
        assertEquals(listOf("Bluebell Diner", "Corner Coffee", "Terminal B"),
                listed("Corner Coffee", "Terminal B", "Bluebell Diner"))
    }

    @Test
    fun thePlacesAreListedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
        assertEquals(listOf("apple", "bob", "\u00c9mile", "Zed"),
                listed("Zed", "apple", "bob", "\u00c9mile"))
    }

    private fun listed(vararg names: String): List<String> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver: ContentResolver = context.contentResolver
        for (name in names) {
            val values = ContentValues()
            values.put(Contract.Place.NAME, name)
            values.put(Contract.Place.ICON, ICON)
            resolver.insert(DataContentProvider.CONTENT_PLACES, values)
        }
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val fragment = PlaceMultiPanelFragment()
        controller.get().supportFragmentManager.beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val listed: MutableList<String> = ArrayList()
        (fragment.onCreateLoader(0, null) as CursorLoader).loadInBackground()!!.use { cursor ->
            while (cursor.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Place.NAME)))
            }
        }
        controller.pause().stop().destroy()
        return listed
    }
}
