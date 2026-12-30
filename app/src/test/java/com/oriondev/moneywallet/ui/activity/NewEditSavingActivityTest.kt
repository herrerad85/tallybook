package com.oriondev.moneywallet.ui.activity

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper

import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.view.text.MaterialEditText

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * Saves the savings goal editor against the real content provider over a fresh database. The
 * editor has no control for whether a goal is complete, so a save must leave that column as it is.
 */
@RunWith(RobolectricTestRunner::class)
class NewEditSavingActivityTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mResolver: ContentResolver
    private var mWallet = 0L

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
        mWallet = insertWallet()
    }

    /** Editing an archived goal used to bring it back into the active list. */
    @Test
    fun editingACompleteGoalKeepsItComplete() {
        val saving = insertSaving(true)
        ActivityScenario.launch<NewEditSavingActivity>(editIntent(saving)).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Trip")
                save(activity)
            }
        }
        assertEquals("Trip", storedColumn(saving, Contract.Saving.DESCRIPTION))
        assertEquals("1", storedColumn(saving, Contract.Saving.COMPLETE))
    }

    @Test
    fun editingAnActiveGoalKeepsItActive() {
        val saving = insertSaving(false)
        ActivityScenario.launch<NewEditSavingActivity>(editIntent(saving)).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Trip")
                save(activity)
            }
        }
        assertEquals("Trip", storedColumn(saving, Contract.Saving.DESCRIPTION))
        assertEquals("0", storedColumn(saving, Contract.Saving.COMPLETE))
    }

    @Test
    fun aNewGoalIsStoredActive() {
        ActivityScenario.launch<NewEditSavingActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Trip")
                save(activity)
            }
        }
        mResolver.query(DataContentProvider.CONTENT_SAVINGS,
                arrayOf(Contract.Saving.DESCRIPTION, Contract.Saving.COMPLETE), null, null, null).use { cursor ->
            assertTrue("no saving was stored", cursor != null && cursor.moveToFirst())
            assertEquals(1, cursor!!.count)
            assertEquals("Trip", cursor.getString(cursor.getColumnIndexOrThrow(Contract.Saving.DESCRIPTION)))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Saving.COMPLETE)))
        }
    }

    /** Saves through the toolbar menu, the way a tap on the check mark does. */
    private fun save(activity: NewEditSavingActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        toolbar.menu.performIdentifierAction(R.id.action_save_changes, 0)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun description(activity: NewEditSavingActivity): MaterialEditText {
        return activity.findViewById(R.id.description_edit_text)
    }

    private fun storedColumn(saving: Long, column: String): String? {
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, saving)
        mResolver.query(uri, arrayOf(column), null, null, null).use { cursor ->
            assertTrue("the saving row is gone", cursor != null && cursor.moveToFirst())
            return cursor!!.getString(cursor.getColumnIndexOrThrow(column))
        }
    }

    private fun newIntent(): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditSavingActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }

    private fun editIntent(saving: Long): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditSavingActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, saving)
        return intent
    }

    private fun insertWallet(): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Cash")
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertSaving(complete: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Saving.DESCRIPTION, "Holiday")
        values.put(Contract.Saving.ICON, ICON)
        values.put(Contract.Saving.START_MONEY, 0L)
        values.put(Contract.Saving.END_MONEY, 2000L)
        values.put(Contract.Saving.WALLET_ID, mWallet)
        values.put(Contract.Saving.COMPLETE, complete)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_SAVINGS, values)!!)
    }
}
