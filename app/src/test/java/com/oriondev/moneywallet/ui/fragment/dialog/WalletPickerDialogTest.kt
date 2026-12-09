package com.oriondev.moneywallet.ui.fragment.dialog

import android.database.Cursor

import androidx.appcompat.app.AppCompatActivity
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull

/**
 * Shows the wallet picker from a bare host activity and reads the query its loader was built
 * with, which decides the wallets it lists.
 */
@RunWith(RobolectricTestRunner::class)
class WalletPickerDialogTest {

    companion object {

        private const val TAG_DIALOG = "WalletPickerDialogTest::Dialog"
    }

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun aPickerGivenACurrencyAsksOnlyForWalletsInIt() {
        val loader = showSinglePicker("EUR")
        assertEquals(Contract.Wallet.ARCHIVED + " = 0 AND " + Contract.Wallet.CURRENCY + " = ?",
                loader.selection)
        assertArrayEquals(arrayOf("EUR"), loader.selectionArgs)
    }

    @Test
    fun aPickerGivenNoCurrencyAsksForEveryWalletThatIsNotArchived() {
        val loader = showSinglePicker(null)
        assertEquals(Contract.Wallet.ARCHIVED + " = 0", loader.selection)
        assertNull(loader.selectionArgs)
    }

    /** A picker restored after the host is recreated still lists only the wallets in its currency. */
    @Test
    fun aPickerGivenACurrencyKeepsItWhenTheHostIsRecreated() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            WalletPickerDialog.newInstance().showSinglePicker(
                    controller.get().supportFragmentManager, TAG_DIALOG, null, "EUR")
            controller.get().supportFragmentManager.executePendingTransactions()
            controller.recreate()
            val dialog = controller.get()
                    .supportFragmentManager.findFragmentByTag(TAG_DIALOG) as WalletPickerDialog?
            assertNotNull(dialog)
            val loader = LoaderManager.getInstance(dialog!!).getLoader<Cursor>(1) as CursorLoader
            assertEquals(Contract.Wallet.ARCHIVED + " = 0 AND " + Contract.Wallet.CURRENCY + " = ?",
                    loader.selection)
            assertArrayEquals(arrayOf("EUR"), loader.selectionArgs)
        } finally {
            controller.close()
        }
    }

    /** Shows a single picker, through the overload without a currency when currencyIso is null. */
    private fun showSinglePicker(currencyIso: String?): CursorLoader {
        // the host is a bare AppCompatActivity, which the manifest does not declare, so it is
        // driven through a controller
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()
            val dialog = WalletPickerDialog.newInstance()
            if (currencyIso == null) {
                dialog.showSinglePicker(activity.supportFragmentManager, TAG_DIALOG, null)
            } else {
                dialog.showSinglePicker(activity.supportFragmentManager, TAG_DIALOG, null, currencyIso)
            }
            activity.supportFragmentManager.executePendingTransactions()
            return LoaderManager.getInstance(dialog).getLoader<Cursor>(1) as CursorLoader
        } finally {
            controller.close()
        }
    }
}
