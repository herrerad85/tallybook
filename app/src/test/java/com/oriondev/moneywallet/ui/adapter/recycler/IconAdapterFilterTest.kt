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
package com.oriondev.moneywallet.ui.adapter.recycler

import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.IconGroup
import com.oriondev.moneywallet.model.VectorIcon

import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.ArrayList
import java.util.Arrays
import java.util.Locale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class IconAdapterFilterTest {

    @Test
    fun filtersOnHeadingAndIconName() {
        val adapter = IconAdapter(null)
        adapter.setIconGroups(Arrays.asList(
                group("Food and drinks", "ic_icon_pizza", "ic_icon_cake", "ic_icon_beer_stein"),
                group("Sport", "ic_icon_dart_board_2", "ic_icon_golf_ball", "ic_icon_basketball")))
        assertEquals(8, adapter.itemCount)

        adapter.setQuery("food")
        assertEquals(4, adapter.itemCount)
        assertEquals("ic_icon_pizza", resourceAt(adapter, 1))
        assertEquals("ic_icon_cake", resourceAt(adapter, 2))
        assertEquals("ic_icon_beer_stein", resourceAt(adapter, 3))

        adapter.setQuery("ball")
        assertEquals(3, adapter.itemCount)
        assertTrue(adapter.isHeader(0))
        assertEquals("Sport", adapter.getHeaderTextAt(0))
        assertFalse(adapter.isHeader(1))
        assertEquals("ic_icon_golf_ball", resourceAt(adapter, 1))
        assertEquals("ic_icon_basketball", resourceAt(adapter, 2))

        adapter.setQuery("dart board")
        assertEquals(2, adapter.itemCount)

        adapter.setQuery("BEER")
        assertEquals(2, adapter.itemCount)
        assertEquals("ic_icon_beer_stein", resourceAt(adapter, 1))

        adapter.setQuery("pizza ")
        assertEquals(2, adapter.itemCount)
        assertEquals("ic_icon_pizza", resourceAt(adapter, 1))

        adapter.setQuery("icon")
        assertEquals(0, adapter.itemCount)

        adapter.setQuery("")
        assertEquals(8, adapter.itemCount)
    }

    @Test
    fun matchesIconNamesOnTurkishDevices() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale("tr", "TR"))
        try {
            val adapter = IconAdapter(null)
            adapter.setIconGroups(Arrays.asList(group("Food and drinks", "ic_icon_pizza", "ic_icon_cake")))
            // the Turkish lower case of I is a dotless i, which no icon name contains
            adapter.setQuery("PIZZA")
            assertEquals(2, adapter.itemCount)
            assertEquals("ic_icon_pizza", resourceAt(adapter, 1))
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun matchesTranslatedHeadingsOnTurkishDevices() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale("tr", "TR"))
        try {
            val adapter = IconAdapter(null)
            adapter.setIconGroups(Arrays.asList(group("Işık", "ic_icon_lamp", "ic_icon_sun")))
            adapter.setQuery("IŞIK")
            assertEquals(3, adapter.itemCount)
            adapter.setQuery("ışık")
            assertEquals(3, adapter.itemCount)
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    private fun resourceAt(adapter: IconAdapter, position: Int): String? {
        return (adapter.getIconAt(position) as VectorIcon).getResourceName()
    }

    private fun group(name: String, vararg resources: String): IconGroup {
        val icons: MutableList<Icon> = ArrayList()
        for (resource in resources) {
            icons.add(VectorIcon(JSONObject().put("resource", resource)))
        }
        return IconGroup(name, icons)
    }
}
