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

import android.icu.text.DateFormat
import android.icu.text.DateIntervalFormat
import android.icu.text.DateIntervalInfo
import android.icu.text.DateTimePatternGenerator
import android.icu.text.SimpleDateFormat
import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale

import java.text.FieldPosition
import java.text.MessageFormat
import java.util.Date
import java.util.Locale

object JalaliDateFormat {

    private const val CALENDAR_KEYWORD = "calendar"
    private const val PERSIAN_CALENDAR = "persian"
    private const val GREGORIAN_CALENDAR = "gregorian"

    private const val DAY_SKELETON = "MMMMd"
    private const val SHORT_DAY_SKELETON = "MMMd"
    private const val DAY_WITH_YEAR_SKELETON = "yMMMMd"
    private const val SHORT_DAY_WITH_YEAR_SKELETON = "yMMMd"
    private const val MONTH_WITH_YEAR_SKELETON = "MMMMy"

    private val ERA_FIELD = Regex("G | G$")

    fun getFormattedDate(date: Date, pattern: String): String {
        return format(getCalendar(date), pattern)
    }

    fun getShortDay(date: Date): String {
        return getFormattedDate(date, getDayPattern(SHORT_DAY_SKELETON))
    }

    fun getShortDayWithYear(date: Date): String {
        return getFormattedDate(date, getDayPattern(SHORT_DAY_WITH_YEAR_SKELETON))
    }

    fun getMonthWithYear(date: Date): String {
        return getFormattedDate(date, getDayPattern(MONTH_WITH_YEAR_SKELETON))
    }

    /**
     * The locale's own date pattern in a style of DateFormat, with one formatter for every day it
     * is given.
     */
    fun getDayFormat(style: Int): (Date) -> String {
        val pattern = (DateFormat.getDateInstance(style, getLocale(GREGORIAN_CALENDAR)) as SimpleDateFormat).toPattern()
        val format = getFormat(pattern.replace(ERA_FIELD, ""))
        return { date -> format.format(getCalendar(date).time) }
    }

    fun isSameYear(first: Date, second: Date): Boolean {
        return isSameYear(getCalendar(first), getCalendar(second))
    }

    /**
     * The days from start to end, or the one day when they are the same. An end at exactly
     * midnight that is not also the start counts as the day before. The year is left out only
     * when both days are in the current Jalali year.
     */
    fun getDateRange(start: Date, end: Date): String {
        val firstDay = getCalendar(start)
        val lastDay = getCalendar(end)
        if (start.time != end.time && lastDay.get(Calendar.MILLISECONDS_IN_DAY) == 0) {
            lastDay.add(Calendar.DAY_OF_MONTH, -1)
        }
        val isCurrentYear = isSameYear(firstDay, lastDay) && isSameYear(firstDay, getToday())
        val pattern = getDayPattern(if (isCurrentYear) DAY_SKELETON else DAY_WITH_YEAR_SKELETON)
        if (isSameDay(firstDay, lastDay)) {
            return format(firstDay, pattern)
        }
        if (isCurrentYear) {
            return formatRangeWithoutYear(firstDay, lastDay)
        }
        val rangePattern = DateIntervalInfo(ULocale.forLocale(Locale.getDefault())).fallbackIntervalPattern
        return MessageFormat.format(rangePattern, format(firstDay, pattern), format(lastDay, pattern))
    }

    private fun format(calendar: Calendar, pattern: String): String {
        return getFormat(pattern).format(calendar.time)
    }

    private fun getFormat(pattern: String): SimpleDateFormat {
        val format = SimpleDateFormat(pattern, getLocale(PERSIAN_CALENDAR).toLocale())
        format.timeZone = TimeZone.GMT_ZONE
        return format
    }

    private fun formatRangeWithoutYear(firstDay: Calendar, lastDay: Calendar): String {
        return DateIntervalFormat.getInstance(DAY_SKELETON, getLocale(PERSIAN_CALENDAR))
                .format(firstDay, lastDay, StringBuffer(), FieldPosition(0)).toString()
    }

    private fun getDayPattern(skeleton: String): String {
        return DateTimePatternGenerator.getInstance(getLocale(GREGORIAN_CALENDAR))
                .getBestPattern(skeleton)
                .replace(ERA_FIELD, "")
    }

    private fun isSameYear(first: Calendar, second: Calendar): Boolean {
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
    }

    private fun isSameDay(first: Calendar, second: Calendar): Boolean {
        return isSameYear(first, second) && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
    }

    private fun getToday(): Calendar {
        return getCalendar(Calendar.getInstance().time)
    }

    internal fun getCalendar(date: Date): Calendar {
        val calendar = Calendar.getInstance(TimeZone.GMT_ZONE, getLocale(PERSIAN_CALENDAR))
        calendar.timeInMillis = date.time + java.util.TimeZone.getDefault().getOffset(date.time)
        return calendar
    }

    private fun getLocale(calendar: String): ULocale {
        return ULocale.forLocale(Locale.getDefault()).setKeywordValue(CALENDAR_KEYWORD, calendar)
    }
}
