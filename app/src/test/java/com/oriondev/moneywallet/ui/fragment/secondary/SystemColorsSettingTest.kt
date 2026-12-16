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

import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SystemColorsSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "SystemColorsSettingTest::Fragment"
    }

    private fun interface Check {

        fun run(fragment: UserInterfaceSettingFragment)
    }

    private var mOriginalSystemColors = false
    private var mOriginalPrimary = 0
    private var mOriginalAccent = 0

    @Before
    fun saveTheTheme() {
        mOriginalSystemColors = ThemeEngine.isSystemColorsEnabled()
        mOriginalPrimary = ThemeEngine.getSavedColorPrimary()
        mOriginalAccent = ThemeEngine.getSavedColorAccent()
    }

    @After
    fun restoreTheTheme() {
        ThemeEngine.setColorPrimary(mOriginalPrimary)
        ThemeEngine.setColorAccent(mOriginalAccent)
        ThemeEngine.setUseSystemColors(mOriginalSystemColors)
    }

    private fun onSettings(check: Check) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UserInterfaceSettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                check.run(fragment)
            }
        }
    }

    /** Robolectric's own maker is on the library's list of makers with dynamic color. */
    @Test
    @Config(sdk = [24, 32])
    fun theSwitchIsHiddenWhereDynamicColorIsUnavailable() {
        ShadowBuild.setManufacturer("acme")
        ShadowBuild.setBrand("acme")
        ThemeEngine.setUseSystemColors(true)
        onSettings { fragment ->
            assertFalse(fragment.findPreference<Preference>("system_colors")!!.isVisible)
            assertTrue(fragment.findPreference<Preference>("theme_color_primary")!!.isVisible)
            assertTrue(fragment.findPreference<Preference>("theme_color_accent")!!.isVisible)
        }
    }

    @Test
    @Config(sdk = [33])
    fun theColorRowsAreHiddenWhileTheSystemColorsAreOn() {
        ThemeEngine.setUseSystemColors(true)
        onSettings { fragment ->
            val system = fragment.findPreference<SwitchPreferenceCompat>("system_colors")
            assertTrue(system!!.isVisible)
            assertTrue(system.isChecked)
            assertFalse(fragment.findPreference<Preference>("theme_color_primary")!!.isVisible)
            assertFalse(fragment.findPreference<Preference>("theme_color_accent")!!.isVisible)
        }
    }

    @Test
    @Config(sdk = [33])
    fun turningTheSwitchStoresItAndHidesOrShowsTheColorRows() {
        ThemeEngine.setUseSystemColors(false)
        onSettings { fragment ->
            val primary = fragment.findPreference<Preference>("theme_color_primary")
            val accent = fragment.findPreference<Preference>("theme_color_accent")
            assertTrue(primary!!.isVisible)
            assertTrue(accent!!.isVisible)

            fragment.findPreference<SwitchPreferenceCompat>("system_colors")!!.performClick()
            assertTrue(ThemeEngine.isSystemColorsEnabled())
            assertFalse(primary.isVisible)
            assertFalse(accent.isVisible)

            fragment.findPreference<SwitchPreferenceCompat>("system_colors")!!.performClick()
            assertFalse(ThemeEngine.isSystemColorsEnabled())
            assertTrue(primary.isVisible)
            assertTrue(accent.isVisible)
        }
    }

    @Test
    @Config(sdk = [33])
    fun thePickersStartFromTheSavedColorsWhileTheSystemColorsAreOn() {
        ThemeEngine.setUseSystemColors(true)
        val savedPrimary = ThemeEngine.getTheme().colorPrimary xor 0x00FFFFFF
        val savedAccent = ThemeEngine.getTheme().colorAccent xor 0x00FFFFFF
        ThemeEngine.setColorPrimary(savedPrimary)
        ThemeEngine.setColorAccent(savedAccent)
        onSettings { fragment ->
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(savedPrimary.toLong(),
                    startColor(fragment, "UserInterfaceSettingFragment::Tag::ColorPrimary").toLong())
            assertEquals(savedAccent.toLong(),
                    startColor(fragment, "UserInterfaceSettingFragment::Tag::ColorAccent").toLong())
        }
    }

    private fun startColor(fragment: UserInterfaceSettingFragment, tag: String): Int {
        return fragment.childFragmentManager.findFragmentByTag(tag)!!.requireArguments()
                .getInt("ColorPicker::Arguments::DefaultColor")
    }
}
