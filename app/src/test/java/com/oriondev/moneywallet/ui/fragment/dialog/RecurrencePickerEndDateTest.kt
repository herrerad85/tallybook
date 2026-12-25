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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.content.DialogInterface
import android.os.Looper
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class RecurrencePickerEndDateTest {

    companion object {

        private const val TAG_DIALOG = "RecurrencePickerEndDateTest::Dialog"

        private const val RULE = "FREQ=DAILY;UNTIL=20261226"
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(systemTimeZone)
    }

    private fun untilTheTwentySixth(zone: String): RecurrenceSetting {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        return RecurrenceSetting(DateUtils.getDate(2026, Calendar.DECEMBER, 24), RULE)
    }

    private fun assertTextNamesTheStoredDay(zone: String) {
        assertEquals("Repeat every day, starting from Thu 24 Dec 2026, until Sat 26 Dec 2026",
                untilTheTwentySixth(zone).getUserReadableString(RuntimeEnvironment.getApplication()))
    }

    private fun assertOkKeepsTheStoredDay(zone: String) {
        val setting = untilTheTwentySixth(zone)
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val fragmentManager = controller.get().supportFragmentManager
            var confirmed: RecurrenceSetting? = null
            val dialog = RecurrencePickerDialog.newInstance()
            dialog.setCallback(object : RecurrencePickerDialog.Callback {

                override fun onRecurrenceSettingChanged(recurrenceSetting: RecurrenceSetting?) {
                    confirmed = recurrenceSetting
                }
            })
            dialog.showPicker(fragmentManager, TAG_DIALOG, setting, true, false)
            fragmentManager.executePendingTransactions()
            shadowOf(Looper.getMainLooper()).idle()
            val alertDialog = dialog.dialog as AlertDialog
            assertEquals("Sat 26 Dec 2026",
                    alertDialog.findViewById<TextView>(R.id.end_date_spinner)!!.text.toString())
            alertDialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertNotNull(confirmed)
            assertEquals(RULE, confirmed!!.getRule())
        } finally {
            controller.close()
        }
    }

    @Test
    fun theTextNamesTheStoredEndDayWestOfUtc() {
        assertTextNamesTheStoredDay("Pacific/Honolulu")
    }

    @Test
    fun theTextNamesTheStoredEndDayEastOfUtc() {
        assertTextNamesTheStoredDay("Pacific/Kiritimati")
    }

    @Test
    fun okWithNothingChangedKeepsTheEndDayWestOfUtc() {
        assertOkKeepsTheStoredDay("Pacific/Honolulu")
    }

    @Test
    fun okWithNothingChangedKeepsTheEndDayEastOfUtc() {
        assertOkKeepsTheStoredDay("Pacific/Kiritimati")
    }
}
