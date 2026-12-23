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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import androidx.annotation.VisibleForTesting

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.DateRangeHeader
import com.oriondev.moneywallet.ui.view.calendar.MonthGridView
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.JalaliDateFormat

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Arrays
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Days on or after one day, on or before it, or between two, picked on a month grid or from a
 * preset. Days are stored as yyyy-MM-dd with ASCII digits, whatever the locale.
 */
class DateSearchEditorFragment : SearchEditorFragment() {

    companion object {

        private const val SS_CHOICE = "DateSearchEditorFragment::SavedState::Choice"
        private const val SS_FIRST = "DateSearchEditorFragment::SavedState::First"
        private const val SS_SECOND = "DateSearchEditorFragment::SavedState::Second"
        private const val SS_FOCUS_TO = "DateSearchEditorFragment::SavedState::FocusTo"
        private const val SS_MONTH = "DateSearchEditorFragment::SavedState::Month"
        private const val SS_YEARS = "DateSearchEditorFragment::SavedState::Years"

        private const val AFTER = 0
        private const val BEFORE = 1
        private const val BETWEEN = 2

        // in the order of the choices above
        private val CHOICE_CHIP_IDS = intArrayOf(R.id.search_date_after_chip,
                R.id.search_date_before_chip, R.id.search_date_between_chip)

        private const val THIS_MONTH = 0
        private const val LAST_MONTH = 1
        private const val LAST_30_DAYS = 2
        private const val THIS_YEAR = 3

        // in the order of the presets above
        private val PRESET_CHIP_IDS = intArrayOf(R.id.search_date_this_month_chip,
                R.id.search_date_last_month_chip, R.id.search_date_last_30_days_chip,
                R.id.search_date_this_year_chip)
        private val PRESET_NAMES = intArrayOf(R.string.search_date_this_month,
                R.string.search_date_last_month, R.string.search_date_last_30_days,
                R.string.search_date_this_year)

        /**
         * Today, in milliseconds, for tests, or null for the clock.
         */
        @VisibleForTesting
        @JvmField
        internal var sToday: Long? = null

        private fun indexOf(ids: IntArray, id: Int): Int {
            for (i in 0 until ids.size) {
                if (ids[i] == id) {
                    return i
                }
            }
            throw IllegalStateException("No choice is checked")
        }

        private fun getOrdered(from: String, to: String): Array<String> {
            return if (from.compareTo(to) > 0) arrayOf(to, from) else arrayOf(from, to)
        }

        /*package-local*/ private fun today(): Calendar {
            val today = Calendar.getInstance()
            if (sToday != null) {
                today.setTimeInMillis(sToday!!)
            }
            DateUtils.setTime(today, 0, 0, 0, 0)
            return today
        }

        /**
         * @return the first and the last day of the preset, as yyyy-MM-dd. The months follow the
         *         first day of the month setting, as the transaction list's month headers do.
         */
        /*package-local*/ private fun getPresetRange(preset: Int, today: Calendar): Array<String> {
            val from: Date?
            val to: Date?
            when (preset) {
                THIS_MONTH, LAST_MONTH -> {
                    var month = DateRangeHeader(Group.MONTHLY, null, null, today.time)
                    if (preset == LAST_MONTH) {
                        val before = DateUtils.addDays(DateUtils.getCalendar(month.startDate), -1)
                        month = DateRangeHeader(Group.MONTHLY, null, null, before)
                    }
                    from = month.startDate
                    to = month.endDate
                }
                LAST_30_DAYS -> {
                    to = today.time
                    from = DateUtils.addDays(today.clone() as Calendar, -29)
                }
                else -> {
                    val year = DateRangeHeader(Group.YEARLY, null, null, today.time)
                    from = year.startDate
                    to = year.endDate
                }
            }
            return arrayOf(DateUtils.getSQLDateString(from), DateUtils.getSQLDateString(to))
        }

        /**
         * @return the chip text for the days, or null when neither end is set.
         */
        /*package-local*/ internal fun getValue(context: Context, from: String?, to: String?): String? {
            val today = today()
            if (from != null && to != null) {
                val range = getOrdered(from, to)
                for (i in 0 until PRESET_NAMES.size) {
                    if (Arrays.equals(range, getPresetRange(i, today))) {
                        return context.getString(PRESET_NAMES[i])
                    }
                }
                return context.getString(R.string.search_value_date_between, formatDay(range[0], today), formatDay(range[1], today))
            }
            if (from != null) {
                return context.getString(R.string.search_value_date_after, formatDay(from, today))
            }
            if (to != null) {
                return context.getString(R.string.search_value_date_before, formatDay(to, today))
            }
            return null
        }

        /**
         * The locale's own month and day, with the year when it is not this one.
         */
        private fun formatDay(day: String, today: Calendar): String {
            val date = DateUtils.getDateFromSQLDateString(day)
            if (PreferenceManager.getCurrentCalendar() == PreferenceManager.CALENDAR_JALALI) {
                return if (JalaliDateFormat.isSameYear(date, today.time)) JalaliDateFormat.getShortDay(date) else JalaliDateFormat.getShortDayWithYear(date)
            }
            val thisYear = DateUtils.getCalendar(date).get(Calendar.YEAR) == today.get(Calendar.YEAR)
            val locale = Locale.getDefault()
            return SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, if (thisYear) "MMMd" else "yMMMd"), locale).format(date)
        }
    }

    private var mChoice: Int = 0

    /**
     * The one day of On or after and On or before, or the From day of Between, as yyyy-MM-dd.
     */
    private var mFirst: String? = null

    /**
     * The To day of Between.
     */
    private var mSecond: String? = null

    private var mFocusTo: Boolean = false

    private var mChoiceChipGroup: ChipGroup? = null
    private var mPresetChipGroup: ChipGroup? = null
    private var mFromBox: View? = null
    private var mFromLabelTextView: TextView? = null
    private var mFromTextView: TextView? = null
    private var mToBox: View? = null
    private var mToTextView: TextView? = null
    private var mMonthGridView: MonthGridView? = null
    private var mDoneButton: View? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_search_editor_date, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mChoiceChipGroup = view.findViewById<ChipGroup>(R.id.search_date_choice_chip_group)
        mPresetChipGroup = view.findViewById<ChipGroup>(R.id.search_date_preset_chip_group)
        mFromBox = view.findViewById<View>(R.id.search_date_from_box)
        mFromLabelTextView = view.findViewById<TextView>(R.id.search_date_from_label_text_view)
        mFromTextView = view.findViewById<TextView>(R.id.search_date_from_text_view)
        mToBox = view.findViewById<View>(R.id.search_date_to_box)
        mToTextView = view.findViewById<TextView>(R.id.search_date_to_text_view)
        mMonthGridView = view.findViewById<MonthGridView>(R.id.search_date_month_grid_view)
        mDoneButton = view.findViewById<View>(R.id.search_date_done_button)
        if (savedInstanceState != null) {
            mChoice = savedInstanceState.getInt(SS_CHOICE)
            mFirst = savedInstanceState.getString(SS_FIRST)
            mSecond = savedInstanceState.getString(SS_SECOND)
            mFocusTo = savedInstanceState.getBoolean(SS_FOCUS_TO)
            mMonthGridView!!.yearsShown = savedInstanceState.getBoolean(SS_YEARS)
        } else {
            val from = getFilter()!!.getDateFrom()
            val to = getFilter()!!.getDateTo()
            if (from != null && to != null) {
                mChoice = BETWEEN
                mFirst = from
                mSecond = to
            } else if (to != null) {
                mChoice = BEFORE
                mFirst = to
            } else {
                mChoice = AFTER
                mFirst = from
            }
        }
        mMonthGridView!!.showMonth(savedInstanceState?.getString(SS_MONTH) ?: mFirst ?: DateUtils.getSQLDateString(today().time))
        mChoiceChipGroup!!.check(CHOICE_CHIP_IDS[mChoice])
        styleChoices(mChoiceChipGroup)
        styleChoices(mPresetChipGroup)
        mChoiceChipGroup!!.setOnCheckedStateChangeListener { group, checkedIds -> onChoiceChanged(indexOf(CHOICE_CHIP_IDS, group.checkedChipId)) }
        for (i in 0 until PRESET_CHIP_IDS.size) {
            val preset = i
            view.findViewById<View>(PRESET_CHIP_IDS[i]).setOnClickListener { v -> applyPreset(preset) }
        }
        mFromBox!!.setOnClickListener { v -> onBoxClick(false) }
        mToBox!!.setOnClickListener { v -> onBoxClick(true) }
        mMonthGridView!!.today = { today() }
        mMonthGridView!!.onDayClick = { day -> onDayClick(day) }
        mDoneButton!!.setOnClickListener { v -> close() }
        (mDoneButton as TextView).setTextColor(ThemedDialog.getAccentColor())
        bindClear(view, { getFilter()!!.setDates(null, null) })
        bind()
    }

    private fun onChoiceChanged(choice: Int) {
        if (choice == mChoice) {
            return
        }
        mChoice = choice
        mSecond = null
        mFocusTo = choice == BETWEEN && mFirst != null
        mMonthGridView!!.yearsShown = false
        apply()
    }

    private fun applyPreset(preset: Int) {
        val range = getPresetRange(preset, today())
        mChoice = BETWEEN
        mChoiceChipGroup!!.check(R.id.search_date_between_chip)
        mFirst = range[0]
        mSecond = range[1]
        mFocusTo = false
        mMonthGridView!!.showMonth(range[0])
        mMonthGridView!!.yearsShown = false
        apply()
    }

    private fun onBoxClick(to: Boolean) {
        if (mChoice == BETWEEN) {
            mFocusTo = to
        }
        val day = if (to) mSecond else mFirst
        if (day != null) {
            mMonthGridView!!.showMonth(day)
        }
        mMonthGridView!!.yearsShown = false
        bind()
    }

    private fun onDayClick(day: String) {
        if (mChoice == BETWEEN && mFocusTo) {
            mSecond = day
        } else {
            mFirst = day
        }
        if (mChoice == BETWEEN) {
            mFocusTo = !mFocusTo
        }
        apply()
    }

    private fun apply() {
        if (mChoice == AFTER) {
            getFilter()!!.setDates(mFirst, null)
        } else if (mChoice == BEFORE) {
            getFilter()!!.setDates(null, mFirst)
        } else if (mFirst != null && mSecond != null) {
            getFilter()!!.setDates(mFirst, mSecond)
        } else {
            getFilter()!!.setDates(null, null)
        }
        onFilterChanged()
        bind()
    }

    private fun bind() {
        val between = mChoice == BETWEEN
        mFromLabelTextView!!.setText(if (between) R.string.search_date_from else R.string.search_type_date)
        mToBox!!.setVisibility(if (between) View.VISIBLE else View.GONE)
        mDoneButton!!.setVisibility(if (between) View.VISIBLE else View.GONE)
        bindBox(mFromBox, mFromTextView, mFirst, between && !mFocusTo)
        bindBox(mToBox, mToTextView, mSecond, between && mFocusTo)
        val from = getFilter()!!.getDateFrom()
        val to = getFilter()!!.getDateTo()
        val range: Array<String>? = if (from != null && to != null) getOrdered(from, to) else null
        val today = today()
        for (i in 0 until PRESET_CHIP_IDS.size) {
            mPresetChipGroup!!.findViewById<Chip>(PRESET_CHIP_IDS[i]).setChecked(range != null && Arrays.equals(range, getPresetRange(i, today)))
        }
        mMonthGridView!!.bind(mFirst, mSecond, between)
    }

    private fun bindBox(box: View?, textView: TextView?, day: String?, focused: Boolean) {
        val theme: ITheme = ThemeEngine.getTheme()
        textView!!.setText(if (day != null) mMonthGridView!!.getDayFormat(DateFormat.MEDIUM)(DateUtils.getDateFromSQLDateString(day)) else getString(R.string.hint_search_date))
        textView.setTextColor(if (day != null) theme.textColorPrimary else theme.hintTextColor)
        val outline = GradientDrawable()
        outline.setCornerRadius(mMonthGridView!!.dp(4f))
        outline.setStroke(Math.round(mMonthGridView!!.dp(if (focused) 2f else 1f)), if (focused) ThemedDialog.getAccentColor()
        else theme.getBestHintColor(theme.colorWindowForeground))
        val mask = GradientDrawable()
        mask.setCornerRadius(mMonthGridView!!.dp(4f))
        mask.setColor(Color.WHITE)
        box!!.setBackground(mMonthGridView!!.withFocus(outline, mask))
        box.setSelected(focused)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SS_CHOICE, mChoice)
        outState.putString(SS_FIRST, mFirst)
        outState.putString(SS_SECOND, mSecond)
        outState.putBoolean(SS_FOCUS_TO, mFocusTo)
        outState.putString(SS_MONTH, mMonthGridView!!.getFirstDay())
        outState.putBoolean(SS_YEARS, mMonthGridView!!.yearsShown)
    }
}
