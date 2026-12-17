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
                group("Food and drinks", "pizza" to "Pizza", "cake" to "Birthday cake", "beer_stein" to "Beer"),
                group("Sport", "dart_board_2" to "Dartboard", "golf_ball" to "Golf", "basketball" to "Basketball")))
        assertEquals(8, adapter.itemCount)

        adapter.setQuery("food")
        assertEquals(4, adapter.itemCount)
        assertEquals("ic_icon_pizza", resourceAt(adapter, 1))
        assertEquals("ic_icon_cake", resourceAt(adapter, 2))
        assertEquals("ic_icon_beer_stein", resourceAt(adapter, 3))

        adapter.setQuery("ball")
        assertEquals(2, adapter.itemCount)
        assertTrue(adapter.isHeader(0))
        assertEquals("Sport", adapter.getHeaderTextAt(0))
        assertFalse(adapter.isHeader(1))
        assertEquals("ic_icon_basketball", resourceAt(adapter, 1))

        adapter.setQuery("birthday")
        assertEquals(2, adapter.itemCount)
        assertEquals("ic_icon_cake", resourceAt(adapter, 1))

        adapter.setQuery("BEER")
        assertEquals(2, adapter.itemCount)
        assertEquals("ic_icon_beer_stein", resourceAt(adapter, 1))

        adapter.setQuery("pizza ")
        assertEquals(2, adapter.itemCount)
        assertEquals("ic_icon_pizza", resourceAt(adapter, 1))

        adapter.setQuery("stein")
        assertEquals(0, adapter.itemCount)

        adapter.setQuery("")
        assertEquals(8, adapter.itemCount)
    }

    @Test
    fun matchesTheReadableNameNotTheResourceName() {
        val adapter = IconAdapter(null)
        adapter.setIconGroups(Arrays.asList(group("Home", "vacume_cleaner" to "Robot vacuum", "couch" to "Couch")))
        adapter.setQuery("vacuum")
        assertEquals(2, adapter.itemCount)
        assertEquals("ic_icon_vacume_cleaner", resourceAt(adapter, 1))
        adapter.setQuery("vacume")
        assertEquals(0, adapter.itemCount)
    }

    @Test
    fun matchesIconNamesOnTurkishDevices() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale("tr", "TR"))
        try {
            val adapter = IconAdapter(null)
            adapter.setIconGroups(Arrays.asList(group("Food and drinks", "pizza" to "Pizza", "cake" to "Birthday cake")))
            // the Turkish lower case of I is a dotless i, which no icon name contains
            adapter.setQuery("PIZZA")
            assertEquals(2, adapter.itemCount)
            assertEquals("ic_icon_pizza", resourceAt(adapter, 1))
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun matchesTranslatedIconNamesOnTurkishDevices() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale("tr", "TR"))
        try {
            val adapter = IconAdapter(null)
            adapter.setIconGroups(Arrays.asList(group("Ev", "desk_lamp" to "Işık", "couch" to "Kanepe")))
            adapter.setQuery("IŞIK")
            assertEquals(2, adapter.itemCount)
            assertEquals("ic_icon_desk_lamp", resourceAt(adapter, 1))
            adapter.setQuery("ışık")
            assertEquals(2, adapter.itemCount)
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
            adapter.setIconGroups(Arrays.asList(group("Işık", "lamp" to "Lamba", "sun" to "Güneş")))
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

    private fun group(name: String, vararg icons: Pair<String, String>): IconGroup {
        val iconList: MutableList<Icon> = ArrayList()
        for ((key, _) in icons) {
            iconList.add(VectorIcon(JSONObject().put("resource", "ic_icon_$key")))
        }
        return IconGroup(name, iconList, icons.map { it.second })
    }
}
