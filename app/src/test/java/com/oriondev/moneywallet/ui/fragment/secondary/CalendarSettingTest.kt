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

import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.preference.ThemedListPreference

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

import java.util.GregorianCalendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CalendarSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "CalendarSettingTest::Fragment"

        private const val POSITION_GREGORIAN = 0
        private const val POSITION_JALALI = 1

        private val CHRISTMAS = GregorianCalendar(2026, 11, 25, 12, 0).time
        private val DATES_IN_GREGORIAN = Regex(".*(2026|/26).*")
        private val DATES_IN_JALALI = Regex(".*(1405|/05).*")
    }

    @After
    fun restoreTheCalendar() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
    }

    private fun onSettings(check: (calendar: ThemedListPreference, dateFormat: ThemedListPreference) -> Unit) {
        FixedClock.at(CHRISTMAS) {
            ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val fragment = UserInterfaceSettingFragment()
                    activity.supportFragmentManager
                            .beginTransaction()
                            .add(android.R.id.content, fragment, TAG_FRAGMENT)
                            .commitNow()
                    check(fragment.findPreference("calendar")!!, fragment.findPreference("date_format")!!)
                }
            }
        }
    }

    private fun open(preference: ThemedListPreference): AlertDialog {
        preference.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        return ShadowDialog.getLatestDialog() as AlertDialog
    }

    private fun entries(preference: ThemedListPreference): List<String> {
        val dialog = open(preference)
        val adapter = dialog.listView.adapter
        val entries = (0 until adapter.count).map { adapter.getItem(it).toString() }
        dialog.dismiss()
        return entries
    }

    private fun choose(preference: ThemedListPreference, position: Int) {
        val dialog = open(preference)
        dialog.listView.performItemClick(null, position, position.toLong())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun assertDates(dateFormat: ThemedListPreference, year: Regex) {
        val dates = entries(dateFormat) + dateFormat.summary.toString()
        assertEquals(10, dates.size)
        dates.forEach { assertTrue(it, year.matches(it)) }
    }

    @Test
    @Config(qualifiers = "en")
    fun theRowStartsOnGregorianAndOffersBoth() {
        onSettings { calendar, dateFormat ->
            assertEquals("Calendar", calendar.title.toString())
            assertEquals("Gregorian Calendar", calendar.summary.toString())
            assertEquals(listOf("Gregorian Calendar", "Persian Calendar"), entries(calendar))
            assertDates(dateFormat, DATES_IN_GREGORIAN)
        }
    }

    @Test
    @Config(qualifiers = "en")
    fun choosingPersianStoresItAndRedrawsTheDates() {
        onSettings { calendar, dateFormat ->
            choose(calendar, POSITION_JALALI)
            assertEquals(PreferenceManager.CALENDAR_JALALI, PreferenceManager.getCurrentCalendar())
            assertEquals("Persian Calendar", calendar.summary.toString())
            assertDates(dateFormat, DATES_IN_JALALI)
        }
    }

    @Test
    @Config(qualifiers = "en")
    fun choosingGregorianAgainStoresItAndRedrawsTheDates() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        onSettings { calendar, dateFormat ->
            assertEquals("Persian Calendar", calendar.summary.toString())
            assertDates(dateFormat, DATES_IN_JALALI)
            choose(calendar, POSITION_GREGORIAN)
            assertEquals(PreferenceManager.CALENDAR_GREGORIAN, PreferenceManager.getCurrentCalendar())
            assertEquals("Gregorian Calendar", calendar.summary.toString())
            assertDates(dateFormat, DATES_IN_GREGORIAN)
        }
    }

    @Test
    @Config(qualifiers = "fa-rIR")
    fun theRowIsInPersian() {
        onSettings { calendar, _ ->
            assertEquals("تقویم", calendar.title.toString())
            assertEquals(listOf("تقویم میلادی", "تقویم هجری شمسی"), entries(calendar))
        }
    }

    @Test
    @Config(sdk = [24, 36], qualifiers = "es")
    fun theNamesStartWithACapital() {
        onSettings { calendar, _ ->
            assertEquals("Calendario gregoriano", calendar.summary.toString())
            assertEquals(listOf("Calendario gregoriano", "Calendario persa"), entries(calendar))
        }
    }
}
