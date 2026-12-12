package com.oriondev.moneywallet.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.CompoundButton
import android.widget.TextView

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp")
class ImportReviewProcessDeathTest {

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
    fun processDeathWithTheRowsOpenOnNewKeepsTheFirstVisibleRowAndTheNewFilter() {
        val file = r0HeldR1ToR78NewAndOneUnreadableRow()
        val controller = build(file).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        activity.findViewById<View>(R.id.import_review_filter_new_chip).performClick()
        idle()
        val summaryFilterAndR1ToR59AboveR60 = 61
        layoutManager(activity).scrollToPositionWithOffset(summaryFilterAndR1ToR59AboveR60, 0)
        idle()
        assertEquals(summaryFilterAndR1ToR59AboveR60, layoutManager(activity).findFirstVisibleItemPosition())
        assertEquals("R60", description(activity, summaryFilterAndR1ToR59AboveR60))

        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        val restored = build(file).setup(state).get()
        awaitLoaded(restored)

        assertEquals(summaryFilterAndR1ToR59AboveR60, layoutManager(restored).findFirstVisibleItemPosition())
        assertEquals("R60", description(restored, summaryFilterAndR1ToR59AboveR60))
        layoutManager(restored).scrollToPosition(0)
        idle()
        assertTrue(restored.findViewById<CompoundButton>(R.id.import_review_filter_new_chip).isChecked)
    }

    @Test
    @Config(qualifiers = "w592dp-h320dp-land", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun processDeathWithTheRowsCollapsedThenShowRowsKeepsTheSummaryWhereTheNewProcessLeftIt() {
        val file = r0HeldR1ToR78NewAndOneUnreadableRow()
        val controller = build(file).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        val recyclerView = activity.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        val summaryHeight = layoutManager(activity).findViewByPosition(0)!!.height
        val listHeight = recyclerView.height - recyclerView.paddingTop - recyclerView.paddingBottom
        assertTrue("summary $summaryHeight in a list of $listHeight", summaryHeight > listHeight)
        recyclerView.scrollBy(0, summaryHeight)
        idle()

        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        val restored = build(file).setup(state).get()
        awaitLoaded(restored)
        val restoredList = restored.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        restoredList.scrollBy(0, -summaryHeight)
        idle()
        restoredList.scrollBy(0, (summaryHeight - listHeight) / 2)
        idle()
        val summaryTopBeforeShowRows = layoutManager(restored).findViewByPosition(0)!!.top
        assertTrue("summary top $summaryTopBeforeShowRows",
                summaryTopBeforeShowRows < 0 && summaryTopBeforeShowRows > listHeight - summaryHeight)

        restored.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()

        assertEquals(summaryTopBeforeShowRows, layoutManager(restored).findViewByPosition(0)!!.top)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun processDeathOnAFilterWithNoRowsThenTappingNewKeepsTheChipsWhereTheNewProcessLeftThem() {
        val file = r0HeldR1ToR78New()
        val controller = build(file).setup()
        val activity = controller.get()
        awaitLoaded(activity)
        activity.findViewById<View>(R.id.import_review_show_rows_button).performClick()
        idle()
        val filterAtOne = 1
        layoutManager(activity).scrollToPositionWithOffset(filterAtOne, 0)
        idle()
        activity.findViewById<View>(R.id.import_review_filter_unreadable_chip).performClick()
        idle()
        val summaryAndFilterAlone = 2
        assertEquals(summaryAndFilterAlone, activity.findViewById<RecyclerView>(R.id.import_review_recycler_view).adapter!!.itemCount)
        layoutManager(activity).scrollToPosition(0)
        idle()
        assertEquals(0, layoutManager(activity).findViewByPosition(0)!!.top)

        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        val restored = build(file).setup(state).get()
        awaitLoaded(restored)
        val restoredList = restored.findViewById<RecyclerView>(R.id.import_review_recycler_view)
        restoredList.scrollBy(0, restoredList.height)
        idle()
        assertTrue(restoredList.canScrollVertically(-1))
        val filter = layoutManager(restored).findViewByPosition(filterAtOne)
        assertNotNull(filter)
        val filterTopBeforeTheTap = filter!!.top
        assertTrue(restored.findViewById<CompoundButton>(R.id.import_review_filter_unreadable_chip).isChecked)

        restored.findViewById<View>(R.id.import_review_filter_new_chip).performClick()
        idle()

        assertTrue(restoredList.adapter!!.itemCount > summaryAndFilterAlone)
        assertEquals(filterTopBeforeTheTap, layoutManager(restored).findViewByPosition(filterAtOne)!!.top)
    }

    @Test
    fun theRowsStayCollapsedThroughARecreateAndProcessDeath() {
        val file = r0HeldR1ToR78New()
        val controller = build(file).setup()
        awaitLoaded(controller.get())
        val r1ToR78New = 78
        val onlyTheSummary = 1
        val showRows = mContext.getString(R.string.import_review_show_rows)
        assertEquals(mContext.resources.getQuantityString(R.plurals.import_review_to_import, r1ToR78New, r1ToR78New),
                controller.get().findViewById<TextView>(R.id.import_review_to_import_text_view).text.toString())
        assertEquals(onlyTheSummary, controller.get().findViewById<RecyclerView>(R.id.import_review_recycler_view).adapter!!.itemCount)

        controller.recreate()
        val recreated = controller.get()
        awaitLoaded(recreated)

        assertEquals(onlyTheSummary, recreated.findViewById<RecyclerView>(R.id.import_review_recycler_view).adapter!!.itemCount)
        assertEquals(showRows, recreated.findViewById<TextView>(R.id.import_review_show_rows_button).text.toString())

        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        val restored = build(file).setup(state).get()
        awaitLoaded(restored)

        assertEquals(onlyTheSummary, restored.findViewById<RecyclerView>(R.id.import_review_recycler_view).adapter!!.itemCount)
        assertEquals(showRows, restored.findViewById<TextView>(R.id.import_review_show_rows_button).text.toString())
    }

    private fun r0HeldR1ToR78NewAndOneUnreadableRow(): File {
        val cash = mFixture.wallet("Cash", "EUR")
        mFixture.expense(cash, "2026-01-02 10:00:00", 100L, "R0")
        val builder = StringBuilder(HEADER)
        for (row in 0..78) {
            builder.append("Cash,EUR,Food,2026-01-02 10:00:00,-1.00,R").append(row).append("\n")
        }
        builder.append("Cash,EUR,Food,2026-02-30,-1.00,Bad\n")
        return mFixture.write(builder.toString())
    }

    private fun r0HeldR1ToR78New(): File {
        val cash = mFixture.wallet("Cash", "EUR")
        mFixture.expense(cash, "2026-01-02 10:00:00", 100L, "R0")
        val builder = StringBuilder(HEADER)
        for (row in 0..78) {
            builder.append("Cash,EUR,Food,2026-01-02 10:00:00,-1.00,R").append(row).append("\n")
        }
        return mFixture.write(builder.toString())
    }

    private fun build(file: File): ActivityController<ImportReviewActivity> {
        val intent = Intent(mContext, ImportReviewActivity::class.java)
                .putExtra(ImportReviewActivity.FILE, file.absolutePath)
        val controller = Robolectric.buildActivity(ImportReviewActivity::class.java, intent)
        mControllers.add(controller)
        return controller
    }

    private fun layoutManager(activity: ImportReviewActivity): LinearLayoutManager =
            activity.findViewById<RecyclerView>(R.id.import_review_recycler_view).layoutManager as LinearLayoutManager

    private fun description(activity: ImportReviewActivity, position: Int): String = layoutManager(activity)
            .findViewByPosition(position)!!.findViewById<TextView>(R.id.import_review_row_description_text_view).text.toString()

    private fun awaitLoaded(activity: ImportReviewActivity) {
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
}
