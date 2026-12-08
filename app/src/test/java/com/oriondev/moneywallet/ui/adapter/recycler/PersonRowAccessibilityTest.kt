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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PersonRowAccessibilityTest {

    private lateinit var mController: ActivityController<Activity>
    private lateinit var mContext: Context
    private lateinit var mAccessibility: ShadowAccessibilityManager
    private lateinit var mAdapter: PersonCursorAdapter
    private lateinit var mRecyclerView: RecyclerView
    private var mLongClickedId = -1L

    @Before
    fun setUp() {
        mController = Robolectric.buildActivity(Activity::class.java).setup()
        mContext = ContextThemeWrapper(mController.get(), R.style.MoneyWalletAppTheme)
        mAccessibility = shadowOf(mContext.getSystemService(AccessibilityManager::class.java))
        val cursor = MatrixCursor(arrayOf(
                Contract.Person.ID, Contract.Person.NAME, Contract.Person.ICON))
        cursor.addRow(arrayOf<Any?>(1L, "First", null))
        cursor.addRow(arrayOf<Any?>(2L, "Second", null))
        cursor.addRow(arrayOf<Any?>(3L, "Third", null))
        mAdapter = PersonCursorAdapter(object : PersonCursorAdapter.ActionListener {

            override fun onPersonClick(id: Long) {}

            override fun onPersonLongClick(id: Long) {
                mLongClickedId = id
            }
        })
        mAdapter.changeCursor(cursor)
        mRecyclerView = RecyclerView(mContext)
        mRecyclerView.layoutManager = LinearLayoutManager(mContext)
    }

    @After
    fun tearDown() {
        mController.close()
    }

    /**
     * With a screen reader on, RecyclerView puts its own item delegate on each bound row. The row
     * must still report its position, stay clickable and carry one long press, the named one, and
     * performing that long press must reach the listener instead of looping between delegates.
     */
    @Test
    fun rowBoundWithAccessibilityOnHasPositionAndNamedLongPress() {
        mAccessibility.setEnabled(true)
        attach()

        val row = rowAt(1)
        val info = row.createAccessibilityNodeInfo()
        assertNotNull(info.collectionItemInfo)
        assertEquals(1, info.collectionItemInfo.rowIndex)
        assertTrue(info.isClickable)
        assertEquals(mContext.getString(R.string.action_open_person_details), longPressLabel(info))

        assertTrue(row.performAccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, null))
        assertEquals(2L, mLongClickedId)
    }

    /**
     * A row bound while accessibility was off gets its delegate replaced on the way through the
     * pool. Turning a screen reader on afterwards must not cost it the long press label.
     */
    @Test
    fun rowBoundWithAccessibilityOffKeepsNamedLongPress() {
        mAccessibility.setEnabled(false)
        attach()
        mAccessibility.setEnabled(true)
        mAdapter.notifyDataSetChanged()
        idle()

        val info = rowAt(1).createAccessibilityNodeInfo()
        assertEquals(mContext.getString(R.string.action_open_person_details), longPressLabel(info))
    }

    private fun attach() {
        mRecyclerView.adapter = mAdapter
        mController.get().setContentView(mRecyclerView)
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun rowAt(position: Int): View {
        val row = mRecyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull(row)
        return row!!
    }

    private fun longPressLabel(info: AccessibilityNodeInfo): String? {
        var label: String? = null
        for (action in info.actionList) {
            if (action.id == AccessibilityNodeInfo.ACTION_LONG_CLICK) {
                label = java.lang.String.valueOf(action.label)
            }
        }
        return label
    }
}
