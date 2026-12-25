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

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale

import org.dmfs.rfc5545.DateTime
import org.dmfs.rfc5545.recur.Freq
import org.dmfs.rfc5545.recur.InvalidRecurrenceRuleException
import org.dmfs.rfc5545.recur.RecurrenceRule

/**
 * A stored repeat rule: the text of an RFC 5545 rule, behind `RSCALE=PERSIAN;` when it counts
 * Jalali months or years. A Jalali rule is monthly or yearly and names its day, and a yearly one
 * its month too. In a month without that day it falls on the last day.
 */
class RepeatRule private constructor(val recurrenceRule: RecurrenceRule, val isJalali: Boolean) {

    constructor(recurrenceRule: RecurrenceRule) : this(recurrenceRule, false)

    @Throws(InvalidRecurrenceRuleException::class)
    constructor(text: String?) : this(RecurrenceRule(text?.removePrefix(JALALI_MARK)), text != null && text.startsWith(JALALI_MARK)) {
        if (isJalali && !namesItsDay()) {
            throw InvalidRecurrenceRuleException("Not a monthly or yearly Jalali rule that names its day: $text")
        }
    }

    fun iterator(seed: DateTime): Iterator<DateTime> {
        return if (isJalali) getJalaliInstances(seed).iterator() else recurrenceRule.iterator(seed)
    }

    override fun toString(): String {
        return if (isJalali) JALALI_MARK + recurrenceRule else recurrenceRule.toString()
    }

    private fun namesItsDay(): Boolean {
        return when (recurrenceRule.freq) {
            Freq.MONTHLY -> getSingleValue(RecurrenceRule.Part.BYMONTHDAY) != null
            Freq.YEARLY -> getSingleValue(RecurrenceRule.Part.BYMONTHDAY) != null
                    && getSingleValue(RecurrenceRule.Part.BYMONTH) != null
            else -> false
        }
    }

    private fun getSingleValue(part: RecurrenceRule.Part): Int? {
        return recurrenceRule.getByPart(part)?.singleOrNull()
    }

    private fun getJalaliInstances(seed: DateTime): Sequence<DateTime> {
        val calendar = Calendar.getInstance(TimeZone.GMT_ZONE, ULocale("@calendar=persian"))
        calendar.timeInMillis = seed.timestamp
        val isYearly = recurrenceRule.freq == Freq.YEARLY
        val month = if (isYearly) getSingleValue(RecurrenceRule.Part.BYMONTH)!! else calendar.get(Calendar.MONTH)
        val day = getSingleValue(RecurrenceRule.Part.BYMONTHDAY)!!
        val firstMonth = calendar.get(Calendar.YEAR) * MONTHS_IN_YEAR + month
        val step = recurrenceRule.interval * (if (isYearly) MONTHS_IN_YEAR else 1L)
        val until: DateTime? = recurrenceRule.until
        val count: Int? = recurrenceRule.count
        val instances = generateSequence(firstMonth) { it + step }
                .takeWhile { it < LAST_YEAR * MONTHS_IN_YEAR }
                .map { getInstance(calendar, it, day) }
                .dropWhile { it.before(seed) }
                .takeWhile { until == null || !it.after(until) }
        return if (count != null) instances.take(count) else instances
    }

    private fun getInstance(calendar: Calendar, month: Long, day: Int): DateTime {
        calendar.clear()
        calendar.set((month / MONTHS_IN_YEAR).toInt(), (month % MONTHS_IN_YEAR).toInt(), 1)
        calendar.set(Calendar.DAY_OF_MONTH, minOf(day, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
        return DateTime(calendar.timeInMillis).toAllDay()
    }

    companion object {

        const val JALALI_MARK = "RSCALE=PERSIAN;"

        private const val MONTHS_IN_YEAR = 12L

        private const val LAST_YEAR = 9000L

        /**
         * The Jalali rule with the parts of `recurrenceRule`, whose days and months are Jalali ones.
         */
        @Throws(InvalidRecurrenceRuleException::class)
        fun createJalali(recurrenceRule: RecurrenceRule): RepeatRule {
            return RepeatRule("$JALALI_MARK$recurrenceRule;SKIP=BACKWARD")
        }
    }
}
