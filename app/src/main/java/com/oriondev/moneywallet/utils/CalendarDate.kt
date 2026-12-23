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

package com.oriondev.moneywallet.utils

import android.icu.util.TimeZone
import android.icu.util.ULocale

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import java.util.Calendar
import java.util.GregorianCalendar

import android.icu.util.Calendar as IcuCalendar

/**
 * A calendar day in the Gregorian calendar or in the one chosen for the app. The month counts
 * from zero in both.
 */
data class CalendarDate(val year: Int, val month: Int, val day: Int)

/**
 * The calendar chosen for the app when this was created, and the conversion between its days and
 * the Gregorian ones. Months count from zero.
 */
class AppCalendar {

    val isJalali = PreferenceManager.getCurrentCalendar() == PreferenceManager.CALENDAR_JALALI

    /**
     * The first day the calendar screen offers, always the first of a month.
     */
    val firstDay = if (isJalali) CalendarDate(1279, 0, 1) else CalendarDate(1900, Calendar.JANUARY, 1)

    private val gregorian by lazy(LazyThreadSafetyMode.NONE) {
        GregorianCalendar(java.util.TimeZone.getTimeZone("GMT"))
    }

    private val jalali by lazy(LazyThreadSafetyMode.NONE) {
        IcuCalendar.getInstance(TimeZone.GMT_ZONE, ULocale("@calendar=persian"))
    }

    fun fromGregorian(year: Int, month: Int, day: Int): CalendarDate {
        if (!isJalali) {
            return CalendarDate(year, month, day)
        }
        gregorian.clear()
        gregorian.set(year, month, day)
        jalali.timeInMillis = gregorian.timeInMillis
        return CalendarDate(jalali.get(IcuCalendar.YEAR), jalali.get(IcuCalendar.MONTH),
                jalali.get(IcuCalendar.DAY_OF_MONTH))
    }

    fun toGregorian(year: Int, month: Int, day: Int): CalendarDate {
        if (!isJalali) {
            return CalendarDate(year, month, day)
        }
        jalali.clear()
        jalali.set(year, month, day)
        gregorian.timeInMillis = jalali.timeInMillis
        return CalendarDate(gregorian.get(Calendar.YEAR), gregorian.get(Calendar.MONTH),
                gregorian.get(Calendar.DAY_OF_MONTH))
    }
}
