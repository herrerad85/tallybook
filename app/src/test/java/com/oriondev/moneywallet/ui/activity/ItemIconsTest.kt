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

package com.oriondev.moneywallet.ui.activity

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.ABACUS
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.EMOJI
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.UNTOUCHED
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.FLAMINGO
import com.oriondev.moneywallet.ui.activity.ItemIconsLedger.Companion.letters
import com.oriondev.moneywallet.utils.IconLoader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ItemIconsTest {

    companion object {

        private const val LATITUDE = 48.853699551665486
        private const val LONGITUDE = -0.12345678901234567
    }

    private lateinit var mContext: Context
    private lateinit var mLedger: ItemIconsLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = ItemIconsLedger(mContext)
    }

    @Test
    fun aNewIconLeavesEveryOtherColumnOfEveryKindAsItWasAndSoDoesTheUndo() {
        val wallet = mLedger.insertWallet("Cash", FLAMINGO)
        val items = listOf(wallet,
                mLedger.insertCategory("Cleaning", FLAMINGO),
                mLedger.insertEvent("Spring cleaning", FLAMINGO),
                mLedger.insertPlace("Hardware store", FLAMINGO, LATITUDE, LONGITUDE),
                mLedger.insertPerson("Ann", FLAMINGO),
                mLedger.insertDebt("Loan", FLAMINGO, wallet),
                mLedger.insertSaving("New bike", FLAMINGO, wallet))
        assertEquals(ItemIcons.Kind.values().toList(), items.map { it.kind })
        val before = items.map { mLedger.rowWithoutIcon(it) }

        val replaced = ItemIcons.change(mContext, items, IconLoader.parse(ABACUS)!!)

        assertEquals(items.associateWith { FLAMINGO }, replaced)
        assertEquals(items.map { ABACUS }, items.map { mLedger.iconOf(it) })
        assertEquals(before, items.map { mLedger.rowWithoutIcon(it) })

        ItemIcons.restore(mContext, replaced)

        assertEquals(items.map { FLAMINGO }, items.map { mLedger.iconOf(it) })
        assertEquals(before, items.map { mLedger.rowWithoutIcon(it) })
    }

    @Test
    fun theCoordinatesOfAPlaceSurviveToTheLastDigit() {
        val place = mLedger.insertPlace("Hardware store", FLAMINGO, LATITUDE, LONGITUDE)
        ItemIcons.change(mContext, listOf(place), IconLoader.parse(ABACUS)!!)
        assertEquals(ABACUS, mLedger.iconOf(place))
        assertEquals(LATITUDE, mLedger.row(place)["place_latitude"])
        assertEquals(LONGITUDE, mLedger.row(place)["place_longitude"])
    }

    @Test
    fun aPlaceWithoutCoordinatesStaysWithoutThem() {
        val place = mLedger.insertPlace("Hardware store", FLAMINGO, null, null)
        ItemIcons.change(mContext, listOf(place), IconLoader.parse(ABACUS)!!)
        assertEquals(ABACUS, mLedger.iconOf(place))
        assertNull(mLedger.row(place)["place_latitude"])
        assertNull(mLedger.row(place)["place_longitude"])
    }

    @Test
    fun aNewIconOnADebtChangesNothingOfItsOpeningTransactionButTheLastEditedTime() {
        val wallet = mLedger.insertWallet("Cash", ABACUS)
        val debt = mLedger.insertDebt("Loan", FLAMINGO, wallet)
        val opening = mLedger.transactions().single()
        ItemIcons.change(mContext, listOf(debt), IconLoader.parse(ABACUS)!!)
        assertEquals(ABACUS, mLedger.iconOf(debt))
        assertEquals(opening - "last_edit", mLedger.transactions().single() - "last_edit")
    }

    @Test
    fun aNewIconOnADebtKeepsItsPeople() {
        val wallet = mLedger.insertWallet("Cash", ABACUS)
        val ann = mLedger.insertPerson("Ann", ABACUS)
        val debt = mLedger.insertDebt("Loan", FLAMINGO, wallet, ann)
        assertEquals("<${ann.id}>", mLedger.peopleOf(debt))
        ItemIcons.change(mContext, listOf(debt), IconLoader.parse(ABACUS)!!)
        assertEquals(ABACUS, mLedger.iconOf(debt))
        assertEquals("<${ann.id}>", mLedger.peopleOf(debt))
    }

    @Test
    fun aColorGivesEachItemTheLettersOfItsOwnName() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val cleaning = mLedger.insertCategory("spring cleaning", FLAMINGO)
        val loan = mLedger.insertDebt("Bank loan", FLAMINGO, cash)
        ItemIcons.change(mContext, listOf(cash, cleaning, loan), IconLoader.parse(letters("#E91E63", "?"))!!)
        assertEquals(letters("#E91E63", "C"), mLedger.iconOf(cash))
        assertEquals(letters("#E91E63", "SC"), mLedger.iconOf(cleaning))
        assertEquals(letters("#E91E63", "BL"), mLedger.iconOf(loan))
    }

    @Test
    fun anEmojiIsTheSameForTheWholeGroup() {
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val ann = mLedger.insertPerson("Ann", FLAMINGO)
        ItemIcons.change(mContext, listOf(cash, ann), IconLoader.parse(EMOJI)!!)
        assertEquals(EMOJI, mLedger.iconOf(cash))
        assertEquals(EMOJI, mLedger.iconOf(ann))
    }

    @Test
    fun anItemThatAlreadyStoresTheSameIconIsNotWritten() {
        val cash = mLedger.insertWallet("Cash", letters("#E91E63", "C"))
        val bank = mLedger.insertWallet("Bank", letters("#E91E63", "C"))
        mLedger.markUntouched()
        val replaced = ItemIcons.change(mContext, listOf(cash, bank), IconLoader.parse(letters("#E91E63", "?"))!!)
        assertEquals(mapOf(bank to letters("#E91E63", "C")), replaced)
        assertEquals(UNTOUCHED, mLedger.row(cash)["last_edit"])
        assertNotEquals(UNTOUCHED, mLedger.row(bank)["last_edit"])
        assertEquals(letters("#E91E63", "B"), mLedger.iconOf(bank))
    }

    @Test
    fun undoPutsBackThePlainNameThatAnImportStoredAndAnEmptyIcon() {
        val ann = mLedger.insertPerson("Ann", "Ann")
        val cash = mLedger.insertWallet("Cash", null)
        val replaced = ItemIcons.change(mContext, listOf(ann, cash), IconLoader.parse(ABACUS)!!)
        assertEquals(listOf(ABACUS, ABACUS), listOf(mLedger.iconOf(ann), mLedger.iconOf(cash)))
        ItemIcons.restore(mContext, replaced)
        assertEquals("Ann", mLedger.iconOf(ann))
        assertNull(mLedger.iconOf(cash))
    }

    @Test
    fun undoKeepsANameAndANoteChangedAfterThePick() {
        val ann = mLedger.insertPerson("Ann", FLAMINGO)
        val replaced = ItemIcons.change(mContext, listOf(ann), IconLoader.parse(ABACUS)!!)
        mLedger.rename(ann, "Anna")
        ItemIcons.restore(mContext, replaced)
        assertEquals(FLAMINGO, mLedger.iconOf(ann))
        assertEquals("Anna", mLedger.row(ann)["person_name"])
        assertEquals("new note", mLedger.row(ann)["person_note"])
    }

    @Test
    fun undoSkipsAnItemDeletedAfterThePick() {
        val ann = mLedger.insertPerson("Ann", FLAMINGO)
        val cash = mLedger.insertWallet("Cash", FLAMINGO)
        val replaced = ItemIcons.change(mContext, listOf(ann, cash), IconLoader.parse(ABACUS)!!)
        mLedger.delete(ann)
        ItemIcons.restore(mContext, replaced)
        assertEquals(FLAMINGO, mLedger.iconOf(cash))
        assertEquals(emptyList<Any>(), mLedger.everything()[ItemIcons.Kind.PERSON])
    }
}
