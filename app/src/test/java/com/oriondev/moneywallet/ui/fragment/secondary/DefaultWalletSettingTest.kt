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

package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Looper
import android.widget.ListView

import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

import java.util.Arrays

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.robolectric.Shadows.shadowOf

/**
 * The summary of the default wallet row names the stored wallet, marks it when it is archived,
 * and reads Current wallet when the stored id names no wallet. The dialog behind the row lists an
 * archived default checked, so pressing OK without a choice keeps it.
 */
@RunWith(RobolectricTestRunner::class)
class DefaultWalletSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "DefaultWalletSettingTest::Fragment"
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mResolver: ContentResolver

    private fun interface Check {

        fun run(row: Preference, dialog: AlertDialog)
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
    }

    private fun summary(): String? {
        val summary = arrayOfNulls<String>(1)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UserInterfaceSettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val preference = fragment.findPreference<Preference>("default_wallet")
                assertNotNull("the settings screen has no default wallet row", preference)
                summary[0] = java.lang.String.valueOf(preference!!.summary)
            }
        }
        return summary[0]
    }

    /**
     * Opens the dialog by tapping the default wallet row and runs the check on both.
     */
    private fun onDialog(check: Check) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UserInterfaceSettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val preference = fragment.findPreference<Preference>("default_wallet")
                assertNotNull("the settings screen has no default wallet row", preference)
                preference!!.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull("tapping the row opened no dialog", dialog)
                check.run(preference, dialog!!)
            }
        }
    }

    private fun pressOk(dialog: AlertDialog) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        // AlertController hands the button click to a Handler, and the looper is paused here.
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun aUsableDefaultShowsItsName() {
        PreferenceManager.setDefaultWallet(insertWallet("Cash", false))
        assertEquals("Cash", summary())
    }

    @Test
    fun anArchivedDefaultShowsItsNameMarkedArchived() {
        PreferenceManager.setDefaultWallet(insertWallet("Cash", true))
        assertEquals("Cash (archived)", summary())
    }

    @Test
    fun aDeletedDefaultShowsCurrentWallet() {
        val walletId = insertWallet("Cash", false)
        PreferenceManager.setDefaultWallet(walletId)
        mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, walletId),
                null, null)
        assertEquals("Current wallet", summary())
    }

    @Test
    fun aDefaultThatDoesNotExistShowsCurrentWallet() {
        insertWallet("Cash", false)
        PreferenceManager.setDefaultWallet(9999L)
        assertEquals("Current wallet", summary())
    }

    @Test
    fun noDefaultShowsCurrentWallet() {
        insertWallet("Cash", false)
        PreferenceManager.setDefaultWallet(PreferenceManager.NO_DEFAULT_WALLET)
        assertEquals("Current wallet", summary())
    }

    @Test
    fun anArchivedDefaultIsListedCheckedUnderItsArchivedName() {
        insertWallet("Bank", false)
        PreferenceManager.setDefaultWallet(insertWallet("Cash", true))
        onDialog { _, dialog ->
            val list: ListView = dialog.listView
            val checked = list.checkedItemPosition
            assertEquals(3L, list.adapter.count.toLong())
            assertEquals(2L, checked.toLong())
            assertEquals("Cash (archived)", java.lang.String.valueOf(list.adapter.getItem(checked)))
        }
    }

    @Test
    fun okWithNoChoiceKeepsAnArchivedDefault() {
        insertWallet("Bank", false)
        val archived = insertWallet("Cash", true)
        PreferenceManager.setDefaultWallet(archived)
        onDialog { row, dialog ->
            pressOk(dialog)
            assertEquals(archived, PreferenceManager.getDefaultWallet())
            assertEquals("Cash (archived)", java.lang.String.valueOf(row.summary))
        }
    }

    @Test
    fun choosingCurrentWalletClearsAnArchivedDefault() {
        insertWallet("Bank", false)
        PreferenceManager.setDefaultWallet(insertWallet("Cash", true))
        onDialog { row, dialog ->
            dialog.listView.performItemClick(null, 0, 0)
            pressOk(dialog)
            assertEquals(PreferenceManager.NO_DEFAULT_WALLET, PreferenceManager.getDefaultWallet())
            assertEquals("Current wallet", java.lang.String.valueOf(row.summary))
        }
    }

    @Test
    fun aUsableDefaultIsListedOnceCheckedAndKeptByOk() {
        insertWallet("Bank", false)
        val usable = insertWallet("Cash", false)
        PreferenceManager.setDefaultWallet(usable)
        onDialog { _, dialog ->
            val list: ListView = dialog.listView
            assertEquals(3L, list.adapter.count.toLong())
            var listed = 0
            for (i in 0 until list.adapter.count) {
                if ("Cash" == java.lang.String.valueOf(list.adapter.getItem(i))) {
                    listed++
                }
            }
            assertEquals(1L, listed.toLong())
            val checked = list.checkedItemPosition
            assertEquals("Cash", java.lang.String.valueOf(list.adapter.getItem(checked)))
            pressOk(dialog)
            assertEquals(usable, PreferenceManager.getDefaultWallet())
        }
    }

    @Test
    fun theWalletsAreListedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
        insertWallet("Zed", false)
        insertWallet("apple", false)
        insertWallet("bob", false)
        insertWallet("Émile", false)
        onDialog { _, dialog ->
            val list: ListView = dialog.listView
            val listed: MutableList<String> = ArrayList()
            for (i in 0 until list.adapter.count) {
                listed.add(java.lang.String.valueOf(list.adapter.getItem(i)))
            }
            assertEquals(Arrays.asList("Current wallet", "apple", "bob", "Émile", "Zed"), listed)
        }
    }

    @Test
    fun choosingAWalletAndPressingOkSavesItAsTheDefault() {
        insertWallet("Bank", false)
        val cash = insertWallet("Cash", false)
        onDialog { row, dialog ->
            val list: ListView = dialog.listView
            assertEquals("Cash", java.lang.String.valueOf(list.adapter.getItem(2)))
            list.performItemClick(null, 2, 2)
            pressOk(dialog)
            assertEquals(cash, PreferenceManager.getDefaultWallet())
            assertEquals("Cash", java.lang.String.valueOf(row.summary))
        }
    }

    @Test
    fun aDefaultThatDoesNotExistChecksCurrentWalletAndOkClearsIt() {
        insertWallet("Bank", false)
        insertWallet("Cash", false)
        PreferenceManager.setDefaultWallet(9999L)
        onDialog { _, dialog ->
            val list: ListView = dialog.listView
            assertEquals(3L, list.adapter.count.toLong())
            for (i in 0 until list.adapter.count) {
                assertNotNull(list.adapter.getItem(i))
            }
            assertEquals(0L, list.checkedItemPosition.toLong())
            assertEquals("Current wallet", java.lang.String.valueOf(list.adapter.getItem(0)))
            pressOk(dialog)
            assertEquals(PreferenceManager.NO_DEFAULT_WALLET, PreferenceManager.getDefaultWallet())
        }
    }

    private fun insertWallet(name: String, archived: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, archived)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }
}
