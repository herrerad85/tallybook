package com.oriondev.moneywallet.storage.database

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SystemCategoryRelocalizedIconTest {

    companion object {

        private const val RETIRED_RUSSIAN_DEBT = "Долг"
        private const val EMOJI = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"💸\",\"emoji\":true}"
        private const val LETTERS = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"Д\"}"
    }

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
    }

    @Test
    fun aSystemCategoryRenamedForTheCurrentLanguageKeepsItsEmojiIcon() {
        storeDebtCategory(RETIRED_RUSSIAN_DEBT, EMOJI)

        SystemCategoryLocalizer.relocalize(context)

        val row = debtCategory()
        assertNotEquals(RETIRED_RUSSIAN_DEBT, row["category_name"])
        assertEquals(EMOJI, row["category_icon"])
    }

    @Test
    fun aSystemCategoryRenamedForTheCurrentLanguageGetsTheNewLettersOnItsLetterIcon() {
        storeDebtCategory(RETIRED_RUSSIAN_DEBT, LETTERS)

        SystemCategoryLocalizer.relocalize(context)

        val row = debtCategory()
        val name = row["category_name"] as String
        assertNotEquals(RETIRED_RUSSIAN_DEBT, name)
        assertEquals("{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"${name.substring(0, 1).uppercase()}\"}",
                row["category_icon"])
    }

    private fun storeDebtCategory(name: String, icon: String) {
        ledger.database().execSQL("UPDATE categories SET category_name = ?, category_icon = ? WHERE category_tag = ?",
                arrayOf<Any>(name, icon, Schema.CategoryTag.DEBT))
    }

    private fun debtCategory(): Map<String, Any?> =
            ledger.rows("categories", "category_tag = '${Schema.CategoryTag.DEBT}'").single()
}
