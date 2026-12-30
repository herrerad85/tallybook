package com.oriondev.moneywallet.ui.activity

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context

import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class WalletSortOrderTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private var mController: ActivityController<WalletSortActivity>? = null

    @After
    fun tearDown() {
        if (mController != null && !mController!!.get().isDestroyed) {
            mController!!.destroy()
        }
    }

    @Test
    fun walletsAtTheSameIndexAreOfferedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver: ContentResolver = context.contentResolver
        for (name in arrayOf("Zed", "apple", "bob", "\u00c9mile")) {
            val values = ContentValues()
            values.put(Contract.Wallet.NAME, name)
            values.put(Contract.Wallet.ICON, ICON)
            values.put(Contract.Wallet.CURRENCY, "EUR")
            values.put(Contract.Wallet.START_MONEY, 0L)
            values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
            resolver.insert(DataContentProvider.CONTENT_WALLETS, values)
        }
        mController = Robolectric.buildActivity(WalletSortActivity::class.java).setup()
        val listed: MutableList<String> = ArrayList()
        (mController!!.get().onCreateLoader(0, null) as CursorLoader).loadInBackground()!!.use { cursor ->
            while (cursor.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.NAME)))
            }
        }
        assertEquals(listOf("apple", "bob", "\u00c9mile", "Zed"), listed)
    }
}
