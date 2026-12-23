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
import android.os.Looper
import android.text.Layout
import android.text.TextPaint
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ContextThemeWrapper
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS")
class JalaliCalendarViewsTest {

    companion object {

        private const val WIDTH = 1080
        private const val YEAR_WIDTH = 12 * 144
        private const val HEIGHT = 400

        private const val FARVARDIN = 0
        private const val AZAR = 8
        private const val DEY = 9
        private const val ESFAND = 11

        private val FONT_SCALES = listOf(1.0f, 1.3f, 2.0f)

        private val YEAR_1405_IN_ENGLISH = listOf("FARVARDIN 05", "ORDIBEHESHT 05", "KHORDAD 05", "TIR 05",
                "MORDAD 05", "SHAHRIVAR 05", "MEHR 05", "ABAN 05", "AZAR 05", "DEY 05", "BAHMAN 05", "ESFAND 05")

        private val YEAR_1405_IN_PERSIAN = listOf("فروردین ۰۵", "اردیبهشت ۰۵", "خرداد ۰۵", "تیر ۰۵",
                "مرداد ۰۵", "شهریور ۰۵", "مهر ۰۵", "آبان ۰۵", "آذر ۰۵", "دی ۰۵", "بهمن ۰۵", "اسفند ۰۵")

        private val YEAR_2026_IN_PERSIAN = listOf("ژانویه ۲۶", "فوریه ۲۶", "مارس ۲۶", "آوریل ۲۶", "مه ۲۶",
                "ژوئن ۲۶", "ژوئیه ۲۶", "اوت ۲۶", "سپتامبر ۲۶", "اکتبر ۲۶", "نوامبر ۲۶", "دسامبر ۲۶")
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    private val systemLocale: Locale = Locale.getDefault()

    private val reports: MutableList<List<Int>> = ArrayList()

    @Before
    fun setUp() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        TimeZone.setDefault(systemTimeZone)
        Locale.setDefault(systemLocale)
    }

    @Test
    fun theDayNumbersStartAgainOnTheFirstOfFarvardin() {
        assertEquals(listOf("27", "28", "29", "1", "2", "3"),
                dayNumbers(strip("2026-03-18", "2026-03-23")))
    }

    @Test
    fun esfandHasThirtyDaysInALeapYearAndTwentyNineInACommonOne() {
        assertEquals(listOf("28", "29", "30", "1", "2"), dayNumbers(strip("2025-03-18", "2025-03-22")))
        assertEquals(listOf("28", "29", "1", "2"), dayNumbers(strip("2027-03-19", "2027-03-22")))
    }

    @Test
    fun aDayWithNoMidnightInTehranHasItsOwnNumber() {
        assertEquals(listOf("29", "1", "2", "3"), dayNumbers(strip("2022-03-20", "2022-03-23")))
    }

    @Test
    fun theDayNumbersAreInPersianDigitsInPersian() {
        language("fa-rIR")
        assertEquals(listOf("۲۹", "۳۰", "۱", "۲"), dayNumbers(strip("2026-12-20", "2026-12-23")))
    }

    @Test
    fun aDragAcrossAMonthEdgeReportsTheJalaliMonthOfTheDayInTheMiddle() {
        val strip = strip("2026-12-10", "2027-02-10")
        assertEquals("29", middleDayNumber(strip))
        val day = strip.getChildAt(0).width
        strip.scrollBy(day, 0)
        assertEquals("30", middleDayNumber(strip))
        strip.scrollBy(day, 0)
        assertEquals("1", middleDayNumber(strip))
        strip.scrollBy(-day, 0)
        assertEquals("30", middleDayNumber(strip))
        assertEquals(listOf(listOf(1405, AZAR), listOf(1405, DEY), listOf(1405, AZAR)), reports)
    }

    @Test
    fun aDragAcrossNowruzReportsTheNextJalaliYear() {
        val strip = strip("2026-03-10", "2026-05-10")
        assertEquals("29", middleDayNumber(strip))
        strip.scrollBy(1, 0)
        strip.scrollBy(strip.getChildAt(0).width, 0)
        assertEquals("1", middleDayNumber(strip))
        assertEquals(listOf(listOf(1404, ESFAND), listOf(1405, FARVARDIN)), reports)
    }

    @Test
    fun placingTheStripOnADayReportsItsJalaliMonth() {
        val strip = strip("2026-12-01", "2027-02-28")
        strip.centerOnPosition(20)
        strip.centerOnPosition(21)
        assertEquals(listOf(listOf(1405, AZAR), listOf(1405, DEY)), reports)
    }

    @Test
    fun theFirstLayoutReportsTheJalaliMonthOfTheSelectedDay() {
        val activity = Robolectric.buildActivity(AppCompatActivity::class.java).setup().get()
        val strip = unlaidStrip(ContextThemeWrapper(activity, R.style.MoneyWalletAppTheme), "2026-12-01", "2027-02-28")
        strip.setSelectedDate(2026, Calendar.DECEMBER, 21)
        activity.setContentView(strip, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(strip.childCount > 0)
        assertEquals(listOf(listOf(1405, AZAR)), reports)
    }

    @Test
    fun aTappedDayReportsItsGregorianDate() {
        val strip = strip("2026-12-20", "2027-01-20")
        strip.setOnDateSelectedListener(object : OnDateSelectedListener {
            override fun onDateSelected(year: Int, month: Int, day: Int, index: Int) {
                reports.add(listOf(year, month, day, index))
            }
        })
        val cell = strip.layoutManager!!.findViewByPosition(2)!!
        assertEquals("1", dayNumber(cell).text.toString())
        reports.clear()
        cell.performClick()
        assertEquals(listOf(listOf(1405, DEY), listOf(2026, Calendar.DECEMBER, 22, 2)), reports)
        assertEquals(listOf(2026, Calendar.DECEMBER, 22),
                listOf(strip.getSelectedYear(), strip.getSelectedMonth(), strip.getSelectedDay()))
    }

    @Test
    fun aDotIsUnderTheMarkedDayAlone() {
        val strip = strip("2026-12-19", "2026-12-24")
        strip.setMarkedDays(setOf(TimelineView.dayKey(2026, Calendar.DECEMBER, 22)))
        layOut(strip, WIDTH)
        val marked = cells(strip).filter {
            it.findViewById<View>(R.id.mti_timeline_dot_marker).visibility == View.VISIBLE
        }
        assertEquals(listOf(3), marked.map { strip.getChildAdapterPosition(it) })
        assertEquals("1", dayNumber(marked.single()).text.toString())
    }

    @Test
    fun aNewRowMarksTheJalaliMonthOfToday() {
        val row = FixedClock.at(DateUtils.getDateFromSQLDateTimeString("2026-12-22 12:00:00")) { MonthView(themed()) }
        assertEquals(listOf(1405, DEY), listOf(row.getSelectedYear(), row.getSelectedMonth()))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    @Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
    fun theRowNamesTheMonthsOfAWholeYear() {
        assertEquals(YEAR_1405_IN_ENGLISH, labels(row(1405, 1405)))
        language("fa-rIR")
        assertEquals(YEAR_1405_IN_PERSIAN, labels(row(1405, 1405)))
        language("fa")
        assertEquals(YEAR_1405_IN_PERSIAN, labels(row(1405, 1405)))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    @Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
    fun farvardinOfTheNextYearComesAfterEsfand() {
        val row = row(1405, 1406)
        row.scrollToPosition(12)
        layOut(row, YEAR_WIDTH)
        assertEquals(listOf("ESFAND 05", "FARVARDIN 06"), listOf(11, 12).map { label(cellAt(row, it)).text.toString() })
        language("fa-rIR")
        val persian = row(1405, 1406)
        persian.scrollToPosition(12)
        layOut(persian, YEAR_WIDTH)
        assertEquals(listOf("اسفند ۰۵", "فروردین ۰۶"),
                listOf(11, 12).map { label(cellAt(persian, it)).text.toString() })
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    @Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
    fun theFirstTenYearsOfACenturyKeepBothDigits() {
        assertEquals((0..9).map { "FARVARDIN 0$it" }, (1400..1409).map { labels(row(it, it)).first() })
        language("fa-rIR")
        assertEquals("۰۱۲۳۴۵۶۷۸۹".map { "فروردین ۰$it" }, (1400..1409).map { labels(row(it, it)).first() })
    }

    @Test
    fun aTappedMonthReportsItsJalaliYearAndMonth() {
        val row = row(1405, 1406)
        cellAt(row, 9).performClick()
        cellAt(row, 9).performClick()
        assertEquals(listOf(listOf(1405, DEY, 9), listOf(1405, DEY, 9)), reports)
        assertEquals(listOf(1405, DEY), listOf(row.getSelectedYear(), row.getSelectedMonth()))
        reports.clear()
        row.scrollToPosition(12)
        layOut(row, YEAR_WIDTH)
        cellAt(row, 12).performClick()
        assertEquals(listOf(listOf(1406, FARVARDIN, 12)), reports)
    }

    @Test
    fun everyLabelFitsItsCellInEveryLanguage() {
        for (language in shippedLanguages()) {
            language(language)
            for (fontScale in FONT_SCALES) {
                RuntimeEnvironment.setFontScale(fontScale)
                assertLabelsFit("$language at $fontScale", row(1405, 1405))
            }
        }
    }

    @Test
    fun theTextKeepsItsSizeInEnglishPersianAndGerman() {
        for (language in listOf("en-rUS", "fa-rIR", "de-rDE")) {
            language(language)
            val row = row(1405, 1405)
            assertEquals(language, declaredSize(row), label(cellAt(row, 0)).textSize, 0f)
            assertTrue(language, row.getChildAt(0).width in dp(row, 72)..dp(row, 144))
        }
    }

    @Test
    fun aWidenedMonthIsCenteredInTheRow() {
        val row = row(1400, 1410)
        row.setSelectedMonth(1405, DEY, false)
        layOut(row, YEAR_WIDTH)
        val cell = cellAt(row, 5 * 12 + DEY)
        assertEquals("DEY 05", label(cell).text.toString())
        assertTrue("${cell.width}", cell.width > dp(row, 72))
        assertEquals(YEAR_WIDTH / 2 - cell.width / 2, cell.left)
    }

    @Test
    fun gregorianCellsKeepTheirWidth() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        for (language in shippedLanguages()) {
            language(language)
            for (fontScale in listOf(1.0f, 2.0f)) {
                RuntimeEnvironment.setFontScale(fontScale)
                val row = row(2026, 2026)
                assertEquals("$language at $fontScale", List(12) { dp(row, 72) }, cells(row).map { it.width })
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    @Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
    fun gregorianMonthsKeepTheirNamesInPersian() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        for (language in listOf("fa", "fa-rIR")) {
            language(language)
            assertEquals(language, YEAR_2026_IN_PERSIAN, labels(row(2026, 2026)))
        }
    }

    private fun assertLabelsFit(where: String, row: MonthView) {
        val cells = cells(row)
        assertEquals(where, 12, cells.size)
        val width = cells.first().width
        val size = label(cells.first()).textSize
        assertEquals(where, List(12) { width }, cells.map { it.width })
        assertEquals(where, List(12) { size }, cells.map { label(it).textSize })
        assertTrue("$where is $width wide", width in dp(row, 72)..dp(row, 144))
        val padding = cells.first().paddingLeft + cells.first().paddingRight
        for (cell in cells) {
            val label = label(cell)
            assertTrue("$where ${label.text}", widthOf(label.text, label.paint) <= width - padding)
        }
        val declared = TextPaint(label(cells.first()).paint)
        declared.textSize = declaredSize(row)
        val widest = cells.maxOf { widestYear(label(it).text.toString(), declared) } + padding
        if (widest <= dp(row, 144)) {
            assertEquals(where, declared.textSize, size, 0f)
            assertEquals(where, maxOf(widest, dp(row, 72)), width)
        } else {
            assertTrue(where, size < declared.textSize)
        }
    }

    private fun declaredSize(row: MonthView): Float {
        return row.resources.getDimensionPixelSize(R.dimen.view_mti_month_lbl_text).toFloat()
    }

    private fun widestYear(label: String, paint: TextPaint): Int {
        return (0..9).maxOf {
            val digit = String.format(Locale.getDefault(), "%d", it)
            widthOf(label.dropLast(2) + digit + digit, paint)
        }
    }

    private fun widthOf(text: CharSequence, paint: TextPaint): Int {
        return Math.ceil(Layout.getDesiredWidth(text, paint).toDouble()).toInt()
    }

    private fun shippedLanguages(): List<String> {
        val resources = File("src/main/res").listFiles()!!
        val languages = resources.filter { it.name.startsWith("values-") && File(it, "strings.xml").exists() }
                .map { it.name.removePrefix("values-") }
        assertTrue(languages.containsAll(listOf("de", "fa", "ml", "pt-rBR", "zh-rCN")))
        return languages.sorted() + "en"
    }

    private fun language(qualifier: String) {
        RuntimeEnvironment.setQualifiers("+$qualifier")
        Locale.setDefault(Locale.forLanguageTag(qualifier.replace("-r", "-")))
    }

    private fun themed(): Context {
        return ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme)
    }

    private fun layOut(view: View, width: Int) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.AT_MOST))
        view.layout(0, 0, width, view.measuredHeight)
    }

    private fun strip(first: String, last: String): TimelineView {
        val strip = unlaidStrip(themed(), first, last)
        layOut(strip, WIDTH)
        return strip
    }

    private fun unlaidStrip(context: Context, first: String, last: String): TimelineView {
        val strip = TimelineView(context)
        val (firstYear, firstMonth, firstDay) = first.split("-").map { it.toInt() }
        val (lastYear, lastMonth, lastDay) = last.split("-").map { it.toInt() }
        strip.setFirstDate(firstYear, firstMonth - 1, firstDay)
        strip.setLastDate(lastYear, lastMonth - 1, lastDay)
        strip.setOnMonthScrolledListener(object : TimelineView.OnMonthScrolledListener {
            override fun onMonthScrolled(year: Int, month: Int) {
                reports.add(listOf(year, month))
            }
        })
        return strip
    }

    private fun row(firstYear: Int, lastYear: Int): MonthView {
        val row = MonthView(themed())
        row.setFirstDate(firstYear, 0)
        row.setLastDate(lastYear, 11)
        row.setOnMonthSelectedListener(object : MonthView.OnMonthSelectedListener {
            override fun onMonthSelected(year: Int, month: Int, index: Int) {
                reports.add(listOf(year, month, index))
            }
        })
        layOut(row, YEAR_WIDTH)
        return row
    }

    private fun cells(view: RecyclerView): List<View> {
        return (0 until view.childCount).map { view.getChildAt(it) }.sortedBy { view.getChildAdapterPosition(it) }
    }

    private fun cellAt(view: RecyclerView, position: Int): View {
        return view.layoutManager!!.findViewByPosition(position)!!
    }

    private fun label(cell: View): TextView {
        return cell.findViewById(R.id.mti_month_lbl)
    }

    private fun labels(row: MonthView): List<String> {
        return cells(row).map { label(it).text.toString() }
    }

    private fun dayNumber(cell: View): TextView {
        return cell.findViewById(R.id.mti_timeline_lbl_date)
    }

    private fun dayNumbers(strip: TimelineView): List<String> {
        return cells(strip).map { dayNumber(it).text.toString() }
    }

    private fun middleDayNumber(strip: TimelineView): String {
        return dayNumber(strip.findChildViewUnder(strip.width / 2f, strip.height / 2f)!!).text.toString()
    }

    private fun dp(view: View, value: Int): Int {
        return Math.round(value * view.resources.displayMetrics.density)
    }
}
