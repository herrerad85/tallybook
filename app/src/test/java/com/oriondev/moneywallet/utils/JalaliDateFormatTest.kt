package com.oriondev.moneywallet.utils

import android.icu.text.DateFormat
import android.icu.text.SimpleDateFormat
import android.icu.util.Calendar
import android.icu.util.ULocale
import android.os.SystemClock

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 28, 29, 30, 31, 32, 33, 34, 36])
class JalaliDateFormatTest {

    companion object {

        private const val THIN_SPACE = '\u2009'

        private val PERSIAN = Locale.forLanguageTag("fa-IR")

        private val PATTERNS = listOf(
                DateFormatter.DATE_PATTERN_0,
                DateFormatter.DATE_PATTERN_1,
                DateFormatter.DATE_PATTERN_2,
                DateFormatter.DATE_PATTERN_3,
                DateFormatter.DATE_PATTERN_4,
                DateFormatter.DATE_PATTERN_5,
                DateFormatter.DATE_PATTERN_6,
                DateFormatter.DATE_PATTERN_7,
                DateFormatter.DATE_PATTERN_8
        )

        private val DAYS = mapOf(
                "2026-11-22" to "01/09/1405",
                "2025-09-22" to "31/06/1404",
                "2025-10-22" to "30/07/1404",
                "2024-03-19" to "29/12/1402",
                "2024-03-20" to "01/01/1403",
                "2025-03-20" to "30/12/1403",
                "2025-03-21" to "01/01/1404",
                "2026-03-20" to "29/12/1404",
                "2026-03-21" to "01/01/1405",
                "2027-03-20" to "29/12/1405",
                "2027-03-21" to "01/01/1406",
                "2028-03-19" to "29/12/1406",
                "2028-03-20" to "01/01/1407",
                "2029-03-19" to "29/12/1407",
                "2029-03-20" to "01/01/1408",
                "2030-03-20" to "30/12/1408",
                "2030-03-21" to "01/01/1409"
        )
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    private val systemLocale: Locale = Locale.getDefault()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        Locale.setDefault(Locale.US)
        SystemClock.setCurrentTimeMillis(moment("2026-11-22 12:00:00").time)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(systemTimeZone)
        Locale.setDefault(systemLocale)
    }

    @Test
    fun thePlatformHasThePersianCalendar() {
        assertEquals("persian", Calendar.getInstance(ULocale("en@calendar=persian")).type)
        val date = moment("2026-11-22 12:00:00")
        assertEquals("Sunday 01 Azar 1405",
                SimpleDateFormat("EEEE dd MMMM yyyy", ULocale("en@calendar=persian")).format(date))
        assertEquals("یکشنبه ۰۱ آذر ۱۴۰۵",
                SimpleDateFormat("EEEE dd MMMM yyyy", ULocale("fa@calendar=persian")).format(date))
    }

    @Test
    fun everyPatternInEnglish() {
        assertEquals(listOf(
                "Sunday 01 Azar 1405",
                "Sunday 01 Azar 1405",
                "Sun 01 Azar 1405",
                "01 Azar 1405",
                "Sun 01/09/1405",
                "01/09/1405",
                "1405/09/01",
                "09/01/1405",
                "Sun 09/01/1405"
        ), PATTERNS.map { format(it, "2026-11-22") })
    }

    @Test
    fun everyPatternInPersian() {
        Locale.setDefault(PERSIAN)
        assertEquals(listOf(
                "یکشنبه ۰۱ آذر ۱۴۰۵",
                "یکشنبه ۰۱ آذر ۱۴۰۵",
                "یکشنبه ۰۱ آذر ۱۴۰۵",
                "۰۱ آذر ۱۴۰۵",
                "یکشنبه ۰۱/۰۹/۱۴۰۵",
                "۰۱/۰۹/۱۴۰۵",
                "۱۴۰۵/۰۹/۰۱",
                "۰۹/۰۱/۱۴۰۵",
                "یکشنبه ۰۹/۰۱/۱۴۰۵"
        ), PATTERNS.map { format(it, "2026-11-22") })
    }

    @Test
    fun monthEndsLeapYearsAndNewYears() {
        assertEquals(DAYS, DAYS.mapValues { format(DateFormatter.DATE_PATTERN_5, it.key) })
    }

    @Test
    fun theDayIsTheOneInTheDefaultTimeZone() {
        val date = moment("2026-11-22 01:30:00")
        assertEquals("01/09/1405", JalaliDateFormat.getFormattedDate(date, DateFormatter.DATE_PATTERN_5))
        assertEquals("Azar 1", JalaliDateFormat.getDateRange(date, date))
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        assertEquals("30/08/1405", JalaliDateFormat.getFormattedDate(date, DateFormatter.DATE_PATTERN_5))
        assertEquals("Aban 30", JalaliDateFormat.getDateRange(date, date))
    }

    @Test
    fun theOffsetIsTheJavaOneWhenIcuHasAnotherForTheZone() {
        TimeZone.setDefault(SimpleTimeZone(16200000, "Asia/Tehran"))
        val date = moment("2026-11-22 00:00:00")
        assertEquals(12600000, android.icu.util.TimeZone.getTimeZone("Asia/Tehran").getOffset(date.time))
        assertEquals("01/09/1405 00:00", JalaliDateFormat.getFormattedDate(date, "dd/MM/yyyy HH:mm"))
        assertEquals("Azar 1", JalaliDateFormat.getShortDay(date))
        assertEquals("Azar 1 – 30", range("2026-11-22 00:00:00", "2026-12-22 00:00:00"))
        assertEquals("Azar 1, 1404 – Azar 30, 1404", range("2025-11-22 00:00:00", "2025-12-22 00:00:00"))
        SystemClock.setCurrentTimeMillis(moment("2027-03-21 00:00:00").time)
        assertEquals("Azar 1, 1405 – Azar 30, 1405", range("2026-11-22 00:00:00", "2026-12-22 00:00:00"))
    }

    @Test
    fun eachDateUsesItsOwnOffset() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        assertEquals("Tir 10 – Azar 30", range("2026-07-01 00:00:00", "2026-12-22 00:00:00"))
    }

    @Test
    fun aRangeToTheSameDayAYearLaterShowsBothDates() {
        assertEquals("Azar 1, 1404 – Azar 1, 1405", range("2025-11-22 00:00:00", "2026-11-22 23:59:59"))
    }

    @Test
    fun aRangeInTheCurrentYearHasNoYear() {
        assertEquals("Azar 1 – 30", range("2026-11-22 00:00:00", "2026-12-21 23:59:59"))
        assertEquals("Shahrivar 1 – Azar 30", range("2026-08-23 00:00:00", "2026-12-21 23:59:59"))
        Locale.setDefault(PERSIAN)
        assertEquals("۱ تا ۳۰ آذر", range("2026-11-22 00:00:00", "2026-12-21 23:59:59"))
        assertEquals("۱ شهریور تا ۳۰ آذر", range("2026-08-23 00:00:00", "2026-12-21 23:59:59"))
    }

    @Test
    fun aRangeInAnotherYearHasTheYearOnBothDates() {
        assertEquals("Azar 1, 1404 – Azar 30, 1404", range("2025-11-22 00:00:00", "2025-12-21 23:59:59"))
        Locale.setDefault(PERSIAN)
        assertEquals("۱ آذر ۱۴۰۴ تا ۳۰ آذر ۱۴۰۴", range("2025-11-22 00:00:00", "2025-12-21 23:59:59"))
    }

    @Test
    fun aRangeInALaterYearHasTheYearOnBothDates() {
        assertEquals("Azar 1, 1406 – Azar 30, 1406", range("2027-11-22 00:00:00", "2027-12-21 23:59:59"))
    }

    @Test
    fun aRangeBetweenTheSameDayOfTwoMonthsShowsBothDates() {
        assertEquals("Azar 1 – Dey 1", range("2026-11-22 00:00:00", "2026-12-22 23:59:59"))
        assertEquals("Azar 1, 1404 – Dey 1, 1404", range("2025-11-22 00:00:00", "2025-12-22 23:59:59"))
    }

    @Test
    fun aRangeAcrossTheNewYearHasBothYears() {
        assertEquals("Esfand 29, 1404 – Farvardin 1, 1405", range("2026-03-20 00:00:00", "2026-03-21 23:59:59"))
        assertEquals("Esfand 29, 1405 – Farvardin 1, 1406", range("2027-03-20 00:00:00", "2027-03-21 23:59:59"))
    }

    @Test
    fun theCurrentYearIsTheJalaliOne() {
        assertEquals("Bahman 1, 1404 – Bahman 30, 1404", range("2026-01-21 00:00:00", "2026-02-19 23:59:59"))
        SystemClock.setCurrentTimeMillis(moment("2027-01-15 12:00:00").time)
        assertEquals("Azar 1 – 30", range("2026-11-22 00:00:00", "2026-12-21 23:59:59"))
        SystemClock.setCurrentTimeMillis(moment("2027-03-20 23:59:59").time)
        assertEquals("Azar 1 – 30", range("2026-11-22 00:00:00", "2026-12-21 23:59:59"))
        SystemClock.setCurrentTimeMillis(moment("2027-03-21 00:00:00").time)
        assertEquals("Azar 1, 1405 – Azar 30, 1405", range("2026-11-22 00:00:00", "2026-12-21 23:59:59"))
    }

    @Test
    fun oneDayPrintsOnce() {
        assertEquals("Azar 1", range("2026-11-22 00:00:00", "2026-11-22 23:59:59"))
        assertEquals("Azar 1, 1404", range("2025-11-22 00:00:00", "2025-11-22 23:59:59"))
        Locale.setDefault(PERSIAN)
        assertEquals("۱ آذر", range("2026-11-22 00:00:00", "2026-11-22 23:59:59"))
        assertEquals("۱ آذر ۱۴۰۴", range("2025-11-22 00:00:00", "2025-11-22 23:59:59"))
    }

    @Test
    fun anEndAtMidnightCountsAsThePreviousDay() {
        assertEquals("Azar 1 – 30", range("2026-11-22 00:00:00", "2026-12-22 00:00:00"))
        assertEquals("Azar 1", range("2026-11-22 00:00:00", "2026-11-23 00:00:00"))
        assertEquals("Azar 1", range("2026-11-22 12:00:00", "2026-11-23 00:00:00"))
        assertEquals("Farvardin 1 – Esfand 29", range("2026-03-21 00:00:00", "2027-03-21 00:00:00"))
        assertEquals("Azar 1, 1404 – Azar 30, 1404", range("2025-11-22 00:00:00", "2025-12-22 00:00:00"))
    }

    @Test
    fun anEndJustPastMidnightCountsAsItsOwnDay() {
        val end = Date(moment("2026-12-22 00:00:00").time + 1)
        assertEquals("Azar 1 – Dey 1",
                withPlainSpaces(JalaliDateFormat.getDateRange(moment("2026-11-22 00:00:00"), end)))
    }

    @Test
    fun aRangeOfOneMidnightIsThatDay() {
        assertEquals("Azar 1", range("2026-11-22 00:00:00", "2026-11-22 00:00:00"))
    }

    @Test
    fun aShortDayHasNoYearInAnyYear() {
        assertEquals("Azar 1", JalaliDateFormat.getShortDay(moment("2026-11-22 00:00:00")))
        assertEquals("Esfand 30", JalaliDateFormat.getShortDay(moment("2025-03-20 00:00:00")))
        Locale.setDefault(PERSIAN)
        assertEquals("۳۰ اسفند", JalaliDateFormat.getShortDay(moment("2025-03-20 00:00:00")))
    }

    @Test
    @Config(sdk = [28, 29, 30, 31, 32, 33, 34, 36])
    fun aShortDayHasTheShortMonthAndARangeTheLongOne() {
        Locale.setDefault(Locale.FRANCE)
        assertEquals("12 far.", JalaliDateFormat.getShortDay(moment("2026-04-01 00:00:00")))
        assertEquals("12 farvardin – 11 ordibehešt", range("2026-04-01 00:00:00", "2026-05-01 23:59:59"))
    }

    @Test
    fun everyLanguageUsesTheJalaliCalendar() {
        for (locale in ULocale.getAvailableLocales()) {
            Locale.setDefault(locale.toLocale())
            val digits = format(DateFormatter.DATE_PATTERN_6, "2026-11-22").codePoints().toArray()
                    .filter { Character.isDigit(it) }.map { Character.getNumericValue(it) }.joinToString("")
            assertEquals(locale.toString(), "14050901", digits)
        }
    }

    @Test
    fun noLanguageShowsAnEra() {
        val date = moment("2026-11-22 12:00:00")
        val locales = ULocale.getAvailableLocales()
        assertTrue(locales.size > 500)
        for (locale in locales) {
            Locale.setDefault(locale.toLocale())
            val era = SimpleDateFormat("G", locale.setKeywordValue("calendar", "persian")).format(date)
            val shown = PATTERNS.map { format(it, "2026-11-22") } + listOf(
                    range("2026-11-22 00:00:00", "2026-12-21 23:59:59"),
                    range("2025-11-22 00:00:00", "2025-12-21 23:59:59"),
                    range("2025-11-22 00:00:00", "2025-11-22 23:59:59"),
                    JalaliDateFormat.getShortDay(date)
            )
            for (text in shown) {
                assertFalse("$locale $text", text.contains(era))
            }
        }
    }

    @Test
    fun aShortDayAndAMonthWithTheirYear() {
        val day = moment("2026-12-23 00:00:00")
        assertEquals("Dey 2, 1405", JalaliDateFormat.getShortDayWithYear(day))
        assertEquals("Dey 1405", JalaliDateFormat.getMonthWithYear(day))
        assertEquals("Esfand 30, 1403", JalaliDateFormat.getShortDayWithYear(moment("2025-03-20 00:00:00")))
        assertEquals("Esfand 1403", JalaliDateFormat.getMonthWithYear(moment("2025-03-20 00:00:00")))
        Locale.setDefault(PERSIAN)
        assertEquals("۲ دی ۱۴۰۵", JalaliDateFormat.getShortDayWithYear(day))
        assertEquals("دی ۱۴۰۵", JalaliDateFormat.getMonthWithYear(day))
    }

    @Test
    fun aDayInTheMediumAndFullPatternOfItsLanguage() {
        val day = moment("2026-12-23 00:00:00")
        assertEquals("Dey 2, 1405", JalaliDateFormat.getDayFormat(DateFormat.MEDIUM)(day))
        assertEquals("Wednesday, Dey 2, 1405", JalaliDateFormat.getDayFormat(DateFormat.FULL)(day))
        Locale.setDefault(PERSIAN)
        assertEquals("۲ دی ۱۴۰۵", JalaliDateFormat.getDayFormat(DateFormat.MEDIUM)(day))
        assertEquals("چهارشنبه ۲ دی ۱۴۰۵", JalaliDateFormat.getDayFormat(DateFormat.FULL)(day))
        Locale.setDefault(Locale.GERMANY)
        assertEquals("02.10.1405", JalaliDateFormat.getDayFormat(DateFormat.MEDIUM)(day))
    }

    @Test
    fun aDayFormatReadsEachDayWithItsOwnOffset() {
        val format = JalaliDateFormat.getDayFormat(DateFormat.FULL)
        assertEquals("Monday, Farvardin 1, 1401", format(moment("2022-03-21 00:00:00")))
        assertEquals("Tuesday, Farvardin 2, 1401", format(moment("2022-03-22 01:00:00")))
        assertEquals("Wednesday, Farvardin 31, 1401", format(moment("2022-04-20 00:00:00")))
        assertEquals("Wednesday, Dey 2, 1405", format(moment("2026-12-23 23:59:59")))
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        assertEquals("Wednesday, Dey 2, 1405", format(moment("2026-12-23 23:59:59")))
    }

    @Test
    fun twoDaysShareAYearOnlyWhenItIsTheSameJalaliYear() {
        val today = moment("2026-12-23 12:00:00")
        assertTrue(JalaliDateFormat.isSameYear(moment("2026-03-21 00:00:00"), today))
        assertTrue(JalaliDateFormat.isSameYear(moment("2027-03-20 23:59:59"), today))
        assertFalse(JalaliDateFormat.isSameYear(moment("2026-03-20 23:59:59"), today))
        assertFalse(JalaliDateFormat.isSameYear(moment("2027-03-21 00:00:00"), today))
    }

    @Test
    fun noLanguageShowsAnEraBesideAYear() {
        val date = moment("2026-11-22 12:00:00")
        for (locale in ULocale.getAvailableLocales()) {
            Locale.setDefault(locale.toLocale())
            val era = SimpleDateFormat("G", locale.setKeywordValue("calendar", "persian")).format(date)
            val shown = listOf(
                    JalaliDateFormat.getShortDayWithYear(date),
                    JalaliDateFormat.getMonthWithYear(date),
                    JalaliDateFormat.getDayFormat(DateFormat.MEDIUM)(date),
                    JalaliDateFormat.getDayFormat(DateFormat.FULL)(date)
            )
            for (text in shown) {
                assertFalse("$locale $text", text.contains(era))
            }
        }
    }

    private fun moment(sqlDateTime: String): Date {
        return DateUtils.getDateFromSQLDateTimeString(sqlDateTime)
    }

    private fun format(pattern: String, sqlDate: String): String {
        return JalaliDateFormat.getFormattedDate(DateUtils.getDateFromSQLDateString(sqlDate), pattern)
    }

    private fun range(start: String, end: String): String {
        return withPlainSpaces(JalaliDateFormat.getDateRange(moment(start), moment(end)))
    }

    private fun withPlainSpaces(text: String): String {
        return text.replace(THIN_SPACE, ' ')
    }
}
