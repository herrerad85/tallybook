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

package com.oriondev.moneywallet.service

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.itextpdf.text.pdf.PdfReader
import com.itextpdf.text.pdf.parser.PdfTextExtractor
import com.opencsv.CSVReader
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.Constants
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import jxl.Workbook

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File
import java.io.FileReader

import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class HiddenAmountsExportTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
        PreferenceManager.setHideAmountsEnabled(true)
    }

    private fun export(dataFormat: DataFormat, name: String): File {
        val folder = File(mContext.cacheDir, name)
        assertTrue(folder.isDirectory || folder.mkdirs())
        return ImportExportIntentService.exportTransactions(mContext, dataFormat, folder,
                null, null, null, false, null).outputFile
    }

    @Test
    fun aCsvExportWritesTheRealDigitsWhileAmountsAreHidden() {
        val moneys: MutableList<String> = ArrayList()
        CSVReader(FileReader(export(DataFormat.CSV, "hidden_csv"))).use { reader ->
            val rows = reader.readAll()
            val money = rows.get(0).indexOf(Constants.COLUMN_MONEY)
            for (row in rows.subList(1, rows.size)) {
                moneys.add(row[money])
            }
        }
        assertTrue(moneys.toString(), moneys.contains("300.00"))
        assertTrue(moneys.toString(), moneys.contains("-50.00"))
    }

    @Test
    fun anXlsExportWritesTheRealDigitsWhileAmountsAreHidden() {
        val cells: MutableList<String> = ArrayList()
        val workbook = Workbook.getWorkbook(export(DataFormat.XLS, "hidden_xls"))
        try {
            for (sheet in workbook.sheets) {
                for (row in 0 until sheet.rows) {
                    for (cell in sheet.getRow(row)) {
                        cells.add(cell.contents)
                    }
                }
            }
        } finally {
            workbook.close()
        }
        assertTrue(cells.toString(), cells.contains("€ 300.00"))
        assertTrue(cells.toString(), cells.contains("€ -50.00"))
    }

    @Test
    fun aPdfExportWritesTheRealDigitsWhileAmountsAreHidden() {
        val text = StringBuilder()
        val reader = PdfReader(export(DataFormat.PDF, "hidden_pdf").path)
        try {
            for (page in 1..reader.numberOfPages) {
                text.append(PdfTextExtractor.getTextFromPage(reader, page))
            }
        } finally {
            reader.close()
        }
        assertTrue(text.toString(), text.contains("300.00"))
        assertTrue(text.toString(), text.contains("-50.00"))
    }
}
