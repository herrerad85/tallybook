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
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.Fragment
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.ExportColumnsPicker
import com.oriondev.moneywallet.picker.ImportExportFormatPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.AbstractDataExporter
import com.oriondev.moneywallet.storage.database.data.csv.CsvImportMapping
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog

import java.io.File
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class ImportExportActivityExtrasTest {

    companion object {

        private const val TAG_DATA_FORMAT_PICKER = "ImportExportActivity::Tag::DataFormatPicker"
        private const val TAG_START_DATE_TIME_PICKER = "ImportExportActivity::Tag::StartDateTimePicker"
        private const val TAG_END_DATE_TIME_PICKER = "ImportExportActivity::Tag::EndDateTimePicker"
        private const val TAG_WALLET_PICKER = "ImportExportActivity::Tag::WalletPicker"
        private const val TAG_IMPORT_WALLET_PICKER = "ImportExportActivity::Tag::ImportWalletPicker"
        private const val TAG_COLUMNS_PICKER = "ImportExportActivity::Tag::ColumnsPicker"

        private const val FOLDER = "content://com.android.externalstorage.documents/tree/primary%3ADownload"
        private const val PICKED_FILE = "content://com.example.files/bank.csv"
        private const val EXPORTED_FILE = "content://com.example.exports/export.xls"

        private const val NEITHER_MODE = -1
    }

    private lateinit var mApplication: Application
    private val mControllers = ArrayList<ActivityController<ImportExportActivity>>()

    @Before
    fun setUp() {
        mApplication = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mApplication)
    }

    @After
    fun tearDown() {
        for (controller in mControllers) {
            controller.close()
        }
    }

    @Test
    fun anExportSendsTheServiceEverythingChosenOnTheScreen() {
        val start = Date(1767323045000L)
        val end = Date(1769915106000L)
        val activity = readyExport()
        picker<DateTimePicker>(activity, TAG_START_DATE_TIME_PICKER).setCurrentDateTime(start)
        picker<DateTimePicker>(activity, TAG_END_DATE_TIME_PICKER).setCurrentDateTime(end)
        picker<ExportColumnsPicker>(activity, TAG_COLUMNS_PICKER).onExportColumnsSelected(arrayOf(1, 3, 4))
        activity.findViewById<View>(R.id.export_unique_wallet_checkbox).performClick()

        val export = export(activity)

        assertEquals(ImportExportIntentService.MODE_EXPORT, export.getIntExtra(ImportExportIntentService.MODE, NEITHER_MODE))
        assertEquals(DataFormat.XLS, export.getSerializableExtra(ImportExportIntentService.FORMAT))
        assertEquals(start, export.getSerializableExtra(ImportExportIntentService.START_DATE))
        assertEquals(end, export.getSerializableExtra(ImportExportIntentService.END_DATE))
        assertEquals(listOf(7L to "Cash", 9L to "Bank"), export.getParcelableArrayExtra(ImportExportIntentService.WALLETS)!!
                .map { it as Wallet }.map { it.getId() to it.name })
        assertFalse("the wallets are joined", export.getBooleanExtra(ImportExportIntentService.UNIQUE_WALLET, true))
        assertArrayEquals(arrayOf(AbstractDataExporter.COLUMN_PEOPLE, AbstractDataExporter.COLUMN_NOTE,
                AbstractDataExporter.COLUMN_BALANCE),
                export.getStringArrayExtra(ImportExportIntentService.OPTIONAL_COLUMNS))
        val folder = export.getSerializableExtra(ImportExportIntentService.FOLDER) as File
        assertEquals(File(mApplication.cacheDir, "export"), folder)
        assertTrue("the folder is there for the service to write in", folder.isDirectory)
    }

    @Test
    fun anExportWithNoDatesAndNoColumnsSendsNoDatesAndAnEmptyColumnListAndJoinsTheWallets() {
        val export = export(readyExport())

        assertNull(export.getSerializableExtra(ImportExportIntentService.START_DATE))
        assertNull(export.getSerializableExtra(ImportExportIntentService.END_DATE))
        assertArrayEquals(emptyArray<String>(), export.getStringArrayExtra(ImportExportIntentService.OPTIONAL_COLUMNS))
        assertTrue("the wallets are separate", export.getBooleanExtra(ImportExportIntentService.UNIQUE_WALLET, false))
    }

    @Test
    fun anImportOfAMappedFileSendsTheServiceEveryChoiceMadeForIt() {
        val activity = readyImport("Booked;Value;Payee;Memo;Kind;Total\n")
        picker<WalletPicker>(activity, TAG_IMPORT_WALLET_PICKER).onWalletSelected(wallet(7L, "Cash"))
        choose(activity, R.id.import_date_column_edit_text, "Value")
        choose(activity, R.id.import_amount_column_edit_text, "Total")
        choose(activity, R.id.import_description_column_edit_text, "Payee")
        choose(activity, R.id.import_note_column_edit_text, "Memo")
        choose(activity, R.id.import_category_column_edit_text, "Kind")
        choose(activity, R.id.import_date_format_edit_text, "dd.MM.yyyy")
        choose(activity, R.id.import_decimal_separator_edit_text, mApplication.getString(R.string.csv_import_decimal_comma))
        activity.findViewById<View>(R.id.import_spending_positive_checkbox).performClick()

        val import = importAfterTheReview(activity)

        assertEquals(ImportExportIntentService.MODE_IMPORT, import.getIntExtra(ImportExportIntentService.MODE, NEITHER_MODE))
        assertEquals(DataFormat.CSV, import.getSerializableExtra(ImportExportIntentService.FORMAT))
        val mapping = import.getSerializableExtra(ImportExportIntentService.MAPPING) as CsvImportMapping
        assertEquals("separator", ';', mapping.separator)
        assertEquals("date", 1, mapping.date)
        assertEquals("amount", 5, mapping.amount)
        assertEquals("description", 2, mapping.description)
        assertEquals("note", 3, mapping.note)
        assertEquals("category", 4, mapping.category)
        assertEquals("date format", "dd.MM.yyyy", mapping.datePattern)
        assertTrue("decimal comma", mapping.decimalComma)
        assertTrue("spending positive", mapping.spendingPositive)
        assertEquals("wallet", 7L, mapping.walletId)
    }

    @Test
    fun anImportOfAFileThisAppWroteSendsNoMapping() {
        val import = importAfterTheReview(readyImport(HEADER))

        assertEquals(ImportExportIntentService.MODE_IMPORT, import.getIntExtra(ImportExportIntentService.MODE, NEITHER_MODE))
        assertEquals(DataFormat.CSV, import.getSerializableExtra(ImportExportIntentService.FORMAT))
        assertFalse("a mapping was sent", import.hasExtra(ImportExportIntentService.MAPPING))
    }

    @Test
    fun anImportSendsTheServiceTheWholeOfAFileLongerThanTheCopyBuffer() {
        val contents = HEADER + (1..5000).joinToString("\n")

        val import = importAfterTheReview(readyImport(contents))

        val staged = import.getSerializableExtra(ImportExportIntentService.FILE) as File
        assertEquals(contents, staged.readText())
    }

    @Test
    fun anExportThatCannotBeCopiedToTheFolderSaysItFailedAndNotThatItWorked() {
        val token = export(readyExport()).getStringExtra(ImportExportIntentService.TOKEN)

        LocalBroadcastManager.getInstance(mApplication).sendBroadcast(Intent(LocalAction.ACTION_EXPORT_SERVICE_FINISHED)
                .putExtra(ImportExportIntentService.TOKEN, token)
                .putExtra(ImportExportIntentService.RESULT_FILE_URI, Uri.parse(EXPORTED_FILE))
                .putExtra(ImportExportIntentService.RESULT_FILE_TYPE, "application/vnd.ms-excel"))
        idle()

        assertEquals(listOf(mApplication.getString(R.string.title_failed)),
                ShadowDialog.getShownDialogs().map { shadowOf(it).title.toString() })
    }

    private fun launch(mode: Int): ImportExportActivity {
        val intent = Intent(mApplication, ImportExportActivity::class.java)
                .putExtra(ImportExportActivity.MODE, mode)
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java, intent)
        mControllers.add(controller)
        return controller.setup().get()
    }

    private fun readyExport(): ImportExportActivity {
        val activity = launch(ImportExportActivity.MODE_EXPORT)
        picker<ImportExportFormatPicker>(activity, TAG_DATA_FORMAT_PICKER).setCurrentFormat(DataFormat.XLS)
        picker<WalletPicker>(activity, TAG_WALLET_PICKER).onWalletsSelected(arrayOf(wallet(7L, "Cash"), wallet(9L, "Bank")))
        pickThroughTheSystem(activity, R.id.export_folder_edit_text, FOLDER)
        return activity
    }

    private fun readyImport(contents: String): ImportExportActivity {
        val activity = launch(ImportExportActivity.MODE_IMPORT)
        shadowOf(mApplication.contentResolver).registerInputStream(Uri.parse(PICKED_FILE), contents.byteInputStream())
        pickThroughTheSystem(activity, R.id.import_file_edit_text, PICKED_FILE)
        picker<ImportExportFormatPicker>(activity, TAG_DATA_FORMAT_PICKER).setCurrentFormat(DataFormat.CSV)
        return activity
    }

    private fun wallet(id: Long, name: String): Wallet {
        return Wallet(id, name, null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
    }

    private inline fun <reified T : Fragment> picker(activity: ImportExportActivity, tag: String): T {
        return activity.supportFragmentManager.findFragmentByTag(tag) as T
    }

    private fun pickThroughTheSystem(activity: ImportExportActivity, field: Int, uri: String) {
        activity.findViewById<View>(field).performClick()
        answer(activity, Intent().setData(Uri.parse(uri)))
    }

    private fun answer(activity: ImportExportActivity, data: Intent) {
        shadowOf(activity).receiveResult(shadowOf(activity).nextStartedActivityForResult.intent, Activity.RESULT_OK, data)
        idle()
    }

    private fun choose(activity: ImportExportActivity, field: Int, item: String) {
        activity.findViewById<View>(field).performClick()
        idle()
        val list = (ShadowDialog.getLatestDialog() as AlertDialog).listView
        val position = (0 until list.count).single { list.getItemAtPosition(it) == item }
        list.performItemClick(null, position, position.toLong())
        idle()
    }

    private fun importAfterTheReview(activity: ImportExportActivity): Intent {
        tapMenu(activity, R.id.action_import_data)
        answer(activity, Intent().putExtra(ImportReviewActivity.WITHOUT_REVIEW, true))
        return nextServiceStart()
    }

    private fun export(activity: ImportExportActivity): Intent {
        tapMenu(activity, R.id.action_export_data)
        return nextServiceStart()
    }

    private fun tapMenu(activity: ImportExportActivity, item: Int) {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(item, 0)
        idle()
    }

    private fun nextServiceStart(): Intent {
        return generateSequence { shadowOf(mApplication).nextStartedService }
                .first { ImportExportIntentService::class.java.name == it.component?.className }
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }
}
