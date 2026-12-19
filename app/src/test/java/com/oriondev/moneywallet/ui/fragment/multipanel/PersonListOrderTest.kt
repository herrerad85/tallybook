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
class PersonListOrderTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"P\"}"
    }

    @Test
    fun thePeopleAreListedInNameOrderWhateverTheCaseOrAccentOfTheirFirstLetter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver: ContentResolver = context.contentResolver
        for (name in arrayOf("Zed", "apple", "bob", "\u00c9mile")) {
            val values = ContentValues()
            values.put(Contract.Person.NAME, name)
            values.put(Contract.Person.ICON, ICON)
            resolver.insert(DataContentProvider.CONTENT_PEOPLE, values)
        }
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val fragment = PersonMultiPanelFragment()
        controller.get().supportFragmentManager.beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val listed: MutableList<String> = ArrayList()
        (fragment.onCreateLoader(0, null) as CursorLoader).loadInBackground()!!.use { cursor ->
            while (cursor.moveToNext()) {
                listed.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Person.NAME)))
            }
        }
        controller.pause().stop().destroy()
        assertEquals(listOf("apple", "bob", "\u00c9mile", "Zed"), listed)
    }
}
