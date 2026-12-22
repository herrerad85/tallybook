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
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.CheckBox

import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.ImportExportFormatPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

@RunWith(RobolectricTestRunner::class)
class ImportExportActivityPdfLandscapeTest {

    companion object {

        private const val SS_EXPORT_FOLDER_URI = "ImportExportActivity::SavedState::ExportFolderUri"
        private const val TAG_DATA_FORMAT_PICKER = "ImportExportActivity::Tag::DataFormatPicker"
        private const val TAG_WALLET_PICKER = "ImportExportActivity::Tag::WalletPicker"
        private const val FOLDER = "content://com.android.externalstorage.documents/tree/primary%3ADownload"
    }

    private lateinit var mApplication: Application
    private val mControllers = ArrayList<ActivityController<ImportExportActivity>>()

    @Before
    fun setUp() {
        mApplication = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mApplication)
        TestDatabases.useFreshDatabase(mApplication)
    }

    @After
    fun tearDown() {
        for (controller in mControllers) {
            if (!controller.get().isDestroyed) {
                controller.destroy()
            }
        }
    }

    private fun launch(mode: Int, state: Bundle? = null): ActivityController<ImportExportActivity> {
        val intent = Intent(mApplication as Context, ImportExportActivity::class.java)
                .putExtra(ImportExportActivity.MODE, mode)
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java, intent)
        mControllers.add(controller)
        if (state != null) {
            controller.setup(state)
        } else {
            controller.setup()
        }
        return controller
    }

    private fun pickFormat(activity: ImportExportActivity, format: DataFormat) {
        val picker = activity.supportFragmentManager.findFragmentByTag(TAG_DATA_FORMAT_PICKER) as ImportExportFormatPicker
        picker.setCurrentFormat(format)
        idle()
    }

    private fun landscape(activity: ImportExportActivity): CheckBox {
        return activity.findViewById(R.id.export_pdf_landscape_checkbox)
    }

    private fun landscapeShown(activity: ImportExportActivity): Boolean {
        return landscape(activity).visibility == View.VISIBLE
    }

    private fun parts(activity: ImportExportActivity): List<CheckBox> {
        return listOf(R.id.export_pdf_summary_checkbox, R.id.export_pdf_categories_checkbox,
                R.id.export_pdf_transactions_checkbox).map { activity.findViewById<CheckBox>(it) }
    }

    private fun readyExport(): ImportExportActivity {
        val state = Bundle()
        state.putString(SS_EXPORT_FOLDER_URI, FOLDER)
        val activity = launch(ImportExportActivity.MODE_EXPORT, state).get()
        pickFormat(activity, DataFormat.PDF)
        val wallets = activity.supportFragmentManager.findFragmentByTag(TAG_WALLET_PICKER) as WalletPicker
        wallets.onWalletsSelected(arrayOf(Wallet(1L, "Cash", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)))
        idle()
        return activity
    }

    private fun tapExport(activity: ImportExportActivity) {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_export_data, 0)
        idle()
    }

    private fun formatFieldShowsAnError(activity: ImportExportActivity): Boolean {
        val error = MaterialEditText::class.java.getDeclaredField("mError")
        error.isAccessible = true
        return error.getBoolean(activity.findViewById<MaterialEditText>(R.id.export_format_edit_text))
    }

    private fun nextExport(): Intent? {
        while (true) {
            val intent = shadowOf(mApplication).nextStartedService ?: return null
            if (ImportExportIntentService::class.java.name == intent.component?.className) {
                return intent
            }
        }
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun theLandscapeCheckboxShowsOnlyForAPdfExport() {
        val activity = launch(ImportExportActivity.MODE_EXPORT).get()
        assertFalse(landscapeShown(activity))

        pickFormat(activity, DataFormat.PDF)
        assertTrue(landscapeShown(activity))
        pickFormat(activity, DataFormat.CSV)
        assertFalse(landscapeShown(activity))
        pickFormat(activity, DataFormat.XLS)
        assertFalse(landscapeShown(activity))

        val importer = launch(ImportExportActivity.MODE_IMPORT).get()
        pickFormat(importer, DataFormat.PDF)
        assertFalse(landscapeShown(importer))
    }

    @Test
    fun theLandscapeCheckboxIsShownWithTheStringResourceAsItsLabel() {
        val activity = launch(ImportExportActivity.MODE_EXPORT).get()
        pickFormat(activity, DataFormat.PDF)

        assertEquals(mApplication.getString(R.string.hint_export_pdf_landscape), landscape(activity).text.toString())
        assertEquals("Landscape pages", mApplication.getString(R.string.hint_export_pdf_landscape))
    }

    @Test
    fun landscapeStartsCheckedAndTheLastChoiceIsRestoredOnAFreshLaunch() {
        val first = launch(ImportExportActivity.MODE_EXPORT)
        assertTrue(landscape(first.get()).isChecked)
        landscape(first.get()).performClick()
        first.pause().stop().destroy()

        val second = launch(ImportExportActivity.MODE_EXPORT)
        assertFalse(landscape(second.get()).isChecked)
        landscape(second.get()).performClick()
        second.pause().stop().destroy()

        val third = launch(ImportExportActivity.MODE_EXPORT).get()
        assertTrue(landscape(third).isChecked)
    }

    @Test
    fun theExportCarriesTheLandscapeChoice() {
        val activity = readyExport()
        tapExport(activity)
        val wide = nextExport()
        assertNotNull(wide)
        assertTrue(wide!!.getBooleanExtra(ImportExportIntentService.PDF_LANDSCAPE, false))

        landscape(activity).performClick()
        tapExport(activity)
        val portrait = nextExport()
        assertNotNull(portrait)
        assertFalse(portrait!!.getBooleanExtra(ImportExportIntentService.PDF_LANDSCAPE, true))
    }

    @Test
    fun aPdfExportWithOnlyLandscapeTickedIsRefusedAndTickingLandscapeLeavesTheErrorShown() {
        val activity = readyExport()
        landscape(activity).performClick()
        for (part in parts(activity)) {
            part.performClick()
        }
        tapExport(activity)
        assertNull(nextExport())
        assertTrue(formatFieldShowsAnError(activity))

        landscape(activity).performClick()
        assertTrue(landscape(activity).isChecked)
        assertTrue(formatFieldShowsAnError(activity))

        tapExport(activity)
        assertNull(nextExport())
        assertTrue(formatFieldShowsAnError(activity))
    }
}
