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

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.text.Layout
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.ScrollView
import android.widget.TextView

import androidx.core.graphics.ColorUtils
import androidx.fragment.app.Fragment
import androidx.test.core.app.ActivityScenario

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The Date editor of the search screen with Jalali chosen, driven through the real activity.
 */
@RunWith(RobolectricTestRunner::class)
class JalaliDateEditorTest {

    companion object {

        private const val SAVED_MONTH = "DateSearchEditorFragment::SavedState::Month"

        private const val RANGE_ALPHA = 0x3D

        private val DEY_1405 = listOf(
                "- 1=2026-12-22 2=2026-12-23 3=2026-12-24 4=2026-12-25 5=2026-12-26 6=2026-12-27",
                "7=2026-12-28 8=2026-12-29 9=2026-12-30 10=2026-12-31 11=2027-01-01 12=2027-01-02 13=2027-01-03",
                "14=2027-01-04 15=2027-01-05 16=2027-01-06 17=2027-01-07 18=2027-01-08 19=2027-01-09 20=2027-01-10",
                "21=2027-01-11 22=2027-01-12 23=2027-01-13 24=2027-01-14 25=2027-01-15 26=2027-01-16 27=2027-01-17",
                "28=2027-01-18 29=2027-01-19 30=2027-01-20 - - - -",
                "- - - - - - -"
        )

        private val DEY_1405_FROM_SATURDAY = listOf(
                "- - - 1=2026-12-22 2=2026-12-23 3=2026-12-24 4=2026-12-25",
                "5=2026-12-26 6=2026-12-27 7=2026-12-28 8=2026-12-29 9=2026-12-30 10=2026-12-31 11=2027-01-01",
                "12=2027-01-02 13=2027-01-03 14=2027-01-04 15=2027-01-05 16=2027-01-06 17=2027-01-07 18=2027-01-08",
                "19=2027-01-09 20=2027-01-10 21=2027-01-11 22=2027-01-12 23=2027-01-13 24=2027-01-14 25=2027-01-15",
                "26=2027-01-16 27=2027-01-17 28=2027-01-18 29=2027-01-19 30=2027-01-20 - -",
                "- - - - - - -"
        )

        private val FARVARDIN_1401 = listOf(
                "1=2022-03-21 2=2022-03-22 3=2022-03-23 4=2022-03-24 5=2022-03-25 6=2022-03-26 7=2022-03-27",
                "8=2022-03-28 9=2022-03-29 10=2022-03-30 11=2022-03-31 12=2022-04-01 13=2022-04-02 14=2022-04-03",
                "15=2022-04-04 16=2022-04-05 17=2022-04-06 18=2022-04-07 19=2022-04-08 20=2022-04-09 21=2022-04-10",
                "22=2022-04-11 23=2022-04-12 24=2022-04-13 25=2022-04-14 26=2022-04-15 27=2022-04-16 28=2022-04-17",
                "29=2022-04-18 30=2022-04-19 31=2022-04-20 - - - -",
                "- - - - - - -"
        )

        private val ESFAND_1403 = listOf(
                "- - 1=2025-02-19 2=2025-02-20 3=2025-02-21 4=2025-02-22 5=2025-02-23",
                "6=2025-02-24 7=2025-02-25 8=2025-02-26 9=2025-02-27 10=2025-02-28 11=2025-03-01 12=2025-03-02",
                "13=2025-03-03 14=2025-03-04 15=2025-03-05 16=2025-03-06 17=2025-03-07 18=2025-03-08 19=2025-03-09",
                "20=2025-03-10 21=2025-03-11 22=2025-03-12 23=2025-03-13 24=2025-03-14 25=2025-03-15 26=2025-03-16",
                "27=2025-03-17 28=2025-03-18 29=2025-03-19 30=2025-03-20 - - -",
                "- - - - - - -"
        )

        private val ESFAND_1405 = listOf(
                "- - - - - 1=2027-02-20 2=2027-02-21",
                "3=2027-02-22 4=2027-02-23 5=2027-02-24 6=2027-02-25 7=2027-02-26 8=2027-02-27 9=2027-02-28",
                "10=2027-03-01 11=2027-03-02 12=2027-03-03 13=2027-03-04 14=2027-03-05 15=2027-03-06 16=2027-03-07",
                "17=2027-03-08 18=2027-03-09 19=2027-03-10 20=2027-03-11 21=2027-03-12 22=2027-03-13 23=2027-03-14",
                "24=2027-03-15 25=2027-03-16 26=2027-03-17 27=2027-03-18 28=2027-03-19 29=2027-03-20 -",
                "- - - - - - -"
        )

        private val YEAR_1405 = listOf(
                "Farvardin 1405" to "2026-03-21",
                "Ordibehesht 1405" to "2026-04-21",
                "Khordad 1405" to "2026-05-22",
                "Tir 1405" to "2026-06-22",
                "Mordad 1405" to "2026-07-23",
                "Shahrivar 1405" to "2026-08-23",
                "Mehr 1405" to "2026-09-23",
                "Aban 1405" to "2026-10-23",
                "Azar 1405" to "2026-11-22",
                "Dey 1405" to "2026-12-22",
                "Bahman 1405" to "2027-01-21",
                "Esfand 1405" to "2027-02-20"
        )
    }

    @After
    fun unpinToday() {
        DateSearchEditorFragment.sToday = null
    }

    @Test
    fun eachDayOfDeyIsUnderItsWeekdayAndStoresItsGregorianDay() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        assertEquals("Dey 1405", monthTitle(activity))
        assertEquals(DEY_1405, grid(activity))
    }

    @Test
    fun farvardin1401InTehranHasEachOfItsDaysOnce() = onScreen("2022-03-25") { activity ->
        openEditor(activity)
        assertEquals("Farvardin 1401", monthTitle(activity))
        assertEquals(FARVARDIN_1401, grid(activity))
        assertEquals("Monday, Farvardin 1, 1401", day(activity, "1").contentDescription.toString())
        assertEquals("Tuesday, Farvardin 2, 1401", day(activity, "2").contentDescription.toString())
        assertEquals("Wednesday, Farvardin 3, 1401", day(activity, "3").contentDescription.toString())
        assertEquals("Wednesday, Farvardin 31, 1401", day(activity, "31").contentDescription.toString())
    }

    @Test
    fun aLeapEsfandHasThirtyDays() = onScreen("2025-03-20") { activity ->
        openEditor(activity)
        assertEquals("Esfand 1403", monthTitle(activity))
        assertEquals(ESFAND_1403, grid(activity))
    }

    @Test
    fun anOrdinaryEsfandHasTwentyNineDays() = onScreen("2027-03-20") { activity ->
        openEditor(activity)
        assertEquals("Esfand 1405", monthTitle(activity))
        assertEquals(ESFAND_1405, grid(activity))
    }

    @Test
    fun theWeekStartsOnTheDayOfItsSetting() = onScreen("2026-12-23") { activity ->
        PreferenceManager.setCurrentFirstDayOfWeek(Calendar.SATURDAY)
        openEditor(activity)
        assertEquals("S S M T W T F", row(activity, 0).joinToString(" ") { it.text })
        assertEquals(DEY_1405_FROM_SATURDAY, grid(activity))
    }

    @Test
    fun aBlankCellCannotBeTappedOrHeard() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        val blanks = days(activity).filter { it.text.isEmpty() }
        assertEquals(12, blanks.size)
        for (cell in blanks) {
            assertNull(cell.background)
            assertNull(cell.contentDescription)
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, cell.importantForAccessibility)
            assertTrue(!cell.isClickable && !cell.isFocusable && !cell.isSelected)
        }
    }

    @Test
    fun theArrowsMoveByJalaliMonthsAcrossNowruzAndBack() = onScreen("2026-03-20") { activity ->
        openEditor(activity)
        assertEquals("Esfand 1404", monthTitle(activity))
        for ((title, firstDay) in YEAR_1405) {
            tap(activity, R.id.search_date_next_button)
            assertEquals(title, monthTitle(activity))
            day(activity, "1").performClick()
            assertDates(activity, firstDay, null)
        }
        tap(activity, R.id.search_date_next_button)
        assertEquals("Farvardin 1406", monthTitle(activity))
        day(activity, "1").performClick()
        assertDates(activity, "2027-03-21", null)
        for ((title, firstDay) in YEAR_1405.reversed()) {
            tap(activity, R.id.search_date_previous_button)
            assertEquals(title, monthTitle(activity))
            day(activity, "1").performClick()
            assertDates(activity, firstDay, null)
        }
        tap(activity, R.id.search_date_previous_button)
        assertEquals("Esfand 1404", monthTitle(activity))
        day(activity, "29").performClick()
        assertDates(activity, "2026-03-20", null)
    }

    @Test
    fun theTitleItsDescriptionAndTheAnnouncementNameTheJalaliMonth() = onScreen("2026-12-23") { activity ->
        val accessibility = activity.getSystemService(AccessibilityManager::class.java)
        shadowOf(accessibility).setEnabled(true)
        openEditor(activity)
        assertEquals("Dey 1405", monthTitle(activity))
        assertEquals("Dey 1405, pick a year", title(activity).contentDescription.toString())
        tap(activity, R.id.search_date_next_button)
        assertEquals("Bahman 1405", monthTitle(activity))
        assertEquals("Bahman 1405, pick a year", title(activity).contentDescription.toString())
        val announced = shadowOf(accessibility).sentAccessibilityEvents
                .filter { it.eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT }.map { it.text.toString() }
        assertEquals(listOf("[Bahman 1405]"), announced)
    }

    @Test
    fun theYearsAreJalaliAndAPickKeepsTheMonth() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        title(activity).performClick()
        assertEquals("1348", years(activity).first().text.toString())
        assertEquals("1415", years(activity).last().text.toString())
        assertEquals(68, years(activity).size)
        assertEquals(listOf("1405"), selectedTexts(years(activity)))
        year(activity, "1403").performClick()
        assertEquals("Dey 1403", monthTitle(activity))
        assertEquals("Dey 1403, pick a year", title(activity).contentDescription.toString())
        day(activity, "1").performClick()
        assertDates(activity, "2024-12-21", null)
        title(activity).performClick()
        assertEquals(listOf("1403"), selectedTexts(years(activity)))
        assertEquals("1415", years(activity).last().text.toString())
        year(activity, "1348").performClick()
        day(activity, "11").performClick()
        assertDates(activity, "1970-01-01", null)
    }

    @Test
    fun theYearsOpenScrolledToTheJalaliYearOnScreen() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        shadowOf(Looper.getMainLooper()).idle()
        title(activity).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
        val row = year(activity, "1405").parent as View
        val list = row.parent as View
        val top = (list.parent as View).top + list.top + row.top
        assertTrue(scrollView.scrollY > 0)
        assertTrue(top >= scrollView.scrollY && top + row.height <= scrollView.scrollY + scrollView.height)
    }

    @Test
    fun theYearsEndTenYearsAfterTheCurrentJalaliYear() = onScreen("2026-03-20") { activity ->
        openEditor(activity)
        title(activity).performClick()
        assertEquals("1348", years(activity).first().text.toString())
        assertEquals("1414", years(activity).last().text.toString())
        assertEquals(listOf("1404"), selectedTexts(years(activity)))
    }

    @Test
    fun theBoxesReadTheirDaysInJalali() = onScreen("2026-12-23") { activity ->
        setDates(activity, "2026-12-23", "2025-03-20")
        openEditor(activity)
        assertEquals("Dey 2, 1405", text(activity, R.id.search_date_from_text_view))
        assertEquals("Esfand 30, 1403", text(activity, R.id.search_date_to_text_view))
    }

    @Test
    fun aDayIsSpokenInJalaliWithItsWeekday() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        assertEquals("Tuesday, Dey 1, 1405", day(activity, "1").contentDescription.toString())
        assertEquals("Wednesday, Dey 2, 1405", day(activity, "2").contentDescription.toString())
        assertEquals("Wednesday, Dey 30, 1405", day(activity, "30").contentDescription.toString())
    }

    @Test
    fun todayAloneIsOutlined() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        val drawn = days(activity).filter { it.text.isNotEmpty() && underRipple(it) != null }
        assertEquals(listOf("2"), drawn.map { it.text.toString() })
        val outline = underRipple(drawn.single()) as GradientDrawable
        assertEquals(ThemedDialog.getAccentColor(), shadowOf(outline).strokeColor)
        assertEquals(0, outline.color!!.defaultColor)
    }

    @Test
    fun aRangeAcrossTwoMonthsIsShadedInBoth() = onScreen("2026-12-23") { activity ->
        setDates(activity, "2026-12-19", "2026-12-24")
        openEditor(activity)
        assertEquals("Azar 1405", monthTitle(activity))
        assertEquals(listOf("28"), selectedTexts(days(activity)))
        assertEquals(listOf("29", "30"), shadedTexts(activity))
        tap(activity, R.id.search_date_next_button)
        assertEquals("Dey 1405", monthTitle(activity))
        assertEquals(listOf("3"), selectedTexts(days(activity)))
        assertEquals(listOf("1", "2"), shadedTexts(activity))
        val today = underRipple(day(activity, "2")) as LayerDrawable
        assertEquals(ThemedDialog.getAccentColor(), shadowOf(today.getDrawable(1) as GradientDrawable).strokeColor)
    }

    @Test
    fun betweenTakesItsEndsFromTwoMonths() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        tap(activity, R.id.search_date_between_chip)
        tap(activity, R.id.search_date_previous_button)
        day(activity, "28").performClick()
        assertEquals("Azar 28, 1405", text(activity, R.id.search_date_from_text_view))
        tap(activity, R.id.search_date_next_button)
        day(activity, "3").performClick()
        assertDates(activity, "2026-12-19", "2026-12-24")
        assertEquals("Dey 3, 1405", text(activity, R.id.search_date_to_text_view))
        assertEquals("Azar 28 to Dey 3", dateChip(activity).text.toString())
    }

    @Test
    fun theChipHasTheYearOnlyForADayOutsideTheCurrentJalaliYear() = onScreen("2026-12-23") { activity ->
        setDates(activity, "2026-12-23", null)
        assertEquals("Dey 2 or later", dateChip(activity).text.toString())
        setDates(activity, "2027-02-01", null)
        assertEquals("Bahman 12 or later", dateChip(activity).text.toString())
        setDates(activity, null, "2026-02-01")
        assertEquals("Bahman 12, 1404 or earlier", dateChip(activity).text.toString())
        setDates(activity, "2026-02-01", "2027-02-01")
        assertEquals("Bahman 12, 1404 to Bahman 12", dateChip(activity).text.toString())
    }

    @Test
    fun theEditorOpensOnTheMonthOfTheSetDay() = onScreen("2026-12-23") { activity ->
        setDates(activity, null, "2025-03-20")
        openEditor(activity)
        assertEquals("Esfand 1403", monthTitle(activity))
        assertEquals("Esfand 30, 1403", text(activity, R.id.search_date_from_text_view))
        assertEquals(listOf("30"), selectedTexts(days(activity)))
    }

    @Test
    fun aTappedBoxShowsTheMonthOfItsDay() = onScreen("2026-12-23") { activity ->
        setDates(activity, "2026-12-21", "2027-01-21")
        openEditor(activity)
        assertEquals("Azar 1405", monthTitle(activity))
        tap(activity, R.id.search_date_to_box)
        assertEquals("Bahman 1405", monthTitle(activity))
        tap(activity, R.id.search_date_from_box)
        assertEquals("Azar 1405", monthTitle(activity))
    }

    @Test
    fun aPresetShowsTheMonthOfItsFirstDay() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        tap(activity, R.id.search_date_last_month_chip)
        assertDates(activity, "2026-11-22", "2026-12-21")
        assertEquals("Azar 1405", monthTitle(activity))
        assertEquals("Azar 1, 1405", text(activity, R.id.search_date_from_text_view))
        assertEquals("Azar 30, 1405", text(activity, R.id.search_date_to_text_view))
        tap(activity, R.id.search_date_this_year_chip)
        assertDates(activity, "2026-03-21", "2027-03-20")
        assertEquals("Farvardin 1405", monthTitle(activity))
    }

    @Test
    fun aRecreateKeepsTheMonthAndTheYearList() = onTwoScreens("2026-12-23", { activity ->
        openEditor(activity)
        repeat(3) { tap(activity, R.id.search_date_next_button) }
        assertEquals("Farvardin 1406", monthTitle(activity))
        title(activity).performClick()
    }, { activity ->
        assertEquals("Farvardin 1406", monthTitle(activity))
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.search_date_year_list).visibility)
        assertEquals(listOf("1406"), selectedTexts(years(activity)))
    })

    @Test
    fun aJalaliMonthIsRestoredAsTheGregorianMonthOfItsFirstDay() = onTwoScreens("2026-10-10", { activity ->
        openEditor(activity)
        repeat(3) { tap(activity, R.id.search_date_next_button) }
        assertEquals("Dey 1405", monthTitle(activity))
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
    }, { activity ->
        assertEquals("December 2026", monthTitle(activity))
    })

    @Test
    fun aGregorianMonthIsRestoredAsTheJalaliMonthOfItsFirstDay() = onTwoScreens("2026-10-10", { activity ->
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        openEditor(activity)
        repeat(2) { tap(activity, R.id.search_date_next_button) }
        assertEquals("December 2026", monthTitle(activity))
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
    }, { activity ->
        assertEquals("Azar 1405", monthTitle(activity))
    })

    @Test
    fun aMonthSavedAsANumberIsRestoredAsTheMonthOfTheSetDayOrOfToday() = onScreen("2026-12-23") { activity ->
        openEditor(activity)
        tap(activity, R.id.search_date_next_button)
        restoreWithANumberForTheMonth(activity)
        assertEquals("Dey 1405", monthTitle(activity))
        setDates(activity, "2025-03-20", null)
        dateChip(activity).performClick()
        openEditor(activity)
        tap(activity, R.id.search_date_next_button)
        restoreWithANumberForTheMonth(activity)
        assertEquals("Esfand 1403", monthTitle(activity))
        assertEquals(listOf("30"), selectedTexts(days(activity)))
    }

    @Test
    fun aTimeZoneChangeKeepsTheMonthAndItsDays() = onTwoScreens("2026-12-23", { activity ->
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
        openEditor(activity)
        TimeZone.setDefault(TimeZone.getTimeZone("America/Chicago"))
        tap(activity, R.id.search_date_previous_button)
        tap(activity, R.id.search_date_next_button)
        assertEquals("Dey 1405", monthTitle(activity))
        assertEquals(DEY_1405, grid(activity))
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"))
    }, { activity ->
        assertEquals("Dey 1405", monthTitle(activity))
        assertEquals(DEY_1405, grid(activity))
    })

    @Test
    fun underPersianTheDigitsArePersianAndTheStoredDaysAscii() = onScreen("2026-12-23", "fa") { activity ->
        openEditor(activity)
        assertEquals("دی ۱۴۰۵", monthTitle(activity))
        assertEquals("- ۱ ۲ ۳ ۴ ۵ ۶", row(activity, 1).joinToString(" ") { it.text.ifEmpty { "-" } })
        assertEquals("۲۸ ۲۹ ۳۰ - - - -", row(activity, 5).joinToString(" ") { it.text.ifEmpty { "-" } })
        assertEquals("چهارشنبه ۲ دی ۱۴۰۵", day(activity, "۲").contentDescription.toString())
        day(activity, "۲").performClick()
        assertDates(activity, "2026-12-23", null)
        assertEquals("۲ دی ۱۴۰۵", text(activity, R.id.search_date_from_text_view))
        assertEquals(activity.getString(R.string.search_value_date_after, "۲ دی"), dateChip(activity).text.toString())
        title(activity).performClick()
        assertEquals("۱۳۴۸", years(activity).first().text.toString())
        assertEquals("۱۴۱۵", years(activity).last().text.toString())
        assertEquals(listOf("۱۴۰۵"), selectedTexts(years(activity)))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp", fontScale = 2.0f)
    fun inEnglishAtTheLargestFontEveryTextFits() = onScreen("2026-03-21") { assertEveryTextFits(it) }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp", fontScale = 2.0f)
    fun inPersianAtTheLargestFontEveryTextFits() = onScreen("2026-03-21", "fa") { assertEveryTextFits(it) }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp", fontScale = 2.0f)
    fun inGermanAtTheLargestFontEveryTextFits() = onScreen("2026-03-21", "de") { assertEveryTextFits(it) }

    private fun assertEveryTextFits(activity: SearchActivity) {
        openEditor(activity)
        val titles = HashSet<String>()
        repeat(12) {
            shadowOf(Looper.getMainLooper()).idle()
            titles.add(monthTitle(activity))
            assertFits(title(activity))
            for (row in 0..6) {
                row(activity, row).filter { it.text.isNotEmpty() }.forEach { assertFits(it) }
            }
            tap(activity, R.id.search_date_next_button)
        }
        assertEquals(12, titles.size)
        title(activity).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(68, years(activity).size)
        years(activity).forEach { assertFits(it) }
    }

    private fun assertFits(view: TextView) {
        assertTrue("${view.text} is cut", view.layout.height <= view.height)
        for (word in view.text.split(" ")) {
            assertTrue("$word is broken", Layout.getDesiredWidth(word, view.paint) <= view.layout.width)
        }
    }

    private fun onScreen(today: String, language: String = "en", block: (SearchActivity) -> Unit) = JalaliInTehran.run {
        if (language != "en") {
            RuntimeEnvironment.setQualifiers("+$language")
            Locale.setDefault(Locale.forLanguageTag(language))
        }
        pinToday(today)
        ActivityScenario.launch(SearchActivity::class.java).use { it.onActivity { activity -> block(activity) } }
    }

    private fun onTwoScreens(today: String, before: (SearchActivity) -> Unit, after: (SearchActivity) -> Unit) = JalaliInTehran.run {
        pinToday(today)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { before(it) }
            scenario.recreate()
            scenario.onActivity { after(it) }
        }
    }

    private fun pinToday(day: String) {
        DateSearchEditorFragment.sToday = DateUtils.getDateFromSQLDateTimeString("$day 12:00:00").time
    }

    private fun openEditor(activity: SearchActivity) {
        dateChip(activity).performClick()
        assertTrue(editor(activity) is DateSearchEditorFragment)
    }

    private fun dateChip(activity: SearchActivity): Chip {
        return activity.findViewById<ChipGroup>(R.id.search_rail_chip_group).getChildAt(7) as Chip
    }

    private fun restoreWithANumberForTheMonth(activity: SearchActivity) {
        val fragments = search(activity).childFragmentManager
        val parcel = Parcel.obtain()
        parcel.writeParcelable(fragments.saveFragmentInstanceState(editor(activity)!!), 0)
        parcel.setDataPosition(0)
        parcel.readString()
        val state = parcel.readBundle(javaClass.classLoader)!!
        parcel.recycle()
        val saved = holderOf(state, SAVED_MONTH)!!
        saved.putInt(SAVED_MONTH, 2026 * 12 + 11)
        val numbered = Parcel.obtain()
        numbered.writeBundle(state)
        numbered.setDataPosition(0)
        val restored = DateSearchEditorFragment()
        restored.setInitialSavedState(Fragment.SavedState.CREATOR.createFromParcel(numbered))
        numbered.recycle()
        fragments.beginTransaction().replace(R.id.search_editor_container, restored).commitNow()
    }

    private fun holderOf(bundle: Bundle, key: String): Bundle? {
        if (bundle.containsKey(key)) {
            return bundle
        }
        return bundle.keySet().asSequence().mapNotNull { bundle.get(it) as? Bundle }
                .mapNotNull { holderOf(it, key) }.firstOrNull()
    }

    private fun setDates(activity: SearchActivity, from: String?, to: String?) {
        search(activity).getFilter()!!.setDates(from, to)
        search(activity).onFilterChanged()
    }

    private fun assertDates(activity: SearchActivity, from: String?, to: String?) {
        val filter = search(activity).getFilter()!!
        assertEquals(from, filter.getDateFrom())
        assertEquals(to, filter.getDateTo())
    }

    private fun tap(activity: SearchActivity, id: Int) {
        activity.findViewById<View>(id).performClick()
    }

    private fun title(activity: SearchActivity): TextView {
        return activity.findViewById(R.id.search_date_month_text_view)
    }

    private fun monthTitle(activity: SearchActivity): String {
        return title(activity).text.toString()
    }

    private fun text(activity: SearchActivity, id: Int): String {
        return activity.findViewById<TextView>(id).text.toString()
    }

    private fun row(activity: SearchActivity, row: Int): List<TextView> {
        val line = activity.findViewById<ViewGroup>(R.id.search_date_grid).getChildAt(row) as ViewGroup
        return (0 until line.childCount).map { line.getChildAt(it) as TextView }
    }

    private fun days(activity: SearchActivity): List<TextView> {
        return (1..6).flatMap { row(activity, it) }
    }

    private fun day(activity: SearchActivity, text: String): TextView {
        return days(activity).single { it.text.toString() == text }
    }

    private fun grid(activity: SearchActivity): List<String> {
        return (1..6).map { row ->
            row(activity, row).joinToString(" ") { cell ->
                if (cell.text.isEmpty()) {
                    "-"
                } else {
                    val number = cell.text
                    search(activity).getFilter()!!.setDates(null, null)
                    cell.performClick()
                    "$number=${search(activity).getFilter()!!.getDateFrom()}"
                }
            }
        }
    }

    private fun years(activity: SearchActivity): List<TextView> {
        val list = activity.findViewById<ViewGroup>(R.id.search_date_year_list)
        return (0 until list.childCount).map { list.getChildAt(it) as ViewGroup }
                .flatMap { line -> (0 until line.childCount).map { line.getChildAt(it) } }
                .filterIsInstance<TextView>()
    }

    private fun year(activity: SearchActivity, text: String): TextView {
        return years(activity).single { it.text.toString() == text }
    }

    private fun selectedTexts(cells: List<TextView>): List<String> {
        return cells.filter { it.isSelected }.map { it.text.toString() }
    }

    private fun shadedTexts(activity: SearchActivity): List<String> {
        val shade = ColorUtils.setAlphaComponent(ThemedDialog.getAccentColor(), RANGE_ALPHA)
        return days(activity).filter { it.text.isNotEmpty() }.filter { cell ->
            val drawn = underRipple(cell)
            val fill = if (drawn is LayerDrawable) drawn.getDrawable(0) else drawn
            (fill as GradientDrawable?)?.color?.defaultColor == shade
        }.map { it.text.toString() }
    }

    private fun underRipple(view: View): Drawable? {
        val ripple = view.background as RippleDrawable
        return if (ripple.getId(0) == android.R.id.mask) null else ripple.getDrawable(0)
    }

    private fun search(activity: SearchActivity): SearchMultiPanelFragment {
        return activity.supportFragmentManager.fragments.filterIsInstance<SearchMultiPanelFragment>().single()
    }

    private fun editor(activity: SearchActivity): Fragment? {
        return search(activity).childFragmentManager.findFragmentById(R.id.search_editor_container)
    }
}
