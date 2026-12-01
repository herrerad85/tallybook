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

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Looper
import android.view.MenuItem
import android.widget.TextView

import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.MainActivity
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.fragment.primary.TransactionListFragment

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HiddenAmountsToolbarTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Cash")
        values.put(Contract.Wallet.ICON, "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}")
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 1250L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        values.put(Contract.Wallet.INDEX, 0)
        context.contentResolver.insert(DataContentProvider.CONTENT_WALLETS, values)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
    }

    private fun toolbar(activity: MainActivity): Toolbar {
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container)!!
        return fragment.requireView().findViewById(R.id.primary_toolbar)
    }

    private fun eye(activity: MainActivity): MenuItem {
        val menu = toolbar(activity).menu
        val hide = menu.findItem(R.id.action_hide_amounts)
        val show = menu.findItem(R.id.action_show_amounts)
        assertEquals(1, listOf(hide, show).count { it.isVisible })
        return if (hide.isVisible) hide else show
    }

    private fun tapEye(activity: MainActivity) {
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container)
        (fragment as TransactionMultiPanelViewPagerFragment).onMenuItemClick(eye(activity))
    }

    private fun drawerTotal(activity: MainActivity): String {
        val total = activity.findViewById<TextView>(R.id.wallet_money_text_view)
        for (attempt in 0 until 200) {
            if (total.text.toString().startsWith("€")) {
                break
            }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        return total.text.toString()
    }

    private fun paintedColors(icon: Drawable): Set<Int> {
        val bitmap = Bitmap.createBitmap(icon.intrinsicWidth, icon.intrinsicHeight, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, bitmap.width, bitmap.height)
        icon.draw(Canvas(bitmap))
        val colors: MutableSet<Int> = HashSet()
        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.alpha(pixel) == 255) {
                    colors.add(pixel)
                }
            }
        }
        return colors
    }

    private fun assertEye(activity: MainActivity, title: Int, icon: Int) {
        val item = eye(activity)
        assertEquals(activity.getString(title), item.title.toString())
        assertEquals(icon, shadowOf(item.icon).createdFromResId)
        assertEquals(setOf(Color.WHITE), paintedColors(item.icon!!))
    }

    private fun assertNoEyeDuringASelectionAndOneEyeAfterIt(title: Int, icon: Int) {
        val ledger = DeletedLedger(ApplicationProvider.getApplicationContext())
        val wallet = ledger.insertWallet("Bank", "EUR")
        val category = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        val transaction = ledger.insertTransaction(ledger.transaction(wallet, category, 400L))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container)!!
                val list = fragment.childFragmentManager.fragments.filterIsInstance<TransactionListFragment>().single()
                val recyclerView = list.requireView().findViewById<RecyclerView>(R.id.recycler_view)
                val adapter = recyclerView.adapter as TransactionCursorAdapter
                for (attempt in 0 until 200) {
                    if ((0 until adapter.itemCount).any { adapter.getItemId(it) == transaction }) {
                        break
                    }
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(25)
                }
                adapter.setSelectedIds(longArrayOf(transaction))
                val menu = toolbar(activity).menu
                assertFalse(menu.findItem(R.id.action_hide_amounts).isVisible)
                assertFalse(menu.findItem(R.id.action_show_amounts).isVisible)
                adapter.clearSelection()
                assertEye(activity, title, icon)
            }
        }
    }

    @Test
    fun theEyeOffersToHideAmountsWhileTheyAreShown() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEye(activity, R.string.action_hide_amounts, R.drawable.ic_visibility_black_24dp)
                assertEquals("€ 12.50", drawerTotal(activity))
            }
        }
    }

    @Test
    fun tappingTheEyeHidesEveryAmountAndTappingItAgainShowsThem() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val shown = arrayOfNulls<Activity>(1)
            scenario.onActivity { activity ->
                shown[0] = activity
                tapEye(activity)
                assertTrue(PreferenceManager.isHideAmountsEnabled())
            }
            val hidden = arrayOfNulls<Activity>(1)
            scenario.onActivity { activity ->
                hidden[0] = activity
                assertNotSame(shown[0], activity)
                assertEye(activity, R.string.action_show_amounts, R.drawable.ic_visibility_off_black_24dp)
                assertEquals("€ ••••", drawerTotal(activity))
                tapEye(activity)
                assertFalse(PreferenceManager.isHideAmountsEnabled())
            }
            scenario.onActivity { activity ->
                assertNotSame(hidden[0], activity)
                assertEye(activity, R.string.action_hide_amounts, R.drawable.ic_visibility_black_24dp)
                assertEquals("€ 12.50", drawerTotal(activity))
            }
        }
    }

    @Test
    fun theToolbarShowsNoEyeDuringASelectionAndTheOpenEyeAfterItWhileAmountsAreShown() {
        assertNoEyeDuringASelectionAndOneEyeAfterIt(R.string.action_hide_amounts, R.drawable.ic_visibility_black_24dp)
    }

    @Test
    fun theToolbarShowsNoEyeDuringASelectionAndTheCrossedEyeAfterItWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)
        assertNoEyeDuringASelectionAndOneEyeAfterIt(R.string.action_show_amounts, R.drawable.ic_visibility_off_black_24dp)
    }
}
