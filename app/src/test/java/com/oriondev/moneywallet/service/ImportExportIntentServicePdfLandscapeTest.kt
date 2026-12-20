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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Looper

import androidx.core.content.FileProvider
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.pdf.TransactionPdfWriter
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

import java.io.File

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ImportExportIntentServicePdfLandscapeTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mContext: Context
    private val mBroadcasts: MutableMap<String?, Intent> = HashMap()

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        val filter = IntentFilter()
        filter.addAction(LocalAction.ACTION_EXPORT_SERVICE_FINISHED)
        filter.addAction(LocalAction.ACTION_EXPORT_SERVICE_FAILED)
        LocalBroadcastManager.getInstance(mContext).registerReceiver(object : BroadcastReceiver() {

            override fun onReceive(context: Context, intent: Intent) {
                mBroadcasts.put(intent.action, intent)
            }

        }, filter)
    }

    private fun landscapeArgumentsOfAPdfExport(name: String, landscape: Boolean?): List<Any?> {
        val ledger = BalanceLedger(mContext)
        val checking = ledger.insertWallet("Checking", 10000L)
        ledger.income(checking, 30000L, noon(5), "salary")
        val folder = File(mContext.cacheDir, name)
        assertTrue(folder.isDirectory || folder.mkdirs())
        val wallet = Wallet(checking, "Checking", IconLoader.parse(ICON), CurrencyManager.getCurrency("EUR"), 0L, 0L)
        val intent = Intent(mContext, ImportExportIntentService::class.java)
                .putExtra(ImportExportIntentService.MODE, ImportExportIntentService.MODE_EXPORT)
                .putExtra(ImportExportIntentService.FORMAT, DataFormat.PDF)
                .putExtra(ImportExportIntentService.WALLETS, arrayOf(wallet))
                .putExtra(ImportExportIntentService.FOLDER, folder)
        if (landscape != null) {
            intent.putExtra(ImportExportIntentService.PDF_LANDSCAPE, landscape)
        }
        val landscapeArguments = ArrayList<Any?>()
        mockStatic(FileProvider::class.java).use { provider ->
            provider.`when`<Uri> { FileProvider.getUriForFile(any(Context::class.java), anyString(), any(File::class.java)) }
                    .thenAnswer { call -> Uri.fromFile(call.getArgument(2)) }
            mockConstruction(TransactionPdfWriter::class.java) { _, context -> landscapeArguments.add(context.arguments()[1]) }.use {
                run(intent)
            }
        }
        assertReached(LocalAction.ACTION_EXPORT_SERVICE_FINISHED, LocalAction.ACTION_EXPORT_SERVICE_FAILED)
        return landscapeArguments
    }

    @Test
    fun anExportIntentAskingForLandscapeHandsItToTheWriter() {
        assertEquals(listOf<Any?>(true), landscapeArgumentsOfAPdfExport("service-landscape", true))
    }

    @Test
    fun anExportIntentWithoutTheLandscapeExtraWritesPortrait() {
        assertEquals(listOf<Any?>(false), landscapeArgumentsOfAPdfExport("service-portrait", null))
    }

    private fun run(intent: Intent) {
        val service = Robolectric.setupService(ImportExportIntentService::class.java)
        ReflectionHelpers.callInstanceMethod<Any>(service, "onHandleIntent",
                ReflectionHelpers.ClassParameter.from(Intent::class.java, intent.putExtra(ImportExportIntentService.TOKEN, "t")))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun assertReached(finished: String, failed: String) {
        val failure = mBroadcasts.get(failed)
        if (failure != null) {
            throw AssertionError("the work failed instead of finishing",
                    failure.getSerializableExtra(ImportExportIntentService.EXCEPTION) as Throwable?)
        }
        assertTrue(finished + " was never sent", mBroadcasts.containsKey(finished))
    }
}
