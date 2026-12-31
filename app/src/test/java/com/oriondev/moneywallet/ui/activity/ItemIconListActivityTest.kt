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
import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.storage.database.SyncContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.ABACUS
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.EMOJI
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.PINK_ABACUS
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.PINK_FLAMINGO
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.FLAMINGO
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.letters
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.awaitWorker
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.executorOf
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.idleMainLooper
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.snackbarText
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.snackbarsOf
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.undoOf
import com.oriondev.moneywallet.ui.fragment.dialog.ColorChooserDialog
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.IconLoader

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
import org.robolectric.shadows.ShadowActivity
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
class ItemIconListActivityTest {

    companion object {

        private const val TAG_ICON_PICKER = "ItemIconListActivity::Tag::IconPicker"
        private const val TAG_COLOR_CHOOSER = "IconPicker::Tag::ColorChooserDialog"
        private const val ARG_PRESELECT_COLOR = "ColorChooserDialog::Arguments::PreselectColor"

        private const val PINK = 0xFFE91E63.toInt()
        private const val BLUE = 0xFF2196F3.toInt()
        private const val QUESTION_MARK_YELLOW = 0xFFFFC107.toInt()

        private const val LONG_LIST = 40
        private const val TIMEOUT_MILLIS = 10000L
    }

    private lateinit var mContext: Context
    private lateinit var mLedger: ItemIconsLedger
    private lateinit var mController: ActivityController<ItemIconListActivity>
    private val mCrashes = CopyOnWriteArrayList<Throwable>()
    private var mCrashHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun setUp() {
        mCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> mCrashes.add(e) }
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = ItemIconsLedger(mContext)
    }

    @After
    fun tearDown() {
        Thread.setDefaultUncaughtExceptionHandler(mCrashHandler)
        ReflectionHelpers.setStaticField(Class.forName("com.google.android.material.snackbar.SnackbarManager"), "snackbarManager", null)
    }

    @Test
    fun aPickChangesEveryItemOfTheGroupAndNothingElseAndUndoPutsTheOldTextBack() {
        val group = listOf(mLedger.insertWallet("Cash", FLAMINGO),
                mLedger.insertCategory("Cleaning", FLAMINGO),
                mLedger.insertEvent("Trip", FLAMINGO))
        mLedger.insertPerson("Ann", "Ann")
        mLedger.insertWallet("Bank", PINK_FLAMINGO)
        mLedger.insertPlace("Gym", letters("#E91E63", "G"), 1.5, 2.5)
        mLedger.markUntouched()
        val before = mLedger.everything()
        launch { controller ->
            val activity = controller.get()
            tap(activity, "Cash, Cleaning, Trip")
            pick(activity, ABACUS)

            assertEquals(listOf(ABACUS, ABACUS, ABACUS), group.map { mLedger.iconOf(it) })
            assertEquals(untouchedRows(before) { row -> FLAMINGO !in row.values }, untouchedRows(mLedger.everything()))
            val snackbar = snackbarsOf(activity).single()
            assertEquals("Icon changed", snackbarText(snackbar))
            awaitList(activity) { rows -> rows.none { it.second == "Cash, Cleaning, Trip" } }

            undoOf(snackbar).performClick()
            settle()

            assertEquals(withoutTimes(before), withoutTimes(mLedger.everything()))
            awaitList(activity) { rows -> rows.any { it.second == "Cash, Cleaning, Trip" } }
        }
    }

    @Test
    @Config(qualifiers = "w800dp-h600dp")
    fun aWideScreenOffersTheUndoToo() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        launch { controller ->
            tap(controller.get(), "Cash")
            pick(controller.get(), ABACUS)
            undoOf(snackbarsOf(controller.get()).single()).performClick()
            settle()
            assertEquals(FLAMINGO, mLedger.iconOf(cash))
        }
    }

    @Test
    fun openingAndRotatingTheScreenAndClosingThePickerWithoutAPickWriteNothing() {
        mLedger.insertWallet("Cash", FLAMINGO)
        mLedger.insertWallet("Bank", letters("#2196F3", "X"))
        mLedger.insertPerson("Ann", "Ann")
        mLedger.insertPerson("Bob", EMOJI)
        mLedger.markUntouched()
        val before = mLedger.everything()
        launch { controller ->
            for (title in listOf("flamingo float", "Bank", "Ann", "Bob")) {
                tap(controller.get(), title)
                val request = nextRequest(controller.get())
                controller.recreate()
                awaitList(controller.get())
                returnTo(controller.get(), request, Activity.RESULT_CANCELED, null)
                settle()
                controller.recreate()
                awaitList(controller.get())
                settle()
                assertEquals(title, before, mLedger.everything())
                assertEquals(title, 0, snackbarsOf(controller.get()).size)
            }
        }
    }

    @Test
    fun theColorTheQuestionMarkAlreadyHasIsSavedForAnItemWithNoIcon() {
        val ann = mLedger.insertPerson("Ann Lee", "Ann Lee")
        launch { controller ->
            tap(controller.get(), "Ann Lee")
            openPalette(controller.get())
            assertEquals(QUESTION_MARK_YELLOW, startColor(controller.get()))
            chooseColor(controller.get(), QUESTION_MARK_YELLOW)
            assertEquals(letters("#FFC107", "AL"), mLedger.iconOf(ann))
            assertEquals(1, snackbarsOf(controller.get()).size)
        }
    }

    @Test
    fun itsOwnColorGivesALetterIconThatReadsAQuestionMarkTheLettersOfItsName() {
        val cash = mLedger.insertWallet("Cash", letters("#E91E63", "?"))
        launch { controller ->
            tap(controller.get(), "Cash")
            openPalette(controller.get())
            chooseColor(controller.get(), PINK)
            assertEquals(letters("#E91E63", "C"), mLedger.iconOf(cash))
        }
    }

    @Test
    fun aMissingPictureGivenAColorBecomesTheLettersOfEachItem() {
        val cash = mLedger.insertWallet("Cash", PINK_FLAMINGO)
        val cleaning = mLedger.insertCategory("Spring cleaning", PINK_FLAMINGO)
        launch { controller ->
            tap(controller.get(), "flamingo float")
            openPalette(controller.get())
            chooseColor(controller.get(), BLUE)
            assertEquals(letters("#2196F3", "C"), mLedger.iconOf(cash))
            assertEquals(letters("#2196F3", "SC"), mLedger.iconOf(cleaning))
        }
    }

    @Test
    fun removingAPictureGivesTheItemItsOwnLettersInTheSameColor() {
        val cash = mLedger.insertWallet("Petty cash", PINK_ABACUS)
        launch { controller ->
            tap(controller.get(), "Petty cash")
            choose(controller.get(), IconListActivity.ACTION_REMOVE_ICON)
            settle()
            assertEquals(letters("#E91E63", "PC"), mLedger.iconOf(cash))
        }
    }

    @Test
    fun aNewColorKeepsAnEmojiAndAPicture() {
        val cash = mLedger.insertWallet("Cash", EMOJI)
        val bank = mLedger.insertWallet("Bank", PINK_ABACUS)
        launch { controller ->
            for (title in listOf("Cash", "Bank")) {
                tap(controller.get(), title)
                openPalette(controller.get())
                chooseColor(controller.get(), BLUE)
            }
            assertEquals(EMOJI.replace("#E91E63", "#2196F3"), mLedger.iconOf(cash))
            assertEquals(PINK_ABACUS.replace("#E91E63", "#2196F3"), mLedger.iconOf(bank))
        }
    }

    @Test
    fun choosingTheColorALetterIconAlreadyHasSaysNothing() {
        mLedger.insertWallet("Cash", letters("#E91E63", "C"))
        mLedger.markUntouched()
        val before = mLedger.everything()
        launch { controller ->
            tap(controller.get(), "Cash")
            openPalette(controller.get())
            chooseColor(controller.get(), PINK)
            assertEquals(before, mLedger.everything())
            assertEquals(0, snackbarsOf(controller.get()).size)
        }
    }

    @Test
    fun thePaletteOpensOnTheColorOfTheTappedItemAndNotOfTheOneBefore() {
        mLedger.insertWallet("Cash", letters("#E91E63", "C"))
        mLedger.insertWallet("Bank", letters("#2196F3", "B"))
        launch { controller ->
            tap(controller.get(), "Cash")
            openPalette(controller.get())
            assertEquals(PINK, startColor(controller.get()))
            dismissPalette(controller.get())
            tap(controller.get(), "Bank")
            openPalette(controller.get())
            assertEquals(BLUE, startColor(controller.get()))
        }
    }

    @Test
    fun aSecondTapWhileThePickerOpensIsIgnored() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val ann = mLedger.insertPerson("Ann", "Ann")
        launch { controller ->
            val activity = controller.get()
            tap(activity, "Cash")
            tap(activity, "Cash")
            controller.pause()
            tap(activity, "Cash")
            tap(activity, "Ann")
            val request = nextRequest(activity)
            assertNull(shadowOf(activity).nextStartedActivityForResult)
            returnTo(activity, request, Activity.RESULT_OK, picked(ABACUS))
            settle()
            assertEquals(listOf(ABACUS, "Ann"), listOf(mLedger.iconOf(cash), mLedger.iconOf(ann)))

            tap(activity, "Ann")
            returnTo(activity, nextRequest(activity), Activity.RESULT_CANCELED, null)
            tap(activity, "Ann")
            pick(activity, ABACUS)
            assertEquals(ABACUS, mLedger.iconOf(ann))
        }
    }

    @Test
    fun anItemDeletedBeforeThePickIsSkipped() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val ann = mLedger.insertPerson("Ann", FLAMINGO)
        launch { controller ->
            tap(controller.get(), "flamingo float")
            mLedger.delete(ann)
            pick(controller.get(), ABACUS)
            assertEquals(ABACUS, mLedger.iconOf(cash))
            assertEquals(emptyList<Any>(), mLedger.everything()[ItemIcons.Kind.PERSON])
            assertEquals(1, snackbarsOf(controller.get()).size)
        }
    }

    @Test
    fun aPickForItemsThatAreAllGoneSaysNothing() {
        val ann = mLedger.insertPerson("Ann", "Ann")
        launch { controller ->
            tap(controller.get(), "Ann")
            mLedger.delete(ann)
            pick(controller.get(), ABACUS)
            assertEquals(0, snackbarsOf(controller.get()).size)
        }
    }

    @Test
    fun aScreenRotatedWhileThePickerIsOpenStillChangesTheTappedItems() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val ann = mLedger.insertPerson("Ann", FLAMINGO)
        val bank = mLedger.insertWallet("Bank", PINK_FLAMINGO)
        launch { controller ->
            tap(controller.get(), "Cash, Ann")
            val request = nextRequest(controller.get())
            controller.recreate()
            returnTo(controller.get(), request, Activity.RESULT_OK, picked(ABACUS))
            settle()
            assertEquals(listOf(ABACUS, ABACUS), listOf(mLedger.iconOf(cash), mLedger.iconOf(ann)))
            assertEquals(PINK_FLAMINGO, mLedger.iconOf(bank))
            assertEquals(1, snackbarsOf(controller.get()).size)
        }
    }

    @Test
    fun aPickStillChangesTheTappedItemsAfterAndroidStoppedTheApp() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val ann = mLedger.insertPerson("Ann", FLAMINGO)
        val first = Robolectric.buildActivity(ItemIconListActivity::class.java).setup()
        awaitList(first.get())
        tap(first.get(), "flamingo float")
        val request = nextRequest(first.get())
        val state = Bundle()
        first.pause().stop().saveInstanceState(state).destroy()
        val second = Robolectric.buildActivity(ItemIconListActivity::class.java).setup(parceled(state))
        mController = second
        try {
            returnTo(second.get(), request, Activity.RESULT_OK, picked(ABACUS))
            settle()
            assertEquals(listOf(ABACUS, ABACUS), listOf(mLedger.iconOf(cash), mLedger.iconOf(ann)))
        } finally {
            second.close()
        }
    }

    @Test
    fun rotatingAfterAnUndoDoesNotApplyThePickAgain() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        launch { controller ->
            tap(controller.get(), "Cash")
            pick(controller.get(), ABACUS)
            undoOf(snackbarsOf(controller.get()).single()).performClick()
            settle()
            controller.recreate()
            settle()
            assertEquals(FLAMINGO, mLedger.iconOf(cash))
        }
    }

    @Test
    fun theListStaysWhereItWasAfterAPick() {
        for (i in 10 until 10 + LONG_LIST) {
            mLedger.insertPerson("Person $i", "Person $i")
        }
        launch { controller ->
            val activity = controller.get()
            val layoutManager = recyclerView(activity).layoutManager as LinearLayoutManager
            layoutManager.scrollToPositionWithOffset(LONG_LIST / 2, -10)
            settle()
            val top = layoutManager.findViewByPosition(LONG_LIST / 2)!!.top
            val firstShown = titleAt(activity, LONG_LIST / 2)
            val tapped = titleAt(activity, LONG_LIST / 2 + 1)
            recyclerView(activity).findViewHolderForAdapterPosition(LONG_LIST / 2 + 1)!!.itemView.performClick()
            pick(activity, ABACUS)
            awaitList(activity) { rows -> rows[LONG_LIST / 2 + 1].first != tapped }
            assertEquals(LONG_LIST / 2, layoutManager.findFirstVisibleItemPosition())
            assertEquals(firstShown, titleAt(activity, LONG_LIST / 2))
            assertEquals(top, layoutManager.findViewByPosition(LONG_LIST / 2)!!.top)
        }
    }

    @Test
    fun aRowNamesTheItemsOnlyForAMissingPicture() {
        mLedger.insertWallet("Cash", FLAMINGO)
        mLedger.insertPerson("Ann", "Ann")
        mLedger.insertPerson("Bob", EMOJI)
        launch { controller ->
            val rows = rows(controller.get())
            assertEquals(listOf("Missing icons" to null, "flamingo float" to "Cash", "Ann" to null), rows.take(3))
            assertEquals("Bob" to null, rows.last())
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aLongRowKeepsItsSecondLineOnOneLineInsideTheRowAtTheLargestFont() {
        for (i in 1..12) {
            mLedger.insertPerson("Person number $i", FLAMINGO)
        }
        launch { controller ->
            val row = show(controller.get(), 1)
            val title = row.findViewById<TextView>(R.id.primary_text_view)
            val usedBy = row.findViewById<TextView>(R.id.secondary_text_view)
            assertEquals(1, usedBy.lineCount)
            assertTrue("the names are not cut with an ellipsis", usedBy.layout.getEllipsisCount(0) > 0)
            assertTrue("the title starts above the row", title.top >= 0)
            assertTrue("the lines overlap", title.bottom <= usedBy.top)
            assertTrue("the names end at ${usedBy.bottom} in a row of ${row.height}", usedBy.bottom <= row.height)
            assertTrue("the names are cut", usedBy.height >= usedBy.layout.height)
        }
    }

    @Test
    fun aScreenReaderHearsTheTitleThenTheItemsAndNotTheImage() {
        mLedger.insertWallet("Cash", FLAMINGO)
        launch { controller ->
            val row = show(controller.get(), 1)
            val spoken = ArrayList<View>()
            (row as ViewGroup).addChildrenForAccessibility(spoken)
            assertEquals(listOf("flamingo float", "Cash"), spoken.map { (it as TextView).text.toString() })
        }
    }

    @Test
    fun aListWithNothingInItSaysSo() {
        mContext.contentResolver.delete(SyncContentProvider.CONTENT_CATEGORIES, null, null)
        val controller = Robolectric.buildActivity(ItemIconListActivity::class.java).setup()
        try {
            val text = controller.get().findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getTextView()!!
            await { text.visibility == View.VISIBLE }
            assertEquals("No icon found", text.text.toString())
        } finally {
            controller.close()
        }
    }

    private fun launch(body: (ActivityController<ItemIconListActivity>) -> Unit) {
        val controller = Robolectric.buildActivity(ItemIconListActivity::class.java).setup()
        mController = controller
        try {
            awaitList(controller.get())
            body(controller)
        } finally {
            controller.close()
        }
    }

    private fun tap(activity: ItemIconListActivity, text: String) {
        val position = rows(activity).indexOfFirst { it.first == text || it.second == text }
        assertTrue("no row reads $text", position >= 0)
        show(activity, position).performClick()
    }

    private fun nextRequest(activity: ItemIconListActivity): ShadowActivity.IntentForResult {
        val request = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("the tap opened no picker", request)
        assertEquals(IconListActivity::class.java.name, request.intent.component!!.className)
        return request
    }

    private fun pick(activity: ItemIconListActivity, icon: String) {
        returnTo(activity, nextRequest(activity), Activity.RESULT_OK, picked(icon))
        settle()
    }

    private fun picked(icon: String): Intent = Intent().putExtra(IconListActivity.RESULT_ICON, IconLoader.parse(icon) as Icon)

    private fun choose(activity: ItemIconListActivity, action: String) {
        returnTo(activity, nextRequest(activity), Activity.RESULT_OK, Intent().putExtra(IconListActivity.RESULT_ACTION, action))
    }

    private fun returnTo(activity: ItemIconListActivity, request: ShadowActivity.IntentForResult, resultCode: Int, data: Intent?) {
        mController.pause()
        ReflectionHelpers.callInstanceMethod<Any?>(activity, "onActivityResult",
                ClassParameter.from(Int::class.javaPrimitiveType, request.requestCode),
                ClassParameter.from(Int::class.javaPrimitiveType, resultCode),
                ClassParameter.from(Intent::class.java, data))
        mController.resume()
    }

    private fun openPalette(activity: ItemIconListActivity) {
        choose(activity, IconListActivity.ACTION_CHANGE_BG_COLOR)
    }

    private fun palette(activity: ItemIconListActivity): ColorChooserDialog =
            picker(activity).childFragmentManager.findFragmentByTag(TAG_COLOR_CHOOSER) as ColorChooserDialog

    private fun startColor(activity: ItemIconListActivity): Int = palette(activity).requireArguments().getInt(ARG_PRESELECT_COLOR)

    private fun chooseColor(activity: ItemIconListActivity, color: Int) {
        picker(activity).onColorSelection(palette(activity), color)
        dismissPalette(activity)
        settle()
    }

    private fun dismissPalette(activity: ItemIconListActivity) {
        palette(activity).dismiss()
        idleMainLooper()
    }

    private fun picker(activity: ItemIconListActivity): IconPicker =
            activity.supportFragmentManager.findFragmentByTag(TAG_ICON_PICKER) as IconPicker

    private fun settle() {
        idleMainLooper()
        assertTrue(awaitWorker(executorOf(ItemIconListActivity::class.java, "sWriteExecutor")))
        assertEquals("a write crashed", emptyList<Throwable>(), mCrashes)
        idleMainLooper()
    }

    private fun recyclerView(activity: ItemIconListActivity): RecyclerView =
            activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()!!

    private fun awaitList(activity: ItemIconListActivity, condition: (List<Pair<String?, String?>>) -> Boolean = { true }) {
        await { recyclerView(activity).adapter!!.itemCount > 0 && condition(rows(activity)) }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
        idleMainLooper()
        while (!condition()) {
            assertTrue("nothing changed within $TIMEOUT_MILLIS ms", System.currentTimeMillis() < deadline)
            Thread.sleep(25)
            idleMainLooper()
        }
    }

    private fun show(activity: ItemIconListActivity, position: Int): View {
        recyclerView(activity).scrollToPosition(position)
        idleMainLooper()
        return recyclerView(activity).findViewHolderForAdapterPosition(position)!!.itemView
    }

    private fun titleAt(activity: ItemIconListActivity, position: Int): String? =
            textOf(recyclerView(activity).findViewHolderForAdapterPosition(position)!!.itemView, R.id.primary_text_view)

    private fun rows(activity: ItemIconListActivity): List<Pair<String?, String?>> =
            (0 until recyclerView(activity).adapter!!.itemCount).map { position ->
                val adapter = recyclerView(activity).adapter!!
                val holder = adapter.createViewHolder(recyclerView(activity), adapter.getItemViewType(position))
                adapter.bindViewHolder(holder, position)
                val view = holder.itemView
                (textOf(view, R.id.left_text_view) ?: textOf(view, R.id.primary_text_view)) to textOf(view, R.id.secondary_text_view)
            }

    private fun textOf(row: View, id: Int): String? =
            row.findViewById<TextView>(id)?.takeIf { it.visibility == View.VISIBLE }?.text?.toString()

    private fun untouchedRows(tables: Map<ItemIcons.Kind, List<Map<String, Any?>>>,
                              condition: (Map<String, Any?>) -> Boolean = { true }): List<Map<String, Any?>> =
            tables.values.flatten().filter { it["last_edit"] == ItemIconsLedger.UNTOUCHED && condition(it) }

    private fun withoutTimes(tables: Map<ItemIcons.Kind, List<Map<String, Any?>>>): List<Map<String, Any?>> =
            tables.values.flatten().map { it - "last_edit" }

    private fun parceled(bundle: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(bundle)
            parcel.setDataPosition(0)
            return parcel.readBundle(mContext.classLoader)!!
        } finally {
            parcel.recycle()
        }
    }
}
