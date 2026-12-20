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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.content.Context
import android.os.Looper

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.AbstractDataExporter

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ExportColumnsBalanceTest {

    @Test
    fun thePickerListsTheBalanceLastAndMapsItToTheBalanceColumn() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val dialogFragment = ExportColumnsDialogFragment.newInstance()
            dialogFragment.show(controller.get().supportFragmentManager, "balance")
            controller.get().supportFragmentManager.executePendingTransactions()
            shadowOf(Looper.getMainLooper()).idle()
            val listView = (dialogFragment.dialog as AlertDialog).listView
            val last = listView.adapter.count - 1
            assertEquals(4, last)
            assertEquals(context.getString(R.string.hint_balance), listView.adapter.getItem(last).toString())
            assertEquals(listOf(AbstractDataExporter.COLUMN_BALANCE),
                    ExportColumnsDialogFragment.getCursorColumnsFromIndices(arrayOf(last))!!.toList())
            assertEquals(listOf(context.getString(R.string.hint_balance)),
                    ExportColumnsDialogFragment.getColumnNameFromIndices(context, arrayOf(last))!!.toList())
        } finally {
            controller.close()
        }
    }
}
