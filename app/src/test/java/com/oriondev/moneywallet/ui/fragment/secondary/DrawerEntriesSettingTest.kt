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

package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Activity
import android.os.Looper
import android.widget.ListView

import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.activity.MainActivity

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

import java.util.Collections

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * The drawer entries setting lists every entry the user can hide, checked when the drawer
 * shows it. Robolectric draws only the first six rows of the list, and a row's checked state
 * is set when it is drawn, so only those rows are read or clicked here.
 */
@RunWith(RobolectricTestRunner::class)
class DrawerEntriesSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "DrawerEntriesSettingTest::Fragment"

        private const val ROW_OVERVIEW = 1
        private const val ROW_BUDGETS = 3
        private const val DRAWN_ROWS = 6

        private val OVERVIEW = java.lang.String.valueOf(MainActivity.HIDEABLE_ENTRY_IDS[ROW_OVERVIEW])
        private val BUDGETS = java.lang.String.valueOf(MainActivity.HIDEABLE_ENTRY_IDS[ROW_BUDGETS])
        private const val SENTINEL = "sentinel"
    }

    private fun interface Check {

        fun run(dialog: AlertDialog)
    }

    @Before
    fun setUp() {
        PreferenceManager.setHiddenDrawerEntries(Collections.emptySet<String>())
    }

    /**
     * Opens the dialog over a settings screen with Budgets hidden, runs the check and tells
     * whether the activity hosting the screen was recreated.
     */
    private fun onDialog(check: Check): Boolean {
        PreferenceManager.setHiddenDrawerEntries(Collections.singleton(BUDGETS))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            val first = arrayOfNulls<Activity>(1)
            scenario.onActivity { activity ->
                first[0] = activity
                val fragment = UserInterfaceSettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val preference = fragment.findPreference<Preference>("drawer_entries")
                assertNotNull("the settings screen has no drawer entries row", preference)
                preference!!.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull("tapping the row opened no dialog", dialog)
                check.run(dialog!!)
            }
            val now = arrayOfNulls<Activity>(1)
            scenario.onActivity { activity -> now[0] = activity }
            return now[0] !== first[0]
        }
    }

    private fun pressOk(dialog: AlertDialog) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        // AlertController hands the button click to a Handler, and the looper is paused here.
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun aHiddenEntryIsListedUnchecked() {
        onDialog { dialog ->
            val list: ListView = dialog.listView
            assertEquals(MainActivity.HIDEABLE_ENTRY_IDS.size.toLong(), list.adapter.count.toLong())
            for (row in 0 until DRAWN_ROWS) {
                assertEquals("row " + row, row != ROW_BUDGETS, list.isItemChecked(row))
            }
        }
    }

    @Test
    fun uncheckingAnEntryStoresItAndRecreates() {
        val recreated = onDialog { dialog ->
            dialog.listView.performItemClick(null, ROW_OVERVIEW, ROW_OVERVIEW.toLong())
            pressOk(dialog)
        }
        val expected: MutableSet<String> = HashSet()
        Collections.addAll(expected, OVERVIEW, BUDGETS)
        assertEquals(expected, PreferenceManager.getHiddenDrawerEntries())
        assertTrue("the activity was not recreated", recreated)
    }

    @Test
    fun okWithNoChangeStoresNothingAndDoesNotRecreate() {
        val recreated = onDialog { dialog ->
            // A value the dialog never writes, so any write at all shows up below.
            PreferenceManager.setHiddenDrawerEntries(Collections.singleton(SENTINEL))
            pressOk(dialog)
        }
        assertEquals(Collections.singleton(SENTINEL), PreferenceManager.getHiddenDrawerEntries())
        assertFalse("the activity was recreated", recreated)
    }
}
