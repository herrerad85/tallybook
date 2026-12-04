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

import android.app.Application
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.EditText
import android.widget.ListView
import android.widget.PopupWindow
import android.widget.ScrollView

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.suggestion.DescriptionSuggestionPopup
import com.oriondev.moneywallet.ui.view.text.MaterialEditText

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowWindowManagerImpl

import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class NewEditTransactionSuggestionTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val CATEGORY_PICKER = "NewEditTransactionActivity::Tag::CategoryPicker"
    }

    private val mContext: Context
        get() = ApplicationProvider.getApplicationContext()

    private val mResolver: ContentResolver
        get() = mContext.contentResolver

    private var mWallet = 0L
    private var mFuel = 0L
    private var mFood = 0L

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(mContext)
        mWallet = insertWallet("Cash", "EUR")
        mFuel = insertCategory("Fuel")
        mFood = insertCategory("Food")
        insertRule("shell", mFuel)
    }

    @Test
    fun typingTwoLettersShowsTheMatchingPastDescriptionsInOrder() {
        insertTransaction("Wash shop", "2026-01-01 10:00:00", mFood)
        insertTransaction("Shoes", "2026-01-02 10:00:00", mFood)
        insertTransaction("Shoes", "2026-01-03 10:00:00", mFood)
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        insertTransaction("Shell Station", "2026-01-05 10:00:00", mFood)
        insertTransaction("Shell Station", "2026-01-06 10:00:00", mFood)
        insertTransaction("Fresh market", "2026-01-07 10:00:00", mFood)
        insertTransaction("Rent", "2026-01-08 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertEquals(listOf("Shell Station", "Shoes", "Wash shop"), shownRows())
            }
        }
    }

    @Test
    fun oneLetterShowsNothingAndTextNothingMatchesClosesTheList() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "s")
                assertFalse(isListShowing())
                type(activity, "sh")
                assertTrue(isListShowing())
                type(activity, "shz")
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun pickingARowFillsTheDescriptionAndTheListStaysClosed() {
        insertTransaction("Shell", "2026-01-05 10:00:00", mFood)
        insertTransaction("Shell", "2026-01-06 10:00:00", mFood)
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertEquals(listOf("Shell", "Shell Station"), shownRows())
                pick(0)
                assertEquals("Shell", description(activity).getTextAsString())
                assertEquals("Shell".length, description(activity).selectionStart)
                assertFalse(isListShowing())
                advance(500L)
                assertFalse(isListShowing())
                advance(1000L)
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun pickingARowARuleCoversShowsTheRuleCategoryAtOnce() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertNoCategory(activity)
                pick(0)
                assertCategory(activity, mFuel, "Fuel")
            }
        }
    }

    @Test
    fun aRecreateWithTheListShowingDoesNotShowItAgain() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals("sh", description(activity).getTextAsString())
                assertTrue(description(activity).hasFocus())
                awaitLoad()
                advance(600L)
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun savingTheStateWithTheListShowingClosesIt() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
                activity.onSaveInstanceState(Bundle())
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun destroyingTheEditorWithTheListShowingLeavesNoWindow() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        var window: PopupWindow? = null
        var popupRoot: View? = null
        var windowManager: ShadowWindowManagerImpl? = null
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
                window = popupWindow()
                popupRoot = popupList().rootView
                windowManager = Shadow.extract(activity.windowManager)
                assertTrue(windowManager?.views?.contains(popupRoot) ?: false)
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.DESTROYED)
            advance(1000L)
        }
        assertFalse(window?.isShowing ?: true)
        assertFalse(windowManager?.views?.contains(popupRoot) ?: true)
    }

    @Test
    fun focusLeavingTheDescriptionClosesTheList() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
                assertTrue(activity.findViewById<EditText>(R.id.note_edit_text).requestFocus())
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun backWithTheListShowingClosesOnlyTheList() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse(isListShowing())
                assertFalse(activity.isFinishing)
                assertNull(ShadowDialog.getLatestDialog())
                activity.onBackPressedDispatcher.onBackPressed()
                assertTrue(ShadowDialog.getLatestDialog().isShowing)
                assertFalse(activity.isFinishing)
            }
        }
    }

    @Test
    fun theDescriptionsAreReadOnceWhenTheEditorOpens() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                insertTransaction("Shellfish shop", "2026-01-05 10:00:00", mFood)
                type(activity, "sh")
                awaitLoad()
                type(activity, "she")
                awaitLoad()
                assertEquals(listOf("Shell Station"), shownRows())
            }
        }
    }

    @Test
    fun anExistingTransactionShowsSuggestionsAndKeepsItsCategory() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        val transaction = insertTransaction("Shopping", "2026-01-05 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(transaction)).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                assertCategory(activity, mFood, "Food")
                type(activity, "sh")
                assertEquals(listOf("Shopping", "Shell Station"), shownRows())
                pick(1)
                assertEquals("Shell Station", description(activity).getTextAsString())
                advance(600L)
                assertCategory(activity, mFood, "Food")
            }
        }
    }

    @Test
    fun showingTheListAnnouncesItsSizeOnceUntilItCloses() {
        insertTransaction("Shell", "2026-01-05 10:00:00", mFood)
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                shadowOf(activity.getSystemService(AccessibilityManager::class.java)).setEnabled(true)
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
                assertEquals(listOf("2 suggestions"), announcements(activity))
                type(activity, "she")
                assertTrue(isListShowing())
                assertEquals(listOf("2 suggestions"), announcements(activity))
            }
        }
    }

    @Test
    fun aLoadThatLandsAfterTheEditorStoppedShowsNoListUntilTheNextKeystroke() {
        insertTransaction("Shell", "2026-01-05 10:00:00", mFood)
        val held = CountDownLatch(1)
        descriptionExecutor().execute { held.await() }
        try {
            ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
                scenario.onActivity { activity ->
                    type(activity, "sh")
                    assertFalse(isListShowing())
                }
                scenario.moveToState(Lifecycle.State.CREATED)
                held.countDown()
                awaitLoad()
                assertFalse(isListShowing())
                scenario.moveToState(Lifecycle.State.RESUMED)
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(isListShowing())
                scenario.onActivity { activity ->
                    type(activity, "she")
                    assertEquals(listOf("Shell"), shownRows())
                }
            }
        } finally {
            held.countDown()
        }
    }

    @Test
    fun aLoadThatLandsAfterTheEditorStartedFinishingShowsNoList() {
        insertTransaction("Shell", "2026-01-05 10:00:00", mFood)
        val held = CountDownLatch(1)
        descriptionExecutor().execute { held.await() }
        try {
            ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
                scenario.onActivity { activity ->
                    type(activity, "sh")
                    activity.finish()
                    held.countDown()
                    awaitLoad()
                    assertTrue(activity.isFinishing)
                    assertEquals(Lifecycle.State.RESUMED, activity.lifecycle.currentState)
                    assertFalse(isListShowing())
                }
            }
        } finally {
            held.countDown()
        }
    }

    @Test
    fun debtAndSavingEditorsShowNoSuggestions() {
        insertTransaction("Shell", "2026-01-05 10:00:00", mFood)
        val debt = insertDebt()
        val saving = insertSaving()
        val debtIntent = newItemIntent()
        debtIntent.putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_DEBT)
        debtIntent.putExtra(NewEditTransactionActivity.DEBT_ID, debt)
        debtIntent.putExtra(NewEditTransactionActivity.DEBT_ACTION, NewEditTransactionActivity.DEBT_PAY)
        val savingIntent = newItemIntent()
        savingIntent.putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_SAVING)
        savingIntent.putExtra(NewEditTransactionActivity.SAVING_ID, saving)
        savingIntent.putExtra(NewEditTransactionActivity.SAVING_ACTION, NewEditTransactionActivity.SAVING_DEPOSIT)
        for (intent in listOf(debtIntent, savingIntent)) {
            ActivityScenario.launch<NewEditTransactionActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    assertFalse(activity.isFinishing)
                    type(activity, "sh")
                    awaitLoad()
                    advance(600L)
                    assertFalse(isListShowing())
                    assertEquals("sh", description(activity).getTextAsString())
                }
            }
        }
    }

    @Test
    fun scrollingTheFormWhileTheListShowsShowsItAgainOutsideTheFieldWithoutASecondAnnouncement() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                shadowOf(activity.getSystemService(AccessibilityManager::class.java)).setEnabled(true)
                awaitLoad()
                showWithTheFieldAtTheTop(activity)
                scrollView(activity).scrollTo(0, 0)
                dispatchScrollChanged(activity)
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(isListShowing())
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                assertEquals(152, field[1])
                val params = popupParams()
                assertTrue("the list at ${params.y}..${params.y + params.height} covers the field at ${field[1]}..${field[1] + description(activity).height}",
                        params.y >= field[1] + description(activity).height || params.y + params.height <= field[1])
                assertEquals(listOf("5 suggestions"), announcements(activity))
            }
        }
    }

    @Test
    fun aScrollEventThatLeavesTheFieldInPlaceDoesNotShowTheListAgain() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                type(activity, "sh")
                assertTrue(isListShowing())
                val width = popupParams().width
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                description(activity).right = description(activity).right - 100
                assertNotEquals(width, description(activity).width)
                dispatchScrollChanged(activity)
                shadowOf(Looper.getMainLooper()).idle()
                val after = IntArray(2)
                description(activity).getLocationInWindow(after)
                assertEquals(field.toList(), after.toList())
                assertTrue(isListShowing())
                assertEquals(width, popupParams().width)
            }
        }
    }

    @Test
    fun closingTheListBeforeAScrollIsHandledKeepsItClosed() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showWithTheFieldAtTheTop(activity)
                scrollView(activity).scrollTo(0, 0)
                dispatchScrollChanged(activity)
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse(isListShowing())
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun releasingTheEditorBeforeAScrollIsHandledKeepsTheListClosed() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showWithTheFieldAtTheTop(activity)
                scrollView(activity).scrollTo(0, 0)
                dispatchScrollChanged(activity)
                suggestionPopup(activity).release()
                assertFalse(isListShowing())
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun closingOrReleasingTheListLeavesNoScrollListenerBehind() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                description(activity).requestFocus()
                val before = scrollListeners(activity)
                type(activity, "sh")
                assertTrue(isListShowing())
                assertNotEquals(before, scrollListeners(activity))
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse(isListShowing())
                assertEquals(before, scrollListeners(activity))
                type(activity, "she")
                assertTrue(isListShowing())
                assertNotEquals(before, scrollListeners(activity))
                suggestionPopup(activity).release()
                assertFalse(isListShowing())
                assertEquals(before, scrollListeners(activity))
            }
        }
    }

    @Test
    fun scrollingTheFieldOutOfSightWhileTheListShowsClosesTheListAndKeepsTheScroll() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showWithTheFieldAtTheTop(activity)
                scrollView(activity).scrollTo(0, 400)
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                assertEquals(-248, field[1])
                dispatchScrollChanged(activity)
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(isListShowing())
                assertEquals(400, scrollView(activity).scrollY)
            }
        }
    }

    @Test
    fun scrollingTheFieldPartlyOutOfSightWhileTheListShowsShowsItAgainOutsideTheField() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showWithTheFieldAtTheTop(activity)
                scrollView(activity).scrollTo(0, 200)
                dispatchScrollChanged(activity)
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(isListShowing())
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                assertEquals(-48, field[1])
                val params = popupParams()
                assertTrue("the list at ${params.y}..${params.y + params.height} covers the field at ${field[1]}..${field[1] + description(activity).height}",
                        params.y >= field[1] + description(activity).height || params.y + params.height <= field[1])
            }
        }
    }

    @Test
    fun aShowThatScrollsTheFormIsFollowedByOneShowAtTheFieldsNewSpot() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                description(activity).requestFocus()
                shadowOf(Looper.getMainLooper()).idle()
                scrollView(activity).scrollTo(0, 400)
                type(activity, "zz")
                assertFalse(isListShowing())
                assertEquals(400, scrollView(activity).scrollY)
                type(activity, "sh")
                assertTrue(isListShowing())
                assertEquals(152, scrollView(activity).scrollY)
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                assertEquals(0, field[1])
                assertEquals(320, popupParams().width)
                description(activity).right = description(activity).right - 100
                assertEquals(220, description(activity).width)
                dispatchScrollChanged(activity)
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(isListShowing())
                assertEquals(220, popupParams().width)
                val params = popupParams()
                assertTrue("the list at ${params.y}..${params.y + params.height} covers the field at ${field[1]}..${field[1] + description(activity).height}",
                        params.y >= field[1] + description(activity).height || params.y + params.height <= field[1])
            }
        }
    }

    @Test
    fun aLineTypedWhileTheListShowsBelowTheFieldMovesTheListOffTheGrownField() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showBelowTheFieldThenTypeALine(activity)
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                assertEquals(152, field[1])
                assertTrue(description(activity).height > 101)
                assertTrue(isListShowing())
                val params = popupParams()
                assertTrue("the list at ${params.y}..${params.y + params.height} covers the field at ${field[1]}..${field[1] + description(activity).height}",
                        params.y >= field[1] + description(activity).height || params.y + params.height <= field[1])
            }
        }
    }

    @Test
    fun theShowThatFollowsAGrownFieldLeavesNothingPendingAndNoFurtherShow() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showBelowTheFieldThenTypeALine(activity)
                assertTrue(isListShowing())
                val shown = WindowManager.LayoutParams()
                shown.copyFrom(popupParams())
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(shown.toString(), popupParams().toString())
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(shown.toString(), popupParams().toString())
                assertTrue(shadowOf(Looper.getMainLooper()).isIdle)
                assertFalse(description(activity).isLayoutRequested)
                assertTrue(isListShowing())
            }
        }
    }

    @Test
    fun aLayoutPassThatMovesAndResizesNothingLeavesTheListAsItWas() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                description(activity).requestFocus()
                shadowOf(Looper.getMainLooper()).idle()
                type(activity, "sh")
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(isListShowing())
                val shown = WindowManager.LayoutParams()
                shown.copyFrom(popupParams())
                val layouts = ArrayList<List<Int>>()
                description(activity).addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                    layouts.add(listOf(left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom))
                }
                description(activity).requestLayout()
                scrollView(activity).requestLayout()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(1, layouts.size)
                assertEquals(layouts[0].subList(0, 4), layouts[0].subList(4, 8))
                assertTrue(isListShowing())
                assertEquals(shown.toString(), popupParams().toString())
                assertTrue(shadowOf(Looper.getMainLooper()).isIdle)
            }
        }
    }

    @Test
    fun aFieldTallerThanTheSpaceAboveAndBelowItShowsNoList() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                placeATallFieldAt(activity, 2)
                type(activity, "sh" + "\n".repeat(40))
                assertFalse(isListShowing())
                val window = popupWindow()
                assertTrue("a list window ${window?.height} px tall", window == null || window.height >= 0)
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun aFieldThatGrowsTallerThanTheSpaceAboveAndBelowItWhileTheListShowsClosesTheList() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                showWithTheFieldAtTheTop(activity)
                assertTrue(isListShowing())
                type(activity, "sh" + "\n".repeat(40))
                shadowOf(Looper.getMainLooper()).idle()
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                assertEquals(0, field[1])
                assertTrue(description(activity).height > 470)
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    fun aFieldWhoseLargerSpaceHoldsTheListsFrameButNotOneRowShowsNoList() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                placeATallFieldAt(activity, 30)
                type(activity, "sh" + "\n".repeat(40))
                assertFalse(isListShowing())
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(isListShowing())
            }
        }
    }

    @Test
    @Config(qualifiers = "ldpi")
    fun atLowDensityTheListTouchesTheFieldAndAKeystrokeNearTheTopKeepsTheScroll() {
        insertFiveShells()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(0.75f, activity.resources.displayMetrics.density)
                awaitLoad()
                description(activity).requestFocus()
                shadowOf(Looper.getMainLooper()).idle()
                type(activity, "sh")
                assertTrue(isListShowing())
                val field = IntArray(2)
                description(activity).getLocationInWindow(field)
                val params = popupParams()
                assertTrue(params.y >= field[1])
                assertEquals(field[1] + description(activity).height, params.y)
                type(activity, "zz")
                assertFalse(isListShowing())
                val screen = IntArray(2)
                description(activity).getLocationOnScreen(screen)
                val frame = Rect()
                description(activity).getWindowVisibleDisplayFrame(frame)
                val frameTop = frame.top + field[1] - screen[1]
                scrollView(activity).scrollBy(0, field[1] + description(activity).height - (frameTop + 3))
                shadowOf(Looper.getMainLooper()).idle()
                description(activity).getLocationInWindow(field)
                assertEquals(frameTop + 3, field[1] + description(activity).height)
                val scrollY = scrollView(activity).scrollY
                type(activity, "sh")
                assertTrue(isListShowing())
                assertEquals(scrollY, scrollView(activity).scrollY)
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(scrollY, scrollView(activity).scrollY)
                assertEquals(frameTop + 3, popupParams().y)
            }
        }
    }

    @Test
    fun closingOrReleasingTheListLeavesNoLayoutListenerOnTheField() {
        insertTransaction("Shell Station", "2026-01-04 10:00:00", mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                awaitLoad()
                description(activity).requestFocus()
                val before = layoutListeners(activity)
                type(activity, "sh")
                assertTrue(isListShowing())
                assertNotEquals(before, layoutListeners(activity))
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse(isListShowing())
                assertEquals(before, layoutListeners(activity))
                type(activity, "she")
                assertTrue(isListShowing())
                assertNotEquals(before, layoutListeners(activity))
                suggestionPopup(activity).release()
                assertFalse(isListShowing())
                assertEquals(before, layoutListeners(activity))
            }
        }
    }

    private fun showBelowTheFieldThenTypeALine(activity: NewEditTransactionActivity) {
        description(activity).requestFocus()
        shadowOf(Looper.getMainLooper()).idle()
        type(activity, "sh")
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(5, shownRows().size)
        val field = IntArray(2)
        description(activity).getLocationInWindow(field)
        assertEquals(152, field[1])
        assertEquals(101, description(activity).height)
        assertTrue(popupParams().y >= 152 + 101)
        type(activity, "sh\n")
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun placeATallFieldAt(activity: NewEditTransactionActivity, y: Int) {
        description(activity).requestFocus()
        shadowOf(Looper.getMainLooper()).idle()
        type(activity, "zz" + "\n".repeat(40))
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(isListShowing())
        assertTrue(description(activity).height > 470)
        scrollView(activity).scrollTo(0, 152 - y)
        shadowOf(Looper.getMainLooper()).idle()
        val field = IntArray(2)
        description(activity).getLocationInWindow(field)
        assertEquals(y, field[1])
    }

    private fun layoutListeners(activity: NewEditTransactionActivity): List<Any?> {
        val info = View::class.java.getDeclaredField("mListenerInfo")
        info.isAccessible = true
        val listenerInfo = info.get(description(activity)) ?: return emptyList()
        val listeners = listenerInfo.javaClass.getDeclaredField("mOnLayoutChangeListeners")
        listeners.isAccessible = true
        return ArrayList(listeners.get(listenerInfo) as List<*>? ?: emptyList<Any?>())
    }

    private fun insertFiveShells() {
        insertTransaction("Shell", "2026-01-01 10:00:00", mFood)
        insertTransaction("Shell A", "2026-01-02 10:00:00", mFood)
        insertTransaction("Shell B", "2026-01-03 10:00:00", mFood)
        insertTransaction("Shell C", "2026-01-04 10:00:00", mFood)
        insertTransaction("Shell D", "2026-01-05 10:00:00", mFood)
    }

    private fun showWithTheFieldAtTheTop(activity: NewEditTransactionActivity) {
        scrollView(activity).scrollTo(0, 250)
        type(activity, "sh")
        assertEquals(5, shownRows().size)
        val field = IntArray(2)
        description(activity).getLocationInWindow(field)
        assertEquals(0, field[1])
    }

    private fun scrollView(activity: NewEditTransactionActivity): ScrollView {
        return activity.findViewById(R.id.primary_panel_scroll_view)
    }

    private fun dispatchScrollChanged(activity: NewEditTransactionActivity) {
        val dispatch = ViewTreeObserver::class.java.getDeclaredMethod("dispatchOnScrollChanged")
        dispatch.isAccessible = true
        dispatch.invoke(description(activity).viewTreeObserver)
    }

    private fun scrollListeners(activity: NewEditTransactionActivity): List<Any?> {
        val listeners = ViewTreeObserver::class.java.getDeclaredField("mOnScrollChangedListeners")
        listeners.isAccessible = true
        val array = listeners.get(description(activity).viewTreeObserver) ?: return emptyList()
        val data = array.javaClass.getDeclaredField("mData")
        data.isAccessible = true
        return ArrayList(data.get(array) as List<*>)
    }

    private fun suggestionPopup(activity: NewEditTransactionActivity): DescriptionSuggestionPopup {
        val field = NewEditTransactionActivity::class.java.getDeclaredField("mDescriptionSuggestionPopup")
        field.isAccessible = true
        return field.get(activity) as DescriptionSuggestionPopup
    }

    private fun popupParams(): WindowManager.LayoutParams {
        return popupList().rootView.layoutParams as WindowManager.LayoutParams
    }

    private fun type(activity: NewEditTransactionActivity, text: String) {
        val description = description(activity)
        description.requestFocus()
        description.setText(text)
    }

    private fun description(activity: NewEditTransactionActivity): MaterialEditText {
        return activity.findViewById(R.id.description_edit_text)
    }

    private fun advance(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
    }

    private fun descriptionExecutor(): Executor {
        val field = DescriptionSuggestionPopup::class.java.getDeclaredField("sDescriptionExecutor")
        field.isAccessible = true
        return field.get(null) as Executor
    }

    private fun awaitLoad() {
        val reached = CountDownLatch(1)
        descriptionExecutor().execute { reached.countDown() }
        assertTrue("the description load did not finish within 5 seconds", reached.await(5, TimeUnit.SECONDS))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun popupWindow(): PopupWindow? {
        return shadowOf(ApplicationProvider.getApplicationContext<Application>()).latestPopupWindow
    }

    private fun isListShowing(): Boolean {
        return popupWindow()?.isShowing == true
    }

    private fun popupList(): ListView {
        val window = popupWindow()
        assertNotNull(window)
        return window?.contentView as ListView
    }

    private fun shownRows(): List<String> {
        assertTrue(isListShowing())
        val adapter = popupList().adapter
        return (0 until adapter.count).map { adapter.getItem(it) as String }
    }

    private fun pick(position: Int) {
        val list = popupList()
        list.performItemClick(list.getChildAt(position), position, list.adapter.getItemId(position))
    }

    private fun announcements(activity: NewEditTransactionActivity): List<String> {
        return shadowOf(activity.getSystemService(AccessibilityManager::class.java)).sentAccessibilityEvents
                .filter { it.eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT }
                .map { it.text.joinToString("") }
    }

    private fun assertCategory(activity: NewEditTransactionActivity, id: Long, name: String) {
        assertEquals(id, categoryPicker(activity).getCurrentCategory()?.getId())
        assertEquals(name, activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
    }

    private fun assertNoCategory(activity: NewEditTransactionActivity) {
        assertNull(categoryPicker(activity).getCurrentCategory())
        assertEquals("", activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
    }

    private fun categoryPicker(activity: NewEditTransactionActivity): CategoryPicker {
        return activity.supportFragmentManager.findFragmentByTag(CATEGORY_PICKER) as CategoryPicker
    }

    private fun newItemIntent(): Intent {
        val intent = Intent(mContext, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }

    private fun editIntent(transaction: Long): Intent {
        val intent = Intent(mContext, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, transaction)
        return intent
    }

    private fun insertWallet(name: String, currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.getValue())
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun insertRule(pattern: String, category: Long) {
        val values = ContentValues()
        values.put(Contract.CategoryRule.PATTERN, pattern)
        values.put(Contract.CategoryRule.CATEGORY_ID, category)
        mResolver.insert(DataContentProvider.CONTENT_CATEGORY_RULES, values)
    }

    private fun insertDebt(): Long {
        val person = ContentValues()
        person.put(Contract.Person.NAME, "Ann")
        person.put(Contract.Person.ICON, ICON)
        val ann = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_PEOPLE, person)!!)
        val values = ContentValues()
        values.put(Contract.Debt.TYPE, Contract.DebtType.DEBT.getValue())
        values.put(Contract.Debt.ICON, ICON)
        values.put(Contract.Debt.DESCRIPTION, "Loan")
        values.put(Contract.Debt.DATE, "2026-01-01")
        values.put(Contract.Debt.WALLET_ID, mWallet)
        values.put(Contract.Debt.MONEY, 1000L)
        values.put(Contract.Debt.ARCHIVED, false)
        values.put(Contract.Debt.PEOPLE_IDS, "<$ann>")
        values.put(Contract.Debt.INSERT_MASTER_TRANSACTION, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_DEBTS, values)!!)
    }

    private fun insertSaving(): Long {
        val values = ContentValues()
        values.put(Contract.Saving.DESCRIPTION, "Holiday")
        values.put(Contract.Saving.ICON, ICON)
        values.put(Contract.Saving.START_MONEY, 0L)
        values.put(Contract.Saving.END_MONEY, 100000L)
        values.put(Contract.Saving.WALLET_ID, mWallet)
        values.put(Contract.Saving.COMPLETE, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_SAVINGS, values)!!)
    }

    private fun insertTransaction(description: String, date: String, category: Long): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, 1000L)
        values.put(Contract.Transaction.DATE, date)
        values.put(Contract.Transaction.DESCRIPTION, description)
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.Transaction.TYPE, Contract.TransactionType.STANDARD)
        values.put(Contract.Transaction.WALLET_ID, mWallet)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }
}
