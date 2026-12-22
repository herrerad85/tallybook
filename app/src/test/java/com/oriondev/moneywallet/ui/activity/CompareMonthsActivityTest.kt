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

package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.RotateDrawable
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView

import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.loader.app.LoaderManager
import androidx.test.core.app.ApplicationProvider

import com.google.android.material.chip.Chip
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.CompareMonthsLedger
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.text.NumberFormat
import java.util.Calendar
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "h2000dp")
class CompareMonthsActivityTest {

    companion object {

        private const val NAME = 0
        private const val CHANGE = 1
        private const val AVERAGE = 2
        private const val NEWEST = 3
        private const val HIDDEN = "••••"
    }

    private lateinit var mContext: Context
    private lateinit var mLedger: CompareMonthsLedger
    private val mControllers = ArrayList<ActivityController<CompareMonthsActivity>>()
    private var mWallet = 0L

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mContext)
        TestDatabases.useFreshDatabase(mContext)
        PreferenceManager.setHideAmountsEnabled(false)
        PreferenceManager.setCurrentFirstDayOfMonth(1)
        mLedger = CompareMonthsLedger(mContext)
        mWallet = mLedger.wallet("Euros", "EUR", true)
        PreferenceManager.setCurrentWallet(mContext, mWallet)
    }

    @After
    fun tearDown() {
        for (controller in mControllers) {
            if (!controller.get().isDestroyed) {
                controller.destroy()
            }
        }
    }

    @Test
    fun rowsSortByTheNewestMonthBiggestFirstWithTiesByNameAndAParentNameTapShowsThenHidesItsChildren() {
        val home = expense("Home", null)
        val rent = expense("Rent", home)
        val power = expense("Power", home)
        val books = expense("Books", null)
        val food = expense("Food", null)
        mLedger.expense(mWallet, rent, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, power, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, books, 500L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        val activity = open()

        val homeRentSixHundredPlusPowerTwoHundredAheadOfTwoFiveHundredsByName =
                listOf("EUR", "Home", "Books", "Food", total())
        assertEquals(homeRentSixHundredPlusPowerTwoHundredAheadOfTwoFiveHundredsByName, names(activity))
        assertEquals(mContext.getString(R.string.description_show_subcategories, "Home"),
                cellOf(activity, "Home", NAME).contentDescription)

        cellOf(activity, "Home", NAME).performClick()
        assertEquals(listOf("EUR", "Home", "Rent", "Power", "Books", "Food", total()), names(activity))
        assertEquals(mContext.getString(R.string.description_hide_subcategories, "Home"),
                cellOf(activity, "Home", NAME).contentDescription)

        cellOf(activity, "Home", NAME).performClick()
        assertEquals(homeRentSixHundredPlusPowerTwoHundredAheadOfTwoFiveHundredsByName, names(activity))
    }

    @Test
    fun aMonthCellOpensItsCategoryForThatMonthAHeaderOpensThePeriodAndTheOtherCellsOpenNothing() {
        val home = expense("Home", null)
        val rent = expense("Rent", home)
        mLedger.expense(mWallet, rent, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, rent, 300L, CompareMonthsLedger.day(1, 10, 1, 12))
        val activity = open()
        val shadow = shadowOf(activity)

        cellOf(activity, "Home", NEWEST + 1).performClick()
        val homeLastMonth = shadow.nextStartedActivity
        assertEquals(TransactionListActivity::class.java.name, homeLastMonth.component!!.className)
        assertEquals(home, homeLastMonth.getLongExtra(TransactionListActivity.CATEGORY_ID, 0L))
        assertEquals(CompareMonthsLedger.periodStart(1, 1), homeLastMonth.getSerializableExtra(TransactionListActivity.START_DATE))
        assertEquals(CompareMonthsLedger.periodEnd(1, 1), homeLastMonth.getSerializableExtra(TransactionListActivity.END_DATE))

        cellOf(activity, "Home", NAME).performClick()
        cellOf(activity, "Rent", NEWEST).performClick()
        val rentThisMonth = shadow.nextStartedActivity
        assertEquals(rent, rentThisMonth.getLongExtra(TransactionListActivity.CATEGORY_ID, 0L))
        assertEquals(CompareMonthsLedger.periodStart(0, 1), rentThisMonth.getSerializableExtra(TransactionListActivity.START_DATE))
        assertEquals(CompareMonthsLedger.periodEnd(0, 1), rentThisMonth.getSerializableExtra(TransactionListActivity.END_DATE))

        cellOf(activity, "EUR", NEWEST + 1).performClick()
        val period = shadow.nextStartedActivity
        assertEquals(PeriodDetailActivity::class.java.name, period.component!!.className)
        assertEquals(CompareMonthsLedger.periodStart(1, 1), period.getSerializableExtra(PeriodDetailActivity.START_DATE))
        assertEquals(CompareMonthsLedger.periodEnd(1, 1), period.getSerializableExtra(PeriodDetailActivity.END_DATE))

        for (cell in listOf(cellOf(activity, "Home", CHANGE), cellOf(activity, "Home", AVERAGE),
                cellOf(activity, total(), NAME), cellOf(activity, total(), CHANGE),
                cellOf(activity, total(), AVERAGE), cellOf(activity, total(), NEWEST))) {
            cell.performClick()
            assertNull(shadow.nextStartedActivity)
        }
    }

    @Test
    fun theCountAndTheDirectionSurviveReopeningWhileTheEndMonthReopensOnTheCurrentMonth() {
        val salary = mLedger.category("Salary", null, Contract.CategoryType.INCOME)
        mLedger.income(mWallet, salary, 900L, firstOfThisMonth())
        mLedger.income(mWallet, salary, 700L, CompareMonthsLedger.day(1, 10, 1, 12))
        val first = open()
        first.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(first)
        first.findViewById<View>(R.id.compare_months_incomes_chip).performClick()
        await(first)
        first.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(first)
        assertEquals(DateFormatter.getDateRange(mContext, CompareMonthsLedger.periodStart(1, 1), CompareMonthsLedger.periodEnd(1, 1)),
                headerTexts(first)[NEWEST])
        mControllers.single().pause().stop().destroy()

        val reopened = open()

        val threeByDefaultPlusOne = 4
        assertEquals(plural(R.plurals.compare_months_count, threeByDefaultPlusOne), text(reopened, R.id.compare_months_count_text_view))
        assertTrue(reopened.findViewById<Chip>(R.id.compare_months_incomes_chip).isChecked)
        assertEquals(listOf("EUR", "Salary", total()), names(reopened))
        assertEquals(NEWEST + threeByDefaultPlusOne, headerTexts(reopened).size)
        assertEquals(currentMonthSoFar(), headerTexts(reopened)[NEWEST])
        assertFalse(reopened.findViewById<View>(R.id.compare_months_later_button).isEnabled)
    }

    @Test
    fun theLaterArrowIsOffOnTheCurrentMonthAndOnOneMonthBackAndTheCountStopsAtTwoAndSix() {
        val activity = open()
        val later = activity.findViewById<View>(R.id.compare_months_later_button)
        val fewer = activity.findViewById<View>(R.id.compare_months_fewer_button)
        val more = activity.findViewById<View>(R.id.compare_months_more_button)

        assertFalse(later.isEnabled)
        activity.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(activity)
        assertTrue(later.isEnabled)
        later.performClick()
        await(activity)
        assertFalse(later.isEnabled)

        fewer.performClick()
        await(activity)
        assertFalse(fewer.isEnabled)
        fewer.performClick()
        assertEquals(plural(R.plurals.compare_months_count, 2), text(activity, R.id.compare_months_count_text_view))
        assertEquals(2, PreferenceManager.getCompareMonthsCount())
        repeat(5) {
            more.performClick()
            await(activity)
        }
        assertFalse(more.isEnabled)
        assertEquals(plural(R.plurals.compare_months_count, 6), text(activity, R.id.compare_months_count_text_view))
        assertEquals(6, PreferenceManager.getCompareMonthsCount())
    }

    @Test
    fun withAmountsHiddenEveryAmountAndEveryCellDescriptionIsMaskedWhileThePercentShowsAsOnThePie() {
        PreferenceManager.setHideAmountsEnabled(true)
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 1, 1, 12))
        val activity = open()

        val labels = headerTexts(activity)
        for (name in listOf("Food", total())) {
            val cells = cellsOf(activity, name)
            for (index in AVERAGE until cells.size) {
                assertMasked(cells[index].text.toString())
            }
            val changeSixHundredMinusAverageThreeHundredPlusZeroOverTwo = 600.0 - (300.0 + 0.0) / 2
            val percent = NumberFormat.getPercentInstance().format(changeSixHundredMinusAverageThreeHundredPlusZeroOverTwo / ((300.0 + 0.0) / 2))
            val template = mContext.getString(R.string.compare_months_change_percent, "\u0000", percent)
            val change = cells[CHANGE].text.toString()
            assertTrue(change, change.endsWith(template.substringAfter("\u0000")))
            assertMasked(change.removeSuffix(template.substringAfter("\u0000")))
        }
        val cells = cellsOf(activity, "Food")
        for (index in NEWEST until cells.size) {
            assertEquals(mContext.getString(R.string.compare_months_cell_description, "Food", labels[index], cells[index].text),
                    cells[index].contentDescription)
            assertMasked(cells[index].text.toString())
        }
    }

    @Test
    fun aZeroAverageShowsTheChangeWithNoPercent() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        PreferenceManager.setCompareMonthsCount(2)
        val activity = open()

        val change = cellOf(activity, "Food", CHANGE).text.toString()

        assertFalse(change, change.contains("%"))
        assertTrue(change, change.contains("5"))
    }

    @Test
    fun theRunningMonthHeaderIsMarkedSoFarAndTheAverageHeaderNamesTheSameDaysWhileACompleteMonthHasNeither() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 200L, CompareMonthsLedger.day(1, 10, 1, 12))
        val dayN = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val activity = open()

        assertEquals(plural(R.plurals.compare_months_average_same_days, dayN), headerTexts(activity)[AVERAGE])
        assertEquals(currentMonthSoFar(), headerTexts(activity)[NEWEST])

        activity.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(activity)

        assertEquals(mContext.getString(R.string.compare_months_average), headerTexts(activity)[AVERAGE])
        assertEquals(DateFormatter.getDateRange(mContext, CompareMonthsLedger.periodStart(1, 1), CompareMonthsLedger.periodEnd(1, 1)),
                headerTexts(activity)[NEWEST])
    }

    @Test
    fun aParentWithChildrenShowsAnEndArrowTurnedHalfWayRoundOnceItsChildrenShowWhileAChildAndAParentWithoutChildrenShowNone() {
        val home = expense("Home", null)
        val rent = expense("Rent", home)
        val power = expense("Power", home)
        val food = expense("Food", null)
        mLedger.expense(mWallet, rent, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, power, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        val activity = open()

        val collapsed = arrowOf(activity, "Home") as RotateDrawable
        assertEquals(0f, collapsed.fromDegrees, 0f)
        assertEquals(180f, collapsed.toDegrees, 0f)
        assertEquals(0, collapsed.level)
        assertNull(arrowOf(activity, "Food"))

        cellOf(activity, "Home", NAME).performClick()

        val expanded = arrowOf(activity, "Home") as RotateDrawable
        assertEquals(0f, expanded.fromDegrees, 0f)
        assertEquals(180f, expanded.toDegrees, 0f)
        assertEquals(10000, expanded.level)
        assertNull(arrowOf(activity, "Rent"))
        assertNull(arrowOf(activity, "Power"))
        assertNull(arrowOf(activity, "Food"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aCollapsedParentWhoseNameIsTheLongestInTheColumnStaysOnOneLineBesideItsArrow() {
        val transport = expense("Transport", null)
        val bus = expense("Bus", transport)
        val taxi = expense("Taxi", transport)
        val food = expense("Food", null)
        mLedger.expense(mWallet, bus, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, taxi, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        val activity = open()
        relayout(activity)

        assertEquals(1, cellOf(activity, "Transport", NAME).layout.lineCount)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftACollapsedParentShowsItsArrowOnTheLeftAndItsLongestNameStaysOnOneLine() {
        val transport = expense("Transport", null)
        val bus = expense("Bus", transport)
        val taxi = expense("Taxi", transport)
        val food = expense("Food", null)
        mLedger.expense(mWallet, bus, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, taxi, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        val activity = open()
        relayout(activity)

        val name = cellOf(activity, "Transport", NAME)
        assertEquals(View.LAYOUT_DIRECTION_RTL, name.layoutDirection)
        assertTrue(name.compoundDrawables[0] is RotateDrawable)
        assertNull(name.compoundDrawables[2])
        assertEquals(1, name.layout.lineCount)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(fontScale = 2.0f)
    fun atTwiceTheFontSizeAParentNameBesideItsArrowAndItsChildNameEachStayOnOneLine() {
        val activity = openTransportWithElectricity()
        relayout(activity)
        val parent = cellOf(activity, "Transport", NAME)
        val eighteenSpGrownToThirtyDpNotThirtySix = 30f
        assertEquals(eighteenSpGrownToThirtyDpNotThirtySix, parent.textSize / activity.resources.displayMetrics.density, 0f)
        assertTrue(parent.compoundDrawables[2] is RotateDrawable)
        val collapsed = parent.layout.lineCount

        parent.performClick()
        idle()
        relayout(activity)

        assertEquals("lines of the collapsed parent, the expanded parent and the child", listOf(1, 1, 1),
                listOf(collapsed, parent.layout.lineCount, cellOf(activity, "Electricity", NAME).layout.lineCount))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl", fontScale = 2.0f)
    fun inRightToLeftAtTwiceTheFontSizeAParentNameBesideItsArrowAndItsChildNameEachStayOnOneLine() {
        val activity = openTransportWithElectricity()
        relayout(activity)
        val parent = cellOf(activity, "Transport", NAME)
        val eighteenSpGrownToThirtyDpNotThirtySix = 30f
        assertEquals(eighteenSpGrownToThirtyDpNotThirtySix, parent.textSize / activity.resources.displayMetrics.density, 0f)
        assertEquals(View.LAYOUT_DIRECTION_RTL, parent.layoutDirection)
        assertTrue(parent.compoundDrawables[0] is RotateDrawable)
        val collapsed = parent.layout.lineCount

        parent.performClick()
        idle()
        relayout(activity)

        assertEquals("lines of the collapsed parent, the expanded parent and the child", listOf(1, 1, 1),
                listOf(collapsed, parent.layout.lineCount, cellOf(activity, "Electricity", NAME).layout.lineCount))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(fontScale = 1.0f)
    fun atTheNormalFontSizeTheNameColumnIsLimitedToOneHundredAndSixtyDp() {
        val activity = openTransportWithElectricity()
        assertEquals("mdpi", 1f, activity.resources.displayMetrics.density, 0f)

        val oneHundredAndSixtyDpAtOnePixelPerDp = 160
        assertNamesLimitedTo(activity, oneHundredAndSixtyDpAtOnePixelPerDp)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(fontScale = 0.85f)
    fun atASmallFontSizeTheNameColumnIsStillLimitedToOneHundredAndSixtyDp() {
        val activity = openTransportWithElectricity()
        assertEquals("mdpi", 1f, activity.resources.displayMetrics.density, 0f)
        assertTrue("the small font size is on", cellOf(activity, "Transport", NAME).textSize < 18f)

        val oneHundredAndSixtyDpAtOnePixelPerDp = 160
        assertNamesLimitedTo(activity, oneHundredAndSixtyDpAtOnePixelPerDp)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+420dpi", fontScale = 1.0f)
    fun atAFractionOfAPixelPerDpAndTheNormalFontSizeTheNameColumnIsLimitedToOneHundredAndSixtyDp() {
        val activity = openTransportWithElectricity()
        assertEquals("420dpi", 2.625f, activity.resources.displayMetrics.density, 0f)

        val oneHundredAndSixtyDpAtTwoPointSixTwoFivePixelsPerDp = 420
        assertNamesLimitedTo(activity, oneHundredAndSixtyDpAtTwoPointSixTwoFivePixelsPerDp)
    }

    @Test
    fun theChangeTheAverageAndEachTotalMonthCellAreDescribedByRowColumnAndShownText() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 1, 1, 12))
        val activity = open()

        assertFiguresAndTotalAreDescribed(activity)
    }

    @Test
    fun withAmountsHiddenTheChangeTheAverageAndTheTotalMonthCellDescriptionsCarryOnlyTheMaskedText() {
        PreferenceManager.setHideAmountsEnabled(true)
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 1, 1, 12))
        val activity = open()

        assertFiguresAndTotalAreDescribed(activity)
        val food0 = cellsOf(activity, "Food")
        val total0 = cellsOf(activity, total())
        for (cell in listOf(food0[CHANGE], food0[AVERAGE], total0[NEWEST + 1])) {
            assertTrue(cell.text.toString(), cell.text.contains(HIDDEN))
        }
        assertMasked(food0[AVERAGE].text.toString())
        assertMasked(total0[NEWEST + 1].text.toString())
    }

    @Test
    fun afterTheFirstLoadTappingEarlierKeepsTheProgressBarHiddenAndTheTableTopInPlaceUntilTheReloadLandsAndAfter() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 10, 1, 12))
        val activity = open()
        val progress = activity.findViewById<View>(R.id.compare_months_progress_bar)
        val table = activity.findViewById<TableLayout>(R.id.compare_months_table_layout)
        val loaders = LoaderManager.getInstance(activity)
        val top = topInContent(activity, table)
        assertEquals(View.GONE, progress.visibility)

        activity.findViewById<View>(R.id.compare_months_earlier_button).performClick()

        assertTrue("the reload is still running", loaders.hasRunningLoaders())
        for (i in 0 until 400) {
            assertEquals("progress bar while loading", View.GONE, progress.visibility)
            assertEquals("table top while loading", top, topInContent(activity, table))
            if (!loaders.hasRunningLoaders()) {
                break
            }
            idle()
            Thread.sleep(25)
        }
        assertFalse("the months were read", loaders.hasRunningLoaders())
        idle()
        assertEquals(DateFormatter.getDateRange(mContext, CompareMonthsLedger.periodStart(1, 1), CompareMonthsLedger.periodEnd(1, 1)),
                headerTexts(activity)[NEWEST])
        assertEquals(View.GONE, progress.visibility)
        assertEquals(top, topInContent(activity, table))
    }

    @Test
    fun theWindowStaysTwoMonthsBackAcrossARecreateAndTheLaterArrowStillStepsForward() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 500L, CompareMonthsLedger.day(2, 1, 1, 12))
        val first = open()
        first.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(first)
        first.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(first)

        val recreated = recreate()

        assertEquals(DateFormatter.getDateRange(mContext, CompareMonthsLedger.periodStart(2, 1), CompareMonthsLedger.periodEnd(2, 1)),
                headerTexts(recreated)[NEWEST])
        val later = recreated.findViewById<View>(R.id.compare_months_later_button)
        assertTrue(later.isEnabled)
        later.performClick()
        await(recreated)
        assertEquals(DateFormatter.getDateRange(mContext, CompareMonthsLedger.periodStart(1, 1), CompareMonthsLedger.periodEnd(1, 1)),
                headerTexts(recreated)[NEWEST])
    }

    @Test
    fun anExpandedParentStillShowsItsChildrenAfterARecreate() {
        val home = expense("Home", null)
        val rent = expense("Rent", home)
        val power = expense("Power", home)
        mLedger.expense(mWallet, rent, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, power, 200L, firstOfThisMonth())
        val first = open()
        cellOf(first, "Home", NAME).performClick()
        assertEquals(listOf("EUR", "Home", "Rent", "Power", total()), names(first))

        val recreated = recreate()

        assertEquals(listOf("EUR", "Home", "Rent", "Power", total()), names(recreated))
    }

    @Test
    fun theTappedParentNameCellStaysTheSameAttachedViewAcrossAnExpandAndACollapse() {
        val activity = openTwoParentsWithChildrenAndASecondCurrency()
        val home = cellOf(activity, "Home", NAME)
        assertTrue(home.isAttachedToWindow)

        home.performClick()
        idle()
        assertSame(home, cellOf(activity, "Home", NAME))
        assertTrue(home.isAttachedToWindow)

        home.performClick()
        idle()
        assertSame(home, cellOf(activity, "Home", NAME))
        assertTrue(home.isAttachedToWindow)
    }

    @Test
    fun expandingAParentInsertsOnlyItsChildRowsRightAfterItAndCollapsingLeavesTheRowsThatWereThereBefore() {
        val activity = openTwoParentsWithChildrenAndASecondCurrency()
        val before = tableRows(activity)
        assertEquals(listOf("EUR", "Home", "Garden", total(), "USD", "Travel", total()), names(activity))

        cellOf(activity, "Home", NAME).performClick()
        idle()

        val homeRentSixHundredAheadOfPowerTwoHundred = listOf("EUR", "Home", "Rent", "Power", "Garden", total(), "USD", "Travel", total())
        assertEquals(homeRentSixHundredAheadOfPowerTwoHundred, names(activity))
        val expanded = tableRows(activity)
        assertSameRows(before, expanded.filterIndexed { index, _ -> index != 2 && index != 3 })

        cellOf(activity, "Home", NAME).performClick()
        idle()

        assertSameRows(before, tableRows(activity))
    }

    @Test
    fun expandingTurnsTheSameArrowAndSaysHideWhileCollapsingTurnsItBackAndSaysShow() {
        val activity = openTwoParentsWithChildrenAndASecondCurrency()
        val arrow = arrowOf(activity, "Home") as RotateDrawable
        assertEquals(0, arrow.level)

        cellOf(activity, "Home", NAME).performClick()
        idle()
        assertSame(arrow, arrowOf(activity, "Home"))
        assertEquals(10000, arrow.level)
        assertEquals(mContext.getString(R.string.description_hide_subcategories, "Home"),
                cellOf(activity, "Home", NAME).contentDescription)

        cellOf(activity, "Home", NAME).performClick()
        idle()
        assertSame(arrow, arrowOf(activity, "Home"))
        assertEquals(0, arrow.level)
        assertEquals(mContext.getString(R.string.description_show_subcategories, "Home"),
                cellOf(activity, "Home", NAME).contentDescription)
    }

    @Test
    fun expandingACategoryInOneCurrencyExpandsItInTheOtherAndCollapsingItInTheOtherCollapsesBoth() {
        expandHomeFromOneSectionAndCollapseItFromTheOther("EUR", "USD")
    }

    @Test
    fun expandingACategoryInTheSecondCurrencyExpandsItInTheFirstAndCollapsingItInTheFirstCollapsesBoth() {
        expandHomeFromOneSectionAndCollapseItFromTheOther("USD", "EUR")
    }

    @Test
    fun theTableAfterExpandingACategoryInPlaceEqualsTheTableARecreateBuildsFromScratch() {
        val first = openHomeInEurosWithTwoChildrenAndInDollarsWithOne(false)
        cellIn(first, "EUR", "Home", NAME).performClick()
        idle()
        val inPlace = rowTexts(first)

        val recreated = recreate()

        assertEquals(names(recreated), inPlace.map { it[NAME] })
        assertEquals(rowTexts(recreated), inPlace)
    }

    @Test
    fun expandingACategoryLeavesASectionWhereItHasNoChildrenAloneAndCollapsingRestoresTheRows() {
        val activity = openHomeInEurosWithTwoChildrenAndInDollarsWithOne(true)
        val before = tableRows(activity)
        val homeRentSixHundredPlusPowerTwoHundredAheadOfGardenThreeHundredAndHomeSeventyOnItselfAheadOfTravelThirty =
                listOf("EUR", "Home", "Garden", total(), "USD", "Home", "Travel", total())
        assertEquals(homeRentSixHundredPlusPowerTwoHundredAheadOfGardenThreeHundredAndHomeSeventyOnItselfAheadOfTravelThirty,
                names(activity))
        val dollarHome = cellIn(activity, "USD", "Home", NAME)
        val dollarDescription = dollarHome.contentDescription
        assertNull(dollarHome.compoundDrawables[0])
        assertNull(dollarHome.compoundDrawables[2])

        cellIn(activity, "EUR", "Home", NAME).performClick()
        idle()

        assertEquals(listOf("EUR", "Home", "Rent", "Power", "Garden", total(), "USD", "Home", "Travel", total()), names(activity))
        assertSameRows(before, tableRows(activity).filterIndexed { index, _ -> index != 2 && index != 3 })
        assertSame(dollarHome, cellIn(activity, "USD", "Home", NAME))
        assertNull(dollarHome.compoundDrawables[0])
        assertNull(dollarHome.compoundDrawables[2])
        assertEquals(dollarDescription, dollarHome.contentDescription)

        cellIn(activity, "EUR", "Home", NAME).performClick()
        idle()

        assertSameRows(before, tableRows(activity))
        assertEquals(dollarDescription, dollarHome.contentDescription)
    }

    @Test
    fun afterAReloadExpandingACategoryInOneCurrencyStillExpandsItInTheOther() {
        val activity = openHomeInEurosWithTwoChildrenAndInDollarsWithOne(false)
        activity.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(activity)
        activity.findViewById<View>(R.id.compare_months_later_button).performClick()
        await(activity)
        val before = tableRows(activity)
        val euroArrow = arrowIn(activity, "EUR", "Home") as RotateDrawable
        val dollarArrow = arrowIn(activity, "USD", "Home") as RotateDrawable

        cellIn(activity, "EUR", "Home", NAME).performClick()
        idle()

        assertHomeExpandedInBothSections(activity, before, euroArrow, dollarArrow)
    }

    @Test
    fun eachTotalMonthCellShowsTheHandSumOfThatMonthsRows() {
        val food = expense("Food", null)
        val books = expense("Books", null)
        mLedger.expense(mWallet, food, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, books, 250L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 1, 1, 12))
        mLedger.expense(mWallet, books, 40L, CompareMonthsLedger.day(1, 1, 1, 12))
        PreferenceManager.setCompareMonthsCount(2)
        val activity = open()

        val formatter = MoneyFormatter.getInstance()
        val euro = CurrencyManager.getCurrency("EUR")
        val thisMonthFoodSixHundredPlusBooksTwoHundredFifty = 600L + 250
        val lastMonthFoodThreeHundredPlusBooksForty = 300L + 40
        val cells = cellsOf(activity, total())
        assertEquals(formatter.getNotTintedString(euro, thisMonthFoodSixHundredPlusBooksTwoHundredFifty), cells[NEWEST].text.toString())
        assertEquals(formatter.getNotTintedString(euro, lastMonthFoodThreeHundredPlusBooksForty), cells[NEWEST + 1].text.toString())
    }

    @Test
    fun aNewestMonthAboveItsAverageShowsItsChangeWithThePlusSign() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 1, 1, 12))
        PreferenceManager.setCompareMonthsCount(2)
        val activity = open()

        val signed = MoneyFormatter.getInstance()
        signed.setShowSymbolEnabled(true)
        val changeSixHundredMinusAverageThreeHundred = 600L - 300
        val expected = signed.getNotTintedString(CurrencyManager.getCurrency("EUR"), changeSixHundredMinusAverageThreeHundred)
        val change = cellOf(activity, "Food", CHANGE).text.toString()
        assertTrue(expected, expected.contains("+"))
        assertTrue(change, change.startsWith(expected))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun withNothingInTheWindowTheEmptyTextIsDrawnOnScreenAndNotCoveredByAnotherView() {
        val activity = open()
        val empty = activity.findViewById<TextView>(R.id.compare_months_empty_text_view)
        val content = relayout(activity)

        assertEquals(View.VISIBLE, empty.visibility)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        val area = Rect()
        empty.getDrawingRect(area)
        content.offsetDescendantRectToMyCoords(empty, area)
        assertTrue(area.toString(), area.intersect(0, 0, bitmap.width, bitmap.height))
        val colors = HashSet<Int>()
        for (x in area.left until area.right) {
            for (y in area.top until area.bottom) {
                colors.add(bitmap.getPixel(x, y))
            }
        }
        assertTrue(colors.toString(), colors.size > 1)
    }

    @Test
    @Config(qualifiers = "w914dp-h411dp-land")
    fun inLandscapeWithTheNavigationBarOnTheRightTheLaterArrowEndsLeftOfTheBar() {
        val activity = open()
        val bar = 126
        val content = relayout(activity, Insets.of(0, 0, bar, 0))

        val later = activity.findViewById<View>(R.id.compare_months_later_button)
        val area = Rect()
        later.getDrawingRect(area)
        content.offsetDescendantRectToMyCoords(later, area)
        assertTrue("later arrow " + area + " bar from " + (content.width - bar), area.right <= content.width - bar)
    }

    @Test
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftEachChildNameIsIndentedOnTheRightAfterAnExpandInPlace() {
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)

        assertChildrenIndented(activity, "expand in place", false)
    }

    @Test
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftEachChildNameIsIndentedOnTheRightAfterAReloadWithItsParentExpandedAndAfterARecreate() {
        val first = openHomeWithElectricityAndWaterBesideInternet()
        cellOf(first, "Home", NAME).performClick()
        idle()

        first.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(first)
        relayout(first)
        assertChildrenIndented(first, "reload", false)

        val recreated = recreate()
        relayout(recreated)
        assertChildrenIndented(recreated, "recreate", false)
    }

    @Test
    fun inLeftToRightEachChildNameIsIndentedOnTheLeftAfterAnExpandInPlaceAfterAReloadAndAfterARecreate() {
        val first = openHomeWithElectricityAndWaterBesideInternet()
        cellOf(first, "Home", NAME).performClick()
        idle()
        relayout(first)
        assertChildrenIndented(first, "expand in place", true)

        first.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(first)
        relayout(first)
        assertChildrenIndented(first, "reload", true)

        val recreated = recreate()
        relayout(recreated)
        assertChildrenIndented(recreated, "recreate", true)
    }

    @Test
    @Config(qualifiers = "+xxhdpi")
    fun atThreePixelsPerDpInLeftToRightEachChildNameIsIndentedSeventyTwoPixelsOnTheLeft() {
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        assertEquals("xxhdpi", 3f, activity.resources.displayMetrics.density, 0f)
        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)

        val twentyFourDpAtThreePixelsPerDp = 72
        assertChildrenIndentedBy(activity, twentyFourDpAtThreePixelsPerDp, true)
    }

    @Test
    @Config(qualifiers = "+fa-ldrtl-xxhdpi")
    fun atThreePixelsPerDpInRightToLeftEachChildNameIsIndentedSeventyTwoPixelsOnTheRight() {
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        assertEquals("xxhdpi", 3f, activity.resources.displayMetrics.density, 0f)
        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)

        val twentyFourDpAtThreePixelsPerDp = 72
        assertChildrenIndentedBy(activity, twentyFourDpAtThreePixelsPerDp, false)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun inLeftToRightTheCurrencyAParentAChildAndTheTotalNameEachSitInTheVerticalMiddleOfTheirCells() {
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)

        assertNamesCenteredVertically(activity)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftTheCurrencyAParentAChildAndTheTotalNameEachSitInTheVerticalMiddleOfTheirCells() {
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)

        assertNamesCenteredVertically(activity)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftTheCurrencyNameAndTheTotalNameSitAtTheRightOfTheirCellsAfterTheFirstLoadAnExpandInPlaceAndAReload() {
        val activity = openHomeWithWaterAndAChildNameOnTwoLines()
        relayout(activity)
        assertHeaderAndTotalLaidOutAtTheRight(activity, "first load")

        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)
        assertHeaderAndTotalLaidOutAtTheRight(activity, "expand in place")

        activity.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(activity)
        relayout(activity)
        assertHeaderAndTotalLaidOutAtTheRight(activity, "reload")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftAnEnglishParentNameAndChildNameSitAtTheRightOfTheirCellsAfterAnExpandInPlace() {
        val activity = openHomeWithWaterAndAChildNameOnTwoLines()
        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)

        assertLaidOutAtTheRight(activity, "expand in place")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftAnEnglishParentNameAndChildNameSitAtTheRightOfTheirCellsAfterAReloadWithTheParentExpanded() {
        val activity = openHomeWithWaterAndAChildNameOnTwoLines()
        cellOf(activity, "Home", NAME).performClick()
        idle()

        activity.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(activity)
        relayout(activity)
        assertLaidOutAtTheRight(activity, "reload")
    }

    @Test
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftATapOnAParentShowsItsChildrenAndTurnsItsLeftArrowAndASecondTapHidesThemAndTurnsItBack() {
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        val home = cellOf(activity, "Home", NAME)
        val arrow = home.compoundDrawables[0] as RotateDrawable
        assertEquals(0, arrow.level)

        home.performClick()
        idle()

        val homeElectricitySixHundredAheadOfWaterTwoHundredAheadOfInternetFifty =
                listOf("EUR", "Home", "Electricity", "Water", "Internet", total())
        assertEquals(homeElectricitySixHundredAheadOfWaterTwoHundredAheadOfInternetFifty, names(activity))
        assertSame(arrow, cellOf(activity, "Home", NAME).compoundDrawables[0])
        assertNull(home.compoundDrawables[2])
        assertEquals(10000, arrow.level)
        assertEquals(mContext.getString(R.string.description_hide_subcategories, "Home"), home.contentDescription)

        home.performClick()
        idle()

        assertEquals(listOf("EUR", "Home", "Internet", total()), names(activity))
        assertSame(arrow, cellOf(activity, "Home", NAME).compoundDrawables[0])
        assertEquals(0, arrow.level)
        assertEquals(mContext.getString(R.string.description_show_subcategories, "Home"), home.contentDescription)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftATableWiderThanTheScreenOpensWithTheWholeNameColumnOnScreenAndStillDoesAfterARecreate() {
        PreferenceManager.setCompareMonthsCount(6)
        val first = openHomeWithElectricityAndWaterBesideInternet()
        relayout(first)
        assertNameColumnOnScreen(first, "first load")

        val recreated = recreate()
        relayout(recreated)
        assertNameColumnOnScreen(recreated, "recreate")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+fa-ldrtl")
    fun inRightToLeftEveryChangeOfTheTableWidthKeepsTheDistanceScrolledFromTheStartOfTheTable() {
        PreferenceManager.setCompareMonthsCount(4)
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        val scroll = horizontalScrollOf(activity)
        relayout(activity)
        scroll.scrollTo(scrollRange(scroll), 0)

        activity.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(activity)
        relayout(activity)
        assertNameColumnOnScreen(activity, "four to five months")
        val home = cellOf(activity, "Home", NAME)
        val narrow = home.width
        home.performClick()
        idle()
        relayout(activity)
        assertTrue("the child indent widens the name column from $narrow to ${home.width}", home.width > narrow)
        assertNameColumnOnScreen(activity, "expand in place")

        val partway = (40 * mContext.resources.displayMetrics.density).toInt()
        scroll.scrollTo(scrollRange(scroll) - partway, 0)
        assertEquals(partway, scrollRange(scroll) - scroll.scrollX)
        activity.findViewById<View>(R.id.compare_months_fewer_button).performClick()
        await(activity)
        relayout(activity)
        assertTrue("room to keep the distance", scrollRange(scroll) > partway)
        assertEquals("five to four months", partway, scrollRange(scroll) - scroll.scrollX)

        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)
        assertEquals("collapse in place", partway, scrollRange(scroll) - scroll.scrollX)

        activity.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(activity)
        relayout(activity)
        assertEquals("four to five months", partway, scrollRange(scroll) - scroll.scrollX)

        scroll.scrollTo(0, 0)
        activity.findViewById<View>(R.id.compare_months_fewer_button).performClick()
        await(activity)
        relayout(activity)
        assertEquals("the far end, clamped to the narrower table", 0, scroll.scrollX)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun inLeftToRightTheTableOpensAtItsLeftEndAndKeepsTheScrolledDistanceAcrossAReloadClampedWhenItNarrows() {
        PreferenceManager.setCompareMonthsCount(4)
        val activity = openHomeWithElectricityAndWaterBesideInternet()
        val scroll = horizontalScrollOf(activity)
        relayout(activity)
        assertEquals(0, scroll.scrollX)

        val partway = (40 * mContext.resources.displayMetrics.density).toInt()
        scroll.scrollTo(partway, 0)
        activity.findViewById<View>(R.id.compare_months_more_button).performClick()
        await(activity)
        relayout(activity)
        assertEquals("four to five months", partway, scroll.scrollX)

        cellOf(activity, "Home", NAME).performClick()
        idle()
        relayout(activity)
        assertEquals("expand in place", partway, scroll.scrollX)

        scroll.scrollTo(scrollRange(scroll), 0)
        val wide = scroll.scrollX
        activity.findViewById<View>(R.id.compare_months_fewer_button).performClick()
        await(activity)
        relayout(activity)
        assertTrue("narrower by a month", scrollRange(scroll) < wide)
        assertEquals("clamped to the narrower table", scrollRange(scroll), scroll.scrollX)

        val recreated = recreate()
        relayout(recreated)
        assertEquals("recreate", 0, horizontalScrollOf(recreated).scrollX)
    }

    @Test
    fun whenTheFirstLoadFindsNothingTheProgressBarGoesAwayAndTheEmptyTextShows() {
        val activity = open()

        assertEquals(View.GONE, activity.findViewById<View>(R.id.compare_months_progress_bar).visibility)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.compare_months_empty_text_view).visibility)
        assertEquals(0, tableRows(activity).size)
    }

    @Test
    fun whileAReloadRunsTheRowsOnScreenStayTheSameRowsAsBeforeTheTap() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 500L, firstOfThisMonth())
        mLedger.expense(mWallet, food, 300L, CompareMonthsLedger.day(1, 10, 1, 12))
        val activity = open()
        val loaders = LoaderManager.getInstance(activity)
        val before = tableRows(activity)
        assertEquals(listOf("EUR", "Food", total()), names(activity))

        activity.findViewById<View>(R.id.compare_months_earlier_button).performClick()

        assertTrue("the reload is still running", loaders.hasRunningLoaders())
        for (i in 0 until 400) {
            if (!loaders.hasRunningLoaders()) {
                break
            }
            assertSameRows(before, tableRows(activity))
            idle()
            Thread.sleep(25)
        }
        assertFalse("the months were read", loaders.hasRunningLoaders())
        idle()
        assertEquals(listOf("EUR", "Food", total()), names(activity))
    }

    @Test
    fun goingEarlierFromAnEmptyWindowToOneWithRowsHidesTheEmptyTextAndShowsTheRows() {
        val food = expense("Food", null)
        mLedger.expense(mWallet, food, 500L, CompareMonthsLedger.day(2, 10, 1, 12))
        PreferenceManager.setCompareMonthsCount(2)
        val activity = open()
        val empty = activity.findViewById<View>(R.id.compare_months_empty_text_view)
        assertEquals(View.VISIBLE, empty.visibility)
        assertEquals(0, tableRows(activity).size)

        activity.findViewById<View>(R.id.compare_months_earlier_button).performClick()
        await(activity)

        assertEquals(View.GONE, empty.visibility)
        assertEquals(listOf("EUR", "Food", total()), names(activity))
        val formatter = MoneyFormatter.getInstance()
        assertEquals(formatter.getNotTintedString(CurrencyManager.getCurrency("EUR"), 500L), cellOf(activity, "Food", NEWEST + 1).text.toString())
    }

    private fun openTransportWithElectricity(): CompareMonthsActivity {
        val transport = expense("Transport", null)
        val electricity = expense("Electricity", transport)
        mLedger.expense(mWallet, electricity, 600L, firstOfThisMonth())
        return open()
    }

    private fun assertNamesLimitedTo(activity: Activity, pixels: Int) {
        cellOf(activity, "Transport", NAME).performClick()
        idle()
        for (name in listOf("EUR", "Transport", "Electricity", total())) {
            assertEquals(name, pixels, cellOf(activity, name, NAME).maxWidth)
        }
    }

    private fun openHomeWithElectricityAndWaterBesideInternet(): CompareMonthsActivity {
        val home = expense("Home", null)
        val electricity = expense("Electricity", home)
        val water = expense("Water", home)
        val internet = expense("Internet", null)
        mLedger.expense(mWallet, electricity, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, water, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, internet, 50L, firstOfThisMonth())
        return open()
    }

    private fun assertChildrenIndented(activity: Activity, path: String, left: Boolean) {
        val home = cellOf(activity, "Home", NAME)
        val indent = (24 * mContext.resources.displayMetrics.density).toInt()
        for (name in listOf("Electricity", "Water")) {
            val child = cellOf(activity, name, NAME)
            assertEquals("$path, $name left", home.paddingLeft + if (left) indent else 0, child.paddingLeft)
            assertEquals("$path, $name right", home.paddingRight + if (left) 0 else indent, child.paddingRight)
        }
    }

    private fun assertChildrenIndentedBy(activity: Activity, pixels: Int, left: Boolean) {
        val home = cellOf(activity, "Home", NAME)
        for (name in listOf("Electricity", "Water")) {
            val child = cellOf(activity, name, NAME)
            assertEquals("$name left", if (left) pixels else 0, child.paddingLeft - home.paddingLeft)
            assertEquals("$name right", if (left) 0 else pixels, child.paddingRight - home.paddingRight)
        }
    }

    private fun assertNamesCenteredVertically(activity: Activity) {
        for (name in listOf("EUR", "Home", "Electricity", total())) {
            val cell = cellOf(activity, name, NAME)
            val text = cell.layout.height
            val room = cell.height - cell.compoundPaddingTop - cell.compoundPaddingBottom
            val above = cell.totalPaddingTop - cell.compoundPaddingTop
            val below = room - text - above
            val measured = "$name text $text px in a ${cell.height} px cell, $above px above and $below px below"
            assertTrue("$measured, the cell is taller than its text", room - text > 4)
            assertEquals(measured, above.toFloat(), below.toFloat(), 1f)
        }
    }

    private fun openHomeWithWaterAndAChildNameOnTwoLines(): CompareMonthsActivity {
        val home = expense("Home", null)
        val heating = expense("Heating oil and firewood", home)
        val water = expense("Water", home)
        mLedger.expense(mWallet, heating, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, water, 200L, firstOfThisMonth())
        return open()
    }

    private fun assertLaidOutAtTheRight(activity: Activity, path: String) {
        assertTrue("$path, the long name wraps", cellOf(activity, "Heating oil and firewood", NAME).layout.lineCount > 1)
        for (name in listOf("Home", "Water", "Heating oil and firewood")) {
            val cell = cellOf(activity, name, NAME)
            val layout = cell.layout
            val textWidth = cell.width - cell.compoundPaddingLeft - cell.compoundPaddingRight
            assertTrue("$path, $name has a line narrower than its cell",
                    (0 until layout.lineCount).any { layout.getLineWidth(it) < textWidth - 1 })
            for (line in 0 until layout.lineCount) {
                assertEquals("$path, $name line $line right edge, line from ${layout.getLineLeft(line)}",
                        (cell.width - cell.compoundPaddingRight).toFloat(), cell.compoundPaddingLeft + layout.getLineRight(line), 1f)
            }
        }
    }

    private fun assertHeaderAndTotalLaidOutAtTheRight(activity: Activity, path: String) {
        for (name in listOf("EUR", total())) {
            val cell = cellOf(activity, name, NAME)
            val layout = cell.layout
            val textWidth = cell.width - cell.compoundPaddingLeft - cell.compoundPaddingRight
            assertEquals("$path, $name is one line", 1, layout.lineCount)
            assertTrue("$path, $name is ${layout.getLineWidth(0)} px wide in a $textWidth px text area",
                    layout.getLineWidth(0) < textWidth - 1)
            assertEquals("$path, $name right edge, line from ${layout.getLineLeft(0)}",
                    (cell.width - cell.compoundPaddingRight).toFloat(), cell.compoundPaddingLeft + layout.getLineRight(0), 1f)
        }
    }

    private fun horizontalScrollOf(activity: Activity): HorizontalScrollView =
            activity.findViewById<View>(R.id.compare_months_table_layout).parent as HorizontalScrollView

    private fun scrollRange(scroll: HorizontalScrollView): Int =
            maxOf(0, scroll.getChildAt(0).width - (scroll.width - scroll.paddingLeft - scroll.paddingRight))

    private fun assertNameColumnOnScreen(activity: Activity, path: String) {
        val scroll = horizontalScrollOf(activity)
        assertTrue("$path, the table is wider than the screen", scroll.getChildAt(0).width > scroll.width)
        for (row in tableRows(activity)) {
            val name = cells(row)[NAME]
            val area = Rect()
            name.getDrawingRect(area)
            scroll.offsetDescendantRectToMyCoords(name, area)
            assertTrue("$path, ${name.text} at $area, on screen from ${scroll.scrollX} to ${scroll.scrollX + scroll.width}",
                    area.left >= scroll.scrollX && area.right <= scroll.scrollX + scroll.width)
        }
    }

    private fun openTwoParentsWithChildrenAndASecondCurrency(): CompareMonthsActivity {
        val dollars = mLedger.wallet("Dollars", "USD", true)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val home = expense("Home", null)
        val rent = expense("Rent", home)
        val power = expense("Power", home)
        val garden = expense("Garden", null)
        val pool = expense("Pool", garden)
        val lawn = expense("Lawn", garden)
        val travel = expense("Travel", null)
        val train = expense("Train", travel)
        val hotel = expense("Hotel", travel)
        mLedger.expense(mWallet, rent, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, power, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, pool, 300L, firstOfThisMonth())
        mLedger.expense(mWallet, lawn, 100L, firstOfThisMonth())
        mLedger.expense(dollars, train, 70L, firstOfThisMonth())
        mLedger.expense(dollars, hotel, 30L, firstOfThisMonth())
        return open()
    }

    private fun openHomeInEurosWithTwoChildrenAndInDollarsWithOne(dollarsOnHomeItself: Boolean): CompareMonthsActivity {
        val dollars = mLedger.wallet("Dollars", "USD", true)
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val home = expense("Home", null)
        val rent = expense("Rent", home)
        val power = expense("Power", home)
        val garden = expense("Garden", null)
        val pool = expense("Pool", garden)
        val travel = expense("Travel", null)
        val train = expense("Train", travel)
        mLedger.expense(mWallet, rent, 600L, firstOfThisMonth())
        mLedger.expense(mWallet, power, 200L, firstOfThisMonth())
        mLedger.expense(mWallet, pool, 300L, firstOfThisMonth())
        mLedger.expense(dollars, if (dollarsOnHomeItself) home else rent, 70L, firstOfThisMonth())
        mLedger.expense(dollars, train, 30L, firstOfThisMonth())
        return open()
    }

    private fun expandHomeFromOneSectionAndCollapseItFromTheOther(first: String, second: String) {
        val activity = openHomeInEurosWithTwoChildrenAndInDollarsWithOne(false)
        val before = tableRows(activity)
        val homeRentSixHundredPlusPowerTwoHundredAheadOfGardenThreeHundredAndHomeSeventyAheadOfTravelThirty =
                listOf("EUR", "Home", "Garden", total(), "USD", "Home", "Travel", total())
        assertEquals(homeRentSixHundredPlusPowerTwoHundredAheadOfGardenThreeHundredAndHomeSeventyAheadOfTravelThirty,
                names(activity))
        val euroArrow = arrowIn(activity, "EUR", "Home") as RotateDrawable
        val dollarArrow = arrowIn(activity, "USD", "Home") as RotateDrawable
        assertHomeArrows(activity, euroArrow, dollarArrow, 0, R.string.description_show_subcategories)
        val firstHome = cellIn(activity, first, "Home", NAME)
        val secondHome = cellIn(activity, second, "Home", NAME)

        firstHome.performClick()
        idle()

        assertHomeExpandedInBothSections(activity, before, euroArrow, dollarArrow)
        assertStaysAttached(activity, first, firstHome)
        assertStaysAttached(activity, second, secondHome)

        secondHome.performClick()
        idle()

        assertSameRows(before, tableRows(activity))
        assertHomeArrows(activity, euroArrow, dollarArrow, 0, R.string.description_show_subcategories)
        assertStaysAttached(activity, first, firstHome)
        assertStaysAttached(activity, second, secondHome)
    }

    private fun assertHomeExpandedInBothSections(activity: Activity, before: List<TableRow>, euroArrow: Drawable,
                                                 dollarArrow: Drawable) {
        val homeRentSixHundredAheadOfPowerTwoHundredInEurosAndRentSeventyAloneInDollars =
                listOf("EUR", "Home", "Rent", "Power", "Garden", total(), "USD", "Home", "Rent", "Travel", total())
        assertEquals(homeRentSixHundredAheadOfPowerTwoHundredInEurosAndRentSeventyAloneInDollars, names(activity))
        assertSameRows(before, tableRows(activity).filterIndexed { index, _ -> index != 2 && index != 3 && index != 8 })
        assertHomeArrows(activity, euroArrow, dollarArrow, 10000, R.string.description_hide_subcategories)
    }

    private fun assertHomeArrows(activity: Activity, euroArrow: Drawable, dollarArrow: Drawable, level: Int, description: Int) {
        for ((section, arrow) in listOf("EUR" to euroArrow, "USD" to dollarArrow)) {
            assertSame(section, arrow, arrowIn(activity, section, "Home"))
            assertEquals(section, level, arrow.level)
            assertEquals(section, mContext.getString(description, "Home"), cellIn(activity, section, "Home", NAME).contentDescription)
        }
    }

    private fun assertStaysAttached(activity: Activity, section: String, home: TextView) {
        assertSame(section, home, cellIn(activity, section, "Home", NAME))
        assertTrue(section, home.isAttachedToWindow)
    }

    private fun open(): CompareMonthsActivity {
        val controller = Robolectric.buildActivity(CompareMonthsActivity::class.java)
        mControllers.add(controller)
        val activity = controller.setup().get()
        await(activity)
        return activity
    }

    private fun recreate(): CompareMonthsActivity {
        val activity = mControllers.last().recreate().get()
        await(activity)
        return activity
    }

    private fun assertFiguresAndTotalAreDescribed(activity: Activity) {
        val labels = headerTexts(activity)
        val food = cellsOf(activity, "Food")
        val totals = cellsOf(activity, total())
        assertEquals(mContext.getString(R.string.compare_months_change), labels[CHANGE])
        assertEquals(mContext.getString(R.string.compare_months_cell_description, "Food", labels[CHANGE], food[CHANGE].text),
                food[CHANGE].contentDescription)
        assertEquals(mContext.getString(R.string.compare_months_cell_description, "Food", labels[AVERAGE], food[AVERAGE].text),
                food[AVERAGE].contentDescription)
        assertEquals(mContext.getString(R.string.compare_months_cell_description, total(), labels[CHANGE], totals[CHANGE].text),
                totals[CHANGE].contentDescription)
        assertEquals(mContext.getString(R.string.compare_months_cell_description, total(), labels[AVERAGE], totals[AVERAGE].text),
                totals[AVERAGE].contentDescription)
        assertEquals(mContext.getString(R.string.compare_months_cell_description, total(), labels[NEWEST + 1], totals[NEWEST + 1].text),
                totals[NEWEST + 1].contentDescription)
    }

    private fun arrowOf(activity: Activity, name: String): Drawable? = cellOf(activity, name, NAME).compoundDrawables[2]

    private fun await(activity: CompareMonthsActivity) {
        val loaders = LoaderManager.getInstance(activity)
        for (i in 0 until 400) {
            if (!loaders.hasRunningLoaders()) {
                break
            }
            idle()
            Thread.sleep(25)
        }
        assertFalse("the months were read", loaders.hasRunningLoaders())
        idle()
    }

    private fun relayout(activity: Activity, bar: Insets = Insets.NONE): ViewGroup {
        val content = (activity.findViewById<ViewGroup>(android.R.id.content)).getChildAt(0) as ViewGroup
        ViewCompat.dispatchApplyWindowInsets(content, WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), bar)
                .build())
        content.measure(View.MeasureSpec.makeMeasureSpec(content.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(content.height, View.MeasureSpec.EXACTLY))
        content.layout(content.left, content.top, content.right, content.bottom)
        return content
    }

    private fun topInContent(activity: Activity, view: View): Int {
        val content = relayout(activity)
        val area = Rect()
        view.getDrawingRect(area)
        content.offsetDescendantRectToMyCoords(view, area)
        return area.top
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun expense(name: String, parent: Long?): Long {
        return mLedger.category(name, parent, Contract.CategoryType.EXPENSE)
    }

    private fun firstOfThisMonth(): Date {
        return CompareMonthsLedger.day(0, 1, 1, 0)
    }

    private fun currentMonthSoFar(): String {
        return mContext.getString(R.string.compare_months_so_far, DateFormatter.getDateRange(mContext,
                CompareMonthsLedger.periodStart(0, 1), CompareMonthsLedger.periodEnd(0, 1)))
    }

    private fun total(): String = mContext.getString(R.string.compare_months_total)

    private fun plural(plural: Int, count: Int): String = mContext.resources.getQuantityString(plural, count, count)

    private fun text(activity: Activity, id: Int): String = activity.findViewById<TextView>(id).text.toString()

    private fun tableRows(activity: Activity): List<TableRow> {
        val table = activity.findViewById<TableLayout>(R.id.compare_months_table_layout)
        return (0 until table.childCount).map { table.getChildAt(it) as TableRow }
    }

    private fun cells(row: TableRow): List<TextView> = (0 until row.childCount).map { row.getChildAt(it) as TextView }

    private fun names(activity: Activity): List<String> = tableRows(activity).map { cells(it)[NAME].text.toString() }

    private fun cellsOf(activity: Activity, name: String): List<TextView> =
            cells(tableRows(activity).first { cells(it)[NAME].text.toString() == name })

    private fun cellOf(activity: Activity, name: String, index: Int): TextView = cellsOf(activity, name)[index]

    private fun headerTexts(activity: Activity): List<String> = cellsOf(activity, "EUR").map { it.text.toString() }

    private fun rowIn(activity: Activity, section: String, name: String): TableRow {
        val rows = tableRows(activity)
        val header = rows.indexOfFirst { cells(it)[NAME].text.toString() == section }
        return rows.drop(header + 1).first { cells(it)[NAME].text.toString() == name }
    }

    private fun cellIn(activity: Activity, section: String, name: String, index: Int): TextView =
            cells(rowIn(activity, section, name))[index]

    private fun arrowIn(activity: Activity, section: String, name: String): Drawable? =
            cellIn(activity, section, name, NAME).compoundDrawables[2]

    private fun rowTexts(activity: Activity): List<List<String>> =
            tableRows(activity).map { row -> cells(row).map { it.text.toString() } }

    private fun assertSameRows(expected: List<TableRow>, actual: List<TableRow>) {
        assertEquals(expected.size, actual.size)
        for (index in expected.indices) {
            assertSame("row $index", expected[index], actual[index])
        }
    }

    private fun assertMasked(text: String) {
        assertTrue(text, text.contains(HIDDEN))
        assertFalse(text, text.any { it.isDigit() })
    }
}
