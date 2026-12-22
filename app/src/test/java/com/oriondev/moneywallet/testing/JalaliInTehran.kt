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

package com.oriondev.moneywallet.testing

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import java.util.Locale
import java.util.TimeZone

object JalaliInTehran {

    fun run(block: () -> Unit) {
        val systemTimeZone = TimeZone.getDefault()
        val systemLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        Locale.setDefault(Locale.US)
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        try {
            block()
        } finally {
            PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
            TimeZone.setDefault(systemTimeZone)
            Locale.setDefault(systemLocale)
        }
    }
}
