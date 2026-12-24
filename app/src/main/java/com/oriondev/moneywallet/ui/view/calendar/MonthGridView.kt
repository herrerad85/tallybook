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

package com.oriondev.moneywallet.ui.view.calendar

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.icu.text.DateFormatSymbols
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.OneShotPreDrawListener
import androidx.core.widget.ImageViewCompat

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.AppCalendar
import com.oriondev.moneywallet.utils.CalendarDate
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.JalaliDateFormat

import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The days of one month under a title with two arrows, and the list of years a tap on the title
 * opens, in the calendar chosen for the app, for a parent inside a ScrollView. Its owner gives and
 * gets days as Gregorian yyyy-MM-dd with ASCII digits. A month or a year list set by the owner
 * draws at the next bind.
 */
class MonthGridView(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {

    companion object {

        private const val WEEKS = 6
        private const val DAYS_IN_WEEK = 7
        private const val FIRST_YEAR = 1970
        private const val YEARS_AFTER_THIS = 10
        private const val YEAR_COLUMNS = 4
        private const val CELL_HEIGHT_DP = 44f
        private const val RANGE_ALPHA = 0x3D
    }

    private val mAppCalendar = AppCalendar()

    lateinit var today: () -> Calendar

    lateinit var onDayClick: (String) -> Unit

    private var mFirst: String? = null
    private var mSecond: String? = null
    private var mBetween: Boolean = false

    /**
     * The first day of the month on screen.
     */
    private var mMonth: Calendar? = null

    var yearsShown: Boolean = false

    /**
     * The first and the last day whose years are listed, or null for the years from the one that
     * holds 1 January 1970 to ten years after this one.
     */
    var listedYears: Pair<String, String>? = null

    private var mMonthTextView: TextView? = null
    private var mGrid: LinearLayout? = null
    private var mYearList: LinearLayout? = null

    init {
        setOrientation(VERTICAL)
        inflate(context, R.layout.view_month_grid, this)
        mMonthTextView = findViewById<TextView>(R.id.search_date_month_text_view)
        mGrid = findViewById<LinearLayout>(R.id.search_date_grid)
        mYearList = findViewById<LinearLayout>(R.id.search_date_year_list)
        val theme: ITheme = ThemeEngine.getTheme()
        val previous = findViewById<ImageView>(R.id.search_date_previous_button)
        val next = findViewById<ImageView>(R.id.search_date_next_button)
        ImageViewCompat.setImageTintList(previous, ColorStateList.valueOf(theme.iconColor))
        ImageViewCompat.setImageTintList(next, ColorStateList.valueOf(theme.iconColor))
        previous.setOnClickListener { v -> moveMonth(-1) }
        next.setOnClickListener { v -> moveMonth(1) }
        val expand = DrawableCompat.wrap(AppCompatResources.getDrawable(context, R.drawable.ic_expand_more_black_24dp)!!).mutate()
        DrawableCompat.setTint(expand, theme.iconColor)
        mMonthTextView!!.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, expand, null)
        mMonthTextView!!.setTextColor(theme.textColorPrimary)
        mMonthTextView!!.setOnClickListener { v ->
            yearsShown = !yearsShown
            bindMonth()
        }
        buildGrid()
    }

    fun bind(first: String?, second: String?, between: Boolean) {
        mFirst = first
        mSecond = second
        mBetween = between
        bindMonth()
    }

    fun showMonth(day: String) {
        mMonth = getMonth(DateUtils.getCalendar(DateUtils.getDateFromSQLDateString(day)))
    }

    fun getFirstDay(): String {
        return DateUtils.getSQLDateString(getMonth(mMonth!!).time)
    }

    /**
     * The locale's own pattern in a style of DateFormat, filled in the calendar chosen for the
     * app.
     */
    internal fun getDayFormat(style: Int): (Date) -> String {
        return if (mAppCalendar.isJalali) JalaliDateFormat.getDayFormat(style) else DateFormat.getDateInstance(style)::format
    }

    private fun getMonth(year: Int, month: Int): Calendar {
        val firstDay = mAppCalendar.toGregorian(year, month, 1)
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(firstDay.year, firstDay.month, firstDay.day)
        return calendar
    }

    private fun getMonth(day: Calendar, monthsLater: Int = 0): Calendar {
        val date = getCalendarDate(day)
        return getMonth(date.year, date.month + monthsLater)
    }

    private fun getCalendarDate(day: Calendar): CalendarDate {
        return mAppCalendar.fromGregorian(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH))
    }

    private fun getYear(day: String): Int {
        return getCalendarDate(DateUtils.getCalendar(DateUtils.getDateFromSQLDateString(day))).year
    }

    private fun moveMonth(months: Int) {
        mMonth = getMonth(mMonth!!, months)
        yearsShown = false
        bindMonth()
        mMonthTextView!!.announceForAccessibility(mMonthTextView!!.text)
    }

    private fun bindMonth() {
        // in the time zone now in force, which can change while the editor is open
        mMonth = getMonth(mMonth!!)
        val locale = Locale.getDefault()
        val title = if (mAppCalendar.isJalali) JalaliDateFormat.getMonthWithYear(mMonth!!.time)
        else SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMMy"), locale).format(mMonth!!.time)
        mMonthTextView!!.setText(title)
        mMonthTextView!!.setContentDescription(context.getString(R.string.search_date_pick_year, title))
        mGrid!!.setVisibility(if (yearsShown) View.GONE else View.VISIBLE)
        mYearList!!.setVisibility(if (yearsShown) View.VISIBLE else View.GONE)
        if (yearsShown) {
            bindYears()
        } else {
            bindGrid()
        }
    }

    /**
     * A row of weekday initials over six weeks of seven days.
     */
    private fun buildGrid() {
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
        var low = mFirst
        var high = mSecond
        if (low != null && high != null && low.compareTo(high) > 0) {
            low = mSecond
            high = mFirst
        }
        val today = DateUtils.getSQLDateString(today().time)
        val digits = NumberFormat.getIntegerInstance()
        val description = getDayFormat(DateFormat.FULL)
        val month = getCalendarDate(mMonth!!).month
        val day = mMonth!!.clone() as Calendar
        day.add(Calendar.DAY_OF_MONTH, -((day.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + DAYS_IN_WEEK) % DAYS_IN_WEEK))
        for (row in 1..WEEKS) {
            val line = mGrid!!.getChildAt(row) as ViewGroup
            for (column in 0 until DAYS_IN_WEEK) {
                val cell = line.getChildAt(column) as TextView
                val shown = getCalendarDate(day)
                if (shown.month != month) {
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
                    val end = date == mFirst || (mBetween && date == mSecond)
                    val inside = mBetween && low != null && high != null && date.compareTo(low) > 0 && date.compareTo(high) < 0
                    var background: Drawable? = if (end) getPill(accent, 0) else if (inside) GradientDrawable() else null
                    if (inside) {
                        (background as GradientDrawable).setColor(ColorUtils.setAlphaComponent(accent, RANGE_ALPHA))
                    }
                    if (!end && date == today) {
                        val outline: Drawable = getPill(0, accent)
                        background = if (background != null) LayerDrawable(arrayOf(background, outline)) else outline
                    }
                    cell.setText(digits.format(shown.day.toLong()))
                    cell.setTextColor(if (end) theme.getBestTextColor(accent) else theme.textColorPrimary)
                    cell.setBackground(withFocus(background, getPill(Color.WHITE, 0)))
                    cell.setContentDescription(description(day.time))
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
     * The listed years, scrolled to the year on screen.
     */
    private fun bindYears() {
        val theme: ITheme = ThemeEngine.getTheme()
        val accent = ThemedDialog.getAccentColor()
        val digits = NumberFormat.getIntegerInstance()
        digits.setGroupingUsed(false)
        val shown = getCalendarDate(mMonth!!).year
        val days = listedYears
        val first = if (days != null) getYear(days.first) else mAppCalendar.fromGregorian(FIRST_YEAR, Calendar.JANUARY, 1).year
        val last = if (days != null) getYear(days.second) else getCalendarDate(today()).year + YEARS_AFTER_THIS
        mYearList!!.removeAllViews()
        var line: LinearLayout? = null
        var selected: View? = null
        for (year in first..last) {
            if ((year - first) % YEAR_COLUMNS == 0) {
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
                mMonth = getMonth(picked, getCalendarDate(mMonth!!).month)
                yearsShown = false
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
            val scrollView = generateSequence(parent) { it.parent }.filterIsInstance<ScrollView>().first()
            // read now, Robolectric has cleared it by the time the scroll runs
            val accessibilityFocused = mMonthTextView!!.createAccessibilityNodeInfo().isAccessibilityFocused
            OneShotPreDrawListener.add(scrollView) {
                // the list closed, or a later bindYears replaced it and queued its own scroll
                if (!yearsShown || !target.isAttachedToWindow) {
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
    internal fun withFocus(background: Drawable?, mask: Drawable): Drawable {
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

    internal fun dp(value: Float): Float {
        return value * resources.displayMetrics.density
    }
}
