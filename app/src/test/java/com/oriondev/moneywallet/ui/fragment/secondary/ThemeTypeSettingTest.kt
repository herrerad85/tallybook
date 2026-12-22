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

import android.os.Looper
import android.widget.ListAdapter

import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.preference.ThemedListPreference
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ThemeTypeSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "ThemeTypeSettingTest::Fragment"

        private const val POSITION_LIGHT = 0
        private const val POSITION_DARK = 1
        private const val POSITION_DEEP_DARK = 2
        private const val POSITION_SYSTEM = 3
    }

    private fun interface Check {

        fun run(activity: BackupListActivity, preference: ThemedListPreference)
    }

    private var mOriginalFollowSystem = false
    private lateinit var mOriginalMode: ThemeEngine.Mode

    @Before
    fun saveTheMode() {
        mOriginalFollowSystem = ThemeEngine.isFollowingSystem()
        mOriginalMode = ThemeEngine.getTheme().mode
    }

    @After
    fun restoreTheMode() {
        if (mOriginalFollowSystem) {
            ThemeEngine.setFollowSystem()
        } else {
            ThemeEngine.setMode(mOriginalMode)
        }
    }

    private fun onSetting(check: Check) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UserInterfaceSettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val preference = fragment.findPreference<ThemedListPreference>("theme_type")
                assertNotNull("the settings screen has no theme row", preference)
                check.run(activity, preference!!)
            }
        }
    }

    private fun open(preference: ThemedListPreference): AlertDialog {
        preference.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
        assertNotNull("tapping the row opened no dialog", dialog)
        return dialog!!
    }

    private fun choose(preference: ThemedListPreference, position: Int) {
        val dialog = open(preference)
        dialog.listView.performItemClick(null, position, position.toLong())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun followSystemIsOfferedLast() {
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        onSetting { activity, preference ->
            val list: ListAdapter = open(preference).listView.adapter
            assertEquals(4L, list.count.toLong())
            assertEquals(activity.getString(R.string.setting_item_ui_theme_type_system),
                    java.lang.String.valueOf(list.getItem(POSITION_SYSTEM)))
        }
    }

    @Test
    fun theRowShowsFollowSystemWhenItIsSaved() {
        ThemeEngine.setFollowSystem()
        onSetting { activity, preference ->
            assertEquals("system", preference.getValue())
            assertEquals(activity.getString(R.string.setting_item_ui_theme_type_system),
                    java.lang.String.valueOf(preference.summary))
        }
    }

    @Test
    fun choosingFollowSystemStoresItAndShowsIt() {
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        onSetting { activity, preference ->
            choose(preference, POSITION_SYSTEM)
            assertTrue(ThemeEngine.isFollowingSystem())
            assertEquals("system", preference.getValue())
            assertEquals(activity.getString(R.string.setting_item_ui_theme_type_system),
                    java.lang.String.valueOf(preference.summary))
        }
    }

    @Test
    fun choosingLightWhileFollowingTheSystemStoresLight() {
        ThemeEngine.setFollowSystem()
        onSetting { _, preference ->
            choose(preference, POSITION_LIGHT)
            assertFalse(ThemeEngine.isFollowingSystem())
            assertEquals(ThemeEngine.Mode.LIGHT, ThemeEngine.getTheme().mode)
            assertEquals("light", preference.getValue())
        }
    }

    @Test
    fun choosingDarkStoresDark() {
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        onSetting { _, preference ->
            choose(preference, POSITION_DARK)
            assertFalse(ThemeEngine.isFollowingSystem())
            assertEquals(ThemeEngine.Mode.DARK, ThemeEngine.getTheme().mode)
        }
    }

    @Test
    fun choosingDeepDarkStoresDeepDark() {
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        onSetting { _, preference ->
            choose(preference, POSITION_DEEP_DARK)
            assertFalse(ThemeEngine.isFollowingSystem())
            assertEquals(ThemeEngine.Mode.DEEP_DARK, ThemeEngine.getTheme().mode)
        }
    }
}
