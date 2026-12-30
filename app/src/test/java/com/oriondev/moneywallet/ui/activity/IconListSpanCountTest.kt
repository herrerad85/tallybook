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

import android.os.Looper
import android.view.View

import androidx.recyclerview.widget.GridLayoutManager
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.adapter.recycler.IconAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.time.Duration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * The icon grid has as many columns as fit across the list. On a phone on its side the panel
 * spans the whole display, on a tablet it is a card of at most 540dp or 640dp, and a side
 * navigation bar or a cutout takes its width out of the list on top of that.
 */
@RunWith(RobolectricTestRunner::class)
class IconListSpanCountTest {

    @Test
    @Config(qualifiers = "w832dp-h384dp-land")
    fun aLandscapePhoneFillsItsWidthWithIcons() {
        assertEquals((832f / iconWidth()).toInt(), spanCount(1f, 0, 0))
    }

    @Test
    @Config(qualifiers = "w914dp-h411dp-land")
    fun aWiderLandscapePhoneFillsItsWidthWithIcons() {
        assertEquals(14, spanCount(1f, 0, 0))
    }

    @Test
    @Config(qualifiers = "w832dp-h384dp-land-xxhdpi")
    fun aDenserLandscapePhoneFillsItsWidthWithIcons() {
        assertEquals((832f / iconWidth()).toInt(), spanCount(3f, 0, 0))
    }

    @Test
    @Config(qualifiers = "w832dp-h384dp-land")
    fun aSideNavigationBarTakesItsWidthFromTheIcons() {
        assertEquals((832 - 2 * 48) / iconWidth(), spanCount(1f, 48, 48))
    }

    @Test
    @Config(qualifiers = "w832dp-h384dp-land-xxhdpi")
    fun aSideNavigationBarOnOneSideTakesItsWidthFromTheIcons() {
        assertEquals((832 - 48) / iconWidth(), spanCount(3f, 0, 48))
    }

    @Test
    @Config(qualifiers = "w700dp-h600dp")
    fun aSmallTabletFitsTheIconsInItsCard() {
        assertEquals(540 / iconWidth(), spanCount(1f, 0, 0))
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun aLargeTabletFitsTheIconsInItsCard() {
        assertEquals(640 / iconWidth(), spanCount(1f, 0, 0))
    }

    private fun iconWidth(): Int {
        val field = IconListActivity::class.java.getDeclaredField("ICON_WIDTH_DP")
        field.isAccessible = true
        return field.getInt(null)
    }

    /**
     * The count once the loader has put the icons on screen, after the padding on the left and
     * right of the list has grown by the given widths in dp, and checked against the cells on
     * screen.
     */
    private fun spanCount(density: Float, extraLeftDp: Int, extraRightDp: Int): Int {
        val spanCount = IntArray(1)
        ActivityScenario.launch(IconListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(density, activity.resources.displayMetrics.density, 0f)
                val advancedRecyclerView = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view)
                val list = advancedRecyclerView.getRecyclerView()!!
                val deadline = System.currentTimeMillis() + 10000
                while (list.visibility != View.VISIBLE || list.childCount == 0) {
                    assertTrue("the icons are on screen", System.currentTimeMillis() < deadline)
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                }
                val paddingLeft = list.paddingLeft + Math.round(extraLeftDp * density)
                val paddingRight = list.paddingRight + Math.round(extraRightDp * density)
                list.setPadding(paddingLeft, list.paddingTop, paddingRight, list.paddingBottom)
                for (frame in 0 until 3) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                }
                assertEquals(paddingLeft, list.paddingLeft)
                assertEquals(paddingRight, list.paddingRight)
                spanCount[0] = (list.layoutManager as GridLayoutManager).spanCount
                val adapter = list.adapter as IconAdapter
                val contentWidth = list.width - paddingLeft - paddingRight
                for (index in 0 until list.childCount) {
                    val child = list.getChildAt(index)
                    if (adapter.isHeader(list.getChildAdapterPosition(child))) {
                        assertEquals("a header fills its row", contentWidth, child.width)
                    } else {
                        val spanIndex = (child.layoutParams as GridLayoutManager.LayoutParams).spanIndex
                        assertEquals("an icon sits in its column", paddingLeft + spanIndex * contentWidth / spanCount[0].toFloat(), child.left.toFloat(), 1f)
                    }
                }
            }
        }
        return spanCount[0]
    }
}
