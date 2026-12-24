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

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

import android.icu.util.Calendar as IcuCalendar

/**
 * The monthly periods and the years of the calendar chosen for the app. A first day of month
 * counts days of that calendar.
 */
object CalendarPeriods {

    /**
     * The last millisecond of the monthly period that holds the date.
     */
    @JvmStatic
    fun getMonthlyPeriodEnd(date: Date, firstDayOfMonth: Int): Date {
        if (!isJalali()) {
            return DateUtils.getMonthlyPeriodEnd(date, firstDayOfMonth)
        }
        val calendar = JalaliDateFormat.getCalendar(date)
        val currentDayOfMonth = calendar.get(IcuCalendar.DAY_OF_MONTH)
        var daysToNextFirstDay = firstDayOfMonth - currentDayOfMonth
        if (currentDayOfMonth >= firstDayOfMonth) {
            daysToNextFirstDay += calendar.getActualMaximum(IcuCalendar.DAY_OF_MONTH)
        }
        return getEndOfDay(date, daysToNextFirstDay - 1)
    }

    /**
     * The first millisecond of the monthly period that holds the date: always one millisecond
     * after the previous period's end.
     */
    @JvmStatic
    fun getMonthlyPeriodStart(date: Date, firstDayOfMonth: Int): Date {
        if (!isJalali()) {
            return DateUtils.getMonthlyPeriodStart(date, firstDayOfMonth)
        }
        val firstDay = getNoonOfTheMonthlyPeriodFirstDay(date, firstDayOfMonth)
        return Date(getEndOfDay(firstDay, -1).time + 1)
    }

    @JvmStatic
    fun getNoonOfTheMonthlyPeriodFirstDay(date: Date, firstDayOfMonth: Int): Date {
        if (!isJalali()) {
            return DateUtils.getNoonOfTheMonthlyPeriodFirstDay(date, firstDayOfMonth)
        }
        val calendar = JalaliDateFormat.getCalendar(date)
        val currentDayOfMonth = calendar.get(IcuCalendar.DAY_OF_MONTH)
        var daysSinceFirstDay = currentDayOfMonth - firstDayOfMonth
        if (currentDayOfMonth < firstDayOfMonth) {
            calendar.add(IcuCalendar.MONTH, -1)
            daysSinceFirstDay += calendar.getActualMaximum(IcuCalendar.DAY_OF_MONTH)
        }
        return getNoon(date, -daysSinceFirstDay)
    }

    /**
     * Noon of the last calendar day of the monthly period that holds the date, inside that day
     * even where its last hour is skipped and the period's end falls on the day after.
     */
    @JvmStatic
    fun getNoonOfTheMonthlyPeriodLastDay(date: Date, firstDayOfMonth: Int): Date {
        val firstDay = getNoonOfTheMonthlyPeriodFirstDay(date, firstDayOfMonth)
        return DateUtils.getNoonOfTheDayBefore(Date(getMonthlyPeriodEnd(firstDay, firstDayOfMonth).time + 1))
    }

    /**
     * The first millisecond of the year that holds the date: always one millisecond after the
     * previous year's end.
     */
    @JvmStatic
    fun getYearStart(date: Date): Date {
        val dayOfYear = if (isJalali()) {
            JalaliDateFormat.getCalendar(date).get(IcuCalendar.DAY_OF_YEAR)
        } else {
            DateUtils.getCalendar(date).get(Calendar.DAY_OF_YEAR)
        }
        return Date(getEndOfDay(date, -dayOfYear).time + 1)
    }

    /**
     * The last millisecond of the year that holds the date.
     */
    @JvmStatic
    fun getYearEnd(date: Date): Date {
        if (isJalali()) {
            val calendar = JalaliDateFormat.getCalendar(date)
            return getEndOfDay(date, calendar.getActualMaximum(IcuCalendar.DAY_OF_YEAR) - calendar.get(IcuCalendar.DAY_OF_YEAR))
        }
        val calendar = DateUtils.getCalendar(date)
        return getEndOfDay(date, calendar.getActualMaximum(Calendar.DAY_OF_YEAR) - calendar.get(Calendar.DAY_OF_YEAR))
    }

    /**
     * The same day of the next month at the same time of day, or that month's last day when it
     * has no such day.
     */
    @JvmStatic
    fun getSameDayOfNextMonth(date: Date): Date {
        val calendar = DateUtils.getCalendar(date)
        if (!isJalali()) {
            return DateUtils.addMonths(calendar, 1)
        }
        val jalaliCalendar = JalaliDateFormat.getCalendar(date)
        val start = jalaliCalendar.timeInMillis
        jalaliCalendar.add(IcuCalendar.MONTH, 1)
        val days = TimeUnit.MILLISECONDS.toDays(jalaliCalendar.timeInMillis - start)
        return DateUtils.addDays(calendar, days.toInt())
    }

    private fun isJalali(): Boolean {
        return PreferenceManager.getCurrentCalendar() == PreferenceManager.CALENDAR_JALALI
    }

    private fun getNoon(date: Date, daysLater: Int): Date {
        val calendar = DateUtils.getCalendar(date)
        DateUtils.setTime(calendar, 12, 0, 0, 0)
        return DateUtils.addDays(calendar, daysLater)
    }

    private fun getEndOfDay(date: Date, daysLater: Int): Date {
        return DateUtils.setTime(getNoon(date, daysLater), 23, 59, 59, 999)
    }
}
