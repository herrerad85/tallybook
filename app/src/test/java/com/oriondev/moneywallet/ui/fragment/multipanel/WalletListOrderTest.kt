package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context

import androidx.appcompat.app.AppCompatActivity
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WalletListOrderTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"P\"}"
    }

    @Test
    fun theWalletsAtTheSameIndexAreListedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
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
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val fragment = WalletMultiPanelFragment()
        controller.get().supportFragmentManager.beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val listed: MutableList<String> = ArrayList()
        (fragment.onCreateLoader(0, null) as CursorLoader).loadInBackground()!!.use { cursor ->
            while (cursor.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.NAME)))
            }
        }
        controller.pause().stop().destroy()
        assertEquals(listOf("apple", "bob", "\u00c9mile", "Zed"), listed)
    }
}
