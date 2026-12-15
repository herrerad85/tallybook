package com.oriondev.moneywallet.ui.fragment.primary

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context

import androidx.appcompat.app.AppCompatActivity
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import java.util.Arrays

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class CategoryListOrderTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    @Test
    fun parentsAndTheChildrenUnderThemAreListedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        val resolver = context.contentResolver
        insertCategory(resolver, "Zed", null)
        val apple = insertCategory(resolver, "apple", null)
        insertCategory(resolver, "bob", null)
        insertCategory(resolver, "\u00c9mile", null)
        for (name in arrayOf("Zinc", "acorn", "berry", "\u00c9clair")) {
            insertCategory(resolver, name, apple)
        }
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val fragment = CategoryListFragment.newInstance(Contract.CategoryType.EXPENSE, true)
        controller.get().supportFragmentManager.beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val listed: MutableList<String> = ArrayList()
        (fragment.onCreateLoader(0, null) as CursorLoader).loadInBackground().use { cursor ->
            while (cursor!!.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.NAME)))
            }
        }
        controller.pause().stop().destroy()
        assertEquals(Arrays.asList("apple", "acorn", "berry", "\u00c9clair", "Zinc", "bob", "\u00c9mile", "Zed"), listed)
    }

    private fun insertCategory(resolver: ContentResolver, name: String, parent: Long?): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        values.put(Contract.Category.PARENT, parent)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }
}
