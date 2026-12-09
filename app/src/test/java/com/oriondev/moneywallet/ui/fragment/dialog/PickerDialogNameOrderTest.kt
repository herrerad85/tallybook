package com.oriondev.moneywallet.ui.fragment.dialog

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import java.util.Arrays
import java.util.Date

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class PickerDialogNameOrderTest {

    companion object {

        private const val TAG_DIALOG = "PickerDialogNameOrderTest::Dialog"
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private val NAMES = arrayOf("Zed", "apple", "bob", "\u00c9mile")
        private val IN_ORDER: List<String> = Arrays.asList("apple", "bob", "\u00c9mile", "Zed")
    }

    private lateinit var mResolver: ContentResolver

    private fun interface Show {

        fun run(fragmentManager: FragmentManager)
    }

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        mResolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
    }

    @Test
    fun thePeoplePickerListsInNameOrderWhateverTheCaseOrAccentOfTheFirstLetter() {
        for (name in NAMES) {
            val values = ContentValues()
            values.put(Contract.Person.NAME, name)
            values.put(Contract.Person.ICON, ICON)
            mResolver.insert(DataContentProvider.CONTENT_PEOPLE, values)
        }
        val dialog = PeoplePickerDialog.newInstance()
        assertEquals(IN_ORDER, listed(dialog, Contract.Person.NAME) { fragmentManager ->
                    dialog.showPicker(fragmentManager, TAG_DIALOG, null)
            })
    }

    @Test
    fun thePlacePickerListsInNameOrderWhateverTheCaseOrAccentOfTheFirstLetter() {
        for (name in NAMES) {
            val values = ContentValues()
            values.put(Contract.Place.NAME, name)
            values.put(Contract.Place.ICON, ICON)
            mResolver.insert(DataContentProvider.CONTENT_PLACES, values)
        }
        val dialog = PlacePickerDialog.newInstance()
        assertEquals(IN_ORDER, listed(dialog, Contract.Place.NAME) { fragmentManager ->
                    dialog.showPicker(fragmentManager, TAG_DIALOG, null)
            })
    }

    @Test
    fun theEventPickerListsInNameOrderWhateverTheCaseOrAccentOfTheFirstLetter() {
        for (name in NAMES) {
            val values = ContentValues()
            values.put(Contract.Event.NAME, name)
            values.put(Contract.Event.ICON, ICON)
            values.put(Contract.Event.START_DATE, DateUtils.getSQLDateString(Date()))
            values.put(Contract.Event.END_DATE, DateUtils.getSQLDateString(Date()))
            mResolver.insert(DataContentProvider.CONTENT_EVENTS, values)
        }
        val dialog = EventPickerDialog.newInstance()
        assertEquals(IN_ORDER, listed(dialog, Contract.Event.NAME) { fragmentManager ->
                    dialog.showPicker(fragmentManager, TAG_DIALOG, null, null)
            })
    }

    @Test
    fun theParentCategoryPickerListsInNameOrderWhateverTheCaseOrAccentOfTheFirstLetter() {
        for (name in NAMES) {
            insertCategory(name, null)
        }
        val dialog = ParentCategoryPickerDialog.newInstance()
        assertEquals(IN_ORDER, listed(dialog, Contract.Category.NAME) { fragmentManager ->
                    dialog.showPicker(fragmentManager, TAG_DIALOG, null, 0L,
                        Contract.CategoryType.EXPENSE)
            })
    }

    @Test
    fun theMultiCategoryPickerListsParentsAndTheirChildrenInNameOrderWhateverTheCaseOrAccentOfTheFirstLetter() {
        insertCategory("Zed", null)
        val apple = insertCategory("apple", null)
        insertCategory("bob", null)
        insertCategory("\u00c9mile", null)
        for (name in arrayOf("Zinc", "acorn", "berry", "\u00c9clair")) {
            insertCategory(name, apple)
        }
        val dialog = MultiCategoryPickerDialog.newInstance()
        assertEquals(Arrays.asList("apple", "acorn", "berry", "\u00c9clair", "Zinc", "bob", "\u00c9mile", "Zed"),
                listed(dialog, Contract.Category.NAME) { fragmentManager ->
                            dialog.showPicker(fragmentManager, TAG_DIALOG, null)
                    })
    }

    @Test
    fun theWalletPickerListsWalletsAtTheSameIndexInNameOrderWhateverTheCaseOrAccentOfTheFirstLetter() {
        for (name in NAMES) {
            val values = ContentValues()
            values.put(Contract.Wallet.NAME, name)
            values.put(Contract.Wallet.ICON, ICON)
            values.put(Contract.Wallet.CURRENCY, "EUR")
            values.put(Contract.Wallet.START_MONEY, 0L)
            values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
            mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)
        }
        val dialog = WalletPickerDialog.newInstance()
        assertEquals(IN_ORDER, listed(dialog, Contract.Wallet.NAME) { fragmentManager ->
                    dialog.showSinglePicker(fragmentManager, TAG_DIALOG, null)
            })
    }

    private fun insertCategory(name: String, parent: Long?): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        values.put(Contract.Category.PARENT, parent)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun listed(dialog: DialogFragment, column: String, show: Show): List<String> {
        val listed: MutableList<String> = ArrayList()
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val fragmentManager = controller.get().supportFragmentManager
            show.run(fragmentManager)
            fragmentManager.executePendingTransactions()
            val loader = LoaderManager.getInstance(dialog).getLoader<Cursor>(1) as CursorLoader
            loader.loadInBackground().use { cursor ->
                while (cursor!!.moveToNext()) {
                    listed.add(cursor.getString(cursor.getColumnIndexOrThrow(column)))
                }
            }
        } finally {
            controller.close()
        }
        return listed
    }
}
