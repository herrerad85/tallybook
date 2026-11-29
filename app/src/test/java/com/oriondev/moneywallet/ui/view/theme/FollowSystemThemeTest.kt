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

package com.oriondev.moneywallet.ui.view.theme

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class FollowSystemThemeTest {

    companion object {

        private const val MODE = "mode"
    }

    private lateinit var mEngineContext: Context
    private lateinit var mEnginePreferences: SharedPreferences
    private var mOriginalStored: Boolean = false
    private var mOriginalMode: Int = 0
    private var mOriginalNight: Int = 0

    private var mNotified: Int = 0

    private val mObserver: ThemeEngine.ThemeObserver = object : ThemeEngine.ThemeObserver {

        override fun onThemeChanged(theme: ITheme?) {
            mNotified++
        }

    }

    @Before
    fun saveTheStoredModeAndTheNightMode() {
        val theme: ITheme = ThemeEngine.getTheme()
        mEngineContext = ReflectionHelpers.getField<Context>(theme, "mContext")
        mEnginePreferences = ReflectionHelpers.getField<SharedPreferences>(theme, "mPreferences")
        mOriginalStored = mEnginePreferences.contains(MODE)
        mOriginalMode = mEnginePreferences.getInt(MODE, 0)
        mOriginalNight = mEngineContext.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK
    }

    @After
    fun restoreTheStoredModeAndTheNightMode() {
        ThemeEngine.unregisterObserver(mObserver)
        if (mOriginalStored) {
            mEnginePreferences.edit().putInt(MODE, mOriginalMode).apply()
        } else {
            mEnginePreferences.edit().remove(MODE).apply()
        }
        setNight(mOriginalNight)
    }

    private fun store(mode: Int) {
        mEnginePreferences.edit().putInt(MODE, mode).apply()
    }

    private fun setNight(night: Int) {
        val resources: Resources = mEngineContext.resources
        val configuration = Configuration(resources.configuration)
        configuration.uiMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        resources.updateConfiguration(configuration, resources.displayMetrics)
        assertEquals("the night mode did not reach the configuration the engine reads", night,
                mEngineContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
    }

    private fun mode(): ThemeEngine.Mode {
        return ThemeEngine.getTheme().mode
    }

    @Test
    fun eachStoredModeGivesItsModeWhateverTheSystemNightMode() {
        val nights = intArrayOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)
        for (night in nights) {
            setNight(night)
            store(0)
            assertEquals(ThemeEngine.Mode.LIGHT, mode())
            store(1)
            assertEquals(ThemeEngine.Mode.DARK, mode())
            store(2)
            assertEquals(ThemeEngine.Mode.DEEP_DARK, mode())
            assertFalse(ThemeEngine.isFollowingSystem())
        }
    }

    @Test
    fun followSystemGivesDarkWhileTheSystemIsInNightMode() {
        store(3)
        setNight(Configuration.UI_MODE_NIGHT_YES)
        assertTrue(ThemeEngine.isFollowingSystem())
        assertEquals(ThemeEngine.Mode.DARK, mode())
        assertTrue(ThemeEngine.getTheme().isDark)
    }

    @Test
    fun followSystemGivesLightWhileTheSystemIsNotInNightMode() {
        store(3)
        setNight(Configuration.UI_MODE_NIGHT_NO)
        assertTrue(ThemeEngine.isFollowingSystem())
        assertEquals(ThemeEngine.Mode.LIGHT, mode())
    }

    @Test
    fun nothingStoredGivesLightEvenInNightMode() {
        mEnginePreferences.edit().remove(MODE).apply()
        setNight(Configuration.UI_MODE_NIGHT_YES)
        assertEquals(ThemeEngine.Mode.LIGHT, mode())
        assertFalse(ThemeEngine.isFollowingSystem())
    }

    @Test
    fun anUnknownStoredValueGivesLight() {
        setNight(Configuration.UI_MODE_NIGHT_YES)
        store(7)
        assertEquals(ThemeEngine.Mode.LIGHT, mode())
        store(-1)
        assertEquals(ThemeEngine.Mode.LIGHT, mode())
        assertFalse(ThemeEngine.isFollowingSystem())
    }

    @Test
    fun choosingDarkWhileFollowingASystemInNightModeStoresDark() {
        store(3)
        setNight(Configuration.UI_MODE_NIGHT_YES)
        assertEquals(ThemeEngine.Mode.DARK, mode())

        ThemeEngine.setMode(ThemeEngine.Mode.DARK)
        assertFalse(ThemeEngine.isFollowingSystem())
        assertEquals(1, mEnginePreferences.getInt(MODE, 0))

        setNight(Configuration.UI_MODE_NIGHT_NO)
        assertEquals(ThemeEngine.Mode.DARK, mode())
    }

    @Test
    fun choosingLightWhileFollowingASystemNotInNightModeStoresLight() {
        store(3)
        setNight(Configuration.UI_MODE_NIGHT_NO)
        assertEquals(ThemeEngine.Mode.LIGHT, mode())

        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        assertFalse(ThemeEngine.isFollowingSystem())
        assertEquals(0, mEnginePreferences.getInt(MODE, 3))

        setNight(Configuration.UI_MODE_NIGHT_YES)
        assertEquals(ThemeEngine.Mode.LIGHT, mode())
    }

    @Test
    fun choosingTheStoredModeAgainNotifiesNothing() {
        store(1)
        ThemeEngine.registerObserver(mObserver)
        ThemeEngine.setMode(ThemeEngine.Mode.DARK)
        assertEquals(0, mNotified)
        ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
        assertEquals(1, mNotified)
        assertEquals(2, mEnginePreferences.getInt(MODE, 0))
    }

    @Test
    fun followSystemStoresItAndNotifiesWhenItChangesTheStoredValue() {
        store(0)
        ThemeEngine.registerObserver(mObserver)
        ThemeEngine.setFollowSystem()
        assertEquals(1, mNotified)
        assertEquals(3, mEnginePreferences.getInt(MODE, 0))
        assertTrue(ThemeEngine.isFollowingSystem())
    }

    @Test
    fun followSystemNotifiesNothingWhenItIsAlreadyStored() {
        store(3)
        ThemeEngine.registerObserver(mObserver)
        ThemeEngine.setFollowSystem()
        assertEquals(0, mNotified)
        assertTrue(ThemeEngine.isFollowingSystem())
    }
}
