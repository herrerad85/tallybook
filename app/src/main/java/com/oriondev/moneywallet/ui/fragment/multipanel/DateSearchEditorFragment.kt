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
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.icu.text.DateFormatSymbols
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView

import androidx.annotation.VisibleForTesting
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.OneShotPreDrawListener
import androidx.core.widget.ImageViewCompat

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.DateRangeHeader
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.DateUtils

import java.text.DateFormat
import java.text.NumberFormat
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

        private const val WEEKS = 6
        private const val DAYS_IN_WEEK = 7
        private const val FIRST_YEAR = 1970
        private const val YEARS_AFTER_THIS = 10
        private const val YEAR_COLUMNS = 4
        private const val CELL_HEIGHT_DP = 44f
        private const val RANGE_ALPHA = 0x3D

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

        private fun getMonth(year: Int, month: Int): Calendar {
            val calendar = Calendar.getInstance()
            calendar.clear()
            calendar.set(year, month, 1)
            return calendar
        }

        private fun getMonth(date: Date?): Calendar {
            val calendar = DateUtils.getCalendar(date)
            return getMonth(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH))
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

    /**
     * The first day of the month on screen.
     */
    private var mMonth: Calendar? = null

    private var mYearsShown: Boolean = false

    private var mChoiceChipGroup: ChipGroup? = null
    private var mPresetChipGroup: ChipGroup? = null
    private var mFromBox: View? = null
    private var mFromLabelTextView: TextView? = null
    private var mFromTextView: TextView? = null
    private var mToBox: View? = null
    private var mToTextView: TextView? = null
    private var mMonthTextView: TextView? = null
    private var mGrid: LinearLayout? = null
    private var mYearList: LinearLayout? = null
    private var mScrollView: ScrollView? = null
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
        mMonthTextView = view.findViewById<TextView>(R.id.search_date_month_text_view)
        mGrid = view.findViewById<LinearLayout>(R.id.search_date_grid)
        mYearList = view.findViewById<LinearLayout>(R.id.search_date_year_list)
        mScrollView = view.findViewById<ScrollView>(R.id.search_date_scroll_view)
        mDoneButton = view.findViewById<View>(R.id.search_date_done_button)
        if (savedInstanceState != null) {
            mChoice = savedInstanceState.getInt(SS_CHOICE)
            mFirst = savedInstanceState.getString(SS_FIRST)
            mSecond = savedInstanceState.getString(SS_SECOND)
            mFocusTo = savedInstanceState.getBoolean(SS_FOCUS_TO)
            val month = savedInstanceState.getInt(SS_MONTH)
            mMonth = getMonth(month / 12, month % 12)
            mYearsShown = savedInstanceState.getBoolean(SS_YEARS)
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
            mMonth = getMonth(if (mFirst != null) DateUtils.getDateFromSQLDateString(mFirst) else today().time)
        }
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
        val theme: ITheme = ThemeEngine.getTheme()
        val previous = view.findViewById<ImageView>(R.id.search_date_previous_button)
        val next = view.findViewById<ImageView>(R.id.search_date_next_button)
        ImageViewCompat.setImageTintList(previous, ColorStateList.valueOf(theme.iconColor))
        ImageViewCompat.setImageTintList(next, ColorStateList.valueOf(theme.iconColor))
        previous.setOnClickListener { v -> moveMonth(-1) }
        next.setOnClickListener { v -> moveMonth(1) }
        val expand = DrawableCompat.wrap(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_expand_more_black_24dp)!!).mutate()
        DrawableCompat.setTint(expand, theme.iconColor)
        mMonthTextView!!.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, expand, null)
        mMonthTextView!!.setTextColor(theme.textColorPrimary)
        mMonthTextView!!.setOnClickListener { v ->
            mYearsShown = !mYearsShown
            bindMonth()
        }
        mDoneButton!!.setOnClickListener { v -> close() }
        (mDoneButton as TextView).setTextColor(ThemedDialog.getAccentColor())
        bindClear(view, { getFilter()!!.setDates(null, null) })
        buildGrid()
        bind()
    }

    private fun onChoiceChanged(choice: Int) {
        if (choice == mChoice) {
            return
        }
        mChoice = choice
        mSecond = null
        mFocusTo = choice == BETWEEN && mFirst != null
        mYearsShown = false
        apply()
    }

    private fun applyPreset(preset: Int) {
        val range = getPresetRange(preset, today())
        mChoice = BETWEEN
        mChoiceChipGroup!!.check(R.id.search_date_between_chip)
        mFirst = range[0]
        mSecond = range[1]
        mFocusTo = false
        mMonth = getMonth(DateUtils.getDateFromSQLDateString(mFirst))
        mYearsShown = false
        apply()
    }

    private fun onBoxClick(to: Boolean) {
        if (mChoice == BETWEEN) {
            mFocusTo = to
        }
        val day = if (to) mSecond else mFirst
        if (day != null) {
            mMonth = getMonth(DateUtils.getDateFromSQLDateString(day))
        }
        mYearsShown = false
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

    private fun moveMonth(months: Int) {
        mMonth!!.add(Calendar.MONTH, months)
        mYearsShown = false
        bindMonth()
        mMonthTextView!!.announceForAccessibility(mMonthTextView!!.text)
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
        bindMonth()
    }

    private fun bindBox(box: View?, textView: TextView?, day: String?, focused: Boolean) {
        val theme: ITheme = ThemeEngine.getTheme()
        textView!!.setText(if (day != null) DateFormat.getDateInstance(DateFormat.MEDIUM).format(DateUtils.getDateFromSQLDateString(day)) else getString(R.string.hint_search_date))
        textView.setTextColor(if (day != null) theme.textColorPrimary else theme.hintTextColor)
        val outline = GradientDrawable()
        outline.setCornerRadius(dp(4f))
        outline.setStroke(Math.round(dp(if (focused) 2f else 1f)), if (focused) ThemedDialog.getAccentColor()
        else theme.getBestHintColor(theme.colorWindowForeground))
        val mask = GradientDrawable()
        mask.setCornerRadius(dp(4f))
        mask.setColor(Color.WHITE)
        box!!.setBackground(withFocus(outline, mask))
        box.setSelected(focused)
    }

    private fun bindMonth() {
        // in the time zone now in force, which can change while the editor is open
        mMonth = getMonth(mMonth!!.get(Calendar.YEAR), mMonth!!.get(Calendar.MONTH))
        val locale = Locale.getDefault()
        val title = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMMy"), locale).format(mMonth!!.time)
        mMonthTextView!!.setText(title)
        mMonthTextView!!.setContentDescription(getString(R.string.search_date_pick_year, title))
        mGrid!!.setVisibility(if (mYearsShown) View.GONE else View.VISIBLE)
        mYearList!!.setVisibility(if (mYearsShown) View.VISIBLE else View.GONE)
        if (mYearsShown) {
            bindYears()
        } else {
            bindGrid()
        }
    }

    /**
     * A row of weekday initials over six weeks of seven days.
     */
    private fun buildGrid() {
        val context: Context = requireContext()
        for (row in 0..WEEKS) {
            val line = LinearLayout(context)
            line.setBaselineAligned(false)
            for (column in 0 until DAYS_IN_WEEK) {
                val cell = TextView(context)
                cell.setGravity(Gravity.CENTER)
                if (row == 0) {
                    cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    cell.setTextColor(ThemeEngine.getTheme().textColorSecondary)
                    cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
                }
                // a minimum, not a fixed height, so a tall script at a large font is not cut
                cell.setMinHeight(Math.round(dp(if (row == 0) 32f else CELL_HEIGHT_DP)))
                line.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            }
            mGrid!!.addView(line)
        }
    }

    private fun bindGrid() {
        val theme: ITheme = ThemeEngine.getTheme()
        val accent = ThemedDialog.getAccentColor()
        val firstDayOfWeek = PreferenceManager.getFirstDayOfWeek()
        val initials = DateFormatSymbols.getInstance(Locale.getDefault()).getWeekdays(DateFormatSymbols.STANDALONE, DateFormatSymbols.NARROW)
        val header = mGrid!!.getChildAt(0) as ViewGroup
        for (column in 0 until DAYS_IN_WEEK) {
            (header.getChildAt(column) as TextView).setText(initials[(firstDayOfWeek - 1 + column) % DAYS_IN_WEEK + 1])
        }
        val between = mChoice == BETWEEN
        var low = mFirst
        var high = mSecond
        if (low != null && high != null && low.compareTo(high) > 0) {
            low = mSecond
            high = mFirst
        }
        val today = DateUtils.getSQLDateString(today().time)
        val digits = NumberFormat.getIntegerInstance()
        val description = DateFormat.getDateInstance(DateFormat.FULL)
        val day = mMonth!!.clone() as Calendar
        day.add(Calendar.DAY_OF_MONTH, -((day.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + DAYS_IN_WEEK) % DAYS_IN_WEEK))
        for (row in 1..WEEKS) {
            val line = mGrid!!.getChildAt(row) as ViewGroup
            for (column in 0 until DAYS_IN_WEEK) {
                val cell = line.getChildAt(column) as TextView
                if (day.get(Calendar.MONTH) != mMonth!!.get(Calendar.MONTH)) {
                    cell.setText(null)
                    cell.setBackground(null)
                    cell.setContentDescription(null)
                    cell.setOnClickListener(null)
                    cell.setClickable(false)
                    cell.setFocusable(false)
                    cell.setSelected(false)
                    cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
                } else {
                    val date = DateUtils.getSQLDateString(day.time)
                    val end = date == mFirst || (between && date == mSecond)
                    val inside = between && low != null && high != null && date.compareTo(low) > 0 && date.compareTo(high) < 0
                    var background: Drawable? = if (end) getPill(accent, 0) else if (inside) GradientDrawable() else null
                    if (inside) {
                        (background as GradientDrawable).setColor(ColorUtils.setAlphaComponent(accent, RANGE_ALPHA))
                    }
                    if (!end && date == today) {
                        val outline: Drawable = getPill(0, accent)
                        background = if (background != null) LayerDrawable(arrayOf(background, outline)) else outline
                    }
                    cell.setText(digits.format(day.get(Calendar.DAY_OF_MONTH).toLong()))
                    cell.setTextColor(if (end) theme.getBestTextColor(accent) else theme.textColorPrimary)
                    cell.setBackground(withFocus(background, getPill(Color.WHITE, 0)))
                    cell.setContentDescription(description.format(day.time))
                    cell.setSelected(end)
                    cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO)
                    cell.setOnClickListener { v -> onDayClick(date) }
                    cell.setFocusable(true)
                }
                day.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
    }

    /**
     * From 1970 to ten years after this one, scrolled to the year on screen.
     */
    private fun bindYears() {
        val context: Context = requireContext()
        val theme: ITheme = ThemeEngine.getTheme()
        val accent = ThemedDialog.getAccentColor()
        val digits = NumberFormat.getIntegerInstance()
        digits.setGroupingUsed(false)
        val shown = mMonth!!.get(Calendar.YEAR)
        val last = today().get(Calendar.YEAR) + YEARS_AFTER_THIS
        mYearList!!.removeAllViews()
        var line: LinearLayout? = null
        var selected: View? = null
        for (year in FIRST_YEAR..last) {
            if ((year - FIRST_YEAR) % YEAR_COLUMNS == 0) {
                line = LinearLayout(context)
                mYearList!!.addView(line)
            }
            val cell = TextView(context)
            cell.setGravity(Gravity.CENTER)
            cell.setText(digits.format(year.toLong()))
            val current = year == shown
            cell.setTextColor(if (current) theme.getBestTextColor(accent) else theme.textColorPrimary)
            cell.setBackground(withFocus(if (current) getPill(accent, 0) else null, getPill(Color.WHITE, 0)))
            cell.setSelected(current)
            cell.setFocusable(true)
            val picked = year
            cell.setOnClickListener { v ->
                // the list hides with the focused year in it, so hand focus to the title
                val accessibilityFocused = v.createAccessibilityNodeInfo().isAccessibilityFocused
                if (v.isFocused) {
                    mMonthTextView!!.requestFocus()
                }
                mMonth!!.set(Calendar.YEAR, picked)
                mYearsShown = false
                bindMonth()
                // a short editor is left scrolled past the title once the list hides
                mMonthTextView!!.requestRectangleOnScreen(Rect(0, 0, mMonthTextView!!.width, mMonthTextView!!.height), true)
                // after the bind, so the new month is what is read out
                if (accessibilityFocused) {
                    mMonthTextView!!.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
                }
            }
            cell.setMinHeight(Math.round(dp(48f)))
            line!!.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            if (current) {
                selected = cell
            }
        }
        while (line!!.childCount < YEAR_COLUMNS) {
            // a filler of any other height sets the row to its own
            line.addView(Space(context), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
        if (selected != null) {
            val target: View = selected
            val scrollView: ScrollView? = mScrollView
            // read now, Robolectric has cleared it by the time the scroll runs
            val accessibilityFocused = mMonthTextView!!.createAccessibilityNodeInfo().isAccessibilityFocused
            OneShotPreDrawListener.add(scrollView!!) {
                // the list closed, or a later bindYears replaced it and queued its own scroll
                if (!mYearsShown || !target.isAttachedToWindow) {
                    return@add
                }
                val bounds = Rect(0, 0, target.width, target.height)
                scrollView.offsetDescendantRectToMyCoords(target, bounds)
                scrollView.scrollTo(0, bounds.centerY() - scrollView.height / 2)
                // the scroll moved the focused title off screen
                if (mMonthTextView!!.isFocused) {
                    target.requestFocus()
                }
                if (accessibilityFocused) {
                    target.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
                }
            }
        }
    }

    /**
     * A ripple's focused state draws on every API, the platform's own focus highlight only from 26.
     */
    private fun withFocus(background: Drawable?, mask: Drawable): Drawable {
        return RippleDrawable(ColorStateList.valueOf(ThemeEngine.getTheme().colorRipple), background, mask)
    }

    private fun getPill(fill: Int, stroke: Int): GradientDrawable {
        val pill = GradientDrawable()
        pill.setCornerRadius(dp(CELL_HEIGHT_DP) / 2f)
        pill.setColor(fill)
        if (stroke != 0) {
            pill.setStroke(Math.round(dp(1f)), stroke)
        }
        return pill
    }

    private fun dp(value: Float): Float {
        return value * resources.displayMetrics.density
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SS_CHOICE, mChoice)
        outState.putString(SS_FIRST, mFirst)
        outState.putString(SS_SECOND, mSecond)
        outState.putBoolean(SS_FOCUS_TO, mFocusTo)
        outState.putInt(SS_MONTH, mMonth!!.get(Calendar.YEAR) * 12 + mMonth!!.get(Calendar.MONTH))
        outState.putBoolean(SS_YEARS, mYearsShown)
    }
}
