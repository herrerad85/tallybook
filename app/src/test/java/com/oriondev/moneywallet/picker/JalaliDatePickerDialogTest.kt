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

package com.oriondev.moneywallet.picker

import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.text.Layout
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.EditText
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.color.MaterialColors
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.activity.CalculatorActivity
import com.oriondev.moneywallet.ui.fragment.dialog.RecurrencePickerDialog
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.Locale
import java.util.TimeZone

/**
 * The day picker a DateTimePicker opens with Jalali chosen, driven through showDatePicker.
 */
@RunWith(RobolectricTestRunner::class)
class JalaliDatePickerDialogTest {

    companion object {

        private const val TAG = "JalaliDatePickerDialogTest::Picker"
        private const val OTHER_TAG = "JalaliDatePickerDialogTest::OtherPicker"
        private const val RECURRENCE_TAG = "JalaliDatePickerDialogTest::Recurrence"
        private const val START_DATE_TAG = "RecurrencePickerDialog::Tag::StartDatePicker"

        private const val SET = "2026-12-23 14:35:00"
    }

    @Test
    fun itOpensOnTheSetDateWithThatDaySelected() = onPicker(SET) { _, picker ->
        val shown = open(picker)
        assertFalse(shown is MaterialDatePicker<*>)
        assertEquals("Dey 2, 1405", title(shown))
        assertEquals("Dey 1405", month(shown))
        assertEquals(listOf("2"), selected(days(shown)))
        assertEquals("Wednesday, Dey 2, 1405", day(shown, "2").contentDescription.toString())
    }

    @Test
    fun anEmptyFieldOpensOnTodayWithThatDaySelected() {
        FixedClock.at(DateUtils.getDateFromSQLDateTimeString("2026-12-21 12:00:00")) {
            onPicker(null) { _, picker ->
                val shown = open(picker)
                assertEquals("Azar 30, 1405", title(shown))
                assertEquals("Azar 1405", month(shown))
                assertEquals(listOf("30"), selected(days(shown)))
                assertNull(picker.getCurrentDateTime())
                press(shown, AlertDialog.BUTTON_POSITIVE)
                assertEquals("2026-12-21", DateUtils.getSQLDateString(picker.getCurrentDateTime()))
            }
        }
    }

    @Test
    fun aTapSelectsTheDayMovesTheTitleAndLeavesTheDialogOpen() = onPicker(SET) { activity, picker ->
        val shown = open(picker)
        day(shown, "10").performClick()
        idle()
        assertEquals("Dey 10, 1405", title(shown))
        assertEquals(listOf("10"), selected(days(shown)))
        tap(shown, R.id.search_date_next_button)
        assertEquals("Bahman 1405", month(shown))
        assertEquals("Dey 10, 1405", title(shown))
        assertEquals(emptyList<String>(), selected(days(shown)))
        day(shown, "1").performClick()
        idle()
        assertEquals("Bahman 1, 1405", title(shown))
        assertTrue(shown.requireDialog().isShowing)
        assertEquals(emptyList<String>(), activity.heardDates())
        assertEquals(SET, date(picker))
    }

    @Test
    fun okSetsTheTappedDayKeepsTheTimeOfDayAndIsHeardOnce() = onPicker(SET) { activity, picker ->
        val shown = open(picker)
        day(shown, "10").performClick()
        press(shown, AlertDialog.BUTTON_POSITIVE)
        assertEquals("2026-12-31 14:35:00", date(picker))
        assertEquals(listOf("2026-12-31 14:35:00"), activity.heardDates())
        assertNull(dialogOf(picker))
    }

    @Test
    fun cancelBackAndATapOutsideChangeAndReportNothing() = onPicker(SET) { activity, picker ->
        val closings = listOf<(AlertDialog) -> Unit>(
                { it.getButton(AlertDialog.BUTTON_NEGATIVE).performClick() },
                { it.onBackPressedDispatcher.onBackPressed() },
                { tapOutside(it) }
        )
        for (close in closings) {
            val shown = open(picker)
            day(shown, "10").performClick()
            close(shown.requireDialog() as AlertDialog)
            idle()
            assertNull(dialogOf(picker))
            assertEquals(SET, date(picker))
            assertEquals(emptyList<String>(), activity.heardDates())
        }
    }

    @Test
    fun noTimeZoneMovesTheTappedDay() {
        for (zone in listOf("Asia/Tehran", "Pacific/Honolulu", "Pacific/Kiritimati")) {
            for (time in listOf("23:45:00", "00:15:00")) {
                onPicker("2026-12-23 $time", zone) { _, picker ->
                    val shown = open(picker)
                    assertEquals("$zone $time", "Dey 2, 1405", title(shown))
                    day(shown, "10").performClick()
                    press(shown, AlertDialog.BUTTON_POSITIVE)
                    assertEquals(zone, "2026-12-31 $time", date(picker))
                    val reopened = open(picker)
                    assertEquals("$zone $time", "Dey 10, 1405", title(reopened))
                    day(reopened, "30").performClick()
                    press(reopened, AlertDialog.BUTTON_POSITIVE)
                    assertEquals(zone, "2027-01-20 $time", date(picker))
                }
            }
        }
    }

    @Test
    fun aTimeZoneChangeWhileItIsOpenDoesNotMoveTheTappedDay() = onPicker("2026-12-23 00:15:00") { _, picker ->
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"))
        assertEquals("2026-12-22 10:45:00", date(picker))
        val shown = open(picker)
        assertEquals("Dey 1, 1405", title(shown))
        day(shown, "10").performClick()
        press(shown, AlertDialog.BUTTON_POSITIVE)
        assertEquals("2026-12-31 10:45:00", date(picker))
    }

    @Test
    fun aDayTehranStartsAtOneIsPickedAsItself() {
        onPicker("2022-03-21 12:00:00") { _, picker ->
            val shown = open(picker)
            assertEquals("Farvardin 1, 1401", title(shown))
            day(shown, "2").performClick()
            idle()
            assertEquals("Farvardin 2, 1401", title(shown))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals("2022-03-22 12:00:00", date(picker))
            assertEquals("Farvardin 2, 1401", title(open(picker)))
        }
    }

    @Test
    fun theYearsRunFrom1279To1479AndADebtDueIn1430IsPickedThroughThem() = onPicker("2026-12-22 14:35:00") { _, picker ->
        val shown = open(picker)
        tap(shown, R.id.search_date_month_text_view)
        assertEquals(View.VISIBLE, find<View>(shown, R.id.search_date_year_list).visibility)
        assertEquals("1279", years(shown).first().text.toString())
        assertEquals("1479", years(shown).last().text.toString())
        assertEquals(201, years(shown).size)
        assertEquals(listOf("1405"), selected(years(shown)))
        year(shown, "1430").performClick()
        idle()
        assertEquals("Dey 1430", month(shown))
        assertEquals("Friday, Dey 1, 1430", day(shown, "1").contentDescription.toString())
        day(shown, "2").performClick()
        idle()
        assertEquals("Dey 2, 1430", title(shown))
        press(shown, AlertDialog.BUTTON_POSITIVE)
        assertEquals("2051-12-23 14:35:00", date(picker))
    }

    @Test
    fun theFirstAndTheLastListedYearCanBePickedAndTheArrowsGoPastThem() {
        onPicker("2027-03-21 14:35:00") { _, picker ->
            val shown = open(picker)
            assertEquals("Farvardin 1, 1406", title(shown))
            tap(shown, R.id.search_date_month_text_view)
            year(shown, "1279").performClick()
            day(shown, "1").performClick()
            tap(shown, R.id.search_date_previous_button)
            assertEquals("Esfand 1278", month(shown))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals("1900-03-21 14:35:00", date(picker))
        }
        onPicker("2026-12-31 14:35:00") { _, picker ->
            val shown = open(picker)
            tap(shown, R.id.search_date_month_text_view)
            year(shown, "1479").performClick()
            day(shown, "10").performClick()
            repeat(3) { tap(shown, R.id.search_date_next_button) }
            assertEquals("Farvardin 1480", month(shown))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals("2100-12-31 14:35:00", date(picker))
        }
    }

    @Test
    fun anUnconfirmedDayAndTheMonthSurviveARestoreInProcess() = assertDayAndMonthSurvive { it }

    @Test
    fun anUnconfirmedDayAndTheMonthSurviveAParcel() = assertDayAndMonthSurvive { parcelled(it) }

    @Test
    fun theOpenYearsSurviveARestoreInProcess() = assertYearsSurvive { it }

    @Test
    fun theOpenYearsSurviveAParcel() = assertYearsSurvive { parcelled(it) }

    private fun assertDayAndMonthSurvive(handBack: (Bundle) -> Bundle) = JalaliInTehran.run {
        restored(handBack, { shown ->
            day(shown, "10").performClick()
            tap(shown, R.id.search_date_next_button)
        }) { picker ->
            val shown = dialogOf(picker)!!
            assertEquals("Dey 10, 1405", title(shown))
            assertEquals("Bahman 1405", month(shown))
            assertEquals(View.VISIBLE, find<View>(shown, R.id.search_date_grid).visibility)
            tap(shown, R.id.search_date_previous_button)
            assertEquals(listOf("10"), selected(days(shown)))
            assertEquals(SET, date(picker))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals("2026-12-31 14:35:00", date(picker))
        }
    }

    private fun assertYearsSurvive(handBack: (Bundle) -> Bundle) = JalaliInTehran.run {
        restored(handBack, { shown ->
            day(shown, "10").performClick()
            tap(shown, R.id.search_date_month_text_view)
            year(shown, "1430").performClick()
            tap(shown, R.id.search_date_month_text_view)
        }) { picker ->
            val shown = dialogOf(picker)!!
            assertEquals("Dey 10, 1405", title(shown))
            assertEquals("Dey 1430", month(shown))
            assertEquals(View.GONE, find<View>(shown, R.id.search_date_grid).visibility)
            assertEquals(View.VISIBLE, find<View>(shown, R.id.search_date_year_list).visibility)
            assertEquals(listOf("1430"), selected(years(shown)))
            assertInView(year(shown, "1430"))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals("2026-12-31 14:35:00", date(picker))
        }
    }

    @Test
    fun aRecreateKeepsTheDialogAndItsNextTapAndOkStillWork() = JalaliInTehran.run {
        val controller = launch()
        try {
            val before = open(createPicker(controller.get(), TAG, SET))
            day(before, "10").performClick()
            tap(before, R.id.search_date_next_button)
            controller.recreate()
            idle()
            val activity = controller.get()
            val picker = pickerOf(activity, TAG)
            val shown = dialogOf(picker)!!
            assertNotSame(before, shown)
            assertEquals("Dey 10, 1405", title(shown))
            assertEquals("Bahman 1405", month(shown))
            activity.heard.clear()
            day(shown, "1").performClick()
            idle()
            assertEquals("Bahman 1, 1405", title(shown))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals(listOf("2027-01-21 14:35:00"), activity.heardDates())
            assertNull(dialogOf(picker))
        } finally {
            controller.close()
        }
    }

    @Test
    fun twoPickersOnOneScreenEachGetTheirOwnDay() = JalaliInTehran.run {
        val controller = launch()
        try {
            createPicker(controller.get(), TAG, SET)
            createPicker(controller.get(), OTHER_TAG, "2026-06-10 09:20:00")
            val first = open(pickerOf(controller.get(), TAG))
            day(first, "10").performClick()
            press(first, AlertDialog.BUTTON_POSITIVE)
            val second = open(pickerOf(controller.get(), OTHER_TAG))
            assertEquals("Khordad 20, 1405", title(second))
            day(second, "27").performClick()
            controller.recreate()
            idle()
            val picker = pickerOf(controller.get(), TAG)
            val other = pickerOf(controller.get(), OTHER_TAG)
            assertNull(dialogOf(picker))
            press(dialogOf(other)!!, AlertDialog.BUTTON_POSITIVE)
            assertEquals("2026-12-31 14:35:00", date(picker))
            assertEquals("2026-06-17 09:20:00", date(other))
        } finally {
            controller.close()
        }
    }

    @Test
    fun aPickerInsideTheRepeatDialogOpensItAndTakesTheDay() = JalaliInTehran.run {
        val controller = launch()
        try {
            val start = DateUtils.getDateFromSQLDateTimeString(SET)
            RecurrencePickerDialog.newInstance().showPicker(controller.get().supportFragmentManager, RECURRENCE_TAG,
                    RecurrenceSetting.Builder(start, RecurrenceSetting.TYPE_DAILY).build(), true, false)
            idle()
            val spinner = recurrence(controller.get()).requireDialog().findViewById<View>(R.id.start_date_spinner)
            spinner.performClick()
            idle()
            day(dialogOf(startDatePicker(controller.get()))!!, "10").performClick()
            controller.recreate()
            idle()
            val shown = dialogOf(startDatePicker(controller.get()))!!
            assertEquals("Dey 10, 1405", title(shown))
            press(shown, AlertDialog.BUTTON_POSITIVE)
            val recurrence = recurrence(controller.get())
            assertTrue(recurrence.requireDialog().isShowing)
            assertEquals("2026-12-31 14:35:00",
                    DateUtils.getSQLDateTimeString(recurrence.getCurrentRecurrenceSetting().getStartDate()))
            assertEquals("Thu 10 Dey 1405",
                    recurrence.requireDialog().findViewById<EditText>(R.id.start_date_spinner).text.toString())
        } finally {
            controller.close()
        }
    }

    @Test
    fun withGregorianChosenTheMaterialPickerOpens() = onPicker(SET) { _, picker ->
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        assertTrue(open(picker) is MaterialDatePicker<*>)
    }

    @Test
    fun aDialogSavedInJalaliAndRestoredInGregorianDrawsThatCalendarAndStillSetsTheDay() {
        for (handBack in listOf<(Bundle) -> Bundle>({ it }, { parcelled(it) })) {
            JalaliInTehran.run {
                restored(handBack, { shown ->
                    day(shown, "10").performClick()
                    PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
                }) { picker ->
                    val shown = dialogOf(picker)!!
                    assertEquals("Dec 31, 2026", title(shown))
                    assertEquals("December 2026", month(shown))
                    assertEquals(listOf("31"), selected(days(shown)))
                    tap(shown, R.id.search_date_month_text_view)
                    assertEquals("1900", years(shown).first().text.toString())
                    assertEquals("2100", years(shown).last().text.toString())
                    assertEquals(listOf("2026"), selected(years(shown)))
                    press(shown, AlertDialog.BUTTON_POSITIVE)
                    assertEquals("2026-12-31 14:35:00", date(picker))
                }
            }
        }
    }

    @Test
    fun aMaterialPickerSavedInGregorianAndRestoredInJalaliStillWorks() = JalaliInTehran.run {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        restored({ it }, { PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI) }) { picker ->
            val shown = dialogOf(picker) as MaterialDatePicker<*>
            shown.requireDialog().findViewById<View>(com.google.android.material.R.id.confirm_button).performClick()
            idle()
            assertEquals(SET, date(picker))
        }
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        restored({ parcelled(it) }, { PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI) }) { picker ->
            val shown = dialogOf(picker)!!
            assertEquals("Dey 2, 1405", title(shown))
            day(shown, "10").performClick()
            press(shown, AlertDialog.BUTTON_POSITIVE)
            assertEquals("2026-12-31 14:35:00", date(picker))
        }
    }

    @Test
    fun inPersianTheTitleTheDaysAndTheYearsHavePersianDigits() = onPicker(SET, language = "fa") { _, picker ->
        val shown = open(picker)
        assertEquals("۲ دی ۱۴۰۵", title(shown))
        assertEquals("دی ۱۴۰۵", month(shown))
        assertEquals(listOf("۲"), selected(days(shown)))
        tap(shown, R.id.search_date_month_text_view)
        assertEquals("۱۲۷۹", years(shown).first().text.toString())
        assertEquals("۱۴۷۹", years(shown).last().text.toString())
        tap(shown, R.id.search_date_month_text_view)
        day(shown, "۱۰").performClick()
        press(shown, AlertDialog.BUTTON_POSITIVE)
        assertEquals("2026-12-31 14:35:00", date(picker))
    }

    @Test
    fun theKeyboardReachesTheArrowsTheTitleEveryDayAndBothButtons() = onPicker(SET) { _, picker ->
        val shown = open(picker)
        val dialog = shown.requireDialog() as AlertDialog
        val decor = dialog.window!!.decorView
        assertEquals(R.id.search_date_previous_button, decor.findFocus().id)
        val reached = LinkedHashSet<View>()
        var focused: View? = decor.findFocus()
        while (focused != null && reached.add(focused)) {
            focused = focused.focusSearch(View.FOCUS_FORWARD)
            focused?.requestFocus()
        }
        val expected = listOf<View>(find(shown, R.id.search_date_previous_button),
                find(shown, R.id.search_date_month_text_view), find(shown, R.id.search_date_next_button)) +
                days(shown).filter { it.text.isNotEmpty() } +
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE) + dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        assertEquals(35, expected.size)
        assertEquals(expected.toSet(), reached)
        for (view in expected) {
            assertTrue(view.isImportantForAccessibility)
        }
    }

    @Test
    fun theYearsOpenedWithTheKeyboardFocusTheShownYearAndAPickGivesTheFocusBack() = onPicker(SET) { _, picker ->
        val shown = open(picker)
        val title = find<View>(shown, R.id.search_date_month_text_view)
        assertTrue(title.requestFocus())
        tap(shown, R.id.search_date_month_text_view)
        assertTrue(year(shown, "1405").isFocused)
        assertInView(year(shown, "1405"))
        year(shown, "1405").performClick()
        idle()
        assertTrue(title.isFocused)
        assertInView(title)
    }

    @Test
    fun theYearsOpenedWithTalkBackFocusTheShownYear() = onPicker(SET) { activity, picker ->
        val accessibility = activity.getSystemService(AccessibilityManager::class.java)
        shadowOf(accessibility).setEnabled(true)
        shadowOf(accessibility).setTouchExplorationEnabled(true)
        val shown = open(picker)
        val title = find<View>(shown, R.id.search_date_month_text_view)
        assertTrue(title.performAccessibilityAction(AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null))
        title.performAccessibilityAction(AccessibilityNodeInfoCompat.ACTION_CLICK, null)
        idle()
        assertEquals("[1405]", shadowOf(accessibility).sentAccessibilityEvents
                .last { it.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED }.text.toString())
        assertInView(year(shown, "1405"))
    }

    @Test
    fun itsSurfaceShowsThroughAndItsTextStandsOutInEveryTheme() = JalaliInTehran.run {
        val original = ThemeEngine.getTheme().mode
        val surfaces = mapOf(ThemeEngine.Mode.LIGHT to 0xFFFFFFFF.toInt(),
                ThemeEngine.Mode.DARK to 0xFF424242.toInt(), ThemeEngine.Mode.DEEP_DARK to 0xFF000000.toInt())
        try {
            for ((mode, surface) in surfaces) {
                ThemeEngine.setMode(mode)
                ActivityScenario.launch(CalculatorActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        val shown = open(createPicker(activity, TAG, SET))
                        val grid = find<View>(shown, R.id.search_date_grid)
                        assertEquals(surface, MaterialColors.getColor(grid,
                                com.google.android.material.R.attr.colorSurfaceContainerHigh))
                        assertEquals("$mode", emptyList<String>(), paintedBehind(grid))
                        val texts = listOf(find<TextView>(shown, R.id.search_date_month_text_view), day(shown, "3"), row(shown, 0)[0])
                        for (text in texts) {
                            assertContrast("$mode ${text.text}", 4.5, text.currentTextColor, surface)
                        }
                        assertContrast("$mode arrow", 3.0, ThemeEngine.getTheme().iconColor, surface)
                        assertContrast("$mode accent", 3.0, ThemedDialog.getAccentColor(), surface)
                        assertContrast("$mode selected", 3.0, day(shown, "2").currentTextColor, ThemedDialog.getAccentColor())
                    }
                }
            }
        } finally {
            ThemeEngine.setMode(original)
        }
    }

    private fun assertContrast(name: String, least: Double, color: Int, surface: Int) {
        val contrast = ColorUtils.calculateContrast(ColorUtils.compositeColors(color, surface), surface)
        assertTrue("$name $contrast", contrast >= least)
    }

    private fun paintedBehind(view: View): List<String> {
        return generateSequence(view) { it.parent as? View }.takeWhile { it.id != android.R.id.content }
                .filter { (it.background as? ColorDrawable)?.color ?: 0 != 0 }.map { it.toString() }.toList()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h480dp-port")
    fun onASmallPhoneEverythingFits() = assertEverythingFits()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h480dp-port", fontScale = 2.0f)
    fun onASmallPhoneAtTheLargestFontEverythingFits() = assertEverythingFits()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33], qualifiers = "w320dp-h480dp-port", fontScale = 2.0f)
    fun onASmallPhoneWithAndroid13AtTheLargestFontEverythingFits() = assertEverythingFits()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w640dp-h320dp-land")
    fun inLandscapeEverythingFits() = assertEverythingFits()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w640dp-h320dp-land", fontScale = 2.0f)
    fun inLandscapeAtTheLargestFontEverythingFits() = assertEverythingFits()

    private fun assertEverythingFits() {
        for (language in listOf("en", "fa", "de")) {
            onPicker("2026-06-10 14:35:00", language = language) { _, picker ->
                val shown = open(picker)
                assertButtonsOnScreen(shown)
                val title = find<TextView>(shown, androidx.appcompat.R.id.alertTitle)
                assertEquals(title.text.toString(), 0, (0 until title.lineCount).sumOf { title.layout.getEllipsisCount(it) })
                val months = HashSet<String>()
                repeat(12) {
                    months.add(month(shown))
                    assertEachLineShownWhole(find(shown, R.id.search_date_month_text_view))
                    assertShownWhole(find(shown, R.id.search_date_previous_button))
                    assertShownWhole(find(shown, R.id.search_date_next_button))
                    row(shown, 0).forEach { assertCellShownWhole(it) }
                    days(shown).filter { it.text.isNotEmpty() }.forEach { assertCellShownWhole(it) }
                    assertButtonsOnScreen(shown)
                    tap(shown, R.id.search_date_next_button)
                }
                assertEquals(12, months.size)
                tap(shown, R.id.search_date_month_text_view)
                years(shown).forEach { assertCellShownWhole(it) }
                assertButtonsOnScreen(shown)
            }
        }
    }

    private fun assertButtonsOnScreen(shown: DialogFragment) {
        val dialog = shown.requireDialog() as AlertDialog
        for (which in listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE)) {
            val button = dialog.getButton(which)
            assertTextWhole(button)
            assertOnScreenWhole(button)
        }
    }

    private fun assertShownWhole(view: View) {
        view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), true)
        assertOnScreenWhole(view)
    }

    private fun assertCellShownWhole(cell: TextView) {
        assertShownWhole(cell)
        assertTextWhole(cell)
    }

    private fun assertOnScreenWhole(view: View) {
        val name = (view as? TextView)?.text ?: view.contentDescription
        val visible = Rect()
        assertTrue("$name is off screen", view.getGlobalVisibleRect(visible))
        assertEquals("$name is cut", "${view.width}x${view.height}", "${visible.width()}x${visible.height()}")
        val display = view.resources.displayMetrics
        val window = IntArray(2)
        view.rootView.getLocationOnScreen(window)
        assertTrue("$name is under the edge", window[0] + visible.right <= display.widthPixels &&
                window[1] + visible.bottom <= display.heightPixels)
    }

    private fun assertEachLineShownWhole(view: TextView) {
        assertTrue("${view.text} is cut", view.layout.height <= view.height)
        for (line in 0 until view.lineCount) {
            val bounds = Rect()
            view.getLineBounds(line, bounds)
            view.requestRectangleOnScreen(Rect(bounds), true)
            val visible = Rect()
            assertTrue("${view.text} is off screen", view.getLocalVisibleRect(visible))
            assertTrue("line $line of ${view.text} is cut", visible.contains(bounds))
        }
    }

    private fun assertTextWhole(view: TextView) {
        assertTrue("${view.text} is cut", view.layout.height <= view.height)
        for (word in view.text.split(" ")) {
            assertTrue("$word is broken", Layout.getDesiredWidth(word, view.paint) <= view.layout.width)
        }
    }

    private fun assertInView(view: View) {
        val visible = Rect()
        assertTrue(view.getGlobalVisibleRect(visible))
        assertEquals(view.height, visible.height())
    }

    private fun onPicker(start: String?, zone: String = "Asia/Tehran", language: String = "en",
                         block: (DateTimePickerTest.ControllerActivity, DateTimePicker) -> Unit) = JalaliInTehran.run {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        if (language != "en") {
            RuntimeEnvironment.setQualifiers("+$language")
            Locale.setDefault(Locale.forLanguageTag(language))
        }
        val controller = launch()
        try {
            val picker = createPicker(controller.get(), TAG, start)
            controller.get().heard.clear()
            block(controller.get(), picker)
        } finally {
            controller.close()
        }
    }

    private fun restored(handBack: (Bundle) -> Bundle, before: (DialogFragment) -> Unit, after: (DateTimePicker) -> Unit) {
        val controller = launch()
        val saved = Bundle()
        try {
            before(open(createPicker(controller.get(), TAG, SET)))
            controller.pause().stop().saveInstanceState(saved)
        } finally {
            controller.destroy()
        }
        val restored: ActivityController<DateTimePickerTest.ControllerActivity> =
                Robolectric.buildActivity(DateTimePickerTest.ControllerActivity::class.java).setup(handBack(saved))
        try {
            idle()
            after(pickerOf(restored.get(), TAG))
        } finally {
            restored.close()
        }
    }

    private fun parcelled(bundle: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(bundle)
            parcel.setDataPosition(0)
            return parcel.readBundle(ApplicationProvider.getApplicationContext<Context>().classLoader)!!
        } finally {
            parcel.recycle()
        }
    }

    private fun launch(): ActivityController<DateTimePickerTest.ControllerActivity> {
        return Robolectric.buildActivity(DateTimePickerTest.ControllerActivity::class.java).setup()
    }

    private fun createPicker(activity: AppCompatActivity, tag: String, start: String?): DateTimePicker {
        val picker = DateTimePicker.createPicker(activity.supportFragmentManager, tag,
                start?.let { DateUtils.getDateFromSQLDateTimeString(it) })
        activity.supportFragmentManager.executePendingTransactions()
        return picker
    }

    private fun open(picker: DateTimePicker): DialogFragment {
        picker.showDatePicker()
        idle()
        return dialogOf(picker)!!
    }

    private fun dialogOf(picker: DateTimePicker): DialogFragment? {
        return picker.childFragmentManager.findFragmentByTag("${picker.tag}::DatePicker") as DialogFragment?
    }

    private fun pickerOf(activity: AppCompatActivity, tag: String): DateTimePicker {
        return pickerIn(activity.supportFragmentManager, tag)
    }

    private fun pickerIn(fragmentManager: FragmentManager, tag: String): DateTimePicker {
        return fragmentManager.findFragmentByTag(tag) as DateTimePicker
    }

    private fun recurrence(activity: AppCompatActivity): RecurrencePickerDialog {
        return activity.supportFragmentManager.findFragmentByTag(RECURRENCE_TAG) as RecurrencePickerDialog
    }

    private fun startDatePicker(activity: AppCompatActivity): DateTimePicker {
        return pickerIn(recurrence(activity).childFragmentManager, START_DATE_TAG)
    }

    private fun DateTimePickerTest.ControllerActivity.heardDates(): List<String> {
        return heard.map { DateUtils.getSQLDateTimeString(it) }
    }

    private fun date(picker: DateTimePicker): String {
        return DateUtils.getSQLDateTimeString(picker.getCurrentDateTime())
    }

    private fun press(shown: DialogFragment, which: Int) {
        (shown.requireDialog() as AlertDialog).getButton(which).performClick()
        idle()
    }

    private fun tapOutside(dialog: AlertDialog) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0L, 0L, action, -1000f, -1000f, 0)
            dialog.window!!.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    private fun tap(shown: DialogFragment, id: Int) {
        find<View>(shown, id).performClick()
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun <T : View> find(shown: DialogFragment, id: Int): T {
        return shown.requireDialog().findViewById(id)
    }

    private fun title(shown: DialogFragment): String {
        return find<TextView>(shown, androidx.appcompat.R.id.alertTitle).text.toString()
    }

    private fun month(shown: DialogFragment): String {
        return find<TextView>(shown, R.id.search_date_month_text_view).text.toString()
    }

    private fun row(shown: DialogFragment, row: Int): List<TextView> {
        val line = find<ViewGroup>(shown, R.id.search_date_grid).getChildAt(row) as ViewGroup
        return (0 until line.childCount).map { line.getChildAt(it) as TextView }
    }

    private fun days(shown: DialogFragment): List<TextView> {
        return (1..6).flatMap { row(shown, it) }
    }

    private fun day(shown: DialogFragment, text: String): TextView {
        return days(shown).single { it.text.toString() == text }
    }

    private fun years(shown: DialogFragment): List<TextView> {
        val list = find<ViewGroup>(shown, R.id.search_date_year_list)
        return (0 until list.childCount).map { list.getChildAt(it) as ViewGroup }
                .flatMap { line -> (0 until line.childCount).map { line.getChildAt(it) } }
                .filterIsInstance<TextView>()
    }

    private fun year(shown: DialogFragment, text: String): TextView {
        return years(shown).single { it.text.toString() == text }
    }

    private fun selected(cells: List<TextView>): List<String> {
        return cells.filter { it.isSelected }.map { it.text.toString() }
    }
}
