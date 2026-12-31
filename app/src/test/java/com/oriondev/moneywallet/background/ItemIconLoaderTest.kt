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

package com.oriondev.moneywallet.background

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.ABACUS
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.EMOJI
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.PINK_FLAMINGO
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.FLAMINGO
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.letters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ItemIconLoaderTest {

    private lateinit var mContext: Context
    private lateinit var mLedger: ItemIconsLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = ItemIconsLedger(mContext)
    }

    @Test
    fun theMissingIconsComeFirstThenEveryKindInTheOrderOfTheMenu() {
        val cash = mLedger.insertWallet("Cash", ABACUS)
        mLedger.insertPerson("Ann", ABACUS)
        mLedger.insertPerson("Bob", "Bob")
        mLedger.insertSaving("Bike", ABACUS, cash)
        mLedger.insertDebt("Loan", ABACUS, cash)
        mLedger.insertPlace("Gym", ABACUS, null, null)
        mLedger.insertEvent("Trip", ABACUS)
        val sections = load()
        assertEquals(listOf(R.string.title_missing_icons, R.string.hint_wallets, R.string.menu_category,
                R.string.menu_event, R.string.menu_place, R.string.menu_people, R.string.menu_debt,
                R.string.menu_saving), sections.map { it.title })
        assertEquals(listOf("Bob"), titles(R.string.title_missing_icons))
        assertEquals(listOf("Ann"), titles(R.string.menu_people))
        assertEquals(listOf("Bike"), titles(R.string.menu_saving))
        assertEquals(listOf("Loan"), titles(R.string.menu_debt))
    }

    @Test
    fun nothingIsHeadedMissingWhenEveryIconCanBeDrawn() {
        mLedger.insertWallet("Cash", ABACUS)
        mLedger.insertPerson("Ann", letters("#E91E63", "A"))
        mLedger.insertPlace("Gym", EMOJI, null, null)
        assertEquals(listOf(R.string.hint_wallets, R.string.menu_category, R.string.menu_place, R.string.menu_people),
                load().map { it.title })
    }

    @Test
    fun itemsThatStoreTheSameMissingPictureShareOneRowNamedInPlainWords() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val cleaning = mLedger.insertCategory("Cleaning", FLAMINGO)
        val trip = mLedger.insertEvent("Trip", FLAMINGO)
        val row = rows(R.string.title_missing_icons).single()
        assertEquals("flamingo float", row.title)
        assertEquals("Cash, Cleaning, Trip", row.usedBy)
        assertEquals(listOf(cash, cleaning, trip), row.items)
        assertNull(row.icon)
    }

    @Test
    fun theSameMissingPictureInTwoColorsIsTwoRows() {
        mLedger.insertWallet("Cash", FLAMINGO)
        mLedger.insertWallet("Bank", PINK_FLAMINGO)
        val rows = rows(R.string.title_missing_icons)
        assertEquals(listOf("flamingo float", "flamingo float"), rows.map { it.title })
        assertEquals(setOf("Cash", "Bank"), rows.map { it.usedBy }.toSet())
    }

    @Test
    fun peopleThatStoreTheSamePlainNameKeepARowEachTitledWithTheirName() {
        val first = mLedger.insertPerson("Ann", "Ann")
        val second = mLedger.insertPerson("Ann", "Ann")
        val rows = rows(R.string.title_missing_icons)
        assertEquals(listOf("Ann", "Ann"), rows.map { it.title })
        assertEquals(listOf(null, null), rows.map { it.usedBy })
        assertEquals(setOf(listOf(first), listOf(second)), rows.map { it.items }.toSet())
    }

    @Test
    fun aPictureTheAppDrawsWithACloseOneIsNotMissing() {
        mLedger.insertWallet("Card", "{\"type\":\"resource\",\"resource\":\"ic_icon_creditcard\"}")
        assertEquals(listOf("Card"), titles(R.string.hint_wallets))
        assertEquals(emptyList<String>(), titles(R.string.title_missing_icons))
    }

    @Test
    fun archivedWalletsFinishedDebtsAndSavingsAndSystemCategoriesAreListed() {
        val old = mLedger.insertWallet("Old", ABACUS, archived = true)
        mLedger.insertDebt("Loan", ABACUS, old)
        mLedger.insertSaving("Bike", ABACUS, old)
        assertEquals(listOf("Old"), titles(R.string.hint_wallets))
        assertEquals(listOf("Loan"), titles(R.string.menu_debt))
        assertEquals(listOf("Bike"), titles(R.string.menu_saving))
        assertEquals(true, titles(R.string.menu_category).containsAll(listOf("Transfer", "Tax", "Deposit")))
    }

    private fun load(): List<ItemIconLoader.Section> = ItemIconLoader(mContext).loadInBackground()!!

    private fun rows(title: Int): List<ItemIconLoader.Row> = load().filter { it.title == title }.flatMap { it.rows }

    private fun titles(title: Int): List<String?> = rows(title).map { it.title }
}
