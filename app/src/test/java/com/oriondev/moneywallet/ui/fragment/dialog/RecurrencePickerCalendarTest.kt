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

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class RecurrencePickerCalendarTest {

    private companion object {

        const val TAG_DIALOG = "RecurrencePickerCalendarTest::Dialog"

        const val START = "2025-09-22"
    }

    @Test
    fun okTurnsAGregorianRepeatJalaliWithTheJalaliCalendarChosen() = JalaliInTehran.run {
        assertOkGives("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD", "FREQ=MONTHLY;BYMONTHDAY=22")
        assertOkGives("RSCALE=PERSIAN;FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=31;SKIP=BACKWARD;UNTIL=20270320",
                "FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=22;UNTIL=20270320")
        assertOkGives("RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=6;BYMONTHDAY=31;SKIP=BACKWARD;COUNT=4", "FREQ=YEARLY;COUNT=4")
    }

    @Test
    fun okTurnsAJalaliRepeatGregorianWithTheGregorianCalendarChosen() {
        assertOkGives("FREQ=MONTHLY;BYMONTHDAY=22", "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD")
        assertOkGives("FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=22;UNTIL=20270320",
                "RSCALE=PERSIAN;FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=31;SKIP=BACKWARD;UNTIL=20270320")
        assertOkGives("FREQ=YEARLY;COUNT=4", "RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=6;BYMONTHDAY=31;SKIP=BACKWARD;COUNT=4")
    }

    @Test
    fun okKeepsAJalaliRepeatWithTheJalaliCalendarChosen() = JalaliInTehran.run {
        for (rule in listOf("RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD",
                "RSCALE=PERSIAN;FREQ=MONTHLY;INTERVAL=2;BYMONTHDAY=31;SKIP=BACKWARD;UNTIL=20270320",
                "RSCALE=PERSIAN;FREQ=YEARLY;BYMONTH=6;BYMONTHDAY=31;SKIP=BACKWARD;COUNT=4")) {
            assertOkGives(rule, rule)
        }
    }

    @Test
    fun okLeavesADailyAndAWeeklyRepeatWithoutTheMark() = JalaliInTehran.run {
        for (rule in listOf("FREQ=DAILY", "FREQ=DAILY;INTERVAL=3;COUNT=4", "FREQ=WEEKLY;BYDAY=MO,TH;UNTIL=20270320")) {
            assertOkGives(rule, rule)
        }
    }

    private fun assertOkGives(expected: String, stored: String) {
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
            dialog.showPicker(fragmentManager, TAG_DIALOG,
                    RecurrenceSetting.build(DateUtils.getDateFromSQLDateString(START), stored), true, false)
            fragmentManager.executePendingTransactions()
            shadowOf(Looper.getMainLooper()).idle()
            (dialog.dialog as AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(expected, confirmed!!.getRule())
            assertEquals(START, DateUtils.getSQLDateString(confirmed!!.getStartDate()))
        } finally {
            controller.close()
        }
    }
}
