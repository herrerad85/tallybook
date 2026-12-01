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

package com.oriondev.moneywallet.ui.adapter.recycler

import android.app.Activity
import android.content.Context
import android.database.MatrixCursor
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView

import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowAccessibilityManager

import java.util.ArrayList
import java.util.Arrays

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * Each sort screen holds items numbered from 1 in that order, in a list attached to an activity so that
 * RecyclerView puts its own item delegate on the rows whenever accessibility is on.
 */
@RunWith(RobolectricTestRunner::class)
class ReorderAccessibilityDelegateTest {

    companion object {

        private val ALL_MOVES: List<Int> = Arrays.asList(R.id.action_move_to_top,
                R.id.action_move_up, R.id.action_move_down, R.id.action_move_to_bottom)
    }

    private lateinit var mController: ActivityController<Activity>
    private lateinit var mContext: Context
    private lateinit var mAccessibility: ShadowAccessibilityManager
    private lateinit var mRecyclerView: RecyclerView

    @Before
    fun setUp() {
        mController = Robolectric.buildActivity(Activity::class.java).setup()
        mContext = ContextThemeWrapper(mController.get(), R.style.MoneyWalletAppTheme)
        mAccessibility = shadowOf(mContext.getSystemService(AccessibilityManager::class.java))
        mRecyclerView = RecyclerView(mContext)
        mRecyclerView.layoutManager = LinearLayoutManager(mContext)
    }

    @After
    fun tearDown() {
        mController.close()
    }

    @Test
    fun eachRowOffersOnlyTheMovesItCanMakeAndKeepsItsPosition() {
        mAccessibility.setEnabled(true)
        attachRules(4)
        assertEquals(Arrays.asList(R.id.action_move_down, R.id.action_move_to_bottom), movesOn(rowAt(0)))
        assertEquals(ALL_MOVES, movesOn(rowAt(1)))
        assertEquals(Arrays.asList(R.id.action_move_to_top, R.id.action_move_up), movesOn(rowAt(3)))
        val info = rowAt(2).createAccessibilityNodeInfo()
        assertNotNull(info.collectionItemInfo)
        assertEquals(2, info.collectionItemInfo.rowIndex)
        assertTrue(rowAt(2).isFocusable)
    }

    @Test
    fun everyMoveSavesTheOrderOnScreen() {
        mAccessibility.setEnabled(true)
        val adapter = attachRules(4)
        move(1, R.id.action_move_up)
        assertEquals(Arrays.asList(2L, 1L, 3L, 4L), adapter.getSortedCategoryRuleIds())
        move(2, R.id.action_move_down)
        assertEquals(Arrays.asList(2L, 1L, 4L, 3L), adapter.getSortedCategoryRuleIds())
        move(3, R.id.action_move_to_top)
        assertEquals(Arrays.asList(3L, 2L, 1L, 4L), adapter.getSortedCategoryRuleIds())
        move(0, R.id.action_move_to_bottom)
        assertEquals(Arrays.asList(2L, 1L, 4L, 3L), adapter.getSortedCategoryRuleIds())
        for (position in 0 until 4) {
            val pattern = rowAt(position).findViewById<TextView>(R.id.primary_text_view)
            assertEquals("p" + adapter.getSortedCategoryRuleIds()[position], pattern.text.toString())
        }
    }

    /**
     * A row bound while accessibility was off loses its delegate on the way through the pool.
     * Turning a screen reader on afterwards must not cost it the moves.
     */
    @Test
    fun rowBoundWithAccessibilityOffKeepsItsMoves() {
        mAccessibility.setEnabled(false)
        val adapter = attachRules(4)
        mAccessibility.setEnabled(true)
        adapter.notifyDataSetChanged()
        idle()
        assertEquals(ALL_MOVES, movesOn(rowAt(1)))
    }

    @Test
    fun aMovedRowStaysOnScreenInAListLongerThanTheScreen() {
        mAccessibility.setEnabled(true)
        attachRules(30)
        move(2, R.id.action_move_to_bottom)
        assertEquals("p3", patternAt(29))
        move(29, R.id.action_move_to_top)
        assertEquals("p3", patternAt(0))
        move(1, R.id.action_move_up)
        assertEquals("p1", patternAt(0))
    }

    @Test
    fun aRowKeepsTheActionsEveryViewHas() {
        mAccessibility.setEnabled(true)
        attachRules(4)
        assertTrue(rowAt(1).createAccessibilityNodeInfo().isFocusable)
        assertTrue(rowAt(1).performAccessibilityAction(AccessibilityNodeInfo.ACTION_FOCUS, null))
        assertTrue(rowAt(1).isFocused)
    }

    @Test
    fun aRowOutsideTheListOffersAndMakesNoMove() {
        val moved: MutableList<Int> = ArrayList()
        val row = View(mContext)
        ViewCompat.setAccessibilityDelegate(row, ReorderAccessibilityDelegate { from, to ->
            moved.add(from)
            true
        })
        assertEquals(ArrayList<Int>(), movesOn(row))
        for (action in ALL_MOVES) {
            assertFalse(row.performAccessibilityAction(action, null))
        }
        assertEquals(ArrayList<Int>(), moved)
    }

    @Test
    fun walletAndCategoryScreensMoveTheRow() {
        mAccessibility.setEnabled(true)
        val walletCursor = MatrixCursor(arrayOf(
                Contract.Wallet.ID, Contract.Wallet.NAME, Contract.Wallet.ICON))
        val categoryCursor = MatrixCursor(arrayOf(
                Contract.Category.ID, Contract.Category.ICON, Contract.Category.NAME))
        for (id in 1L..4L) {
            walletCursor.addRow(arrayOf<Any?>(id, "w" + id, null))
            categoryCursor.addRow(arrayOf<Any?>(id, null, "c" + id))
        }
        val wallets = WalletSortCursorAdapter(null)
        wallets.swapCursor(walletCursor)
        attach(wallets)
        move(3, R.id.action_move_to_top)
        assertEquals(Arrays.asList(4L, 1L, 2L, 3L), wallets.getSortedCategoryIds())
        val categories = CategorySortCursorAdapter(null)
        categories.swapCursor(categoryCursor)
        attach(categories)
        move(3, R.id.action_move_to_top)
        assertEquals(Arrays.asList(4L, 1L, 2L, 3L), categories.getSortedCategoryIds())
    }

    private fun attachRules(count: Int): CategoryRuleSortCursorAdapter {
        val cursor = MatrixCursor(arrayOf(
                Contract.CategoryRule.ID, Contract.CategoryRule.PATTERN, Contract.CategoryRule.CATEGORY_NAME))
        for (id in 1L..count.toLong()) {
            cursor.addRow(arrayOf<Any?>(id, "p" + id, "Category"))
        }
        val adapter = CategoryRuleSortCursorAdapter(null)
        adapter.swapCursor(cursor)
        attach(adapter)
        return adapter
    }

    private fun attach(adapter: RecyclerView.Adapter<*>) {
        mRecyclerView.adapter = adapter
        if (mRecyclerView.parent == null) {
            mController.get().setContentView(mRecyclerView)
        }
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun rowAt(position: Int): View {
        val row = mRecyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull("nothing was laid out at position " + position, row)
        return row!!
    }

    private fun patternAt(position: Int): String {
        val pattern = rowAt(position).findViewById<TextView>(R.id.primary_text_view)
        return pattern.text.toString()
    }

    private fun move(position: Int, action: Int) {
        assertTrue(rowAt(position).performAccessibilityAction(action, null))
        idle()
    }

    private fun movesOn(row: View): List<Int> {
        val moves: MutableList<Int> = ArrayList()
        for (action in row.createAccessibilityNodeInfo().actionList) {
            if (ALL_MOVES.contains(action.id)) {
                moves.add(action.id)
            }
        }
        return moves
    }
}
