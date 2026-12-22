package com.oriondev.moneywallet.utils

import android.content.Context
import android.database.MatrixCursor
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.BudgetPeriodCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.BudgetCursorAdapter

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class DateFormatterTest {

    companion object {

        private const val THIN_SPACE = '\u2009'

        private const val NARROW_NO_BREAK_SPACE = '\u202F'

        private val PERSIAN = Locale.forLanguageTag("fa-IR")

        private val PATTERNS = listOf(
                "EEEE dd MMMM yyyy",
                "EEEE dd MMM yyyy",
                "EEE dd MMM yyyy",
                "dd MMM yyyy",
                "EEE dd/MM/yyyy",
                "dd/MM/yyyy",
                "yyyy/MM/dd",
                "MM/dd/yyyy",
                "EEE MM/dd/yyyy"
        )

        private val BUDGET_COLUMNS = arrayOf(
                Contract.Budget.ID,
                Contract.Budget.TYPE,
                Contract.Budget.SHOWN_MONEY,
                Contract.Budget.START_DATE,
                Contract.Budget.END_DATE,
                Contract.Budget.CATEGORY_ICON,
                Contract.Budget.CATEGORY_NAME,
                Contract.Budget.CATEGORY_TYPE,
                Contract.Budget.CURRENCY,
                Contract.Budget.PROGRESS
        )
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    private val systemLocale: Locale = Locale.getDefault()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        Locale.setDefault(Locale.US)
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
        SystemClock.setCurrentTimeMillis(moment("2026-11-22 12:00:00").time)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(systemTimeZone)
        Locale.setDefault(systemLocale)
    }

    @Test
    fun aNewInstallIsGregorian() {
        assertEquals(PreferenceManager.CALENDAR_GREGORIAN, PreferenceManager.getCurrentCalendar())
        assertEquals("Sun 22 Nov 2026", DateFormatter.getFormattedDate(moment("2026-11-22 17:45:00")))
    }

    @Test
    fun anUnknownStoredCalendarIsGregorian() {
        PreferenceManager.setCurrentCalendar(7)
        assertEquals("Sun 22 Nov 2026", DateFormatter.getFormattedDate(moment("2026-11-22 17:45:00")))
    }

    @Test
    fun gregorianDatesReadAsTheyDid() {
        val date = moment("2026-11-22 17:45:00")
        for (locale in listOf(Locale.US, PERSIAN)) {
            Locale.setDefault(locale)
            for (calendar in listOf(null, PreferenceManager.CALENDAR_GREGORIAN)) {
                calendar?.let { PreferenceManager.setCurrentCalendar(it) }
                for ((index, pattern) in PATTERNS.withIndex()) {
                    assertEquals(SimpleDateFormat(pattern, locale).format(date),
                            DateFormatter.getFormattedDate(date, index))
                    assertEquals(SimpleDateFormat(pattern + ", " + DateFormatter.getTimePattern(), locale).format(date),
                            DateFormatter.getFormattedDateTime(date, index))
                }
            }
        }
    }

    @Test
    fun gregorianRangesReadAsTheyDid() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        val days = listOf("2025-11-22 00:00:00", "2026-01-21 00:00:00", "2026-11-22 00:00:00",
                "2026-11-22 23:59:59", "2026-12-22 00:00:00", "2027-01-01 00:00:00").map { moment(it) }
        for (locale in listOf(Locale.US, PERSIAN)) {
            Locale.setDefault(locale)
            for (start in days) {
                for (end in days.filter { it >= start }) {
                    assertEquals(android.text.format.DateUtils.formatDateRange(context, start.time, end.time,
                            android.text.format.DateUtils.FORMAT_SHOW_DATE), DateFormatter.getDateRange(context, start, end))
                }
                assertEquals(android.text.format.DateUtils.formatDateTime(context, start.time,
                        android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_ABBREV_MONTH
                                or android.text.format.DateUtils.FORMAT_NO_YEAR), DateFormatter.getShortDay(context, start))
            }
        }
        Locale.setDefault(Locale.US)
        assertEquals("November 22 – December 21", withPlainSpaces(DateFormatter.getDateRange(context, days[2], days[4])))
        assertEquals("Nov 22", DateFormatter.getShortDay(context, days[2]))
    }

    @Test
    fun jalaliDatesFollowTheChosenDateFormat() {
        chooseJalali()
        val date = moment("2026-11-22 17:45:00")
        assertEquals("Sun 01 Azar 1405", DateFormatter.getFormattedDate(date))
        PreferenceManager.setCurrentDateFormatIndex(PreferenceManager.DATE_FORMAT_TYPE_6)
        assertEquals("1405/09/01", DateFormatter.getFormattedDate(date))
        assertEquals("Sunday 01 Azar 1405", DateFormatter.getFormattedDate(date, PreferenceManager.DATE_FORMAT_TYPE_0))
        Locale.setDefault(PERSIAN)
        assertEquals("۱۴۰۵/۰۹/۰۱", DateFormatter.getFormattedDate(date))
    }

    @Test
    fun jalaliDatesWithTimeKeepTheTime() {
        chooseJalali()
        val date = moment("2026-11-22 17:45:00")
        assertEquals("Sun 01 Azar 1405, 17:45", DateFormatter.getFormattedDateTime(date))
        assertEquals("17:45", DateFormatter.getFormattedTime(date))
        Locale.setDefault(PERSIAN)
        assertEquals("یکشنبه ۰۱ آذر ۱۴۰۵, ۱۷:۴۵", DateFormatter.getFormattedDateTime(date))
    }

    @Test
    fun jalaliDatesWithTimeFollowTheTwelveHourClock() {
        chooseJalali()
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
        assertEquals("Sun 01 Azar 1405, 5:45 PM",
                withPlainSpaces(DateFormatter.getFormattedDateTime(moment("2026-11-22 17:45:00"))))
    }

    @Test
    fun textViewsFollowTheCalendar() {
        chooseJalali()
        val date = moment("2026-11-22 17:45:00")
        val view = TextView(context)
        DateFormatter.applyDate(view, date)
        assertEquals("Sun 01 Azar 1405", view.text.toString())
        DateFormatter.applyDateTime(view, date)
        assertEquals("Sun 01 Azar 1405, 17:45", view.text.toString())
        DateFormatter.applyDateFromToday(view, date, R.string.relative_string_ended_on)
        assertEquals(context.getString(R.string.relative_string_ended_on, "Sun 01 Azar 1405"), view.text.toString())
        DateFormatter.applyDateRange(view, date, moment("2026-12-21 23:59:59"))
        assertEquals("Azar 1 – 30", withPlainSpaces(view.text.toString()))
    }

    @Test
    fun timesReadTheSameInBothCalendars() {
        val start = moment("2026-11-22 17:45:00")
        val end = moment("2026-11-22 18:45:00")
        val time = DateFormatter.getFormattedTime(start)
        val range = DateFormatter.getTimeRange(context, start, end)
        chooseJalali()
        assertEquals(time, DateFormatter.getFormattedTime(start))
        assertEquals(range, DateFormatter.getTimeRange(context, start, end))
    }

    @Test
    fun jalaliRanges() {
        chooseJalali()
        assertEquals("Azar 1 – 30", withPlainSpaces(DateFormatter.getDateRange(context,
                moment("2026-11-22 00:00:00"), moment("2026-12-22 00:00:00"))))
        assertEquals("Azar 1, 1404 – Azar 30, 1404", withPlainSpaces(DateFormatter.getDateRange(context,
                moment("2025-11-22 00:00:00"), moment("2025-12-21 23:59:59"))))
    }

    @Test
    fun theBudgetBarsFollowTheCalendar() {
        assertEquals(listOf("Aug 23", "Sep 23", "Oct 23"), boundBudgetBarDates())
        chooseJalali()
        assertEquals(listOf("Shahrivar 1", "Mehr 1", "Aban 1"), boundBudgetBarDates())
    }

    @Test
    fun versionDatesFollowTheCalendar() {
        for (text in listOf("Dec 16, 2026", "Aug 01, 2026", "Dec 2, 2026", "soon", null)) {
            assertEquals(text, DateFormatter.getVersionDate(text))
        }
        chooseJalali()
        assertEquals("25 Azar 1405", DateFormatter.getVersionDate("Dec 16, 2026"))
        assertEquals("10 Mordad 1405", DateFormatter.getVersionDate("Aug 01, 2026"))
        assertEquals("11 Azar 1405", DateFormatter.getVersionDate("Dec 2, 2026"))
        Locale.setDefault(PERSIAN)
        assertEquals("۱۱ آذر ۱۴۰۵", DateFormatter.getVersionDate("Dec 2, 2026"))
    }

    @Test
    fun aVersionDateThatDoesNotParseIsShownAsItIs() {
        chooseJalali()
        for (text in listOf("soon", "", "Dec 16, 2026 beta", "Feb 30, 2026", "2026-12-16", null)) {
            assertEquals(text, DateFormatter.getVersionDate(text))
        }
    }

    @Test
    fun storedTextStaysGregorian() {
        chooseJalali()
        val date = moment("2026-11-22 17:45:09")
        for (locale in listOf(Locale.US, PERSIAN)) {
            Locale.setDefault(locale)
            assertEquals("2026-11-22", DateUtils.getSQLDateString(date))
            assertEquals("2026-11-22 17:45:09", DateUtils.getSQLDateTimeString(date))
            assertEquals("2026-11-22 17:45:09", DateUtils.getSQLDateTimeString(date.time))
            assertEquals("2026-11-22_17-45-09", DateUtils.getFilenameDateTimeString(date))
            assertEquals(date, DateUtils.getDateFromSQLDateTimeString("2026-11-22 17:45:09"))
        }
    }

    private fun chooseJalali() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
    }

    private fun moment(sqlDateTime: String): Date {
        return DateUtils.getDateFromSQLDateTimeString(sqlDateTime)
    }

    private fun boundBudgetBarDates(): List<String> {
        val cursor = MatrixCursor(BUDGET_COLUMNS)
        cursor.addRow(arrayOf<Any?>(1L, Contract.BudgetType.EXPENSES.value, 10000L, "2026-11-22", "2026-12-21", null, null,
                null, "EUR", 0L))
        val starts = arrayOf(moment("2026-08-23 00:00:00"), moment("2026-09-23 00:00:00"), moment("2026-10-23 00:00:00"))
        val dates = ArrayList<String>()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val adapter = BudgetCursorAdapter(null)
                adapter.changeCursor(BudgetPeriodCursor(cursor, arrayOf(starts), arrayOf(longArrayOf(1, 2, 3))))
                val holder = adapter.onCreateViewHolder(FrameLayout(activity), 0)
                adapter.onBindViewHolder(holder, 0)
                for ((column, id) in listOf(
                        R.id.period_column_layout_1 to R.id.period_date_text_view_1,
                        R.id.period_column_layout_2 to R.id.period_date_text_view_2,
                        R.id.period_column_layout_3 to R.id.period_date_text_view_3)) {
                    val date = holder.itemView.findViewById<TextView>(id).text.toString()
                    assertEquals(true, holder.itemView.findViewById<View>(column).contentDescription.contains(date))
                    dates.add(date)
                }
            }
        }
        return dates
    }

    private fun withPlainSpaces(text: String): String {
        return text.replace(THIN_SPACE, ' ').replace(NARROW_NO_BREAK_SPACE, ' ')
    }
}
