package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.CsvImportMapping
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.MAPPED_HEADER
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.ui.view.theme.ThemedToolbar

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import org.robolectric.shadows.ShadowDialog

import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "h2000dp")
class ImportReviewActivityTest {

    companion object {

        private const val LEFT_BAR = 48
        private const val TOP_BAR = 24
        private const val RIGHT_BAR = 96
        private const val BOTTOM_BAR = 32
    }

    private lateinit var mContext: Context
    private lateinit var mFixture: ImportReviewFixture
    private val mControllers = ArrayList<ActivityController<ImportReviewActivity>>()

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mContext)
        TestDatabases.useFreshDatabase(mContext)
        PreferenceManager.setHideAmountsEnabled(false)
        mFixture = ImportReviewFixture(mContext)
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
    fun theSummaryCountsEachKindOfRowAndNetsTheRowsToImportPerCurrencyWithTheListCollapsed() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())

        val threeNewRows = 3
        assertEquals(plural(R.plurals.import_review_to_import, threeNewRows), text(activity, R.id.import_review_to_import_text_view))
        assertEquals(plural(R.plurals.import_review_unreadable, 1), text(activity, R.id.import_review_unreadable_text_view))
        assertEquals(plural(R.plurals.import_review_already_saved, 1), text(activity, R.id.import_review_already_saved_text_view))
        val payHundredMinusLunchTwelveFifty = "€ 87.50"
        val cabSevenTwentyFive = "$ -7.25"
        assertEquals(setOf(payHundredMinusLunchTwelveFifty, cabSevenTwentyFive), netLines(activity))
        assertNull(activity.findViewById<View>(R.id.import_review_filter_chip_group))
        assertTrue(rowViews(activity).isEmpty())
    }

    @Test
    fun aZeroCountOtherThanTheRowsToImportIsHidden() {
        val file = mFixture.write(HEADER + "Cash,EUR,Food,2026-01-03 10:00:00,-12.50,Lunch\n")

        val activity = open(file)

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.import_review_to_import_text_view).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.import_review_unreadable_text_view).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.import_review_already_saved_text_view).visibility)
    }

    @Test
    fun anUntickedRowLowersTheCountAndTheNetAndBothLastWithTheListAndItsFilterThroughProcessDeath() {
        val file = twoCurrenciesOneBadRowOneHeldRow()
        val controller = build(file, null).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        checkBoxOf(activity, "Lunch").performClick()
        activity.findViewById<View>(R.id.import_review_unreadable_text_view).performClick()
        idle()

        val twoRowsLeft = 2
        val payHundredAlone = "€ 100.00"
        val cabSevenTwentyFive = "$ -7.25"
        assertEquals(plural(R.plurals.import_review_to_import, twoRowsLeft), text(activity, R.id.import_review_to_import_text_view))
        assertEquals(setOf(payHundredAlone, cabSevenTwentyFive), netLines(activity))

        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        val restored = build(file, null).setup(state).get()
        awaitLoaded(restored)

        assertEquals(plural(R.plurals.import_review_to_import, twoRowsLeft), text(restored, R.id.import_review_to_import_text_view))
        assertEquals(setOf(payHundredAlone, cabSevenTwentyFive), netLines(restored))
        assertNotNull(restored.findViewById<View>(R.id.import_review_filter_chip_group))
        assertFalse(rowViews(restored).isEmpty())
        assertTrue(restored.findViewById<Chip>(R.id.import_review_filter_unreadable_chip).isChecked)
        restored.findViewById<View>(R.id.import_review_filter_new_chip).performClick()
        idle()
        assertFalse(checkBoxOf(restored, "Lunch").isChecked)
        assertTrue(checkBoxOf(restored, "Pay").isChecked)
    }

    @Test
    fun aFileWithNoRowThatCanBeTickedCannotBeSaved() {
        val checking = mFixture.wallet("Checking", "EUR")
        mFixture.expense(checking, "2026-01-02 10:00:00", 500L, "Shop")
        val file = mFixture.write(HEADER +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-02-30,-1.00,Bad\n")

        val activity = open(file)

        assertFalse(saveItem(activity).isEnabled)
    }

    @Test
    fun aFileWithARowThatCanBeTickedCanBeSaved() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())

        assertTrue(saveItem(activity).isEnabled)
    }

    @Test
    fun saveWarnsFirstAndOkReturnsTheUntickedAndUnreadableRowsButNeverTheHeldOne() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        checkBoxOf(activity, "Pay").performClick()

        val dialog = tapSave(activity)
        assertEquals(mContext.getString(R.string.message_data_import_without_backup), message(dialog))
        assertFalse(activity.isFinishing)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        val untickedPayAtTwoAndBadRowAtFour = intArrayOf(2, 4)
        assertArrayEquals(untickedPayAtTwoAndBadRowAtFour,
                shadowOf(activity).resultIntent.getIntArrayExtra(ImportReviewActivity.SKIPPED_ROWS))
    }

    @Test
    fun cancellingTheWarningReturnsNothing() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())

        tapSave(activity).getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        idle()

        assertFalse(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        assertNull(shadowOf(activity).resultIntent)
    }

    @Test
    fun tappingTheUnreadableCountListsOnlyThoseRowsAndTheFullListPutsTheLockedRowsFirst() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())

        activity.findViewById<View>(R.id.import_review_unreadable_text_view).performClick()
        idle()

        assertNotNull(activity.findViewById<View>(R.id.import_review_filter_chip_group))
        assertFalse(rowViews(activity).isEmpty())
        val badRowOnLineSix = "Line 6: the datetime \"2026-02-30\" is not a real date as yyyy-MM-dd HH:mm:ss or yyyy-MM-dd"
        assertEquals(listOf(badRowOnLineSix), shownRows(activity))

        activity.findViewById<View>(R.id.import_review_filter_all_chip).performClick()
        idle()

        assertEquals(listOf("Shop", badRowOnLineSix, "Lunch", "Pay", "Cab"), shownRows(activity))
        assertFalse(checkBoxOf(activity, "Shop").isEnabled)
        assertTrue(checkBoxOf(activity, "Lunch").isEnabled)
    }

    @Test
    fun aFileOverTheLimitSaysSoAndImportingItWithoutReviewWarnsAndReturnsTheMarker() {
        val card = mFixture.wallet("Card", "USD")
        val builder = StringBuilder(MAPPED_HEADER)
        val tenThousandAndOneRows = 10_001
        for (row in 0 until tenThousandAndOneRows) {
            builder.append("01/02/2026,Row ").append(row).append(",-1.00\n")
        }
        val activity = open(mFixture.write(builder.toString()), mFixture.mapping(card))

        val tenThousand = 10_000
        assertEquals(mContext.getString(R.string.import_review_too_large, tenThousand),
                text(activity, R.id.import_review_too_large_text_view))
        assertFalse(saveItem(activity).isEnabled)
        activity.findViewById<View>(R.id.import_review_without_review_button).performClick()
        idle()
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertEquals(mContext.getString(R.string.message_data_import_without_backup), message(dialog))
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        assertTrue(shadowOf(activity).resultIntent.getBooleanExtra(ImportReviewActivity.WITHOUT_REVIEW, false))
        assertNull(shadowOf(activity).resultIntent.getIntArrayExtra(ImportReviewActivity.SKIPPED_ROWS))
    }

    @Test
    fun aReviewThatFailsShowsTheFailedTextAndClosesReturningNothing() {
        val card = mFixture.wallet("Card", "USD")
        val mapping = mFixture.mapping(card)
        assertEquals(1, mContext.contentResolver.delete(
                ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, card), null, null))
        val activity = build(mFixture.write(MAPPED_HEADER + "01/02/2026,Shop,-5.00\n"), mapping).setup().get()
        awaitLoaded(activity)

        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertEquals(mContext.getString(R.string.message_data_import_failed,
                "the wallet picked for this import no longer exists"), message(dialog))
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        assertNull(shadowOf(activity).resultIntent)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    fun inPhoneLandscapeTheListFillsThePanelAndItsLastRowScrollsFullyIntoViewAndCanBeUnticked() {
        val activity = open(newRows(40))
        val fortyNewRows = 40
        assertEquals(plural(R.plurals.import_review_to_import, fortyNewRows), text(activity, R.id.import_review_to_import_text_view))
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        assertEquals((recyclerView.parent as View).height, recyclerView.height)

        val summaryFilterAndFortyRows = 42
        assertEquals(summaryFilterAndFortyRows, recyclerView.adapter!!.itemCount)
        recyclerView.scrollToPosition(summaryFilterAndFortyRows - 1)
        idle()

        val lastRow = recyclerView.findViewHolderForAdapterPosition(summaryFilterAndFortyRows - 1)!!.itemView
        assertTrue(lastRow.isAttachedToWindow)
        assertEquals("R39", lastRow.findViewById<TextView>(R.id.import_review_row_description_text_view).text.toString())
        assertTrue(lastRow.top >= recyclerView.paddingTop)
        assertTrue(lastRow.bottom <= recyclerView.height - recyclerView.paddingBottom)
        lastRow.findViewById<View>(R.id.import_review_row_check_box).performClick()
        recyclerView.scrollToPosition(0)
        idle()

        val thirtyNineLeft = 39
        assertEquals(plural(R.plurals.import_review_to_import, thirtyNineLeft), text(activity, R.id.import_review_to_import_text_view))
    }

    @Test
    fun theListTakesTheSideAndBottomBarsButNotTheTopAndDrawsUnderThem() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val left = recyclerView.paddingLeft
        val top = recyclerView.paddingTop
        val right = recyclerView.paddingRight
        val bottom = recyclerView.paddingBottom

        dispatchBars(recyclerView)

        assertEquals(left + LEFT_BAR, recyclerView.paddingLeft)
        assertEquals(top, recyclerView.paddingTop)
        assertEquals(right + RIGHT_BAR, recyclerView.paddingRight)
        assertEquals(bottom + BOTTOM_BAR, recyclerView.paddingBottom)
        assertFalse(recyclerView.clipToPadding)
    }

    @Test
    fun theTooLargeTextAndItsButtonAreClearOfTheSideBars() {
        val card = mFixture.wallet("Card", "USD")
        val builder = StringBuilder(MAPPED_HEADER)
        val tenThousandAndOneRows = 10_001
        for (row in 0 until tenThousandAndOneRows) {
            builder.append("01/02/2026,Row ").append(row).append(",-1.00\n")
        }
        val activity = open(mFixture.write(builder.toString()), mFixture.mapping(card))
        val tooLarge = activity.findViewById<View>(R.id.import_review_too_large_layout)
        assertEquals(View.VISIBLE, tooLarge.visibility)
        assertTrue(isAncestor(tooLarge, activity.findViewById(R.id.import_review_too_large_text_view)))
        assertTrue(isAncestor(tooLarge, activity.findViewById(R.id.import_review_without_review_button)))
        val left = tooLarge.paddingLeft
        val right = tooLarge.paddingRight

        dispatchBars(tooLarge)

        assertEquals(left + LEFT_BAR, tooLarge.paddingLeft)
        assertEquals(right + RIGHT_BAR, tooLarge.paddingRight)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun anUntickedRowStaysUntickedAfterItsViewIsRecycledForAnotherRow() {
        val activity = open(newRows(80))
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        checkBoxOf(activity, "R0").performClick()
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        while (recyclerView.canScrollVertically(1)) {
            recyclerView.scrollBy(0, recyclerView.height / 2)
            idle()
        }
        val summaryFilterAndEightyRows = 82
        assertEquals(summaryFilterAndEightyRows - 1,
                (recyclerView.layoutManager as LinearLayoutManager).findLastVisibleItemPosition())
        while (recyclerView.canScrollVertically(-1)) {
            recyclerView.scrollBy(0, -recyclerView.height / 2)
            idle()
        }

        tapSave(activity).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()

        val onlyRowZero = intArrayOf(0)
        assertArrayEquals(onlyRowZero, shadowOf(activity).resultIntent.getIntArrayExtra(ImportReviewActivity.SKIPPED_ROWS))
    }

    @Test
    fun selectNoneUnticksOnlyTheNewRowsAndSelectAllTicksThemAllAgain() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()

        activity.findViewById<View>(R.id.import_review_select_none_button).performClick()
        idle()

        assertEquals(plural(R.plurals.import_review_to_import, 0), text(activity, R.id.import_review_to_import_text_view))
        assertEquals(plural(R.plurals.import_review_unreadable, 1), text(activity, R.id.import_review_unreadable_text_view))
        assertEquals(plural(R.plurals.import_review_already_saved, 1), text(activity, R.id.import_review_already_saved_text_view))

        activity.findViewById<View>(R.id.import_review_select_all_button).performClick()
        idle()

        val threeNewRows = 3
        assertEquals(plural(R.plurals.import_review_to_import, threeNewRows), text(activity, R.id.import_review_to_import_text_view))
        tapSave(activity).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        val onlyTheBadRowAtFour = intArrayOf(4)
        assertArrayEquals(onlyTheBadRowAtFour, shadowOf(activity).resultIntent.getIntArrayExtra(ImportReviewActivity.SKIPPED_ROWS))
    }

    @Test
    fun saveIsOffWithNoRowTickedAndOnAndCountedOnceOneRowIsTickedByHand() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()

        activity.findViewById<View>(R.id.import_review_select_none_button).performClick()
        idle()
        assertFalse(saveItem(activity).isEnabled)

        checkBoxOf(activity, "Lunch").performClick()
        idle()
        assertTrue(saveItem(activity).isEnabled)
        assertEquals(plural(R.plurals.import_review_to_import, 1), text(activity, R.id.import_review_to_import_text_view))

        checkBoxOf(activity, "Lunch").performClick()
        idle()
        assertFalse(saveItem(activity).isEnabled)
        assertEquals(plural(R.plurals.import_review_to_import, 0), text(activity, R.id.import_review_to_import_text_view))
    }

    @Test
    fun eachFilterTappedInTurnListsOnlyItsRowsAndStaysChecked() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val badRowOnLineSix = "Line 6: the datetime \"2026-02-30\" is not a real date as yyyy-MM-dd HH:mm:ss or yyyy-MM-dd"

        tapFilter(activity, R.id.import_review_filter_new_chip)
        assertEquals(listOf("Lunch", "Pay", "Cab"), shownRows(activity))
        tapFilter(activity, R.id.import_review_filter_unreadable_chip)
        assertEquals(listOf(badRowOnLineSix), shownRows(activity))
        tapFilter(activity, R.id.import_review_filter_already_saved_chip)
        assertEquals(listOf("Shop"), shownRows(activity))
        tapFilter(activity, R.id.import_review_filter_new_chip)
        assertEquals(listOf("Lunch", "Pay", "Cab"), shownRows(activity))
        tapFilter(activity, R.id.import_review_filter_all_chip)
        assertEquals(listOf("Shop", badRowOnLineSix, "Lunch", "Pay", "Cab"), shownRows(activity))
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun leavingTheScreenAndComingBackKeepsTheFirstVisibleRowAndRemovesOrInsertsNoItem() {
        val controller = build(newRows(80), null).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val layoutManager = recyclerView.layoutManager as LinearLayoutManager
        val summaryFilterAndSixtyRowsAboveR60 = 62
        layoutManager.scrollToPositionWithOffset(summaryFilterAndSixtyRowsAboveR60, 0)
        idle()
        assertEquals(summaryFilterAndSixtyRowsAboveR60, layoutManager.findFirstVisibleItemPosition())
        assertEquals("R60", layoutManager.findViewByPosition(summaryFilterAndSixtyRowsAboveR60)!!
                .findViewById<TextView>(R.id.import_review_row_description_text_view).text.toString())
        val removedOrInserted = ArrayList<String>()
        recyclerView.adapter!!.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {

            override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) {
                removedOrInserted.add("removed $positionStart+$itemCount")
            }

            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                removedOrInserted.add("inserted $positionStart+$itemCount")
            }
        })

        controller.pause().stop()
        idle()
        controller.restart().resume()
        idle()

        assertEquals(emptyList<String>(), removedOrInserted)
        assertEquals(summaryFilterAndSixtyRowsAboveR60, layoutManager.findFirstVisibleItemPosition())
    }

    @Test
    fun aReviewThatFailsShowsOneFailedDialogAndStillOneAfterLeavingTheScreenAndComingBack() {
        val card = mFixture.wallet("Card", "USD")
        val mapping = mFixture.mapping(card)
        assertEquals(1, mContext.contentResolver.delete(
                ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, card), null, null))
        val controller = build(mFixture.write(MAPPED_HEADER + "01/02/2026,Shop,-5.00\n"), mapping).setup()
        awaitLoaded(controller.get())
        val failed = mContext.getString(R.string.message_data_import_failed,
                "the wallet picked for this import no longer exists")
        assertEquals(listOf(failed), showingDialogMessages())

        controller.pause().stop()
        idle()
        controller.restart().resume()
        idle()

        assertEquals(listOf(failed), showingDialogMessages())
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun saveIsDrawnAtHalfAlphaWhileItIsOffAndAtFullAlphaWhileItIsOnEvenAfterTheToolbarTintsItAgain() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        val fullAlpha = 255
        val halfOf255RoundedUp = 128
        assertSame(saveItem(activity).icon, drawnSaveIcon(activity))
        assertEquals(fullAlpha, drawnSaveIcon(activity).alpha)
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()

        activity.findViewById<View>(R.id.import_review_select_none_button).performClick()
        idle()
        assertEquals(halfOf255RoundedUp, drawnSaveIcon(activity).alpha)
        activity.findViewById<ThemedToolbar>(R.id.primary_toolbar).onApplyTheme(ThemeEngine.getTheme())
        idle()
        assertSame(saveItem(activity).icon, drawnSaveIcon(activity))
        assertEquals(halfOf255RoundedUp, drawnSaveIcon(activity).alpha)

        checkBoxOf(activity, "Lunch").performClick()
        idle()
        assertEquals(fullAlpha, drawnSaveIcon(activity).alpha)

        checkBoxOf(activity, "Lunch").performClick()
        idle()
        assertEquals(halfOf255RoundedUp, drawnSaveIcon(activity).alpha)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aFileWithNoRowThatCanBeTickedDrawsSaveAtHalfAlphaFromTheFirstFrameAfterLoading() {
        val checking = mFixture.wallet("Checking", "EUR")
        mFixture.expense(checking, "2026-01-02 10:00:00", 500L, "Shop")
        val file = mFixture.write(HEADER +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-02-30,-1.00,Bad\n")

        val activity = open(file)

        val halfOf255RoundedUp = 128
        assertEquals(halfOf255RoundedUp, drawnSaveIcon(activity).alpha)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aFileOverTheLimitDrawsSaveAtHalfAlpha() {
        val card = mFixture.wallet("Card", "USD")
        val builder = StringBuilder(MAPPED_HEADER)
        val tenThousandAndOneRows = 10_001
        for (row in 0 until tenThousandAndOneRows) {
            builder.append("01/02/2026,Row ").append(row).append(",-1.00\n")
        }

        val activity = open(mFixture.write(builder.toString()), mFixture.mapping(card))

        val halfOf255RoundedUp = 128
        assertEquals(halfOf255RoundedUp, drawnSaveIcon(activity).alpha)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun saveIsStillDrawnAtHalfAlphaAfterARecreateWithEveryRowUnticked() {
        val controller = build(twoCurrenciesOneBadRowOneHeldRow(), null).setup()
        awaitLoaded(controller.get())
        controller.get().findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        controller.get().findViewById<View>(R.id.import_review_select_none_button).performClick()
        idle()

        controller.recreate()
        val recreated = controller.get()
        awaitLoaded(recreated)

        val halfOf255RoundedUp = 128
        assertFalse(saveItem(recreated).isEnabled)
        assertEquals(halfOf255RoundedUp, drawnSaveIcon(recreated).alpha)
    }

    @Test
    fun hideRowsFoldsTheListBackToTheSummaryAloneAndTheButtonReadsShowRowsAgain() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        val showRows = mContext.getString(R.string.import_review_show_rows)
        val hideRows = mContext.getString(R.string.import_review_hide_rows)
        assertEquals(showRows, text(activity, R.id.import_review_show_rows_button))

        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        assertEquals(hideRows, text(activity, R.id.import_review_show_rows_button))
        assertFalse(rowViews(activity).isEmpty())

        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        assertEquals(showRows, text(activity, R.id.import_review_show_rows_button))
        val onlyTheSummary = 1
        assertEquals(onlyTheSummary, activity.findViewById<RecyclerView>(R.id.import_review_recycler_view).adapter!!.itemCount)
        assertNull(activity.findViewById<View>(R.id.import_review_filter_chip_group))
        assertTrue(rowViews(activity).isEmpty())
    }

    @Test
    fun tappingTheUnreadableCountWhileTheRowsAreOpenMovesTheCheckFromAllToUnreadable() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        assertTrue(activity.findViewById<Chip>(R.id.import_review_filter_all_chip).isChecked)

        activity.findViewById<View>(R.id.import_review_unreadable_text_view).performClick()
        idle()

        assertTrue(activity.findViewById<Chip>(R.id.import_review_filter_unreadable_chip).isChecked)
        assertFalse(activity.findViewById<Chip>(R.id.import_review_filter_all_chip).isChecked)
        val badRowOnLineSix = "Line 6: the datetime \"2026-02-30\" is not a real date as yyyy-MM-dd HH:mm:ss or yyyy-MM-dd"
        assertEquals(listOf(badRowOnLineSix), shownRows(activity))
    }

    @Test
    fun barsDispatchedFromTheWindowReachTheListWhichTakesTheSidesAndTheBottomButNotTheTop() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val left = recyclerView.paddingLeft
        val top = recyclerView.paddingTop
        val right = recyclerView.paddingRight
        val bottom = recyclerView.paddingBottom

        dispatchBars(activity.window.decorView)

        assertEquals(left + LEFT_BAR, recyclerView.paddingLeft)
        assertEquals(top, recyclerView.paddingTop)
        assertEquals(right + RIGHT_BAR, recyclerView.paddingRight)
        assertEquals(bottom + BOTTOM_BAR, recyclerView.paddingBottom)
    }

    @Test
    fun barsDispatchedFromTheWindowReachTheTooLargeTextWhichTakesTheSidesAndTheBottom() {
        val card = mFixture.wallet("Card", "USD")
        val builder = StringBuilder(MAPPED_HEADER)
        val tenThousandAndOneRows = 10_001
        for (row in 0 until tenThousandAndOneRows) {
            builder.append("01/02/2026,Row ").append(row).append(",-1.00\n")
        }
        val activity = open(mFixture.write(builder.toString()), mFixture.mapping(card))
        val tooLarge = activity.findViewById<View>(R.id.import_review_too_large_layout)
        assertEquals(View.VISIBLE, tooLarge.visibility)
        val left = tooLarge.paddingLeft
        val right = tooLarge.paddingRight
        val bottom = tooLarge.paddingBottom

        dispatchBars(activity.window.decorView)

        assertEquals(left + LEFT_BAR, tooLarge.paddingLeft)
        assertEquals(right + RIGHT_BAR, tooLarge.paddingRight)
        assertEquals(bottom + BOTTOM_BAR, tooLarge.paddingBottom)
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-land")
    fun onATabletWhereThePanelIsACardTheListTakesOnlyTheBottomBarFromTheWindow() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        assertFalse(activity.resources.getBoolean(R.bool.panel_fills_window))
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val left = recyclerView.paddingLeft
        val top = recyclerView.paddingTop
        val right = recyclerView.paddingRight
        val bottom = recyclerView.paddingBottom

        dispatchBars(activity.window.decorView)

        assertEquals(left, recyclerView.paddingLeft)
        assertEquals(top, recyclerView.paddingTop)
        assertEquals(right, recyclerView.paddingRight)
        assertEquals(bottom + BOTTOM_BAR, recyclerView.paddingBottom)
    }

    @Test
    fun theSummaryIsTheFirstItemTheFilterTheSecondAndTheRowsFollow() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)

        val summaryAtZero = 0
        val filterAtOne = 1
        val firstRowAtTwo = 2
        assertNotNull(recyclerView.findViewHolderForAdapterPosition(summaryAtZero)!!.itemView
                .findViewById<View>(R.id.import_review_to_import_text_view))
        assertNotNull(recyclerView.findViewHolderForAdapterPosition(filterAtOne)!!.itemView
                .findViewById<View>(R.id.import_review_filter_chip_group))
        assertNotNull(recyclerView.findViewHolderForAdapterPosition(firstRowAtTwo)!!.itemView
                .findViewById<View>(R.id.import_review_row_check_box))
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun aRecreateKeepsTheFirstVisibleRow() {
        val controller = build(newRows(80), null).setup()
        awaitLoaded(controller.get())
        controller.get().findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val summaryFilterAndSixtyRowsAboveR60 = 62
        (controller.get().findViewById<RecyclerView>(R.id.import_review_recycler_view).layoutManager as LinearLayoutManager)
                .scrollToPositionWithOffset(summaryFilterAndSixtyRowsAboveR60, 0)
        idle()

        controller.recreate()
        val recreated = controller.get()
        awaitLoaded(recreated)

        val layoutManager = recreated.findViewById<RecyclerView>(R.id.import_review_recycler_view).layoutManager as LinearLayoutManager
        assertEquals(summaryFilterAndSixtyRowsAboveR60, layoutManager.findFirstVisibleItemPosition())
        assertEquals("R60", layoutManager.findViewByPosition(summaryFilterAndSixtyRowsAboveR60)!!
                .findViewById<TextView>(R.id.import_review_row_description_text_view).text.toString())
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun atTwiceTheFontTheFourFilterChoicesWrapOntoMoreThanOneRowAndEachShowsItsWholeLabelInsideTheList() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val filterAtOne = 1
        (recyclerView.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(filterAtOne, 0)
        idle()

        val group = activity.findViewById<ViewGroup>(R.id.import_review_filter_chip_group)
        val allNewUnreadableAndAlreadySaved = 4
        assertEquals(allNewUnreadableAndAlreadySaved, group.childCount)
        val choices = (0 until group.childCount).map { group.getChildAt(it) as TextView }
        val bounds = choices.joinToString { "${it.text}=[${it.left},${it.top}][${it.right},${it.bottom}]" } +
                " in ${group.width}x${group.height}"
        assertTrue(bounds, choices.any { it.top >= choices[0].bottom })
        for (choice in choices) {
            assertTrue(bounds, choice.left >= 0 && choice.right <= group.width)
            assertEquals(bounds, 1, choice.layout.lineCount)
            assertEquals(bounds, 0, choice.layout.getEllipsisCount(0))
        }
        assertTrue(bounds, recyclerView.findViewHolderForAdapterPosition(filterAtOne)!!.itemView.height < recyclerView.height)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun theFilterChipsAlwaysHaveExactlyOneCheckedAndTappingTheCheckedOneAgainKeepsIt() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val filterAtOne = 1
        (activity.findViewById<RecyclerView>(R.id.import_review_recycler_view).layoutManager as LinearLayoutManager)
                .scrollToPositionWithOffset(filterAtOne, 0)
        idle()
        val badRowOnLineSix = "Line 6: the datetime \"2026-02-30\" is not a real date as yyyy-MM-dd HH:mm:ss or yyyy-MM-dd"
        assertEquals(listOf(R.id.import_review_filter_all_chip), checkedChips(activity))
        assertEquals(listOf("Shop", badRowOnLineSix, "Lunch", "Pay", "Cab"), shownRows(activity))

        activity.findViewById<View>(R.id.import_review_filter_new_chip).performClick()
        idle()
        assertEquals(listOf(R.id.import_review_filter_new_chip), checkedChips(activity))
        assertEquals(listOf("Lunch", "Pay", "Cab"), shownRows(activity))

        activity.findViewById<View>(R.id.import_review_filter_new_chip).performClick()
        idle()
        assertEquals(listOf(R.id.import_review_filter_new_chip), checkedChips(activity))
        assertEquals(listOf("Lunch", "Pay", "Cab"), shownRows(activity))
    }

    @Test
    fun theFilterChipsTakeTheSearchEditorColorsTheDialogAccentWhenCheckedAndTransparentOtherwise() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val checked = activity.findViewById<Chip>(R.id.import_review_filter_all_chip)
        val unchecked = activity.findViewById<Chip>(R.id.import_review_filter_new_chip)
        assertTrue(checked.isChecked)
        assertFalse(unchecked.isChecked)

        val accentOnADialog = ThemedDialog.getAccentColor()
        val notTheAccent = accentOnADialog.inv()
        val notTransparent = Color.BLACK
        assertEquals(accentOnADialog, checked.chipBackgroundColor!!
                .getColorForState(intArrayOf(android.R.attr.state_checked), notTheAccent))
        assertEquals(accentOnADialog, checked.chipBackgroundColor!!.getColorForState(checked.drawableState, notTheAccent))
        assertEquals(Color.TRANSPARENT, unchecked.chipBackgroundColor!!.getColorForState(unchecked.drawableState, notTransparent))
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    fun aRecreateWithTheRowsCollapsedKeepsWhereTheSummaryWasScrolled() {
        val builder = StringBuilder(HEADER)
        for (currency in listOf("EUR", "USD", "GBP", "JPY", "CHF", "CAD")) {
            builder.append("W").append(currency).append(",").append(currency).append(",Food,2026-01-03 10:00:00,-1.00,R")
                    .append(currency).append("\n")
        }
        builder.append("WEUR,EUR,Food,2026-02-30,-1.00,Bad\n")
        val controller = build(mFixture.write(builder.toString()), null).setup()
        awaitLoaded(controller.get())
        val recyclerView = controller.get().findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val summaryHeight = recyclerView.getChildAt(0).height
        val listHeight = recyclerView.height - recyclerView.paddingTop - recyclerView.paddingBottom
        assertTrue("summary $summaryHeight in a list of $listHeight", summaryHeight > listHeight + 120)
        recyclerView.scrollBy(0, 120)
        idle()
        val scrolledBy120 = -120
        assertEquals(scrolledBy120, recyclerView.getChildAt(0).top)

        controller.recreate()
        val recreated = controller.get()
        awaitLoaded(recreated)

        assertEquals(scrolledBy120, recreated.findViewById<RecyclerView>(R.id.import_review_recycler_view).getChildAt(0).top)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aRecreateOnAFilterWithNoRowsThenTappingNewKeepsTheChipsWhereTheUserLeftThem() {
        val controller = build(newRows(80), null).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val filterAtOne = 1
        (recyclerView.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(filterAtOne, 0)
        idle()
        activity.findViewById<View>(R.id.import_review_filter_unreadable_chip).performClick()
        idle()
        val summaryAndFilterAlone = 2
        assertEquals(summaryAndFilterAlone, recyclerView.adapter!!.itemCount)
        recyclerView.scrollToPosition(0)
        idle()
        assertEquals(0, recyclerView.getChildAt(0).top)

        controller.recreate()
        val recreated = controller.get()
        awaitLoaded(recreated)
        val recreatedList = recreated.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val layoutManager = recreatedList.layoutManager as LinearLayoutManager
        recreatedList.scrollBy(0, recreatedList.height)
        idle()
        assertTrue(recreatedList.canScrollVertically(-1))
        assertTrue(recreated.findViewById<Chip>(R.id.import_review_filter_unreadable_chip).isChecked)
        val filterTopBeforeTheTap = layoutManager.findViewByPosition(filterAtOne)!!.top

        recreated.findViewById<View>(R.id.import_review_filter_new_chip).performClick()
        idle()

        assertTrue(recreatedList.adapter!!.itemCount > summaryAndFilterAlone)
        assertEquals(filterTopBeforeTheTap, layoutManager.findViewByPosition(filterAtOne)!!.top)
    }

    @Test
    fun tappingTheToImportCountListsOnlyTheNewRowsWithNewChecked() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())

        activity.findViewById<View>(R.id.import_review_to_import_text_view).performClick()
        idle()

        assertTrue(activity.findViewById<Chip>(R.id.import_review_filter_new_chip).isChecked)
        assertEquals(listOf("Lunch", "Pay", "Cab"), shownRows(activity))
    }

    @Test
    fun tappingTheAlreadySavedCountListsOnlyTheHeldRowWithAlreadySavedChecked() {
        val activity = open(twoCurrenciesOneBadRowOneHeldRow())

        activity.findViewById<View>(R.id.import_review_already_saved_text_view).performClick()
        idle()

        assertTrue(activity.findViewById<Chip>(R.id.import_review_filter_already_saved_chip).isChecked)
        assertEquals(listOf("Shop"), shownRows(activity))
    }

    @Test
    fun aTappedCountReadsHideRowsAndHideRowsFoldsAFilteredListThroughAProcessDeath() {
        val file = twoCurrenciesOneBadRowOneHeldRow()
        val controller = build(file, null).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        val showRows = mContext.getString(R.string.import_review_show_rows)
        val hideRows = mContext.getString(R.string.import_review_hide_rows)
        activity.findViewById<View>(R.id.import_review_unreadable_text_view).performClick()
        idle()
        assertEquals(hideRows, text(activity, R.id.import_review_show_rows_button))

        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        val restored = build(file, null).setup(state).get()
        awaitLoaded(restored)
        assertEquals(hideRows, text(restored, R.id.import_review_show_rows_button))

        restored.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()

        assertEquals(showRows, text(restored, R.id.import_review_show_rows_button))
        val onlyTheSummary = 1
        assertEquals(onlyTheSummary, restored.findViewById<RecyclerView>(R.id.import_review_recycler_view).adapter!!.itemCount)
    }

    private fun tapFilter(activity: Activity, id: Int) {
        activity.findViewById<View>(id).performClick()
        idle()
        assertTrue(activity.findViewById<Chip>(id).isChecked)
    }

    private fun checkedChips(activity: Activity): List<Int> {
        val group = activity.findViewById<ChipGroup>(R.id.import_review_filter_chip_group)
        return (0 until group.childCount).map { group.getChildAt(it) as Chip }.filter { it.isChecked }.map { it.id }
    }

    private fun newRows(count: Int): File {
        val builder = StringBuilder(HEADER)
        for (row in 0 until count) {
            builder.append("Cash,EUR,Food,2026-01-02 10:00:00,-1.00,R").append(row).append("\n")
        }
        return mFixture.write(builder.toString())
    }

    private fun dispatchBars(view: View) {
        val bars = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(LEFT_BAR, TOP_BAR, RIGHT_BAR, BOTTOM_BAR))
                .build()
        ViewCompat.dispatchApplyWindowInsets(view, bars)
    }

    private fun isAncestor(ancestor: View, view: View): Boolean {
        var parent = view.parent
        while (parent != null) {
            if (parent === ancestor) {
                return true
            }
            parent = parent.parent
        }
        return false
    }

    private fun twoCurrenciesOneBadRowOneHeldRow(): File {
        val checking = mFixture.wallet("Checking", "EUR")
        mFixture.expense(checking, "2026-01-02 10:00:00", 500L, "Shop")
        return mFixture.write(HEADER +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-01-03 10:00:00,-12.50,Lunch\n" +
                "Checking,EUR,Salary,2026-01-04 10:00:00,100.00,Pay\n" +
                "Travel,USD,Taxi,2026-01-05 10:00:00,-7.25,Cab\n" +
                "Travel,USD,Food,2026-02-30,-1.00,Bad\n")
    }

    private fun build(file: File, mapping: CsvImportMapping?): ActivityController<ImportReviewActivity> {
        val intent = Intent(mContext, ImportReviewActivity::class.java)
                .putExtra(ImportReviewActivity.FILE, file.absolutePath)
        if (mapping != null) {
            intent.putExtra(ImportReviewActivity.MAPPING, mapping)
        }
        val controller = Robolectric.buildActivity(ImportReviewActivity::class.java, intent)
        mControllers.add(controller)
        return controller
    }

    private fun open(file: File, mapping: CsvImportMapping? = null): ImportReviewActivity {
        val activity = build(file, mapping).setup().get()
        awaitLoaded(activity)
        return activity
    }

    private fun awaitLoaded(activity: Activity) {
        val progress = activity.findViewById<View>(R.id.import_review_progress_bar)
        for (i in 0 until 400) {
            if (progress.visibility == View.GONE) {
                break
            }
            idle()
            Thread.sleep(25)
        }
        assertEquals("the rows were read", View.GONE, progress.visibility)
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun plural(plural: Int, count: Int): String = mContext.resources.getQuantityString(plural, count, count)

    private fun text(activity: Activity, id: Int): String = activity.findViewById<TextView>(id).text.toString()

    private fun netLines(activity: Activity): Set<String> = text(activity, R.id.import_review_net_text_view).split("\n").toSet()

    private fun saveItem(activity: Activity) = activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.findItem(R.id.action_save_import)

    private fun tapSave(activity: Activity): AlertDialog {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_save_import, 0)
        idle()
        return ShadowDialog.getLatestDialog() as AlertDialog
    }

    private fun message(dialog: AlertDialog): String = dialog.findViewById<TextView>(android.R.id.message)!!.text.toString()

    private fun rowViews(activity: Activity): List<View> {
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        return (0 until recyclerView.childCount).map { recyclerView.getChildAt(it) }
                .filter { it.findViewById<View>(R.id.import_review_row_check_box) != null }
    }

    private fun shownRows(activity: Activity): List<String> = rowViews(activity).map { row ->
        val description = row.findViewById<TextView>(R.id.import_review_row_description_text_view).text
        if (description.isNullOrEmpty()) {
            row.findViewById<TextView>(R.id.import_review_row_status_text_view).text.toString()
        } else {
            description.toString()
        }
    }

    private fun checkBoxOf(activity: Activity, description: String): CheckBox = rowViews(activity).first {
        it.findViewById<TextView>(R.id.import_review_row_description_text_view).text.toString() == description
    }.findViewById(R.id.import_review_row_check_box)

    private fun showingDialogMessages(): List<String> =
            ShadowDialog.getShownDialogs().filter { it.isShowing }.map { message(it as AlertDialog) }

    private fun drawnSaveIcon(activity: Activity): Drawable {
        val views = ArrayList<View>()
        activity.findViewById<Toolbar>(R.id.primary_toolbar)
                .findViewsWithText(views, saveItem(activity).title, View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        val saveView = views.single() as TextView
        assertEquals("androidx.appcompat.view.menu.ActionMenuItemView", saveView.javaClass.name)
        return saveView.compoundDrawables[0]
    }
}
