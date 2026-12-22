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

import org.mockito.Mockito.CALLS_REAL_METHODS
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.Mockito.withSettings

import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar

object FixedClock {

    /**
     * The result of the block, run with `Date()` and `Calendar.getInstance()` answering the given
     * moment on this thread. SQLite keeps its own clock.
     */
    fun <T> at(now: Date, block: () -> T): T {
        val millis = now.time
        mockStatic(Calendar::class.java, CALLS_REAL_METHODS).use { calendars ->
            calendars.`when`<Calendar> { Calendar.getInstance() }.thenAnswer {
                val calendar = GregorianCalendar()
                calendar.timeInMillis = millis
                calendar
            }
            val dateSettings = withSettings().defaultAnswer(CALLS_REAL_METHODS).stubOnly()
            mockConstruction(Date::class.java, dateSettings) { date, context ->
                date.time = context.arguments().firstOrNull() as Long? ?: millis
            }.use {
                return block()
            }
        }
    }
}
