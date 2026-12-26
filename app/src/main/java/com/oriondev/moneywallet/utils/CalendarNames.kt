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

import android.icu.text.DisplayContext
import android.icu.text.LocaleDisplayNames
import android.icu.util.ULocale

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import java.util.Locale

object CalendarNames {

    private const val CALENDAR_KEYWORD = "calendar"
    private const val PERSIAN_CALENDAR = "persian"
    private const val GREGORIAN_CALENDAR = "gregorian"

    fun getName(calendar: Int): String {
        val type = if (calendar == PreferenceManager.CALENDAR_JALALI) PERSIAN_CALENDAR else GREGORIAN_CALENDAR
        return LocaleDisplayNames.getInstance(ULocale.forLocale(Locale.getDefault()),
                DisplayContext.CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE)
                .keyValueDisplayName(CALENDAR_KEYWORD, type)
    }
}
