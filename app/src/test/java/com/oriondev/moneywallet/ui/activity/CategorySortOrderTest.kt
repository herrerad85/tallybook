package com.oriondev.moneywallet.ui.activity

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent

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
class CategorySortOrderTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private var mController: ActivityController<CategorySortActivity>? = null

    @After
    fun tearDown() {
        if (mController != null && !mController!!.get().isDestroyed) {
            mController!!.destroy()
        }
    }

    @Test
    fun categoriesAtTheSameIndexAreOfferedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver: ContentResolver = context.contentResolver
        for (name in arrayOf("Zed", "apple", "bob", "\u00c9mile")) {
            val values = ContentValues()
            values.put(Contract.Category.NAME, name)
            values.put(Contract.Category.ICON, ICON)
            values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
            values.put(Contract.Category.SHOW_REPORT, true)
            resolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)
        }
        val intent = Intent(context, CategorySortActivity::class.java)
        intent.putExtra(CategorySortActivity.TYPE, Contract.CategoryType.EXPENSE)
        mController = Robolectric.buildActivity(CategorySortActivity::class.java, intent).setup()
        val listed: MutableList<String> = ArrayList()
        (mController!!.get().onCreateLoader(0, null) as CursorLoader).loadInBackground()!!.use { cursor ->
            while (cursor.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.NAME)))
            }
        }
        assertEquals(listOf("apple", "bob", "\u00c9mile", "Zed"), listed)
    }
}
