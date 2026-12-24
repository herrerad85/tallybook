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

import android.content.Context
import android.content.Intent

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NewItemDefaultMonthTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
    }

    @Test
    fun aNewBudgetEndsOnTheSameDayOfTheNextJalaliMonth() = JalaliInTehran.run {
        assertDates("2026-12-21 2027-01-20", NewEditBudgetActivity::class.java, "NewEditBudgetActivity")
    }

    @Test
    fun aNewEventEndsOnTheSameDayOfTheNextJalaliMonth() = JalaliInTehran.run {
        assertDates("2026-12-21 2027-01-20", NewEditEventActivity::class.java, "NewEditEventActivity")
    }

    @Test
    fun withGregorianANewBudgetEndsOnTheSameDayOfTheNextMonth() {
        assertDates("2026-12-21 2027-01-21", NewEditBudgetActivity::class.java, "NewEditBudgetActivity")
    }

    @Test
    fun withGregorianANewEventEndsOnTheSameDayOfTheNextMonth() {
        assertDates("2026-12-21 2027-01-21", NewEditEventActivity::class.java, "NewEditEventActivity")
    }

    private fun <T : NewEditItemActivity> assertDates(expected: String, editor: Class<T>, tag: String) {
        val intent = Intent(mContext, editor)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        FixedClock.at(DateUtils.getDateFromSQLDateTimeString("2026-12-21 12:00:00")) {
            ActivityScenario.launch<T>(intent)
        }.use { scenario ->
            scenario.onActivity { activity ->
                val dates = listOf("StartDatePicker", "EndDatePicker").joinToString(" ") {
                    val picker = activity.supportFragmentManager.findFragmentByTag("$tag::Tag::$it") as DateTimePicker
                    DateUtils.getSQLDateString(picker.getCurrentDateTime())
                }
                assertEquals(expected, dates)
            }
        }
    }
}
