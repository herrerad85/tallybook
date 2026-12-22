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

package com.oriondev.moneywallet.model

import java.util.Date

/**
 * Consecutive monthly periods, newest first, and per currency the categories with money in any
 * of them. Every amount array is indexed like [months]. The average is over every month after the
 * first, and when the first is still running each of those counts only its first [sameDays]
 * days, which is 0 when the first month is complete.
 */
class CompareMonthsData(val months: List<Month>, val sameDays: Int, val sections: List<Section>) {

    class Month(val start: Date, val end: Date, val running: Boolean)

    class Section(val currency: String, val rows: List<Row>, val total: Row)

    class Row(val id: Long, val name: String?, val amounts: LongArray, val average: Long, val change: Long,
              val percent: Double?, val children: List<Row>)
}
