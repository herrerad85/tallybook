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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.loader.app.LoaderManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.SearchFilter
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

import java.math.BigDecimal
import java.time.Duration
import java.util.Arrays
import java.util.Calendar
import java.util.Collections
import java.util.Locale
import java.util.Objects
import java.util.TimeZone
import java.util.function.BooleanSupplier

/**
 * The rail, the editor panel and the ways it closes, driven through the real activity.
 */
@RunWith(RobolectricTestRunner::class)
class SearchScreenTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    @Test
    fun theRailHoldsTheMatchToggleThenTheCategoryChip() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Status", "Wallet", "Amount", "Date"), railTexts(activity))
                assertFalse(activity.findViewById<View>(R.id.search_rail_scroll_view).isSaveEnabled)
            }
        }
    }

    @Test
    fun theMatchToggleFlipsBetweenAllAndAny() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val toggle = activity.findViewById<ChipGroup>(R.id.search_rail_chip_group).getChildAt(0) as Chip
                toggle.performClick()
                assertEquals(SearchFilter.Match.ANY, search(activity).getFilter()!!.getMatch())
                assertEquals("Any", toggle.text.toString())
                toggle.performClick()
                assertEquals(SearchFilter.Match.ALL, search(activity).getFilter()!!.getMatch())
                assertEquals("All", toggle.text.toString())
            }
        }
    }

    @Test
    fun theTextChipOpensTheEditorAndATapOnItClosesIt() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rail = activity.findViewById<ChipGroup>(R.id.search_rail_chip_group)
                val panel = activity.findViewById<View>(R.id.search_editor_panel)
                assertEquals(View.GONE, panel.visibility)
                assertFalse(rail.isClickable)
                textChip(activity).performClick()
                assertEquals(View.VISIBLE, panel.visibility)
                assertTrue(editor(activity) is TextSearchEditorFragment)
                assertTrue(rail.isClickable)
                assertFalse(rail.isFocusable)
                assertEquals("Close editor", rail.contentDescription.toString())
                textChip(activity).performClick()
                assertEquals(View.GONE, panel.visibility)
                assertNull(editor(activity))
                assertFalse(rail.isClickable)
                assertNull(rail.contentDescription)
            }
        }
    }

    @Test
    fun typingSetsTheFilterAndTheChipShowsTheText() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                val field = activity.findViewById<EditText>(R.id.search_text_edit_text)
                assertTrue(field.hasFocus())
                field.setText("  coffee ")
                assertEquals("coffee", search(activity).getFilter()!!.getText())
                assertEquals("\u201Ccoffee\u201D", textChip(activity).text.toString())
            }
        }
    }

    @Test
    fun typingNarrowsTheResultStripAndTheList() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        insertExpenses("Morning coffee", "Rent")
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "2 results")
                assertEquals("list rows", 2, listItemCount(activity))
                textChip(activity).performClick()
                activity.findViewById<EditText>(R.id.search_text_edit_text).setText("coffee")
                awaitSummary(activity, "1 result")
                assertEquals("list rows", 1, listItemCount(activity))
            }
        }
    }

    @Test
    fun clearUnsetsTheTextAndCloses() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                activity.findViewById<EditText>(R.id.search_text_edit_text).setText("coffee")
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertNull(search(activity).getFilter()!!.getText())
                assertNull(editor(activity))
                assertEquals("Text", textChip(activity).text.toString())
            }
        }
    }

    @Test
    fun reopeningTheTextEditorShowsTheText() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                activity.findViewById<EditText>(R.id.search_text_edit_text).setText("coffee")
                textChip(activity).performClick()
                textChip(activity).performClick()
                assertEquals("coffee", activity.findViewById<EditText>(R.id.search_text_edit_text).text.toString())
            }
        }
    }

    @Test
    fun backClosesTheEditorBeforeLeaving() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                activity.onBackPressed()
                assertNull(editor(activity))
                assertFalse(activity.isFinishing)
                activity.onBackPressed()
                assertTrue(activity.isFinishing)
            }
        }
    }

    @Test
    fun aTapOnTheRailBackgroundClosesTheEditor() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                activity.findViewById<View>(R.id.search_rail_chip_group).performClick()
                assertNull(editor(activity))
            }
        }
    }

    @Test
    fun aTapOutsideClosesOnTheUpAndReachesNothingUnderIt() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                val strip = activity.findViewById<View>(R.id.search_summary_text_view)
                val at = centerOf(strip)
                val reached = BooleanArray(1)
                strip.setOnTouchListener { v, event ->
                    reached[0] = true
                    true
                }
                assertTrue(activity.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, at)))
                assertTrue(editor(activity) != null)
                assertTrue(activity.dispatchTouchEvent(event(MotionEvent.ACTION_UP, at)))
                assertNull(editor(activity))
                assertFalse(reached[0])
            }
        }
    }

    @Test
    fun aTouchOnTheMatchToggleFlipsItAndLeavesTheEditorOpen() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> textChip(activity).performClick() }
            scenario.onActivity { activity ->
                val at = centerOf(activity.findViewById<ChipGroup>(R.id.search_rail_chip_group).getChildAt(0))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, at))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_UP, at))
                // the chip posts its click
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(editor(activity) != null)
                assertEquals(SearchFilter.Match.ANY, search(activity).getFilter()!!.getMatch())
            }
        }
    }

    @Test
    fun aCancelledGestureOutsideLeavesTheEditorOpen() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                val at = centerOf(activity.findViewById(R.id.search_summary_text_view))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, at))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_CANCEL, at))
                assertTrue(editor(activity) != null)
            }
        }
    }

    @Test
    fun aTapInsideThePanelDoesNotClose() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> textChip(activity).performClick() }
            scenario.onActivity { activity ->
                val panel = activity.findViewById<View>(R.id.search_editor_panel)
                val at = centerOf(panel)
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, at))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_UP, at))
                assertTrue(editor(activity) != null)
                assertTrue(panel.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, intArrayOf(1, 1))))
            }
        }
    }

    @Test
    fun anOpenEditorAndItsTextSurviveARecreate() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                textChip(activity).performClick()
                activity.findViewById<EditText>(R.id.search_text_edit_text).setText("coffee")
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is TextSearchEditorFragment)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.search_editor_panel).visibility)
                assertTrue(activity.findViewById<View>(R.id.search_rail_chip_group).isClickable)
                assertEquals("coffee", search(activity).getFilter()!!.getText())
                assertEquals("coffee", activity.findViewById<EditText>(R.id.search_text_edit_text).text.toString())
                assertEquals(8, activity.findViewById<ChipGroup>(R.id.search_rail_chip_group).childCount)
            }
        }
    }

    @Test
    fun aResultOverTheEditorBlocksItsFocusAndHidesItFromBackAndTaps() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> textChip(activity).performClick() }
            scenario.onActivity { activity ->
                val search = search(activity)
                val before = primaryPanel(activity).descendantFocusability
                val at = centerOf(activity.findViewById(R.id.search_summary_text_view))
                search.showSecondaryPanel()
                assertEquals(ViewGroup.FOCUS_BLOCK_DESCENDANTS, primaryPanel(activity).descendantFocusability)
                assertFalse(search.isEditorShown())
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, at))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_UP, at))
                activity.onBackPressed()
                assertTrue(editor(activity) != null)
                assertEquals(View.VISIBLE, primaryPanel(activity).visibility)
                assertEquals(before, primaryPanel(activity).descendantFocusability)
                assertTrue(search.isEditorShown())
            }
        }
    }

    @Test
    fun hidingTheResultPanelWithNoShowLeavesTheFocusAlone() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val search = search(activity)
                primaryPanel(activity).descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                search.hideSecondaryPanel()
                assertEquals(ViewGroup.FOCUS_AFTER_DESCENDANTS, primaryPanel(activity).descendantFocusability)
            }
        }
    }

    @Test
    @Config(qualifiers = "port")
    fun portraitKeepsTheKeyboardRestoreAndResizes() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.amountShowsKeyboardOnOpen())
                assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED,
                        activity.window.attributes.softInputMode)
            }
        }
    }

    @Test
    @Config(qualifiers = "land")
    fun landscapeHidesTheRestoredKeyboardAndResizes() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.amountShowsKeyboardOnOpen())
                assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN,
                        activity.window.attributes.softInputMode)
            }
        }
    }

    @Test
    fun theStatusEditorSetsTheStatusAtOnceAndClearUnsetsItAndCloses() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        fixture.transaction(euro, null, true)
        fixture.transaction(euro, null, false)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "2 results")
                val status = chip(activity, "Status")
                status.performClick()
                assertTrue(editor(activity) is StatusSearchEditorFragment)
                activity.findViewById<View>(R.id.search_status_unconfirmed_radio_button).performClick()
                assertEquals(SearchFilter.Status.UNCONFIRMED, search(activity).getFilter()!!.getStatus())
                assertEquals("Unconfirmed", status.text.toString())
                assertEquals("Status, Unconfirmed", status.contentDescription.toString())
                awaitSummary(activity, "1 result")
                activity.findViewById<View>(R.id.search_status_confirmed_radio_button).performClick()
                assertEquals(SearchFilter.Status.CONFIRMED, search(activity).getFilter()!!.getStatus())
                assertEquals("Confirmed", status.text.toString())
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertNull(search(activity).getFilter()!!.getStatus())
                assertNull(editor(activity))
                assertEquals("Status", status.text.toString())
                awaitSummary(activity, "2 results")
            }
        }
    }

    @Test
    fun thePeopleEditorTicksPeopleInListOrderAndClearUnsetsItAndCloses() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val savings = fixture.wallet("Savings", false)
        val bob = fixture.person("Bob")
        val alice = fixture.person("Alice")
        fixture.transaction(euro, "<" + alice + ">", true)
        fixture.transaction(euro, null, true)
        fixture.transfer(euro, savings, 0L, "<" + bob + ">")
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "4 results")
                awaitRail(activity)
                val people = chip(activity, "People")
                people.performClick()
                assertTrue(editor(activity) is PeopleSearchEditorFragment)
                await("the people rows") { listRows(activity).childCount == 2 }
                assertEquals("1", rowCount(row(activity, "Alice")))
                // both sides of the transfer
                assertEquals("2", rowCount(row(activity, "Bob")))
                row(activity, "Bob").performClick()
                assertEquals(Collections.singleton(bob), search(activity).getFilter()!!.getPeopleIds())
                awaitSummary(activity, "2 results")
                row(activity, "Alice").performClick()
                assertEquals("Alice, Bob", people.text.toString())
                assertEquals("People, Alice, Bob", people.contentDescription.toString())
                awaitSummary(activity, "3 results")
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertTrue(search(activity).getFilter()!!.getPeopleIds().isEmpty())
                assertNull(editor(activity))
                assertEquals("People", people.text.toString())
            }
        }
    }

    @Test
    fun aPersonOnNothingIsLeftOutOfThePeopleListUnlessTicked() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val alice = fixture.person("Alice")
        val carol = fixture.person("Carol")
        fixture.transaction(euro, "<" + alice + ">", true)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val people = chip(activity, "People")
                people.performClick()
                await("the people rows") { listRows(activity).childCount > 0 }
                assertEquals(Collections.singletonList("Alice"), rowNames(activity))
                activity.onBackPressed()
                search(activity).getFilter()!!.setPeopleIds(Collections.singleton(carol))
                search(activity).onFilterChanged()
                people.performClick()
                await("the people rows") { listRows(activity).childCount > 0 }
                assertEquals(Arrays.asList("Alice", "Carol"), rowNames(activity))
                assertEquals("0", rowCount(row(activity, "Carol")))
                assertTrue(row(activity, "Carol").findViewById<CompoundButton>(R.id.search_row_check_box).isChecked)
            }
        }
    }

    @Test
    fun theWalletEditorTicksWalletsAndTransfersOnlyAndClearUnsetsItAndCloses() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val attic = fixture.wallet("Attic", true)
        val euro = fixture.wallet("Euro", false)
        val cash = fixture.wallet("Cash", false)
        fixture.transaction(euro, null, true)
        fixture.transaction(cash, null, true)
        fixture.transfer(euro, attic, 0L, null)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "4 results")
                awaitRail(activity)
                val wallet = chip(activity, "Wallet")
                wallet.performClick()
                assertTrue(editor(activity) is WalletSearchEditorFragment)
                await("the wallet rows") { listRows(activity).childCount == 3 }
                assertEquals(Arrays.asList("Cash", "Euro", "Attic"), rowNames(activity))
                assertTrue(row(activity, "Attic").findViewById<View>(R.id.search_row_name_text_view).alpha < 1f)
                assertEquals("Attic (archived)", row(activity, "Attic").contentDescription.toString())
                assertNull(row(activity, "Euro").contentDescription)
                assertEquals(1f, row(activity, "Euro").findViewById<View>(R.id.search_row_name_text_view).alpha, 0f)
                val transfersOnly = activity.findViewById<CompoundButton>(R.id.search_transfers_only_switch)
                assertEquals(View.VISIBLE, transfersOnly.visibility)
                transfersOnly.performClick()
                assertTrue(search(activity).getFilter()!!.isTransfersOnly())
                assertEquals("Transfers", wallet.text.toString())
                // each side of the one transfer
                awaitSummary(activity, "2 results")
                row(activity, "Euro").performClick()
                assertEquals(Collections.singleton(euro), search(activity).getFilter()!!.getWalletIds())
                assertEquals("Euro (transfers)", wallet.text.toString())
                awaitSummary(activity, "1 result")
                transfersOnly.performClick()
                assertEquals("Euro", wallet.text.toString())
                assertEquals("Wallet, Euro", wallet.contentDescription.toString())
                awaitSummary(activity, "2 results")
                row(activity, "Cash").performClick()
                assertEquals("Cash, Euro", wallet.text.toString())
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertTrue(search(activity).getFilter()!!.getWalletIds().isEmpty())
                assertFalse(search(activity).getFilter()!!.isTransfersOnly())
                assertNull(editor(activity))
                assertEquals("Wallet", wallet.text.toString())
            }
        }
    }

    // from API 26 a clickable view is focusable anyway
    @Test
    @Config(sdk = [24])
    fun editorRowsTakeKeyboardFocusOnApi24() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val cash = fixture.wallet("Cash", false)
        fixture.transaction(euro, null, true)
        fixture.transaction(cash, null, true)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                chip(activity, "Wallet").performClick()
                await("the wallet rows") { listRows(activity).childCount == 2 }
                assertTrue(row(activity, "Euro").isFocusable)
                assertTrue(row(activity, "Cash").isFocusable)
            }
        }
    }

    @Test
    fun aCloseByBackMovesTheSetChipsToTheFront() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity)
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Confirmed", "Wallet", "Amount", "Date"), railTexts(activity))
                activity.onBackPressed()
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun aCloseByATapOutsideMovesTheSetChipsToTheFront() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity)
                val at = centerOf(activity.findViewById(R.id.search_summary_text_view))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, at))
                activity.dispatchTouchEvent(event(MotionEvent.ACTION_UP, at))
                assertNull(editor(activity))
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun aCloseByClearMovesTheSetChipsToTheFront() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity)
                chip(activity, "Text").performClick()
                activity.findViewById<EditText>(R.id.search_text_edit_text).setText("coffee")
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun aCloseByTheOpenChipLeavesTheOrderUntilTheNextCloseByAnotherRoute() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val status = setStatusConfirmed(activity)
                status.performClick()
                assertNull(editor(activity))
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Confirmed", "Wallet", "Amount", "Date"), railTexts(activity))
                chip(activity, "Wallet").performClick()
                activity.onBackPressed()
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun aCloseByTheRailBackgroundLeavesTheOrderUntilTheNextCloseByAnotherRoute() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity)
                activity.findViewById<View>(R.id.search_rail_chip_group).performClick()
                assertNull(editor(activity))
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Confirmed", "Wallet", "Amount", "Date"), railTexts(activity))
                chip(activity, "Text").performClick()
                activity.onBackPressed()
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun switchingEditorsByAChipTapMovesNoChip() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity)
                chip(activity, "Wallet").performClick()
                assertTrue(editor(activity) is WalletSearchEditorFragment)
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Confirmed", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun aRecreateWithATypeSetAndNoEditorOpenPutsTheSetChipFirst() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity).performClick()
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Confirmed", "Wallet", "Amount", "Date"), railTexts(activity))
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertNull(editor(activity))
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    fun aRecreateWithTypesSetAndAnEditorOpenPutsTheSetChipsFirst() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                setStatusConfirmed(activity)
                chip(activity, "Wallet").performClick()
                activity.findViewById<View>(R.id.search_transfers_only_switch).performClick()
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Confirmed", "Transfers", "Amount", "Date"), railTexts(activity))
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is WalletSearchEditorFragment)
                assertEquals(Arrays.asList("All", "Confirmed", "Transfers", "Category", "Text", "People", "Amount", "Date"), railTexts(activity))
            }
        }
    }

    @Test
    @Config(qualifiers = "w180dp")
    fun aRecreateWithAnEditorOpenBringsItsChipIntoView() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        fixtureThatHidesNothing()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                chip(activity, "Wallet").performClick()
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                val scrollView = activity.findViewById<HorizontalScrollView>(R.id.search_rail_scroll_view)
                val wallet = chip(activity, "Wallet")
                assertTrue("the rail is wider than the screen", scrollView.getChildAt(0).width > scrollView.width)
                assertTrue(scrollView.scrollX > 0)
                assertTrue(wallet.right <= scrollView.scrollX + scrollView.width)
            }
        }
    }

    @Test
    @Config(qualifiers = "w180dp")
    fun tappingAChipPartOffTheEdgeBringsItIntoView() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        fixtureThatHidesNothing()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<HorizontalScrollView>(R.id.search_rail_scroll_view)
                val wallet = chip(activity, "Wallet")
                // the chip's middle on the right edge
                scrollView.scrollTo((wallet.left + wallet.right) / 2 - scrollView.width, 0)
                assertTrue("wallet starts in view", wallet.left < scrollView.scrollX + scrollView.width)
                assertTrue("wallet ends off the edge", wallet.right > scrollView.scrollX + scrollView.width)
                wallet.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(editor(activity) is WalletSearchEditorFragment)
                assertTrue("wallet right " + wallet.right + ", view ends at " + (scrollView.scrollX + scrollView.width),
                        wallet.right <= scrollView.scrollX + scrollView.width)
            }
        }
    }

    @Test
    @Config(qualifiers = "w180dp")
    fun namesThatLandAfterARecreateLeaveTheOpenChipInView() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val fixture = Fixture()
        val people = Arrays.asList(fixture.person("Alexandria Montgomery"),
                fixture.person("Bartholomew Fitzgerald"), fixture.person("Cornelius Vanderbilt"))
        TestDatabases.hold(context)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { activity ->
                    search(activity).getFilter()!!.setPeopleIds(java.util.TreeSet(people))
                    search(activity).onFilterChanged()
                    chip(activity, "Wallet").performClick()
                }
                scenario.recreate()
                scenario.onActivity { activity ->
                    // the rail is laid out before the names land
                    assertNull(search(activity).getRailResult())
                    assertTrue(activity.findViewById<View>(R.id.search_rail_scroll_view).width > 0)
                }
            } finally {
                scenario.onActivity { activity -> TestDatabases.release(context) }
            }
            scenario.onActivity { activity ->
                awaitRail(activity)
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<HorizontalScrollView>(R.id.search_rail_scroll_view)
                val wallet = chip(activity, "Wallet")
                assertTrue(railTexts(activity)[1].startsWith("Alexandria Montgomery"))
                assertTrue("wallet right " + wallet.right + ", view ends at " + (scrollView.scrollX + scrollView.width),
                        wallet.right <= scrollView.scrollX + scrollView.width)
            }
        }
    }

    @Test
    fun aRecreateWithNoEditorOpenLeavesTheRailAtItsStart() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { activity -> assertEquals(0, activity.findViewById<View>(R.id.search_rail_scroll_view).scrollX) }
        }
    }

    @Test
    fun everyTypeShowsUntilTheRailLoadLandsThenTheRuledOutOnesHide() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        fixtureWithNothingToPick()
        TestDatabases.hold(context)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                try {
                    assertNull(search(activity).getRailResult())
                    assertEquals(Arrays.asList(true, true, true, true), visibleTypes(activity))
                } finally {
                    TestDatabases.release(context)
                }
                awaitRail(activity)
                // Text, People, Status, Wallet
                assertEquals(Arrays.asList(true, false, false, false), visibleTypes(activity))
            }
        }
    }

    @Test
    fun aSetTypeIsNeverHidden() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        fixtureWithNothingToPick()
        TestDatabases.hold(context)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                try {
                    setStatusConfirmed(activity)
                    activity.onBackPressed()
                } finally {
                    TestDatabases.release(context)
                }
                awaitRail(activity)
                assertEquals(Arrays.asList("All", "Confirmed", "Category", "Text", "People", "Wallet", "Amount", "Date"), railTexts(activity))
                assertEquals(View.VISIBLE, chip(activity, "Confirmed").visibility)
                assertEquals(View.GONE, chip(activity, "People").visibility)
                assertEquals(View.GONE, chip(activity, "Wallet").visibility)
            }
        }
    }

    @Test
    fun aLoadThatLandsWithAnEditorOpenHidesNothingUntilTheClose() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        fixtureWithNothingToPick()
        TestDatabases.hold(context)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                try {
                    chip(activity, "Wallet").performClick()
                } finally {
                    TestDatabases.release(context)
                }
                awaitRail(activity)
                assertEquals(Arrays.asList(true, true, true, true), visibleTypes(activity))
                activity.onBackPressed()
                assertEquals(Arrays.asList(true, false, false, false), visibleTypes(activity))
            }
        }
    }

    @Test
    fun aRecreateWithAnEditorOpenHidesTheRuledOutTypesButTheOpenOne() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        fixtureWithNothingToPick()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                chip(activity, "Wallet").performClick()
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is WalletSearchEditorFragment)
                assertEquals(Arrays.asList(true, false, false, true), visibleTypes(activity))
            }
        }
    }

    @Test
    fun theChipOfAnOpenEditorStaysShownThroughAReload() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val fixture = fixtureWithNothingToPick()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                val wallet = chip(activity, "Wallet")
                assertEquals(View.GONE, wallet.visibility)
                // a chip hidden under a finger still gets the click on the lift
                wallet.performClick()
                assertEquals(View.VISIBLE, wallet.visibility)
                val first = search(activity).getRailResult()
                fixture.transaction(fixture.mWallet, null, true)
                await("the rail reload") { search(activity).getRailResult() !== first }
                assertEquals(View.VISIBLE, wallet.visibility)
                assertEquals(View.GONE, chip(activity, "People").visibility)
            }
        }
    }

    @Test
    fun aPersonOnATransferKeepsPeopleShownAndASecondWalletKeepsWalletShown() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val savings = fixture.wallet("Savings", false)
        val alice = fixture.person("Alice")
        fixture.transfer(euro, savings, 0L, "<" + alice + ">")
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                // Text, People, Status, Wallet
                assertEquals(Arrays.asList(true, true, false, true), visibleTypes(activity))
            }
        }
    }

    @Test
    fun anUnconfirmedRowKeepsStatusShown() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        fixture.transaction(euro, null, false)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                assertEquals(Arrays.asList(true, false, true, false), visibleTypes(activity))
            }
        }
    }

    @Test
    fun theCategoryChipShowsWhenEveryOtherRuleHides() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        fixtureWithNothingToPick()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                assertEquals(Arrays.asList(true, false, false, false), visibleTypes(activity))
                assertEquals(View.VISIBLE, chip(activity, "Category").visibility)
            }
        }
    }

    @Test
    fun theCategoryEditorTicksAParentWithEveryChildAndClearUnsetsItAndCloses() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val ids = categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "8 results")
                val category = openCategoryEditor(activity)
                assertTrue(editor(activity) is CategorySearchEditorFragment)
                assertEquals("Expenses", tabs(activity).getTabAt(0)!!.text.toString())
                assertEquals("Incomes", tabs(activity).getTabAt(1)!!.text.toString())
                assertEquals(0, tabs(activity).selectedTabPosition)
                assertEquals(withSystem("Food", "Misc"), rowNames(activity))
                // its own row and its children's three
                assertEquals("4", rowCount(row(activity, "Food")))
                assertEquals("1", rowCount(row(activity, "Misc")))
                assertEquals("0", rowCount(row(activity, "Debt")))
                row(activity, "Food").performClick()
                assertEquals(idsOf(ids, "Food", "Groceries", "Dining"), search(activity).getFilter()!!.getCategoryIds())
                assertEquals("Food", category.text.toString())
                assertEquals("Category, Food", category.contentDescription.toString())
                awaitSummary(activity, "4 results")
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertTrue(search(activity).getFilter()!!.getCategoryIds().isEmpty())
                assertNull(editor(activity))
                assertEquals("Category", category.text.toString())
                awaitSummary(activity, "8 results")
            }
        }
    }

    @Test
    fun untickingOneChildLeavesTheParentDashedAndTappingTheDashTicksTheRest() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val ids = categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val category = openCategoryEditor(activity)
                row(activity, "Food").performClick()
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Food"))
                expand(activity, "Food")
                assertEquals(Arrays.asList("Food", "Dining", "Groceries", "Misc"), rowNames(activity).subList(0, 4))
                assertEquals("1", rowCount(row(activity, "Dining")))
                assertEquals("2", rowCount(row(activity, "Groceries")))
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Groceries"))
                row(activity, "Groceries").performClick()
                assertEquals(idsOf(ids, "Food", "Dining"), search(activity).getFilter()!!.getCategoryIds())
                assertEquals(MaterialCheckBox.STATE_INDETERMINATE, checkedState(activity, "Food"))
                assertDashDrawn(activity, "Food")
                assertEquals("Partly checked", AccessibilityNodeInfoCompat.wrap(row(activity, "Food")
                        .createAccessibilityNodeInfo()).stateDescription.toString())
                assertEquals(MaterialCheckBox.STATE_UNCHECKED, checkedState(activity, "Groceries"))
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Dining"))
                assertEquals("Food, Dining", category.text.toString())
                awaitSummary(activity, "2 results")
                row(activity, "Food").performClick()
                assertEquals(idsOf(ids, "Food", "Groceries", "Dining"), search(activity).getFilter()!!.getCategoryIds())
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Food"))
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Groceries"))
                assertEquals("Food", category.text.toString())
                row(activity, "Food").performClick()
                assertTrue(search(activity).getFilter()!!.getCategoryIds().isEmpty())
                assertEquals(MaterialCheckBox.STATE_UNCHECKED, checkedState(activity, "Food"))
                assertEquals(MaterialCheckBox.STATE_UNCHECKED, checkedState(activity, "Dining"))
                assertEquals("Category", category.text.toString())
            }
        }
    }

    @Test
    @Config(sdk = [24])
    fun aPartlyTickedParentDrawsTheDashOnApi24() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                openCategoryEditor(activity)
                row(activity, "Food").performClick()
                expand(activity, "Food")
                row(activity, "Groceries").performClick()
                assertEquals(MaterialCheckBox.STATE_INDETERMINATE, checkedState(activity, "Food"))
                assertDashDrawn(activity, "Food")
            }
        }
    }

    @Test
    fun theSystemGroupSitsUnderBothTabsWithOneTickAndFindsBothSidesOfATransfer() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val category = openCategoryEditor(activity)
                assertEquals(Collections.singletonList("System"), headings(activity))
                row(activity, "Transfer").performClick()
                assertEquals(1, search(activity).getFilter()!!.getCategoryIds().size)
                awaitSummary(activity, "2 results")
                tabs(activity).getTabAt(1)!!.select()
                assertEquals(withSystem("Salary"), rowNames(activity))
                assertEquals(Collections.singletonList("System"), headings(activity))
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Transfer"))
                assertEquals("Transfer", category.text.toString())
            }
        }
    }

    @Test
    fun theCategoryChipNamesTheTicksInEditorOrderWithTheFirstOnesIcon() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val category = openCategoryEditor(activity)
                assertNotNull("the unset symbol takes the chip's tint", category.chipIconTint)
                expand(activity, "Food")
                row(activity, "Transfer").performClick()
                tabs(activity).getTabAt(1)!!.select()
                row(activity, "Salary").performClick()
                tabs(activity).getTabAt(0)!!.select()
                row(activity, "Groceries").performClick()
                assertEquals("Groceries, Salary, Transfer", category.text.toString())
                assertEquals("Category, Groceries, Salary, Transfer", category.contentDescription.toString())
                assertNotNull(category.chipIcon)
                assertNull("a category icon keeps its own colors", category.chipIconTint)
                awaitSummary(activity, "5 results")
            }
        }
    }

    @Test
    fun aCategoryIconTheChipCannotDrawFallsBackToTheTypeSymbol() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val lost = fixture.category("Lost", Contract.CategoryType.EXPENSE, null, "{\"type\":\"resource\",\"resource\":\"no_such_icon\"}")
        fixture.transaction(euro, lost, null, true)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val category = openCategoryEditor(activity)
                row(activity, "Lost").performClick()
                assertEquals("Lost", category.text.toString())
                assertNotNull(category.chipIcon)
                assertNotNull(category.chipIconTint)
            }
        }
    }

    @Test
    fun anUnsetChipShowsItsTypeSymbolBeforeAndAfterATick() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val category = openCategoryEditor(activity)
                assertEquals(R.drawable.ic_table_large_24dp, iconResource(category))
                assertEquals(R.drawable.ic_search_black_24dp, iconResource(chip(activity, "Text")))
                row(activity, "Food").performClick()
                row(activity, "Food").performClick()
                assertEquals("Category", category.text.toString())
                assertEquals(R.drawable.ic_table_large_24dp, iconResource(category))
            }
        }
    }

    @Test
    fun theCategoryChipShowsTheIconOfTheFirstTickInEditorOrder() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val aaa = fixture.category("Aaa", Contract.CategoryType.INCOME, null, "{\"type\":\"resource\",\"resource\":\"ic_animals_02\"}")
        val mid = fixture.category("Mid", Contract.CategoryType.EXPENSE, null, "{\"type\":\"resource\",\"resource\":\"ic_animals_01\"}")
        val zzz = fixture.category("Zzz", Contract.CategoryType.INCOME, null, "{\"type\":\"resource\",\"resource\":\"ic_bank_transfer_in_24dp\"}")
        fixture.transaction(euro, aaa, null, true)
        fixture.transaction(euro, mid, null, true)
        fixture.transaction(euro, zzz, null, true)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val category = openCategoryEditor(activity)
                tabs(activity).getTabAt(1)!!.select()
                row(activity, "Aaa").performClick()
                tabs(activity).getTabAt(0)!!.select()
                row(activity, "Mid").performClick()
                tabs(activity).getTabAt(1)!!.select()
                row(activity, "Zzz").performClick()
                assertEquals("Mid, Aaa, Zzz", category.text.toString())
                assertEquals(R.drawable.ic_animals_01, iconResource(category))
            }
        }
    }

    @Test
    fun aTabSwitchOpensTheOtherListAtItsTop() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                openCategoryEditor(activity)
                shadowOf(Looper.getMainLooper()).idle()
                val list = activity.findViewById<ScrollView>(R.id.search_list_scroll_view)
                list.scrollTo(0, list.getChildAt(0).height)
                assertTrue("the expense list scrolled down", list.scrollY > 0)
                tabs(activity).getTabAt(1)!!.select()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(0, list.scrollY)
            }
        }
    }

    @Test
    fun aTabSwitchStopsAFlingStillRunningOnTheOldList() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                openCategoryEditor(activity)
                shadowOf(Looper.getMainLooper()).idle()
                val list = activity.findViewById<ScrollView>(R.id.search_list_scroll_view)
                list.fling(4000)
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                list.computeScroll()
                assertTrue("the expense list is flinging", list.scrollY > 0)
                tabs(activity).getTabAt(1)!!.select()
                shadowOf(Looper.getMainLooper()).idle()
                for (frame in 0 until 10) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                    list.computeScroll()
                }
                assertEquals(0, list.scrollY)
            }
        }
    }

    @Test
    fun anOpenCategoryEditorKeepsItsTabItsExpandedParentsAndTheFilterThroughARecreate() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val ids = categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                openCategoryEditor(activity)
                expand(activity, "Food")
                row(activity, "Groceries").performClick()
                tabs(activity).getTabAt(1)!!.select()
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is CategorySearchEditorFragment)
                assertEquals(1, tabs(activity).selectedTabPosition)
                await("the category rows") { !rowNames(activity).isEmpty() }
                assertEquals(withSystem("Salary"), rowNames(activity))
                assertEquals(idsOf(ids, "Groceries"), search(activity).getFilter()!!.getCategoryIds())
                awaitRail(activity)
                assertEquals("Groceries", chip(activity, "Groceries").text.toString())
                tabs(activity).getTabAt(0)!!.select()
                assertEquals(Arrays.asList("Food", "Dining", "Groceries", "Misc"), rowNames(activity).subList(0, 4))
                assertEquals(MaterialCheckBox.STATE_CHECKED, checkedState(activity, "Groceries"))
                assertEquals(MaterialCheckBox.STATE_INDETERMINATE, checkedState(activity, "Food"))
            }
        }
    }

    @Test
    fun aLongCategoryListScrollsInsideThePanelWithTheTabsAndClearInIt() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        categoryFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                openCategoryEditor(activity)
                shadowOf(Looper.getMainLooper()).idle()
                val list = activity.findViewById<ScrollView>(R.id.search_list_scroll_view)
                val panel = activity.findViewById<View>(R.id.search_editor_panel)
                val strip = activity.findViewById<View>(R.id.search_strip)
                assertTrue("the list is taller than its room", list.getChildAt(0).height > list.height)
                val panelAt = centerOf(panel)
                val panelTop = panelAt[1] - panel.height / 2
                val panelBottom = panelTop + panel.height
                assertTrue("the panel stays under the strip", panelTop >= centerOf(strip)[1] + strip.height / 2)
                for (view in arrayOf<View>(tabs(activity), activity.findViewById(R.id.search_clear_button))) {
                    val at = centerOf(view)
                    assertTrue(at[1] - view.height / 2 >= panelTop)
                    assertTrue(at[1] + view.height / 2 <= panelBottom)
                }
            }
        }
    }

    @Test
    fun eachAmountOpSetsTheFilterAndTheStripCountsItsRows() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        amountFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "6 results")
                chip(activity, "Amount").performClick()
                assertTrue(editor(activity) is AmountSearchEditorFragment)
                amountField(activity).setText("25.5")
                assertAmount(activity, SearchFilter.AmountOp.EXACTLY, SearchFilter.AmountSide.EITHER, "25.5", null)
                // out 25.50 and in 25.50
                awaitSummary(activity, "2 results")
                pickAmountOp(activity, "At most")
                assertAmount(activity, SearchFilter.AmountOp.AT_MOST, SearchFilter.AmountSide.EITHER, "25.5", null)
                // out 10, out 25.50, in 25.50
                awaitSummary(activity, "3 results")
                pickAmountOp(activity, "At least")
                assertAmount(activity, SearchFilter.AmountOp.AT_LEAST, SearchFilter.AmountSide.EITHER, "25.5", null)
                // every row but out 10
                awaitSummary(activity, "5 results")
                amountField(activity).setText("40")
                // out 40, in 50, in 100
                awaitSummary(activity, "3 results")
                pickAmountOp(activity, "Between (inclusive)")
                assertEquals(View.VISIBLE, amountToField(activity).visibility)
                assertFalse("one end typed", search(activity).getFilter()!!.isAmountSet())
                awaitSummary(activity, "6 results")
                amountToField(activity).setText("10")
                assertAmount(activity, SearchFilter.AmountOp.BETWEEN, SearchFilter.AmountSide.EITHER, "40", "10")
                // out 10, out 25.50, out 40, in 25.50
                awaitSummary(activity, "4 results")
            }
        }
    }

    @Test
    fun outAndInNarrowTheAmountByDirectionAndEitherDoesNot() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        amountFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                pickAmountOp(activity, "At least")
                amountField(activity).setText("25.5")
                awaitSummary(activity, "5 results")
                activity.findViewById<View>(R.id.search_amount_out_chip).performClick()
                assertAmount(activity, SearchFilter.AmountOp.AT_LEAST, SearchFilter.AmountSide.OUT, "25.5", null)
                // out 25.50, out 40
                awaitSummary(activity, "2 results")
                activity.findViewById<View>(R.id.search_amount_in_chip).performClick()
                assertAmount(activity, SearchFilter.AmountOp.AT_LEAST, SearchFilter.AmountSide.IN, "25.5", null)
                // in 25.50, in 50, in 100
                awaitSummary(activity, "3 results")
                activity.findViewById<View>(R.id.search_amount_either_chip).performClick()
                assertAmount(activity, SearchFilter.AmountOp.AT_LEAST, SearchFilter.AmountSide.EITHER, "25.5", null)
                awaitSummary(activity, "5 results")
            }
        }
    }

    @Test
    fun aCommaAndTheArabicSeparatorAreTheDecimalPointAndEveryDigitReadsAsAscii() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        amountFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                amountField(activity).setText("25,5")
                assertAmount(activity, SearchFilter.AmountOp.EXACTLY, SearchFilter.AmountSide.EITHER, "25.5", null)
                awaitSummary(activity, "2 results")
                amountField(activity).setText("25\u066B5")
                assertAmount(activity, SearchFilter.AmountOp.EXACTLY, SearchFilter.AmountSide.EITHER, "25.5", null)
                amountField(activity).setText("\u06F2\u06F5\u066B\u06F5")
                assertAmount(activity, SearchFilter.AmountOp.EXACTLY, SearchFilter.AmountSide.EITHER, "25.5", null)
                amountField(activity).setText("\u0664\u0660")
                assertAmount(activity, SearchFilter.AmountOp.EXACTLY, SearchFilter.AmountSide.EITHER, "40", null)
                awaitSummary(activity, "1 result")
            }
        }
    }

    @Test
    fun textThatIsNotANumberAndBetweenWithOneEndEmptyLeaveTheAmountUnset() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        amountFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val amount = chip(activity, "Amount")
                amount.performClick()
                for (text in arrayOf(".", "1.2.3", "")) {
                    amountField(activity).setText("25.5")
                    assertTrue(search(activity).getFilter()!!.isAmountSet())
                    awaitSummary(activity, "2 results")
                    amountField(activity).setText(text)
                    assertFalse("\"" + text + "\" sets no amount", search(activity).getFilter()!!.isAmountSet())
                    assertEquals("Amount", amount.text.toString())
                    awaitSummary(activity, "6 results")
                }
                pickAmountOp(activity, "Between (inclusive)")
                amountField(activity).setText("40")
                assertFalse("only the first end", search(activity).getFilter()!!.isAmountSet())
                amountToField(activity).setText("10")
                assertTrue(search(activity).getFilter()!!.isAmountSet())
                awaitSummary(activity, "4 results")
                amountField(activity).setText("")
                assertFalse("only the second end", search(activity).getFilter()!!.isAmountSet())
                assertEquals("Amount", amount.text.toString())
                awaitSummary(activity, "6 results")
            }
        }
    }

    @Test
    fun clearUnsetsTheAmountAndCloses() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val amount = chip(activity, "Amount")
                amount.performClick()
                amountField(activity).setText("25.5")
                assertTrue(search(activity).getFilter()!!.isAmountSet())
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertFalse(search(activity).getFilter()!!.isAmountSet())
                assertNull(search(activity).getFilter()!!.getAmountSide())
                assertNull(editor(activity))
                assertEquals("Amount", amount.text.toString())
                assertNull(amount.contentDescription)
            }
        }
    }

    @Test
    fun theAmountChipReadsTheOpTheValuesAndASideOtherThanEither() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val amount = chip(activity, "Amount")
                amount.performClick()
                amountField(activity).setText("25.5")
                assertEquals("= 25.5", amount.text.toString())
                assertEquals("Amount, = 25.5", amount.contentDescription.toString())
                pickAmountOp(activity, "At least")
                assertEquals("\u2265 25.5", amount.text.toString())
                pickAmountOp(activity, "At most")
                assertEquals("\u2264 25.5", amount.text.toString())
                pickAmountOp(activity, "Between (inclusive)")
                amountField(activity).setText("1250")
                amountToField(activity).setText("25.5")
                // low end first, whatever order they were typed in
                assertEquals("25.5 to 1,250", amount.text.toString())
                activity.findViewById<View>(R.id.search_amount_out_chip).performClick()
                assertEquals("Out 25.5 to 1,250", amount.text.toString())
                amountToField(activity).setText("4000")
                assertEquals("Out 1,250 to 4,000", amount.text.toString())
                pickAmountOp(activity, "Exactly")
                activity.findViewById<View>(R.id.search_amount_in_chip).performClick()
                assertEquals("In = 1,250", amount.text.toString())
                assertEquals("Amount, In = 1,250", amount.contentDescription.toString())
                amountField(activity).setText("25.1234")
                assertEquals("In = 25.1234", amount.text.toString())
            }
        }
    }

    @Test
    @Config(qualifiers = "fa")
    fun theAmountChipShowsPersianDigitsUnderPersian() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale("fa"))
        try {
            ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    search(activity).getFilter()!!.setAmount(SearchFilter.AmountOp.AT_LEAST, SearchFilter.AmountSide.EITHER, BigDecimal("25.5"), null)
                    search(activity).onFilterChanged()
                    assertTrue(railTexts(activity).contains("\u2265 \u06F2\u06F5\u066B\u06F5"))
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun anOpenAmountEditorKeepsItsOpSideTextAndTheFilterThroughARecreate() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                pickAmountOp(activity, "Between (inclusive)")
                activity.findViewById<View>(R.id.search_amount_out_chip).performClick()
                amountField(activity).setText("40")
                assertFalse(search(activity).getFilter()!!.isAmountSet())
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is AmountSearchEditorFragment)
                assertEquals("Between", amountOpChip(activity).text.toString())
                assertTrue(activity.findViewById<Chip>(R.id.search_amount_out_chip).isChecked)
                assertFalse(activity.findViewById<Chip>(R.id.search_amount_either_chip).isChecked)
                assertEquals("40", amountField(activity).text.toString())
                assertEquals(View.VISIBLE, amountToField(activity).visibility)
                assertFalse(search(activity).getFilter()!!.isAmountSet())
                amountToField(activity).setText("10")
                assertAmount(activity, SearchFilter.AmountOp.BETWEEN, SearchFilter.AmountSide.OUT, "40", "10")
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is AmountSearchEditorFragment)
                assertEquals("Between", amountOpChip(activity).text.toString())
                assertTrue(activity.findViewById<Chip>(R.id.search_amount_out_chip).isChecked)
                assertEquals("40", amountField(activity).text.toString())
                assertEquals("10", amountToField(activity).text.toString())
                assertAmount(activity, SearchFilter.AmountOp.BETWEEN, SearchFilter.AmountSide.OUT, "40", "10")
                assertTrue(railTexts(activity).contains("Out 10 to 40"))
            }
        }
    }

    @Test
    fun reopeningTheAmountEditorShowsTheSetAmount() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val amount = chip(activity, "Amount")
                amount.performClick()
                pickAmountOp(activity, "Between (inclusive)")
                activity.findViewById<View>(R.id.search_amount_in_chip).performClick()
                amountField(activity).setText("12,5")
                amountToField(activity).setText("3")
                amount.performClick()
                assertNull(editor(activity))
                amount.performClick()
                assertEquals("Between", amountOpChip(activity).text.toString())
                assertTrue(activity.findViewById<Chip>(R.id.search_amount_in_chip).isChecked)
                assertEquals("12.5", amountField(activity).text.toString())
                assertEquals("3", amountToField(activity).text.toString())
                assertAmount(activity, SearchFilter.AmountOp.BETWEEN, SearchFilter.AmountSide.IN, "12.5", "3")
            }
        }
    }

    @Test
    fun theOpChipReadsTheOpWithBetweenShortened() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                assertEquals("Exactly", amountOpChip(activity).text.toString())
                pickAmountOp(activity, "At least")
                assertEquals("At least", amountOpChip(activity).text.toString())
                pickAmountOp(activity, "At most")
                assertEquals("At most", amountOpChip(activity).text.toString())
                pickAmountOp(activity, "Between (inclusive)")
                assertEquals("Between", amountOpChip(activity).text.toString())
                pickAmountOp(activity, "Exactly")
                assertEquals("Exactly", amountOpChip(activity).text.toString())
            }
        }
    }

    @Test
    fun onlyBetweenShowsTheSecondFieldAndTheAnd() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                val and = activity.findViewById<View>(R.id.search_amount_and_text_view)
                assertEquals(View.GONE, and.visibility)
                assertEquals(View.GONE, amountToField(activity).visibility)
                pickAmountOp(activity, "Between (inclusive)")
                assertEquals(View.VISIBLE, and.visibility)
                assertEquals(View.VISIBLE, amountToField(activity).visibility)
                pickAmountOp(activity, "At least")
                assertEquals(View.GONE, and.visibility)
                assertEquals(View.GONE, amountToField(activity).visibility)
            }
        }
    }

    @Test
    fun theOpListNamesTheFourOpsInFullAndChecksTheCurrentOne() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                val dialog = openOpList(activity)
                var list = dialog.listView
                assertEquals(Arrays.asList("Exactly", "At least", "At most", "Between (inclusive)"), items(list))
                assertEquals("Exactly", items(list)[list.checkedItemPosition])
                dialog.cancel()
                pickAmountOp(activity, "At most")
                assertFalse("a pick closes the list", latestDialog().isShowing)
                list = openOpList(activity).listView
                assertEquals("At most", items(list)[list.checkedItemPosition])
                latestDialog().cancel()
                pickAmountOp(activity, "Between (inclusive)")
                list = openOpList(activity).listView
                assertEquals("Between (inclusive)", items(list)[list.checkedItemPosition])
            }
        }
    }

    @Test
    fun pickingAnOpFromTheListSetsTheFilterAndTheStripCount() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        amountFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "6 results")
                chip(activity, "Amount").performClick()
                amountField(activity).setText("40")
                // out 40
                awaitSummary(activity, "1 result")
                pickAmountOp(activity, "At least")
                assertAmount(activity, SearchFilter.AmountOp.AT_LEAST, SearchFilter.AmountSide.EITHER, "40", null)
                // out 40, in 50, in 100
                awaitSummary(activity, "3 results")
            }
        }
    }

    @Test
    fun thePickedOpAndItsChipTextSurviveARecreate() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                pickAmountOp(activity, "At most")
                amountField(activity).setText("25.5")
                assertFalse(latestDialog().isShowing)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is AmountSearchEditorFragment)
                assertEquals("At most", amountOpChip(activity).text.toString())
                assertAmount(activity, SearchFilter.AmountOp.AT_MOST, SearchFilter.AmountSide.EITHER, "25.5", null)
                amountField(activity).setText("40")
                assertAmount(activity, SearchFilter.AmountOp.AT_MOST, SearchFilter.AmountSide.EITHER, "40", null)
            }
        }
    }

    @Test
    fun theOpChipDescriptionNamesTheAmountConditionAndTheOp() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                assertEquals("Amount condition, Exactly", amountOpChip(activity).contentDescription.toString())
                pickAmountOp(activity, "At least")
                assertEquals("Amount condition, At least", amountOpChip(activity).contentDescription.toString())
                pickAmountOp(activity, "Between (inclusive)")
                assertEquals("Amount condition, Between (inclusive)", amountOpChip(activity).contentDescription.toString())
            }
        }
    }

    @Test
    fun aTypedAmountMatchesEachWalletInItsOwnMinorUnits() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", "EUR", false)
        val yen = fixture.wallet("Yen", "JPY", false)
        // 12.50 and 12.00 euro, 12 and 1250 yen
        fixture.money(euro, Contract.Direction.EXPENSE, 1250L)
        fixture.money(euro, Contract.Direction.EXPENSE, 1200L)
        fixture.money(yen, Contract.Direction.EXPENSE, 12L)
        fixture.money(yen, Contract.Direction.EXPENSE, 1250L)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "4 results")
                chip(activity, "Amount").performClick()
                // no yen amount has a fraction
                amountField(activity).setText("12.5")
                awaitSummary(activity, "1 result")
                amountField(activity).setText("12")
                awaitSummary(activity, "2 results")
                amountField(activity).setText("1250")
                awaitSummary(activity, "1 result")
                assertEquals("list rows", 1, listItemCount(activity))
            }
        }
    }

    @Test
    fun theAmountChipShowsWhenEveryOtherRuleHides() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        fixtureWithNothingToPick()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                assertEquals(Arrays.asList(true, false, false, false), visibleTypes(activity))
                val amount = chip(activity, "Amount")
                assertEquals(View.VISIBLE, amount.visibility)
                assertEquals(R.drawable.ic_coin_24dp, iconResource(amount))
            }
        }
    }

    @Test
    @Config(qualifiers = "port")
    fun inPortraitTheAmountChipFocusesTheFieldAndRaisesTheKeyboard() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(amountField(activity).hasFocus())
                assertTrue(shadowOf(inputMethodManager(activity)).isSoftInputVisible)
                activity.onBackPressed()
                assertFalse(shadowOf(inputMethodManager(activity)).isSoftInputVisible)
            }
        }
    }

    @Test
    @Config(qualifiers = "land")
    fun inLandscapeTheAmountChipFocusesTheFieldWithNoKeyboard() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Text").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(shadowOf(inputMethodManager(activity)).isSoftInputVisible)
                chip(activity, "Amount").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(amountField(activity).hasFocus())
                assertFalse(shadowOf(inputMethodManager(activity)).isSoftInputVisible)
            }
        }
    }

    @Test
    @Config(qualifiers = "land")
    fun aTallAmountEditorScrollsInsideThePanelWithClearInIt() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                pickAmountOp(activity, "Between (inclusive)")
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<ScrollView>(R.id.search_amount_scroll_view)
                val panel = activity.findViewById<View>(R.id.search_editor_panel)
                val strip = activity.findViewById<View>(R.id.search_strip)
                assertTrue("the editor is taller than its room", scrollView.getChildAt(0).height > scrollView.height)
                val panelAt = centerOf(panel)
                val panelTop = panelAt[1] - panel.height / 2
                val panelBottom = panelTop + panel.height
                assertTrue("the panel stays under the strip", panelTop >= centerOf(strip)[1] + strip.height / 2)
                val clear = activity.findViewById<View>(R.id.search_clear_button)
                val at = centerOf(clear)
                assertTrue(at[1] - clear.height / 2 >= panelTop)
                assertTrue(at[1] + clear.height / 2 <= panelBottom)
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w840dp-h600dp", fontScale = 1.3f)
    fun betweenKeepsBothAmountFieldsOneLineHigh() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Amount").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                // alone in the row the hint fits on one line
                val oneLine = amountField(activity).height
                pickAmountOp(activity, "Between (inclusive)")
                assertEquals(oneLine, amountField(activity).height)
                assertEquals(oneLine, amountToField(activity).height)
            }
        }
    }

    @Test
    fun theSortLabelReadsNewestWithItsArrowAndNamesItselfAsTheSort() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val label = sortLabel(activity)
                assertEquals("Newest", label.text.toString())
                assertEquals("Sort, Newest", label.contentDescription.toString())
                assertNotNull(label.compoundDrawablesRelative[2])
                assertEquals(1, label.maxLines)
                assertTrue(label.minHeight >= Math.round(48 * activity.resources.displayMetrics.density))
                assertEquals(activity.findViewById<View>(R.id.search_strip), label.parent)
            }
        }
    }

    @Test
    fun theSortLabelTakesTheThemesArrowColorAndARipple() {
        // dark, where the icon color and the secondary text color differ
        ThemeEngine.setMode(ThemeEngine.Mode.DARK)
        try {
            ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val label = sortLabel(activity)
                    assertNotNull(TextViewCompat.getCompoundDrawableTintList(label))
                    assertEquals(ThemeEngine.getTheme().textColorSecondary, TextViewCompat.getCompoundDrawableTintList(label)!!.defaultColor)
                    assertTrue(label.background is RippleDrawable)
                }
            }
        } finally {
            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    fun aWrappedSummaryStaysInsideTheStripAndOneLineSharesTheSortBaseline() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val strip = activity.findViewById<View>(R.id.search_strip)
                val summary = activity.findViewById<TextView>(R.id.search_summary_text_view)
                val label = sortLabel(activity)
                pickSort(activity, "Largest amount")
                await("the sorted load") { !LoaderManager.getInstance(search(activity)).hasRunningLoaders() }
                summary.setText("72 results  ·  -\$12,345.67  ·  +\$8,901.23")
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue("the summary wraps here", summary.lineCount >= 2)
                assertTrue(summary.layout.height <= summary.height)
                assertTrue(summary.bottom <= strip.height - strip.paddingBottom)
                summary.setText("72 results")
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(1, summary.lineCount)
                assertEquals(label.top + label.baseline, summary.top + summary.baseline)
            }
        }
    }

    @Test
    fun theSortListNamesTheFiveSortsAndChecksTheCurrentOne() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog = openSortList(activity)
                var list = dialog.listView
                assertEquals(Arrays.asList("Newest", "Oldest", "Category A to Z", "Largest amount", "Smallest amount"), items(list))
                assertEquals("Newest", items(list)[list.checkedItemPosition])
                dialog.cancel()
                pickSort(activity, "Largest amount")
                assertFalse("a pick closes the list", latestDialog().isShowing)
                assertEquals(SearchFilter.Sort.LARGEST, search(activity).getFilter()!!.getSort())
                assertEquals("Largest amount", sortLabel(activity).text.toString())
                assertEquals("Sort, Largest amount", sortLabel(activity).contentDescription.toString())
                list = openSortList(activity).listView
                assertEquals("Largest amount", items(list)[list.checkedItemPosition])
            }
        }
    }

    @Test
    fun pickingASortReordersTheListWithoutTheSpinner() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val a = fixture.row(euro, 300L, "2026-01-10 12:00:00")
        val b = fixture.row(euro, 100L, "2026-01-12 12:00:00")
        val c = fixture.row(euro, 500L, "2026-01-11 12:00:00")
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "3 results")
                assertEquals(Arrays.asList(b, c, a), listedIds(activity))
                pickSort(activity, "Oldest")
                val list: View? = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()
                assertEquals("the list stays shown while the load runs", View.VISIBLE, list!!.visibility)
                await("the oldest order") { Arrays.asList(a, c, b).equals(listedIds(activity)) }
                assertEquals(View.VISIBLE, list.visibility)
                pickSort(activity, "Largest amount")
                assertEquals(View.VISIBLE, list.visibility)
                await("the largest order") { Arrays.asList(c, a, b).equals(listedIds(activity)) }
                pickSort(activity, "Smallest amount")
                await("the smallest order") { Arrays.asList(b, a, c).equals(listedIds(activity)) }
                assertFalse(LoaderManager.getInstance(search(activity)).hasRunningLoaders())
            }
        }
    }

    @Test
    fun pickingASortStartsTheListFromItsTop() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val largest = fixture.row(euro, 90000L, "2026-01-01 12:00:00")
        for (day in 2..28) {
            fixture.row(euro, 100L + day, String.format(Locale.ROOT, "2026-01-%02d 12:00:00", day))
        }
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "28 results")
                val list = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()
                val layout = list!!.layoutManager as LinearLayoutManager
                list.scrollToPosition(27)
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue("the list is scrolled before the pick", layout.findFirstVisibleItemPosition() > 0)
                pickSort(activity, "Largest amount")
                await("the largest order") { listedIds(activity)[0] == largest }
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(0, layout.findFirstVisibleItemPosition())
            }
        }
    }

    @Test
    fun anAmountSortOnOneCurrencyKeepsTheTotalsAndAddsNoHeader() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        fixture.money(euro, Contract.Direction.EXPENSE, 1000L)
        fixture.money(euro, Contract.Direction.INCOME, 2550L)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "2 results")
                val before = summaryText(activity)
                pickSort(activity, "Largest amount")
                await("the amount sort") { listedIds(activity).size == 2 &&
                        !LoaderManager.getInstance(search(activity)).hasRunningLoaders() }
                assertEquals(before, summaryText(activity))
                assertTrue(before, before.contains("\u00B7"))
                assertEquals(2, listItemCount(activity))
            }
        }
    }

    @Test
    fun anAmountSortOnTwoCurrenciesHeadsEachRunAndCountsRowsWithNoTotals() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val fixture = Fixture()
        val yen = fixture.wallet("Yen", "JPY", false)
        val euro = fixture.wallet("Euro", "EUR", false)
        fixture.money(yen, Contract.Direction.EXPENSE, 800L)
        fixture.money(euro, Contract.Direction.EXPENSE, 1000L)
        fixture.money(euro, Contract.Direction.INCOME, 2550L)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "3 results")
                assertEquals("no header under Newest", 3, listItemCount(activity))
                pickSort(activity, "Smallest amount")
                await("the headers") { listItemCount(activity) == 5 }
                awaitSummary(activity, "3 results")
                assertEquals("3 results", summaryText(activity))
                val list = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()
                val euroHeader = list!!.layoutManager!!.findViewByPosition(0)
                val yenHeader = list.layoutManager!!.findViewByPosition(3)
                assertEquals("Euro (EUR)", (euroHeader as TextView).text.toString())
                assertEquals("Japanese Yen (JPY)", (yenHeader as TextView).text.toString())
                assertTrue(ViewCompat.isAccessibilityHeading(euroHeader))
                assertFalse(euroHeader.performClick())
                assertEquals(3, listedIds(activity).size)
                assertEquals("a header opens nothing", View.VISIBLE, primaryPanel(activity).visibility)
                list.layoutManager!!.findViewByPosition(1)!!.performClick()
                assertEquals("a row opens its transaction", View.GONE, primaryPanel(activity).visibility)
            }
        }
    }

    @Test
    fun theSortSurvivesARecreateWithNoEditorOpen() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> pickSort(activity, "Category A to Z") }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals(SearchFilter.Sort.CATEGORY, search(activity).getFilter()!!.getSort())
                assertEquals("Category A to Z", sortLabel(activity).text.toString())
                assertEquals("Sort, Category A to Z", sortLabel(activity).contentDescription.toString())
            }
        }
    }

    @Test
    fun theSortSurvivesARecreateWithAnEditorOpen() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                pickSort(activity, "Oldest")
                textChip(activity).performClick()
                activity.findViewById<EditText>(R.id.search_text_edit_text).setText("coffee")
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is TextSearchEditorFragment)
                assertEquals(SearchFilter.Sort.OLDEST, search(activity).getFilter()!!.getSort())
                assertEquals("Oldest", sortLabel(activity).text.toString())
                assertEquals("coffee", search(activity).getFilter()!!.getText())
            }
        }
    }

    @Test
    fun aSortAloneSetsNoChipAndNoSelection() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                pickSort(activity, "Smallest amount")
                assertEquals(Arrays.asList("All", "Category", "Text", "People", "Status", "Wallet", "Amount", "Date"), railTexts(activity))
                val rail = activity.findViewById<ChipGroup>(R.id.search_rail_chip_group)
                for (i in 1 until rail.childCount) {
                    assertNull(rail.getChildAt(i).contentDescription)
                }
                assertNull(search(activity).getFilter()!!.toSelection(null).getL())
            }
        }
    }

    private fun sortLabel(activity: SearchActivity): TextView {
        return activity.findViewById(R.id.search_sort_text_view)
    }

    private fun summaryText(activity: SearchActivity): String {
        return activity.findViewById<TextView>(R.id.search_summary_text_view).text.toString()
    }

    /**
     * Taps the sort label and returns the list it opened, failing if no list showed.
     */
    private fun openSortList(activity: SearchActivity): AlertDialog {
        val before = ShadowDialog.getLatestDialog()
        assertTrue("no list is open before the tap", before == null || !before.isShowing)
        sortLabel(activity).performClick()
        val dialog = latestDialog()
        assertTrue(dialog.isShowing)
        return dialog
    }

    /**
     * Picks the sort that reads name, leaving its load to the caller.
     */
    private fun pickSort(activity: SearchActivity, name: String) {
        val list = openSortList(activity).listView
        val position = items(list).indexOf(name)
        assertTrue(name + " is in the sort list", position >= 0)
        list.performItemClick(list, position, list.adapter.getItemId(position))
    }

    /**
     * The ids of the rows on the list, in order, headers left out.
     */
    private fun listedIds(activity: SearchActivity): List<Long> {
        val adapter = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()!!.adapter
        val ids: MutableList<Long> = ArrayList()
        for (i in 0 until adapter!!.itemCount) {
            if (adapter.getItemViewType(i) == TransactionHeaderCursor.TYPE_ITEM) {
                ids.add(adapter.getItemId(i))
            }
        }
        return ids
    }

    @After
    fun unpinToday() {
        DateSearchEditorFragment.sToday = null
    }

    @Test
    fun onOrAfterSetsTheFromDayAtOnceAndCountsThatWholeDay() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        dateFixture()
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "5 results")
                val date = chip(activity, "Date")
                date.performClick()
                assertTrue(editor(activity) is DateSearchEditorFragment)
                assertTrue(activity.findViewById<Chip>(R.id.search_date_after_chip).isChecked)
                assertEquals("September 2026", monthTitle(activity))
                day(activity, "1").performClick()
                assertDates(activity, "2026-09-01", null)
                // Sep 1 at midnight, Sep 10, Sep 30 and Oct 1
                awaitSummary(activity, "4 results")
                assertEquals("Sep 1 or later", date.text.toString())
                assertEquals("Date, Sep 1 or later", date.contentDescription.toString())
                assertNotNull("the editor stays open", editor(activity))
            }
        }
    }

    @Test
    fun onOrBeforeSetsTheToDayAtOnceAndCountsThatWholeDay() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        dateFixture()
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "5 results")
                val date = chip(activity, "Date")
                date.performClick()
                activity.findViewById<View>(R.id.search_date_before_chip).performClick()
                day(activity, "30").performClick()
                assertDates(activity, null, "2026-09-30")
                // every row but Oct 1, Sep 30 at 23:59:59 included
                awaitSummary(activity, "4 results")
                assertEquals("Sep 30 or earlier", date.text.toString())
            }
        }
    }

    @Test
    fun betweenAppliesOnlyWithBothEndsAndTakesThemBackwards() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        dateFixture()
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "5 results")
                val date = chip(activity, "Date")
                date.performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                assertEquals("From", activity.findViewById<TextView>(R.id.search_date_from_label_text_view).text.toString())
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.search_date_to_box).visibility)
                assertTrue("From takes the first tap", activity.findViewById<View>(R.id.search_date_from_box).isSelected)
                day(activity, "30").performClick()
                assertDates(activity, null, null)
                assertEquals("Date", date.text.toString())
                assertEquals("Sep 30, 2026", boxText(activity, R.id.search_date_from_text_view))
                assertEquals("Pick a date", boxText(activity, R.id.search_date_to_text_view))
                assertTrue("then To", activity.findViewById<View>(R.id.search_date_to_box).isSelected)
                awaitSummary(activity, "5 results")
                day(activity, "1").performClick()
                assertDates(activity, "2026-09-30", "2026-09-01")
                // Sep 1, Sep 10 and Sep 30, both ends whole
                awaitSummary(activity, "3 results")
                day(activity, "2").performClick()
                assertDates(activity, "2026-09-02", "2026-09-01")
                awaitSummary(activity, "1 result")
            }
        }
    }

    @Test
    fun switchingTheChoiceKeepsTheFirstDayAndDropsTheOther() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                day(activity, "10").performClick()
                assertDates(activity, "2026-09-10", null)
                activity.findViewById<View>(R.id.search_date_before_chip).performClick()
                assertDates(activity, null, "2026-09-10")
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                assertDates(activity, null, null)
                assertEquals("Sep 10, 2026", boxText(activity, R.id.search_date_from_text_view))
                assertTrue(activity.findViewById<View>(R.id.search_date_to_box).isSelected)
                day(activity, "20").performClick()
                assertDates(activity, "2026-09-10", "2026-09-20")
                activity.findViewById<View>(R.id.search_date_after_chip).performClick()
                assertDates(activity, "2026-09-10", null)
                assertEquals(View.GONE, activity.findViewById<View>(R.id.search_date_to_box).visibility)
                assertEquals("Date", activity.findViewById<TextView>(R.id.search_date_from_label_text_view).text.toString())
                // the 20th went with the switch, so Between has one end again
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                assertDates(activity, null, null)
                assertEquals("Pick a date", boxText(activity, R.id.search_date_to_text_view))
            }
        }
    }

    @Test
    fun aTimeZoneChangeWhileTheEditorIsOpenKeepsItsMonthAndDays() {
        val before = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
        pinToday(2026, 9, 17)
        try {
            ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    chip(activity, "Date").performClick()
                    TimeZone.setDefault(TimeZone.getTimeZone("America/Chicago"))
                    activity.findViewById<View>(R.id.search_date_previous_button).performClick()
                    activity.findViewById<View>(R.id.search_date_next_button).performClick()
                    assertEquals("September 2026", monthTitle(activity))
                    day(activity, "1").performClick()
                    assertDates(activity, "2026-09-01", null)
                }
            }
        } finally {
            TimeZone.setDefault(before)
        }
    }

    @Test
    fun aChoiceAPresetABoxOrAnArrowTappedWithTheYearsListedClosesTheList() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                val yearList = activity.findViewById<View>(R.id.search_date_year_list)
                for (id in intArrayOf(R.id.search_date_before_chip, R.id.search_date_last_month_chip,
                        R.id.search_date_from_box, R.id.search_date_next_button)) {
                    val name = activity.resources.getResourceEntryName(id)
                    activity.findViewById<View>(R.id.search_date_month_text_view).performClick()
                    assertEquals(name, View.VISIBLE, yearList.visibility)
                    activity.findViewById<View>(id).performClick()
                    assertEquals(name, View.GONE, yearList.visibility)
                    assertEquals(name, View.VISIBLE, activity.findViewById<View>(R.id.search_date_grid).visibility)
                }
                // Last month showed August, From kept it, and the arrow moved on one
                assertEquals("September 2026", monthTitle(activity))
            }
        }
    }

    @Test
    fun aDayCellLeftBlankByAMonthChangeCannotBeTappedOrHeard() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                // From is Sep 2 and To is next, so a tap reaching Sep 2's old listener would set To
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                // Sep 2 under the default Monday start, and blank in August, whose 1st is a Saturday
                assertEquals("2", gridCell(activity, 1, 2).text.toString())
                day(activity, "2").performClick()
                assertNotNull(underRipple(gridCell(activity, 1, 2)))
                activity.findViewById<View>(R.id.search_date_previous_button).performClick()
                val blank = gridCell(activity, 1, 2)
                assertEquals("", blank.text.toString())
                assertNull(blank.background)
                assertFalse(blank.isClickable)
                assertNull(blank.contentDescription)
                assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, blank.importantForAccessibility)
                blank.performClick()
                assertDates(activity, null, null)
                activity.findViewById<View>(R.id.search_date_next_button).performClick()
                assertTrue(blank.isClickable)
                assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO, blank.importantForAccessibility)
            }
        }
    }

    @Test
    fun theYearsScrollRunsOnlyWhenTheListIsStillOpenAtTheNextFrame() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                val yearList = activity.findViewById<View>(R.id.search_date_year_list)
                scrollView.scrollTo(0, scrollView.getChildAt(0).height)
                val bottom = scrollView.scrollY
                assertTrue("the editor scrolled", bottom > 0)
                // open and close inside one frame
                title.performClick()
                title.performClick()
                assertEquals(View.GONE, yearList.visibility)
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(bottom, scrollView.scrollY)
                // open, close and open again, so the first open's year has left the list by the frame
                scrollView.scrollTo(0, 0)
                title.performClick()
                title.performClick()
                title.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(View.VISIBLE, yearList.visibility)
                val shown = years(activity)[2026 - 1970]
                val bounds = Rect(0, 0, shown.width, shown.height)
                scrollView.offsetDescendantRectToMyCoords(shown, bounds)
                assertTrue("the last open scrolled", scrollView.scrollY > 0)
                assertTrue("the year on screen is in view", bounds.top >= scrollView.scrollY &&
                        bounds.bottom <= scrollView.scrollY + scrollView.height)
            }
        }
    }

    @Test
    @Config(sdk = [24])
    fun onAndroid7TheDaysTheYearsAndTheTitleTakeKeyboardFocus() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                assertTrue(title.isFocusable)
                assertTrue(gridCell(activity, 1, 2).isFocusable)
                // Sep 2's cell, blank in August
                activity.findViewById<View>(R.id.search_date_previous_button).performClick()
                assertFalse(gridCell(activity, 1, 2).isFocusable)
                title.performClick()
                assertTrue(years(activity)[0].isFocusable)
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                assertTrue(activity.findViewById<View>(R.id.search_date_from_box).isFocusable)
                assertTrue(activity.findViewById<View>(R.id.search_date_to_box).isFocusable)
            }
        }
    }

    @Test
    fun aYearPickedWithTheKeyboardLeavesTheFocusOnTheTitle() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                title.performClick()
                val year = years(activity)[2023 - 1970]
                assertTrue("not in touch mode, so a year can take focus", year.requestFocus())
                year.performClick()
                assertEquals("September 2023", monthTitle(activity))
                assertTrue(title.isFocused)
            }
        }
    }

    @Test
    fun theYearsOpenedWithTheKeyboardFocusTheShownYear() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                showDecember2025(activity)
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                assertTrue(title.requestFocus())
                title.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val shown = years(activity)[2025 - 1970]
                assertTrue(shown.isFocused)
                val bounds = Rect(0, 0, shown.width, shown.height)
                scrollView.offsetDescendantRectToMyCoords(shown, bounds)
                assertTrue("the focused year is in view", bounds.top >= scrollView.scrollY &&
                        bounds.bottom <= scrollView.scrollY + scrollView.height)
            }
        }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun aYearPickedWithTalkBackMovesItsFocusToTheTitle() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                enterTouchMode(activity)
                val accessibility = activity.getSystemService(AccessibilityManager::class.java)
                shadowOf(accessibility).setEnabled(true)
                shadowOf(accessibility).setTouchExplorationEnabled(true)
                chip(activity, "Date").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                val opened = shadowOf(accessibility).sentAccessibilityEvents.size
                title.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val openEvents = shadowOf(accessibility).sentAccessibilityEvents
                for (event in openEvents.subList(opened, openEvents.size)) {
                    assertTrue("the title had no TalkBack focus, yet " + event.text + " took it",
                            event.eventType != AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                }
                val year = years(activity)[2023 - 1970]
                assertTrue(year.performAccessibilityAction(AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null))
                val sent = shadowOf(accessibility).sentAccessibilityEvents.size
                year.performAccessibilityAction(AccessibilityNodeInfoCompat.ACTION_CLICK, null)
                assertEquals("September 2023", monthTitle(activity))
                // Robolectric clears accessibility focus on the next layout, so read it now
                assertTrue(title.createAccessibilityNodeInfo().isAccessibilityFocused)
                var read: String? = null
                val events = shadowOf(accessibility).sentAccessibilityEvents
                for (event in events.subList(sent, events.size)) {
                    if (event.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED) {
                        read = Objects.toString(event.contentDescription)
                    }
                }
                assertTrue(read, read != null && read.startsWith("September 2023"))
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val bounds = Rect(0, 0, title.width, title.height)
                scrollView.offsetDescendantRectToMyCoords(title, bounds)
                assertTrue("the title is in view", bounds.top >= scrollView.scrollY &&
                        bounds.bottom <= scrollView.scrollY + scrollView.height)
            }
        }
    }

    @Test
    fun aMonthChangeIsAnnounced() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val accessibility = activity.getSystemService(AccessibilityManager::class.java)
                shadowOf(accessibility).setEnabled(true)
                chip(activity, "Date").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                var sent = shadowOf(accessibility).sentAccessibilityEvents.size
                activity.findViewById<View>(R.id.search_date_next_button).performClick()
                var read: String? = null
                var events = shadowOf(accessibility).sentAccessibilityEvents
                for (event in events.subList(sent, events.size)) {
                    if (event.eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT) {
                        read = Objects.toString(event.text)
                    }
                }
                assertEquals("[October 2026]", read)
                sent = shadowOf(accessibility).sentAccessibilityEvents.size
                day(activity, "1").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                events = shadowOf(accessibility).sentAccessibilityEvents
                for (event in events.subList(sent, events.size)) {
                    assertTrue("a day tap announced " + event.text, event.eventType != AccessibilityEvent.TYPE_ANNOUNCEMENT)
                }
            }
        }
    }

    @Test
    fun theYearsOpenedWithTalkBackFocusTheShownYear() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                enterTouchMode(activity)
                val accessibility = activity.getSystemService(AccessibilityManager::class.java)
                shadowOf(accessibility).setEnabled(true)
                shadowOf(accessibility).setTouchExplorationEnabled(true)
                chip(activity, "Date").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                showDecember2025(activity)
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                assertTrue(title.performAccessibilityAction(AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null))
                val sent = shadowOf(accessibility).sentAccessibilityEvents.size
                title.performAccessibilityAction(AccessibilityNodeInfoCompat.ACTION_CLICK, null)
                shadowOf(Looper.getMainLooper()).idle()
                var read: String? = null
                val events = shadowOf(accessibility).sentAccessibilityEvents
                for (event in events.subList(sent, events.size)) {
                    if (event.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED) {
                        read = Objects.toString(event.text)
                    }
                }
                assertEquals("[2025]", read)
                val shown = years(activity)[2025 - 1970]
                assertTrue(shown.createAccessibilityNodeInfo().isAccessibilityFocused)
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val bounds = Rect(0, 0, shown.width, shown.height)
                scrollView.offsetDescendantRectToMyCoords(shown, bounds)
                assertTrue("the focused year is in view", bounds.top >= scrollView.scrollY &&
                        bounds.bottom <= scrollView.scrollY + scrollView.height)
            }
        }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun aYearPickedByTouchBringsTheTitleBackIntoView() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                enterTouchMode(activity)
                chip(activity, "Date").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val title = activity.findViewById<View>(R.id.search_date_month_text_view)
                title.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                years(activity)[2023 - 1970].performClick()
                assertEquals("September 2023", monthTitle(activity))
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val bounds = Rect(0, 0, title.width, title.height)
                scrollView.offsetDescendantRectToMyCoords(title, bounds)
                assertTrue("the title is in view", bounds.top >= scrollView.scrollY &&
                        bounds.bottom <= scrollView.scrollY + scrollView.height)
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp", fontScale = 2.0f)
    fun aWrappedMonthTitleKeepsItsYearInView() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val title = activity.findViewById<TextView>(R.id.search_date_month_text_view)
                assertEquals("September 2026 wraps here", 2, title.lineCount)
                assertTrue(title.layout.height <= title.height)
            }
        }
    }

    @Test
    fun tappingTheCheckedChoiceKeepsItChecked() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                val before = activity.findViewById<Chip>(R.id.search_date_before_chip)
                before.performClick()
                before.performClick()
                assertTrue(before.isChecked)
                chip(activity, "Amount").performClick()
                val out = activity.findViewById<Chip>(R.id.search_amount_out_chip)
                out.performClick()
                out.performClick()
                assertTrue(out.isChecked)
            }
        }
    }

    @Test
    fun theMonthArrowsAreLabeled() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                assertEquals("Previous month", activity.findViewById<View>(R.id.search_date_previous_button).contentDescription)
                assertEquals("Next month", activity.findViewById<View>(R.id.search_date_next_button).contentDescription)
            }
        }
    }

    @Test
    fun aPresetPutsTheFocusBackOnFrom() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                day(activity, "5").performClick()
                assertTrue(activity.findViewById<View>(R.id.search_date_to_box).isSelected)
                activity.findViewById<View>(R.id.search_date_this_month_chip).performClick()
                assertTrue(activity.findViewById<View>(R.id.search_date_from_box).isSelected)
                assertFalse(activity.findViewById<View>(R.id.search_date_to_box).isSelected)
                day(activity, "3").performClick()
                assertDates(activity, "2026-09-03", "2026-09-30")
            }
        }
    }

    @Test
    fun tappingABoxFocusesItAndShowsItsMonth() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                // On or after has one box, never shown focused
                assertFalse(activity.findViewById<View>(R.id.search_date_from_box).isSelected)
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                // both boxes empty, so neither tap moves the month, which is not today's
                activity.findViewById<View>(R.id.search_date_next_button).performClick()
                activity.findViewById<View>(R.id.search_date_to_box).performClick()
                assertTrue(activity.findViewById<View>(R.id.search_date_to_box).isSelected)
                assertEquals(ThemeEngine.getTheme().hintTextColor, activity.findViewById<TextView>(R.id.search_date_to_text_view).currentTextColor)
                activity.findViewById<View>(R.id.search_date_from_box).performClick()
                assertTrue(activity.findViewById<View>(R.id.search_date_from_box).isSelected)
                assertEquals("October 2026", monthTitle(activity))
                activity.findViewById<View>(R.id.search_date_previous_button).performClick()
                day(activity, "5").performClick()
                activity.findViewById<View>(R.id.search_date_next_button).performClick()
                assertEquals("October 2026", monthTitle(activity))
                day(activity, "7").performClick()
                assertDates(activity, "2026-09-05", "2026-10-07")
                assertEquals(ThemeEngine.getTheme().textColorPrimary, activity.findViewById<TextView>(R.id.search_date_from_text_view).currentTextColor)
                activity.findViewById<View>(R.id.search_date_from_box).performClick()
                assertEquals("September 2026", monthTitle(activity))
                assertTrue(activity.findViewById<View>(R.id.search_date_from_box).isSelected)
                day(activity, "8").performClick()
                assertDates(activity, "2026-09-08", "2026-10-07")
                activity.findViewById<View>(R.id.search_date_to_box).performClick()
                assertEquals("October 2026", monthTitle(activity))
                activity.findViewById<View>(R.id.search_date_previous_button).performClick()
                activity.findViewById<View>(R.id.search_date_previous_button).performClick()
                assertEquals("August 2026", monthTitle(activity))
            }
        }
    }

    @Test
    fun theDaysBetweenTheEndsAreShadedAndTheEndsSelected() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                day(activity, "12").performClick()
                day(activity, "9").performClick()
                val accent = ThemedDialog.getAccentColor()
                val onAccent = ThemeEngine.getTheme().getBestTextColor(accent)
                val primary = ThemeEngine.getTheme().textColorPrimary
                assertTrue("the two text colors differ, or the check below proves nothing", onAccent != primary)
                for (number in 1..30) {
                    val cell = day(activity, number.toString())
                    val end = number == 9 || number == 12
                    assertEquals("day " + number, end, cell.isSelected)
                    assertEquals("day " + number + " text", if (end) onAccent else primary, cell.currentTextColor)
                    val inside = number == 10 || number == 11
                    val drawn = end || inside || number == 17
                    assertEquals("day " + number + " background", drawn, underRipple(cell) != null)
                    if (end || inside) {
                        val fill = (underRipple(cell) as GradientDrawable).color!!.defaultColor
                        assertEquals("day " + number + " fill", if (end) accent else ColorUtils.setAlphaComponent(accent, 0x3D), fill)
                    }
                }
                val ring = underRipple(day(activity, "17")) as GradientDrawable
                assertEquals(0, ring.color!!.defaultColor)
                assertEquals(accent, shadowOf(ring).strokeColor)
                // today inside a range keeps the shading under its ring
                pickPreset(activity, R.id.search_date_this_month_chip)
                val today = underRipple(day(activity, "17"))
                assertTrue(today is LayerDrawable)
                assertEquals(2, (today as LayerDrawable).numberOfLayers)
                val fill = (today.getDrawable(0) as GradientDrawable).color!!.defaultColor
                assertEquals(ColorUtils.setAlphaComponent(accent, 0x3D), fill)
                assertEquals(accent, shadowOf(today.getDrawable(1) as GradientDrawable).strokeColor)
            }
        }
    }

    @Test
    fun theDateBoxesDaysAndYearsDrawAKeyboardFocusBefore26() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                assertTrue(activity.findViewById<View>(R.id.search_date_from_box).background is RippleDrawable)
                assertTrue(activity.findViewById<View>(R.id.search_date_to_box).background is RippleDrawable)
                assertTrue(day(activity, "3").background is RippleDrawable)
                activity.findViewById<View>(R.id.search_date_month_text_view).performClick()
                assertTrue(years(activity)[2025 - 1970].background is RippleDrawable)
            }
        }
    }

    @Test
    fun aResultRowTakesNoKeyboardFocusWhileAnEditorIsOpen() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        dateFixture()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "5 results")
                val list = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()!!
                var row: View? = null
                var i = 0
                while (row == null) {
                    if (list.adapter!!.getItemViewType(i) == TransactionHeaderCursor.TYPE_ITEM) {
                        row = list.findViewHolderForAdapterPosition(i)!!.itemView
                    }
                    i++
                }
                chip(activity, "Date").performClick()
                assertFalse(row.requestFocus())
                assertFalse(list.requestFocus())
                activity.findViewById<View>(R.id.search_rail_chip_group).performClick()
                assertNull(editor(activity))
                assertTrue(row.requestFocus())
            }
        }
    }

    @Test
    fun doneShowsOnlyForBetweenAndClosesTheEditor() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                val done = activity.findViewById<View>(R.id.search_date_done_button)
                assertEquals(View.GONE, done.visibility)
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                assertEquals(View.VISIBLE, done.visibility)
                day(activity, "3").performClick()
                day(activity, "4").performClick()
                done.performClick()
                assertNull(editor(activity))
                assertDates(activity, "2026-09-03", "2026-09-04")
            }
        }
    }

    @Test
    fun clearUnsetsTheDatesAndCloses() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val date = chip(activity, "Date")
                date.performClick()
                activity.findViewById<View>(R.id.search_date_this_year_chip).performClick()
                assertDates(activity, "2026-01-01", "2026-12-31")
                activity.findViewById<View>(R.id.search_clear_button).performClick()
                assertDates(activity, null, null)
                assertNull(editor(activity))
                assertEquals("Date", date.text.toString())
                assertNull(date.contentDescription)
            }
        }
    }

    @Test
    fun eachPresetSetsBetweenWithItsRangeAndCountsItsRows() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        dateFixture()
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitSummary(activity, "5 results")
                val date = chip(activity, "Date")
                date.performClick()
                pickPreset(activity, R.id.search_date_last_month_chip)
                assertDates(activity, "2026-08-01", "2026-08-31")
                assertTrue(activity.findViewById<Chip>(R.id.search_date_between_chip).isChecked)
                assertEquals("August 2026", monthTitle(activity))
                assertEquals("Last month", date.text.toString())
                // Aug 31 at 23:59:59
                awaitSummary(activity, "1 result")
                pickPreset(activity, R.id.search_date_this_month_chip)
                assertDates(activity, "2026-09-01", "2026-09-30")
                assertEquals("September 2026", monthTitle(activity))
                assertEquals("This month", date.text.toString())
                awaitSummary(activity, "3 results")
                // Aug 19 to today, the 17th
                pickPreset(activity, R.id.search_date_last_30_days_chip)
                assertDates(activity, "2026-08-19", "2026-09-17")
                assertEquals("August 2026", monthTitle(activity))
                assertEquals("Last 30 days", date.text.toString())
                // Aug 31, Sep 1 and Sep 10
                awaitSummary(activity, "3 results")
                pickPreset(activity, R.id.search_date_this_year_chip)
                assertDates(activity, "2026-01-01", "2026-12-31")
                assertEquals("January 2026", monthTitle(activity))
                assertEquals("This year", date.text.toString())
                awaitSummary(activity, "5 results")
            }
        }
    }

    @Test
    fun withJalaliTheMonthAndYearPresetsAreJalaliOnes() = JalaliInTehran.run {
        pinToday(2026, 4, 5)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                pickPreset(activity, R.id.search_date_this_month_chip)
                assertDates(activity, "2026-03-21", "2026-04-20")
                pickPreset(activity, R.id.search_date_last_month_chip)
                assertDates(activity, "2026-02-20", "2026-03-20")
                pickPreset(activity, R.id.search_date_this_year_chip)
                assertDates(activity, "2026-03-21", "2027-03-20")
            }
        }
    }

    @Test
    fun aRangeEqualToAPresetShowsThatPresetAsSelected() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val date = chip(activity, "Date")
                date.performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                // picked backwards
                day(activity, "30").performClick()
                day(activity, "1").performClick()
                assertEquals(Arrays.asList(true, false, false, false), checkedPresets(activity))
                assertEquals("This month", date.text.toString())
                // From takes it, To keeps the 1st
                day(activity, "2").performClick()
                assertEquals(Arrays.asList(false, false, false, false), checkedPresets(activity))
                assertEquals("Sep 1 to Sep 2", date.text.toString())
            }
        }
    }

    @Test
    fun thisMonthAndLastMonthFollowTheFirstDayOfMonthBeforeAndAfterThatDay() {
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                pinToday(2026, 9, 10)
                pickPreset(activity, R.id.search_date_this_month_chip)
                assertDates(activity, "2026-08-15", "2026-09-14")
                pickPreset(activity, R.id.search_date_last_month_chip)
                assertDates(activity, "2026-07-15", "2026-08-14")
                pinToday(2026, 9, 20)
                pickPreset(activity, R.id.search_date_this_month_chip)
                assertDates(activity, "2026-09-15", "2026-10-14")
                pickPreset(activity, R.id.search_date_last_month_chip)
                assertDates(activity, "2026-08-15", "2026-09-14")
                pinToday(2027, 1, 3)
                pickPreset(activity, R.id.search_date_this_month_chip)
                assertDates(activity, "2026-12-15", "2027-01-14")
                pickPreset(activity, R.id.search_date_last_month_chip)
                assertDates(activity, "2026-11-15", "2026-12-14")
            }
        }
    }

    @Test
    fun lastThirtyDaysAndThisYearAcrossAYearEnd() {
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                pinToday(2027, 1, 10)
                pickPreset(activity, R.id.search_date_last_30_days_chip)
                assertDates(activity, "2026-12-12", "2027-01-10")
                pickPreset(activity, R.id.search_date_this_year_chip)
                assertDates(activity, "2027-01-01", "2027-12-31")
            }
        }
    }

    @Test
    fun theGridStartsOnSundayWhenTheWeekDoes() {
        PreferenceManager.setCurrentFirstDayOfWeek(Calendar.SUNDAY)
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                assertEquals(Arrays.asList("S", "M", "T", "W", "T", "F", "S"), weekdayInitials(activity))
                // Sep 1 2026 is a Tuesday
                assertEquals("1", gridCell(activity, 1, 2).text.toString())
                assertEquals("Tuesday, September 1, 2026", gridCell(activity, 1, 2).contentDescription.toString())
                assertEquals("", gridCell(activity, 1, 1).text.toString())
                assertEquals("6", gridCell(activity, 2, 0).text.toString())
            }
        }
    }

    @Test
    fun theGridStartsOnMondayWhenTheWeekDoes() {
        PreferenceManager.setCurrentFirstDayOfWeek(Calendar.MONDAY)
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                assertEquals(Arrays.asList("M", "T", "W", "T", "F", "S", "S"), weekdayInitials(activity))
                assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, gridCell(activity, 0, 0).importantForAccessibility)
                assertEquals("1", gridCell(activity, 1, 1).text.toString())
                assertEquals("", gridCell(activity, 1, 0).text.toString())
                assertEquals("7", gridCell(activity, 2, 0).text.toString())
            }
        }
    }

    @Test
    @Config(qualifiers = "fa")
    fun underPersianTheStoredDaysStayAsciiAndTheCountHolds() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale("fa"))
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        dateFixture()
        pinToday(2026, 9, 17)
        try {
            ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    await("every row") { listItemCount(activity) == 5 }
                    chip(activity, activity.getString(R.string.search_type_date)).performClick()
                    activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                    // Persian 1 and 30, as the grid draws them
                    day(activity, "۱").performClick()
                    day(activity, "۳۰").performClick()
                    val filter = search(activity).getFilter()!!
                    assertTrue(filter.getDateFrom(), filter.getDateFrom()!!.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
                    assertDates(activity, "2026-09-01", "2026-09-30")
                    await("Sep 1, Sep 10 and Sep 30") { listItemCount(activity) == 3 }
                    awaitSummary(activity, "۳")
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "fa")
    fun underPersianEveryWeekRowIsTheSameHeight() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale("fa"))
        // Oct 2026 has blanks in its first and last rows, and row 2 has none
        pinToday(2026, 10, 17)
        try {
            ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    chip(activity, activity.getString(R.string.search_type_date)).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    val grid = activity.findViewById<ViewGroup>(R.id.search_date_grid)
                    for (row in 1..6) {
                        assertEquals("row " + row, grid.getChildAt(2).height, grid.getChildAt(row).height)
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "my-w320dp", fontScale = 2.0f)
    fun underBurmeseAtTheLargestFontEveryCellFitsItsText() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale("my"))
        pinToday(2026, 9, 17)
        try {
            ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    chip(activity, "Date").performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    for (row in 0..6) {
                        for (column in 0 until 7) {
                            val cell = gridCell(activity, row, column)
                            if (cell.length() > 0) {
                                assertTrue("row " + row + " column " + column, cell.layout.height <= cell.height)
                            }
                        }
                    }
                    activity.findViewById<View>(R.id.search_date_month_text_view).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    for (year in years(activity)) {
                        assertTrue(year.text.toString(), year.layout.height <= year.height)
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun tappingTheMonthTitleListsTheYearsAndAPickKeepsTheMonth() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> chip(activity, "Date").performClick() }
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals("September 2026, pick a year", activity.findViewById<View>(R.id.search_date_month_text_view).contentDescription.toString())
                assertTrue("the title is a 48dp target", activity.findViewById<View>(R.id.search_date_month_text_view).height >=
                        Math.round(48 * activity.resources.displayMetrics.density))
                assertTrue("a day is a 44dp target", gridCell(activity, 2, 0).height >=
                        Math.round(44 * activity.resources.displayMetrics.density))
                activity.findViewById<View>(R.id.search_date_month_text_view).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(View.GONE, activity.findViewById<View>(R.id.search_date_grid).visibility)
                val years = years(activity)
                assertEquals("1970 to 2036", 67, years.size)
                assertEquals("1970", years[0].text.toString())
                assertEquals("2036", years[66].text.toString())
                val shown = years[2026 - 1970]
                assertTrue("a year is a 48dp target", shown.height >=
                        Math.round(48 * activity.resources.displayMetrics.density))
                assertTrue(shown.isSelected)
                val accent = ThemedDialog.getAccentColor()
                assertEquals(ThemeEngine.getTheme().getBestTextColor(accent), shown.currentTextColor)
                assertEquals(accent, (underRipple(shown) as GradientDrawable).color!!.defaultColor)
                val other = years[2025 - 1970]
                assertFalse(other.isSelected)
                assertNull(underRipple(other))
                assertEquals(ThemeEngine.getTheme().textColorPrimary, other.currentTextColor)
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val bounds = Rect(0, 0, shown.width, shown.height)
                scrollView.offsetDescendantRectToMyCoords(shown, bounds)
                assertTrue("the list opened scrolled down", scrollView.scrollY > 0)
                assertTrue("the year on screen is in view", bounds.top >= scrollView.scrollY &&
                        bounds.bottom <= scrollView.scrollY + scrollView.height)
                years[2023 - 1970].performClick()
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.search_date_grid).visibility)
                assertEquals(View.GONE, activity.findViewById<View>(R.id.search_date_year_list).visibility)
                assertEquals("September 2023", monthTitle(activity))
                assertEquals("September 2023, pick a year", activity.findViewById<View>(R.id.search_date_month_text_view).contentDescription.toString())
                // Sep 1 2023 is a Friday, under the default Monday start
                assertEquals("1", gridCell(activity, 1, 4).text.toString())
                // the list still ends ten years after this one, not after the year picked
                activity.findViewById<View>(R.id.search_date_month_text_view).performClick()
                assertEquals(67, years(activity).size)
                assertTrue(years(activity)[2023 - 1970].isSelected)
            }
        }
    }

    @Test
    fun theDateChipReadsAPresetOrTheDaysWithTheYearOnlyWhenNotThisOne() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val date = chip(activity, "Date")
                val filter = search(activity).getFilter()!!
                filter.setDates("2026-09-01", null)
                search(activity).onFilterChanged()
                assertEquals("Sep 1 or later", date.text.toString())
                filter.setDates(null, "2026-09-30")
                search(activity).onFilterChanged()
                assertEquals("Sep 30 or earlier", date.text.toString())
                filter.setDates("2026-09-02", "2026-09-30")
                search(activity).onFilterChanged()
                assertEquals("Sep 2 to Sep 30", date.text.toString())
                assertEquals("Date, Sep 2 to Sep 30", date.contentDescription.toString())
                filter.setDates("2026-12-31", "2026-01-01")
                search(activity).onFilterChanged()
                assertEquals("This year", date.text.toString())
                filter.setDates("2025-12-31", "2026-01-02")
                search(activity).onFilterChanged()
                assertEquals("Dec 31, 2025 to Jan 2", date.text.toString())
                filter.setDates(null, "2027-03-04")
                search(activity).onFilterChanged()
                assertEquals("Mar 4, 2027 or earlier", date.text.toString())
            }
        }
    }

    @Test
    fun anOpenDateEditorKeepsItsChoiceItsSingleEndItsMonthAndTheFilterThroughARecreate() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                day(activity, "10").performClick()
                activity.findViewById<View>(R.id.search_date_next_button).performClick()
                assertDates(activity, null, null)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(editor(activity) is DateSearchEditorFragment)
                assertTrue(activity.findViewById<Chip>(R.id.search_date_between_chip).isChecked)
                assertEquals("Sep 10, 2026", boxText(activity, R.id.search_date_from_text_view))
                assertEquals("Pick a date", boxText(activity, R.id.search_date_to_text_view))
                assertTrue(activity.findViewById<View>(R.id.search_date_to_box).isSelected)
                assertEquals("October 2026", monthTitle(activity))
                assertDates(activity, null, null)
                day(activity, "5").performClick()
                assertDates(activity, "2026-09-10", "2026-10-05")
                activity.findViewById<View>(R.id.search_date_month_text_view).performClick()
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertDates(activity, "2026-09-10", "2026-10-05")
                assertTrue(railTexts(activity).contains("Sep 10 to Oct 5"))
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.search_date_year_list).visibility)
                assertEquals(View.GONE, activity.findViewById<View>(R.id.search_date_grid).visibility)
                assertTrue(years(activity)[2026 - 1970].isSelected)
                assertTrue(activity.findViewById<View>(R.id.search_date_from_box).isSelected)
                assertEquals("Oct 5, 2026", boxText(activity, R.id.search_date_to_text_view))
            }
        }
    }

    @Test
    fun reopeningTheDateEditorShowsTheSetDays() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val date = chip(activity, "Date")
                val filter = search(activity).getFilter()!!
                filter.setDates(null, "2025-03-04")
                search(activity).onFilterChanged()
                date.performClick()
                assertTrue(activity.findViewById<Chip>(R.id.search_date_before_chip).isChecked)
                assertEquals("Mar 4, 2025", boxText(activity, R.id.search_date_from_text_view))
                assertEquals("March 2025", monthTitle(activity))
                assertTrue(day(activity, "4").isSelected)
            }
        }
    }

    @Test
    fun reopeningTheDateEditorOnOnOrAfterShowsTheSetDay() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val date = chip(activity, "Date")
                val filter = search(activity).getFilter()!!
                filter.setDates("2025-03-04", null)
                search(activity).onFilterChanged()
                date.performClick()
                assertTrue(activity.findViewById<Chip>(R.id.search_date_after_chip).isChecked)
                assertEquals("Mar 4, 2025", boxText(activity, R.id.search_date_from_text_view))
                assertEquals("March 2025", monthTitle(activity))
                assertTrue(day(activity, "4").isSelected)
                activity.findViewById<View>(R.id.search_date_before_chip).performClick()
                assertDates(activity, null, "2025-03-04")
            }
        }
    }

    @Test
    fun reopeningTheDateEditorOnARangeShowsBetweenWithBothEnds() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val date = chip(activity, "Date")
                val filter = search(activity).getFilter()!!
                filter.setDates("2026-09-10", "2026-10-05")
                search(activity).onFilterChanged()
                date.performClick()
                assertTrue(activity.findViewById<Chip>(R.id.search_date_between_chip).isChecked)
                assertEquals("Sep 10, 2026", boxText(activity, R.id.search_date_from_text_view))
                assertEquals("Oct 5, 2026", boxText(activity, R.id.search_date_to_text_view))
                assertEquals("September 2026", monthTitle(activity))
                assertTrue(day(activity, "10").isSelected)
            }
        }
    }

    @Test
    fun theDateChipShowsWhenEveryOtherRuleHides() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        fixtureWithNothingToPick()
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitRail(activity)
                assertEquals(Arrays.asList(true, false, false, false), visibleTypes(activity))
                val date = chip(activity, "Date")
                assertEquals(View.VISIBLE, date.visibility)
                assertEquals(R.drawable.ic_date_range_black_24dp, iconResource(date))
            }
        }
    }

    @Test
    fun aTallDateEditorScrollsInsideThePanelWithClearAndDoneInIt() {
        pinToday(2026, 9, 17)
        ActivityScenario.launch(SearchActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                chip(activity, "Date").performClick()
                activity.findViewById<View>(R.id.search_date_between_chip).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val scrollView = activity.findViewById<ScrollView>(R.id.search_date_scroll_view)
                val panel = activity.findViewById<View>(R.id.search_editor_panel)
                val strip = activity.findViewById<View>(R.id.search_strip)
                assertTrue("the editor is taller than its room", scrollView.getChildAt(0).height > scrollView.height)
                val panelAt = centerOf(panel)
                val panelTop = panelAt[1] - panel.height / 2
                val panelBottom = panelTop + panel.height
                assertTrue("the panel stays under the strip", panelTop >= centerOf(strip)[1] + strip.height / 2)
                for (id in intArrayOf(R.id.search_clear_button, R.id.search_date_done_button)) {
                    val button = activity.findViewById<View>(id)
                    val at = centerOf(button)
                    assertTrue(at[1] - button.height / 2 >= panelTop)
                    assertTrue(at[1] + button.height / 2 <= panelBottom)
                }
            }
        }
    }

    /**
     * Euro rows on Aug 31 at 23:59:59, Sep 1 at midnight, Sep 10, Sep 30 at 23:59:59 and Oct 1 at
     * midnight, all in 2026.
     */
    private fun dateFixture() {
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        for (date in arrayOf("2026-08-31 23:59:59", "2026-09-01 00:00:00",
                "2026-09-10 12:00:00", "2026-09-30 23:59:59", "2026-10-01 00:00:00")) {
            fixture.dated(euro, date)
        }
    }

    /**
     * In touch mode a tapped year cannot take focus.
     */
    private fun enterTouchMode(activity: SearchActivity) {
        try {
            val root = View::class.java.getMethod("getViewRootImpl").invoke(activity.window.decorView)
            val ensure = root.javaClass.getDeclaredMethod("ensureTouchMode", Boolean::class.javaPrimitiveType)
            ensure.isAccessible = true
            ensure.invoke(root, true)
        } catch (e: ReflectiveOperationException) {
            throw AssertionError(e)
        }
        assertTrue(activity.window.decorView.isInTouchMode)
    }

    private fun pinToday(year: Int, month: Int, day: Int) {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month - 1, day, 12, 0)
        DateSearchEditorFragment.sToday = calendar.timeInMillis
    }

    private fun assertDates(activity: SearchActivity, from: String?, to: String?) {
        val filter = search(activity).getFilter()!!
        assertEquals(from, filter.getDateFrom())
        assertEquals(to, filter.getDateTo())
    }

    private fun pickPreset(activity: SearchActivity, id: Int) {
        activity.findViewById<View>(id).performClick()
        assertTrue(activity.findViewById<Chip>(id).isChecked)
    }

    private fun checkedPresets(activity: SearchActivity): List<Boolean> {
        val checked: MutableList<Boolean> = ArrayList()
        for (id in intArrayOf(R.id.search_date_this_month_chip, R.id.search_date_last_month_chip,
                R.id.search_date_last_30_days_chip, R.id.search_date_this_year_chip)) {
            checked.add(activity.findViewById<Chip>(id).isChecked)
        }
        return checked
    }

    private fun monthTitle(activity: SearchActivity): String {
        return activity.findViewById<TextView>(R.id.search_date_month_text_view).text.toString()
    }

    private fun boxText(activity: SearchActivity, id: Int): String {
        return activity.findViewById<TextView>(id).text.toString()
    }

    private fun gridCell(activity: SearchActivity, row: Int, column: Int): TextView {
        val grid = activity.findViewById<ViewGroup>(R.id.search_date_grid)
        return (grid.getChildAt(row) as ViewGroup).getChildAt(column) as TextView
    }

    private fun weekdayInitials(activity: SearchActivity): List<String> {
        val initials: MutableList<String> = ArrayList()
        for (column in 0 until 7) {
            initials.add(gridCell(activity, 0, column).text.toString())
        }
        return initials
    }

    private fun day(activity: SearchActivity, text: String): TextView {
        for (row in 1..6) {
            for (column in 0 until 7) {
                val cell = gridCell(activity, row, column)
                if (cell.text.toString().equals(text)) {
                    return cell
                }
            }
        }
        throw AssertionError("no day reads " + text)
    }

    /**
     * Steps back from September 2026 to a year that is not today's.
     */
    private fun showDecember2025(activity: SearchActivity) {
        val previous = activity.findViewById<View>(R.id.search_date_previous_button)
        for (i in 0 until 9) {
            previous.performClick()
        }
        assertEquals("December 2025", monthTitle(activity))
    }

    /**
     * A date view's own drawing, under the ripple that draws its keyboard focus, or null.
     */
    private fun underRipple(view: View): Drawable? {
        val ripple = view.background as RippleDrawable
        return if (ripple.getId(0) == android.R.id.mask) null else ripple.getDrawable(0)
    }

    private fun years(activity: SearchActivity): List<TextView> {
        val list = activity.findViewById<ViewGroup>(R.id.search_date_year_list)
        val years: MutableList<TextView> = ArrayList()
        for (row in 0 until list.childCount) {
            val line = list.getChildAt(row) as ViewGroup
            for (column in 0 until line.childCount) {
                if (line.getChildAt(column) is TextView) {
                    years.add(line.getChildAt(column) as TextView)
                }
            }
        }
        return years
    }

    /**
     * Euro rows out 10, 25.50 and 40, and in 25.50, 50 and 100.
     */
    private fun amountFixture() {
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        for (money in longArrayOf(1000L, 2550L, 4000L)) {
            fixture.money(euro, Contract.Direction.EXPENSE, money)
        }
        for (money in longArrayOf(2550L, 5000L, 10000L)) {
            fixture.money(euro, Contract.Direction.INCOME, money)
        }
    }

    private fun assertAmount(activity: SearchActivity, op: SearchFilter.AmountOp, side: SearchFilter.AmountSide, amount: String, amountTo: String?) {
        val filter = search(activity).getFilter()!!
        assertEquals(op, filter.getAmountOp())
        assertEquals(side, filter.getAmountSide())
        assertEquals(BigDecimal(amount), filter.getAmount())
        assertEquals(if (amountTo != null) BigDecimal(amountTo) else null, filter.getAmountTo())
    }

    private fun amountField(activity: SearchActivity): EditText {
        return activity.findViewById(R.id.search_amount_edit_text)
    }

    private fun amountToField(activity: SearchActivity): EditText {
        return activity.findViewById(R.id.search_amount_to_edit_text)
    }

    private fun amountOpChip(activity: SearchActivity): Chip {
        return activity.findViewById(R.id.search_amount_op_chip)
    }

    private fun latestDialog(): AlertDialog {
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue("the last dialog shown is not the op list", dialog is AlertDialog)
        return dialog as AlertDialog
    }

    private fun items(list: ListView): List<String> {
        val items: MutableList<String> = ArrayList()
        for (i in 0 until list.adapter.count) {
            items.add(list.adapter.getItem(i).toString())
        }
        return items
    }

    /**
     * Taps the op chip and returns the list it opened, failing if no list showed.
     */
    private fun openOpList(activity: SearchActivity): AlertDialog {
        val before = ShadowDialog.getLatestDialog()
        assertTrue("no list is open before the tap", before == null || !before.isShowing)
        amountOpChip(activity).performClick()
        val dialog = latestDialog()
        assertTrue(dialog.isShowing)
        return dialog
    }

    /**
     * Opens the op list from the op chip and taps the row that reads name.
     */
    private fun pickAmountOp(activity: SearchActivity, name: String) {
        val list = openOpList(activity).listView
        val position = items(list).indexOf(name)
        assertTrue(name + " is in the op list", position >= 0)
        list.performItemClick(list, position, list.adapter.getItemId(position))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun inputMethodManager(activity: SearchActivity): InputMethodManager {
        return activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    }

    /**
     * Food with one row, Groceries under it with two and Dining under it with one, Salary with
     * one, the fixture's own Misc with one, and an untaxed transfer between two wallets.
     */
    private fun categoryFixture(): Map<String, Long> {
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        val savings = fixture.wallet("Savings", false)
        val ids: MutableMap<String, Long> = HashMap()
        ids["Food"] = fixture.category("Food", Contract.CategoryType.EXPENSE, null, ICON)
        ids["Groceries"] = fixture.category("Groceries", Contract.CategoryType.EXPENSE, ids["Food"], ICON)
        ids["Dining"] = fixture.category("Dining", Contract.CategoryType.EXPENSE, ids["Food"], ICON)
        ids["Salary"] = fixture.category("Salary", Contract.CategoryType.INCOME, null, ICON)
        for (name in arrayOf("Food", "Groceries", "Groceries", "Dining", "Salary")) {
            fixture.transaction(euro, ids[name]!!, null, true)
        }
        fixture.transaction(euro, null, true)
        fixture.transfer(euro, savings, 0L, null)
        return ids
    }

    private fun idsOf(ids: Map<String, Long>, vararg names: String): Set<Long> {
        val picked: MutableSet<Long> = HashSet()
        for (name in names) {
            picked.add(ids[name]!!)
        }
        return picked
    }

    /**
     * The names, then the eleven system categories, which every fresh database holds.
     */
    private fun withSystem(vararg names: String): List<String> {
        val all: MutableList<String> = ArrayList(Arrays.asList(*names))
        all.addAll(Arrays.asList("Credit", "Credit paid", "Debt", "Debt paid", "Deposit",
                "Interest paid", "Interest received", "Tax", "Transfer", "Transfer tax", "Withdraw"))
        return all
    }

    private fun openCategoryEditor(activity: SearchActivity): Chip {
        awaitRail(activity)
        val category = chip(activity, "Category")
        category.performClick()
        await("the category rows") { !rowNames(activity).isEmpty() }
        return category
    }

    private fun iconResource(chip: Chip): Int {
        return shadowOf(chip.chipIcon).createdFromResId
    }

    private fun tabs(activity: SearchActivity): TabLayout {
        return activity.findViewById(R.id.search_category_tab_layout)
    }

    private fun expand(activity: SearchActivity, name: String) {
        row(activity, name).findViewById<View>(R.id.search_row_expand_image_view).performClick()
    }

    private fun checkedState(activity: SearchActivity, name: String): Int {
        return row(activity, name).findViewById<MaterialCheckBox>(R.id.search_row_check_box).checkedState
    }

    private fun assertDashDrawn(activity: SearchActivity, name: String) {
        val box = row(activity, name).findViewById<MaterialCheckBox>(R.id.search_row_check_box)
        assertEquals(com.google.android.material.R.drawable.mtrl_checkbox_button,
                shadowOf(box.buttonDrawable).createdFromResId)
        assertEquals(com.google.android.material.R.drawable.mtrl_checkbox_button_icon,
                shadowOf(box.buttonIconDrawable).createdFromResId)
    }

    private fun headings(activity: SearchActivity): List<String> {
        val rows = listRows(activity)
        val headings: MutableList<String> = ArrayList()
        for (i in 0 until rows.childCount) {
            if (rows.getChildAt(i) is TextView) {
                headings.add((rows.getChildAt(i) as TextView).text.toString())
            }
        }
        return headings
    }

    /**
     * One wallet, no transfer, no person on anything and every row confirmed.
     */
    private fun fixtureWithNothingToPick(): Fixture {
        val fixture = Fixture()
        fixture.mWallet = fixture.wallet("Euro", false)
        fixture.person("Alice")
        fixture.transaction(fixture.mWallet, null, true)
        return fixture
    }

    /**
     * Two wallets and an unconfirmed row with a person on it.
     */
    private fun fixtureThatHidesNothing() {
        val fixture = Fixture()
        val euro = fixture.wallet("Euro", false)
        fixture.wallet("Savings", false)
        fixture.transaction(euro, "<" + fixture.person("Alice") + ">", false)
    }

    /**
     * Opens Status and picks Confirmed, which leaves the editor open.
     */
    private fun setStatusConfirmed(activity: SearchActivity): Chip {
        val status = chip(activity, "Status")
        status.performClick()
        activity.findViewById<View>(R.id.search_status_confirmed_radio_button).performClick()
        assertEquals("Confirmed", status.text.toString())
        return status
    }

    private fun railTexts(activity: SearchActivity): List<String> {
        val rail = activity.findViewById<ChipGroup>(R.id.search_rail_chip_group)
        val texts: MutableList<String> = ArrayList()
        for (i in 0 until rail.childCount) {
            texts.add((rail.getChildAt(i) as Chip).text.toString())
        }
        return texts
    }

    private fun chip(activity: SearchActivity, text: String): Chip {
        val rail = activity.findViewById<ChipGroup>(R.id.search_rail_chip_group)
        for (i in 0 until rail.childCount) {
            val chip = rail.getChildAt(i) as Chip
            if (chip.text.toString().equals(text)) {
                return chip
            }
        }
        throw AssertionError("no chip reads " + text)
    }

    /**
     * Whether the Text, People, Status and Wallet chips show, in that order, with nothing set.
     */
    private fun visibleTypes(activity: SearchActivity): List<Boolean> {
        val visible: MutableList<Boolean> = ArrayList()
        for (type in arrayOf("Text", "People", "Status", "Wallet")) {
            visible.add(chip(activity, type).visibility == View.VISIBLE)
        }
        return visible
    }

    private fun listRows(activity: SearchActivity): ViewGroup {
        return activity.findViewById(R.id.search_list_linear_layout)
    }

    private fun rowNames(activity: SearchActivity): List<String> {
        val rows = listRows(activity)
        val names: MutableList<String> = ArrayList()
        for (i in 0 until rows.childCount) {
            val name: TextView? = rows.getChildAt(i).findViewById(R.id.search_row_name_text_view)
            if (name != null) {
                names.add(name.text.toString())
            }
        }
        return names
    }

    private fun row(activity: SearchActivity, name: String): View {
        val rows = listRows(activity)
        for (i in 0 until rows.childCount) {
            val row = rows.getChildAt(i)
            val nameView: TextView? = row.findViewById(R.id.search_row_name_text_view)
            if (nameView != null && nameView.text.toString().equals(name)) {
                return row
            }
        }
        throw AssertionError("no row reads " + name)
    }

    private fun rowCount(row: View): String {
        return row.findViewById<TextView>(R.id.search_row_count_text_view).text.toString()
    }

    private fun awaitRail(activity: SearchActivity) {
        await("the rail load") { search(activity).getRailResult() != null }
    }

    /**
     * Loaders run on a background thread and land on the main looper, which the test drives by
     * hand.
     */
    private fun await(what: String, condition: BooleanSupplier) {
        for (i in 0 until 200) {
            if (condition.getAsBoolean()) {
                break
            }
            shadowOf(Looper.getMainLooper()).idle()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
        }
        assertTrue("waited for " + what, condition.getAsBoolean())
    }

    /**
     * Rows written through the provider, in euro, under one expense category.
     */
    private class Fixture {

        private val mResolver: ContentResolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        private val mCategory: Long
        var mWallet = 0L

        init {
            val category = ContentValues()
            category.put(Contract.Category.NAME, "Misc")
            category.put(Contract.Category.ICON, ICON)
            category.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
            category.put(Contract.Category.SHOW_REPORT, true)
            mCategory = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        }

        fun wallet(name: String, archived: Boolean): Long {
            return wallet(name, "EUR", archived)
        }

        fun wallet(name: String, currency: String, archived: Boolean): Long {
            val values = ContentValues()
            values.put(Contract.Wallet.NAME, name)
            values.put(Contract.Wallet.ICON, ICON)
            values.put(Contract.Wallet.CURRENCY, currency)
            values.put(Contract.Wallet.START_MONEY, 0L)
            values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
            values.put(Contract.Wallet.ARCHIVED, archived)
            return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
        }

        fun person(name: String): Long {
            val values = ContentValues()
            values.put(Contract.Person.NAME, name)
            values.put(Contract.Person.ICON, ICON)
            return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_PEOPLE, values)!!)
        }

        fun category(name: String, type: Contract.CategoryType, parent: Long?, icon: String): Long {
            val values = ContentValues()
            values.put(Contract.Category.NAME, name)
            values.put(Contract.Category.ICON, icon)
            values.put(Contract.Category.TYPE, type.value)
            values.put(Contract.Category.SHOW_REPORT, true)
            values.put(Contract.Category.PARENT, parent)
            return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
        }

        fun transaction(wallet: Long, people: String?, confirmed: Boolean) {
            transaction(wallet, mCategory, people, confirmed)
        }

        fun transaction(wallet: Long, category: Long, people: String?, confirmed: Boolean) {
            insert(wallet, category, people, confirmed, Contract.Direction.EXPENSE, 200L, "2026-01-15 12:00:00")
        }

        fun money(wallet: Long, direction: Int, money: Long) {
            insert(wallet, mCategory, null, true, direction, money, "2026-01-15 12:00:00")
        }

        fun row(wallet: Long, money: Long, date: String): Long {
            return insert(wallet, mCategory, null, true, Contract.Direction.EXPENSE, money, date)
        }

        fun dated(wallet: Long, date: String) {
            insert(wallet, mCategory, null, true, Contract.Direction.EXPENSE, 200L, date)
        }

        private fun insert(wallet: Long, category: Long, people: String?, confirmed: Boolean, direction: Int, money: Long, date: String): Long {
            val values = ContentValues()
            values.put(Contract.Transaction.MONEY, money)
            values.put(Contract.Transaction.DATE, date)
            values.put(Contract.Transaction.DESCRIPTION, "Row")
            values.put(Contract.Transaction.CATEGORY_ID, category)
            values.put(Contract.Transaction.DIRECTION, direction)
            values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
            values.put(Contract.Transaction.WALLET_ID, wallet)
            values.put(Contract.Transaction.CONFIRMED, confirmed)
            values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
            values.put(Contract.Transaction.PEOPLE_IDS, people)
            return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
        }

        /** A tax above zero writes a third row, in the from wallet. */
        fun transfer(from: Long, to: Long, tax: Long, people: String?) {
            val values = ContentValues()
            values.put(Contract.Transfer.DESCRIPTION, "Moved")
            values.put(Contract.Transfer.DATE, "2026-01-15 12:00:00")
            values.put(Contract.Transfer.TRANSACTION_FROM_WALLET_ID, from)
            values.put(Contract.Transfer.TRANSACTION_FROM_MONEY, 1000L)
            values.put(Contract.Transfer.TRANSACTION_TO_WALLET_ID, to)
            values.put(Contract.Transfer.TRANSACTION_TO_MONEY, 1000L)
            values.put(Contract.Transfer.TRANSACTION_TAX_WALLET_ID, from)
            values.put(Contract.Transfer.TRANSACTION_TAX_MONEY, tax)
            values.put(Contract.Transfer.CONFIRMED, true)
            values.put(Contract.Transfer.COUNT_IN_TOTAL, true)
            values.put(Contract.Transfer.PEOPLE_IDS, people)
            mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)
        }
    }

    private fun search(activity: SearchActivity): SearchMultiPanelFragment {
        for (fragment in activity.supportFragmentManager.fragments) {
            if (fragment is SearchMultiPanelFragment) {
                return fragment
            }
        }
        throw AssertionError("no search fragment")
    }

    private fun editor(activity: SearchActivity): Fragment? {
        return search(activity).childFragmentManager.findFragmentById(R.id.search_editor_container)
    }

    private fun primaryPanel(activity: SearchActivity): ViewGroup {
        return activity.findViewById(R.id.primary_panel_constraint_layout)
    }

    private fun textChip(activity: SearchActivity): Chip {
        return activity.findViewById<ChipGroup>(R.id.search_rail_chip_group).getChildAt(2) as Chip
    }

    private fun listItemCount(activity: SearchActivity): Int {
        return activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()!!.adapter!!.itemCount
    }

    private fun centerOf(view: View): IntArray {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        assertTrue(view.width > 0 && view.height > 0)
        return intArrayOf(location[0] + view.width / 2, location[1] + view.height / 2)
    }

    private fun event(action: Int, at: IntArray): MotionEvent {
        val now = SystemClock.uptimeMillis()
        return MotionEvent.obtain(now, now, action, at[0].toFloat(), at[1].toFloat(), 0)
    }

    /**
     * The results arrive through a cursor loader on a background thread and land on the main
     * looper, which the test drives by hand. A restarted load leaves the last count on the strip
     * until it lands, so the wait is also for every load to have delivered.
     */
    private fun awaitSummary(activity: SearchActivity, count: String) {
        val strip = activity.findViewById<TextView>(R.id.search_summary_text_view)
        val loaders = LoaderManager.getInstance(search(activity))
        for (i in 0 until 200) {
            if (strip.text.toString().startsWith(count) && !loaders.hasRunningLoaders()) {
                break
            }
            shadowOf(Looper.getMainLooper()).idle()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
        }
        assertFalse("a load is still running", loaders.hasRunningLoaders())
        assertTrue("the strip reads \"" + strip.text + "\"", strip.text.toString().startsWith(count))
    }

    /**
     * One euro wallet with an expense for each description.
     */
    private fun insertExpenses(vararg descriptions: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolver = context.contentResolver
        val category = ContentValues()
        category.put(Contract.Category.NAME, "Misc")
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        category.put(Contract.Category.SHOW_REPORT, true)
        val categoryId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        val wallet = ContentValues()
        wallet.put(Contract.Wallet.NAME, "Euro")
        wallet.put(Contract.Wallet.ICON, ICON)
        wallet.put(Contract.Wallet.CURRENCY, "EUR")
        wallet.put(Contract.Wallet.START_MONEY, 0L)
        wallet.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        wallet.put(Contract.Wallet.ARCHIVED, false)
        val walletId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, wallet)!!)
        for (description in descriptions) {
            val values = ContentValues()
            values.put(Contract.Transaction.MONEY, 200L)
            values.put(Contract.Transaction.DATE, "2026-01-15 12:00:00")
            values.put(Contract.Transaction.DESCRIPTION, description)
            values.put(Contract.Transaction.CATEGORY_ID, categoryId)
            values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
            values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
            values.put(Contract.Transaction.WALLET_ID, walletId)
            values.put(Contract.Transaction.CONFIRMED, true)
            values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
            resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
        }
    }
}
