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

import android.app.Activity
import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup

import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.ArrayList
import java.util.Arrays
import java.util.Calendar
import java.util.Collections

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS")
class CalendarMonthRowTest {

    companion object {

        private const val WIDTH = 1080
        private const val HEIGHT = 400
    }

    private val reports: MutableList<List<Int>> = ArrayList()

    private fun themed(): Context {
        return ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                R.style.MoneyWalletAppTheme)
    }

    private fun laidOut(view: View) {
        view.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.AT_MOST))
        view.layout(0, 0, WIDTH, view.measuredHeight)
    }

    private fun strip(context: Context): TimelineView {
        val strip = TimelineView(context)
        strip.setFirstDate(2026, Calendar.SEPTEMBER, 1)
        strip.setLastDate(2026, Calendar.DECEMBER, 31)
        strip.setOnMonthScrolledListener(object : TimelineView.OnMonthScrolledListener {
            override fun onMonthScrolled(year: Int, month: Int) {
                reports.add(Arrays.asList(year, month))
            }
        })
        return strip
    }

    private fun monthRow(): MonthView {
        val row = MonthView(themed())
        row.setFirstDate(2026, Calendar.JANUARY)
        row.setLastDate(2026, Calendar.DECEMBER)
        row.setOnMonthSelectedListener(object : MonthView.OnMonthSelectedListener {
            override fun onMonthSelected(year: Int, month: Int, index: Int) {
                reports.add(Arrays.asList(year, month, index))
            }
        })
        laidOut(row)
        return row
    }

    private fun middlePosition(strip: TimelineView): Int {
        val middle = strip.findChildViewUnder(strip.width / 2f, strip.height / 2f)
        assertNotNull("no day sits in the middle of the strip", middle)
        return strip.getChildAdapterPosition(middle!!)
    }

    private fun firstPosition(strip: TimelineView): Int {
        return strip.getChildAdapterPosition(strip.getChildAt(0))
    }

    @Test
    fun aLayoutAloneReportsNoMonth() {
        val strip = strip(themed())
        laidOut(strip)
        assertTrue("the strip laid out no days", strip.childCount > 0)
        assertEquals("the strip named a month before anyone scrolled it, which puts the month row "
                        + "on the strip's first month every time the calendar opens",
                Collections.emptyList<Any>(), reports)
    }

    @Test
    fun aScrollReportsTheMonthOfTheDayInTheMiddle() {
        val strip = strip(themed())
        laidOut(strip)
        strip.scrollBy(25 * strip.getChildAt(0).width, 0)
        assertEquals("the first day on screen is not September 26", 25, firstPosition(strip))
        assertEquals("the day in the middle of the strip is not October 6", 35, middlePosition(strip))
        assertEquals("the month row names September while the middle of the strip is on October",
                Collections.singletonList(Arrays.asList(2026, Calendar.OCTOBER)), reports)
    }

    @Test
    fun twoScrollsInARowEachReportTheirOwnMonth() {
        val strip = strip(themed())
        laidOut(strip)
        val day = strip.getChildAt(0).width
        strip.scrollBy(25 * day, 0)
        strip.scrollBy(31 * day, 0)
        assertEquals("the day in the middle of the strip is not November 6", 66, middlePosition(strip))
        assertEquals("after a second drag the month row names a month the strip is not on",
                Arrays.asList(Arrays.asList(2026, Calendar.OCTOBER),
                        Arrays.asList(2026, Calendar.NOVEMBER)), reports)
    }

    @Test
    fun aStripNobodyListensToScrolls() {
        val strip = TimelineView(themed())
        strip.setFirstDate(2026, Calendar.SEPTEMBER, 1)
        strip.setLastDate(2026, Calendar.DECEMBER, 31)
        laidOut(strip)
        try {
            strip.scrollBy(25 * strip.getChildAt(0).width, 0)
        } catch (e: NullPointerException) {
            fail("a calendar strip that nobody asks for the month crashes the app as soon as it "
                    + "is dragged")
        }
        assertEquals("the strip did not move when it was dragged", 25, firstPosition(strip))
    }

    @Test
    fun placingTheStripOnADayReportsItsMonthAndPutsItInTheMiddle() {
        val strip = strip(themed())
        laidOut(strip)
        strip.centerOnPosition(40)
        laidOut(strip)
        assertEquals("the strip was put on October 11 and the month row did not follow it",
                Collections.singletonList(Arrays.asList(2026, Calendar.OCTOBER)), reports)
        assertEquals("the strip was asked to put October 11 in its middle and put another day "
                + "there", 40, middlePosition(strip))
    }

    @Test
    fun placingAStripNotLaidOutYetReportsNoMonth() {
        val strip = strip(themed())
        strip.centerOnPosition(40)
        assertEquals("a strip that is not on the screen yet moved the month row",
                Collections.emptyList<Any>(), reports)
    }

    @Test
    fun tappingTheSelectedDayReportsItsMonth() {
        val strip = strip(themed())
        laidOut(strip)
        strip.setSelectedDate(2026, Calendar.OCTOBER, 5)
        laidOut(strip)
        strip.scrollBy(-8 * strip.getChildAt(0).width, 0)
        reports.clear()
        val selected = strip.layoutManager!!.findViewByPosition(strip.getSelectedPosition())
        assertNotNull("October 5 is not on screen to be tapped", selected)
        selected!!.performClick()
        assertEquals("tapping the day already selected left the month row on the month the last "
                        + "drag reached",
                Collections.singletonList(Arrays.asList(2026, Calendar.OCTOBER)), reports)
    }

    @Test
    fun theFirstLayoutOnScreenReportsTheMonthOfTheSelectedDay() {
        val activity: Activity = Robolectric.buildActivity(AppCompatActivity::class.java).setup().get()
        val strip = strip(ContextThemeWrapper(activity, R.style.MoneyWalletAppTheme))
        strip.setSelectedDate(2026, Calendar.NOVEMBER, 15)
        activity.setContentView(strip, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("the strip laid out no days on screen", strip.childCount > 0)
        assertEquals("the calendar opened with the month row on the strip's first month and not "
                        + "on the month of the day it shows",
                Collections.singletonList(Arrays.asList(2026, Calendar.NOVEMBER)), reports)
    }

    @Test
    fun aScrollWithNoDayInTheMiddleReportsNoMonth() {
        val strip = strip(themed())
        strip.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY))
        strip.layout(0, 0, WIDTH, HEIGHT)
        strip.scrollBy(25 * strip.getChildAt(0).width, 0)
        assertEquals("the strip did not move when it was dragged", 25, firstPosition(strip))
        assertNull("a day sits in the middle of the strip",
                strip.findChildViewUnder(WIDTH / 2f, HEIGHT / 2f))
        assertEquals("a drag with no day under the middle of the strip moved the month row to "
                        + "August, a month the strip does not show",
                Collections.emptyList<Any>(), reports)
    }

    @Test
    fun tappingTheMarkedMonthReachesTheCalendar() {
        val row = monthRow()
        row.layoutManager!!.findViewByPosition(0)!!.performClick()
        assertEquals("tapping the month the row already marks did nothing, so the marked month is "
                        + "the one month that does not load its days",
                Collections.singletonList(Arrays.asList(2026, Calendar.JANUARY, 0)), reports)
    }

    @Test
    fun tappingAnotherMonthReachesTheCalendarAndMarksIt() {
        val row = monthRow()
        row.layoutManager!!.findViewByPosition(2)!!.performClick()
        assertEquals("tapping March did not load March",
                Collections.singletonList(Arrays.asList(2026, Calendar.MARCH, 2)), reports)
        assertEquals("tapping March left another month marked", 2, row.getSelectedPosition())
    }

    @Test
    fun placingAStripWithNoDays() {
        val strip = strip(themed())
        strip.setLastDate(2026, Calendar.AUGUST, 31)
        laidOut(strip)
        assertEquals("the strip laid out days it does not have", 0, strip.childCount)
        assertTrue("the strip is not laid out", strip.isLaidOut)
        try {
            strip.centerOnPosition(0)
        } catch (e: NullPointerException) {
            fail("a calendar strip with no days crashes the app as soon as it is put on a day")
        }
    }

    @Test
    fun tappingTheMarkedMonthAfterADragPutsItBackInTheMiddle() {
        val row = MonthView(themed())
        row.setFirstDate(2025, Calendar.JANUARY)
        row.setLastDate(2027, Calendar.DECEMBER)
        row.setSelectedMonth(2026, Calendar.JUNE, false, true)
        laidOut(row)
        row.scrollBy(7 * row.getChildAt(0).width, 0)
        val marked = row.layoutManager!!.findViewByPosition(row.getSelectedPosition())
        assertNotNull("June 2026 is not on screen to be tapped", marked)
        assertEquals("the drag did not move June 2026 out of the middle of the row", 14,
                row.getChildAdapterPosition(row.findChildViewUnder(WIDTH / 2f, row.height / 2f)!!))
        marked!!.performClick()
        laidOut(row)
        assertEquals("tapping the month the row already marks left the row where the last drag put "
                        + "it, so the marked month stays off to the side", 17,
                row.getChildAdapterPosition(row.findChildViewUnder(WIDTH / 2f, row.height / 2f)!!))
    }
}
