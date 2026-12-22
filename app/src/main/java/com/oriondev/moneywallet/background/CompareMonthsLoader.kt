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

package com.oriondev.moneywallet.background

import android.content.Context
import android.net.Uri

import com.oriondev.moneywallet.model.CategoryMoney
import com.oriondev.moneywallet.model.CompareMonthsData
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CalendarPeriods
import com.oriondev.moneywallet.utils.DateUtils

import java.text.Collator
import java.util.Date
import java.util.TreeMap

class CompareMonthsLoader : AbstractGenericLoader<CompareMonthsData> {

    private val mMonthsBack: Int
    private val mCount: Int
    private val mIncomes: Boolean

    constructor(context: Context, monthsBack: Int, count: Int, incomes: Boolean) : super(context) {
        mMonthsBack = monthsBack
        mCount = count
        mIncomes = incomes
    }

    override fun getObservedUri(): Uri? {
        return DataContentProvider.CONTENT_ALL
    }

    override fun loadInBackground(): CompareMonthsData? {
        val now = Date()
        val months = buildMonths(now, PreferenceManager.getFirstDayOfMonth())
        val sameDays = if (months[0].running) DateUtils.getCalendarDaysBetween(months[0].start, now) + 1 else 0
        val sections: MutableMap<String, MutableMap<Long, Tally>> = TreeMap()
        for (index in months.indices) {
            val month = months[index]
            val full = ReportedCategoryTotals.read(context, month.start, month.end, mIncomes)
            tally(sections, full, index, true, sameDays == 0)
            if (sameDays > 0 && index > 0) {
                val window = ReportedCategoryTotals.read(context, month.start,
                        DateUtils.getEndOfDayWithinPeriod(month.start, month.end, sameDays), mIncomes)
                tally(sections, window, index, false, true)
            }
        }
        val collator = Collator.getInstance()
        val result: MutableList<CompareMonthsData.Section> = ArrayList()
        for (entry in sections.entries) {
            val total = Tally(0L, null, mCount)
            for (parent in entry.value.values) {
                for (index in 0 until mCount) {
                    total.amounts[index] += parent.amounts[index]
                    total.compared[index] += parent.compared[index]
                }
            }
            result.add(CompareMonthsData.Section(entry.key, toRows(entry.value.values, collator), toRow(total, collator)))
        }
        return CompareMonthsData(months, sameDays, result)
    }

    private fun buildMonths(now: Date, firstDayOfMonth: Int): List<CompareMonthsData.Month> {
        var anchor = CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(now, firstDayOfMonth)
        repeat(mMonthsBack) {
            anchor = CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(DateUtils.getNoonOfTheDayBefore(anchor), firstDayOfMonth)
        }
        val months: MutableList<CompareMonthsData.Month> = ArrayList()
        for (index in 0 until mCount) {
            val end = CalendarPeriods.getMonthlyPeriodEnd(anchor, firstDayOfMonth)
            months.add(CompareMonthsData.Month(CalendarPeriods.getMonthlyPeriodStart(anchor, firstDayOfMonth), end,
                    DateUtils.isAfterEqual(end, now)))
            anchor = CalendarPeriods.getNoonOfTheMonthlyPeriodFirstDay(DateUtils.getNoonOfTheDayBefore(anchor), firstDayOfMonth)
        }
        return months
    }

    private fun tally(sections: MutableMap<String, MutableMap<Long, Tally>>, categories: List<CategoryMoney>,
                      index: Int, shown: Boolean, compared: Boolean) {
        for (category in categories) {
            for (entry in category.getMoney().currencyMoneys.entries) {
                val parent = parentOf(sections, entry.key, category)
                parent.add(index, entry.value, shown, compared)
                if (category.getChildren().isEmpty()) {
                    parent.childOf(category).add(index, entry.value, shown, compared)
                }
            }
            for (child in category.getChildren()) {
                for (entry in child.getMoney().currencyMoneys.entries) {
                    parentOf(sections, entry.key, category).childOf(child).add(index, entry.value, shown, compared)
                }
            }
        }
    }

    private fun parentOf(sections: MutableMap<String, MutableMap<Long, Tally>>, currency: String?,
                         category: CategoryMoney): Tally {
        val section = sections.getOrPut(currency.orEmpty()) { HashMap() }
        return section.getOrPut(category.getId()) { Tally(category.getId(), category.getName(), mCount) }
    }

    private fun toRows(tallies: Collection<Tally>, collator: Collator): List<CompareMonthsData.Row> {
        return tallies.filter { tally -> tally.amounts.any { it != 0L } }
                .sortedWith(Comparator<Tally> { left, right ->
                    val byNewest = right.amounts[0].compareTo(left.amounts[0])
                    if (byNewest != 0) byNewest else collator.compare(left.name.orEmpty(), right.name.orEmpty())
                })
                .map { toRow(it, collator) }
    }

    private fun toRow(tally: Tally, collator: Collator): CompareMonthsData.Row {
        var children = toRows(tally.children.values, collator)
        if (children.size == 1 && children[0].id == tally.id) {
            children = emptyList()
        }
        var earlier = 0L
        for (index in 1 until mCount) {
            earlier += tally.compared[index]
        }
        val average = Math.round(earlier.toDouble() / (mCount - 1))
        val change = tally.amounts[0] - average
        val percent = if (average == 0L) null else change.toDouble() / average
        return CompareMonthsData.Row(tally.id, tally.name, tally.amounts, average, change, percent, children)
    }

    private class Tally(val id: Long, val name: String?, count: Int) {

        val amounts = LongArray(count)
        val compared = LongArray(count)
        val children: MutableMap<Long, Tally> = HashMap()

        fun add(index: Int, money: Long, shown: Boolean, compared: Boolean) {
            if (shown) {
                amounts[index] += money
            }
            if (compared) {
                this.compared[index] += money
            }
        }

        fun childOf(category: CategoryMoney): Tally {
            return children.getOrPut(category.getId()) { Tally(category.getId(), category.getName(), amounts.size) }
        }
    }
}
