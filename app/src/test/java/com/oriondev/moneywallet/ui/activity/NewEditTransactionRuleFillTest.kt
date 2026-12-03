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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.widget.EditText

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

import java.time.Duration
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

@RunWith(RobolectricTestRunner::class)
class NewEditTransactionRuleFillTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val CATEGORY_PICKER = "NewEditTransactionActivity::Tag::CategoryPicker"
    }

    private val mContext: Context
        get() = ApplicationProvider.getApplicationContext()

    private val mResolver: ContentResolver
        get() = mContext.contentResolver

    private var mWallet = 0L
    private var mFuel = 0L
    private var mFood = 0L

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(mContext)
        mWallet = insertWallet("Cash", "EUR")
        mFuel = insertCategory("Fuel")
        mFood = insertCategory("Food")
        insertRule("fuel", mFuel)
    }

    @Test
    fun theRuleCategoryAppearsHalfASecondAfterTheDescriptionIsTyped() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "fuel")
                advance(499L)
                assertNoCategory(activity)
                advance(1L)
                assertCategory(activity, mFuel, "Fuel")
            }
        }
    }

    @Test
    fun typingThatKeepsGoingWaitsForTheLastChange() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "f")
                advance(400L)
                type(activity, "fuel")
                advance(400L)
                assertNoCategory(activity)
                advance(100L)
                assertCategory(activity, mFuel, "Fuel")
            }
        }
    }

    @Test
    fun aDescriptionThatStopsMatchingClearsTheRuleCategoryOnceTheDelayPasses() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "fuel")
                advance(500L)
                assertCategory(activity, mFuel, "Fuel")
                type(activity, "food shop")
                advance(500L)
                assertNoCategory(activity)
            }
        }
    }

    @Test
    fun aCategoryTheUserPickedSurvivesTyping() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                categoryPicker(activity).setCategory(food())
                type(activity, "fuel")
                advance(500L)
                assertCategory(activity, mFood, "Food")
            }
        }
    }

    @Test
    fun typingIntoAnExistingTransactionLeavesItsCategoryAlone() {
        val transaction = insertTransaction(mFood)
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(transaction)).use { scenario ->
            scenario.onActivity { activity ->
                assertCategory(activity, mFood, "Food")
                type(activity, "fuel")
                advance(500L)
                assertCategory(activity, mFood, "Food")
            }
        }
    }

    @Test
    fun aFillPendingWhenTheEditorIsDestroyedDoesNotRun() {
        lateinit var picker: CategoryPicker
        lateinit var field: MaterialEditText
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                picker = categoryPicker(activity)
                field = activity.findViewById(R.id.category_edit_text)
                type(activity, "fuel")
                advance(100L)
            }
            scenario.moveToState(Lifecycle.State.DESTROYED)
            advance(1000L)
            assertNull(picker.getCurrentCategory())
            assertEquals("", field.getTextAsString())
        }
    }

    @Test
    fun aFillPendingWhenTheStateIsSavedDoesNotRun() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "fuel")
                advance(100L)
                activity.onSaveInstanceState(Bundle())
                advance(1000L)
                assertNoCategory(activity)
            }
        }
    }

    @Test
    fun aCategoryTheUserPickedSurvivesTypingAndARecreate() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                categoryPicker(activity).setCategory(food())
                type(activity, "fuel")
                advance(500L)
                assertCategory(activity, mFood, "Food")
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals("fuel", activity.findViewById<MaterialEditText>(R.id.description_edit_text).getTextAsString())
                advance(500L)
                assertCategory(activity, mFood, "Food")
            }
        }
    }

    private fun type(activity: NewEditTransactionActivity, text: String) {
        activity.findViewById<EditText>(R.id.description_edit_text).setText(text)
    }

    private fun advance(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
    }

    private fun assertCategory(activity: NewEditTransactionActivity, id: Long, name: String) {
        assertEquals(id, categoryPicker(activity).getCurrentCategory()?.getId())
        assertEquals(name, activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
    }

    private fun assertNoCategory(activity: NewEditTransactionActivity) {
        assertNull(categoryPicker(activity).getCurrentCategory())
        assertEquals("", activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
    }

    private fun categoryPicker(activity: NewEditTransactionActivity): CategoryPicker {
        return activity.supportFragmentManager.findFragmentByTag(CATEGORY_PICKER) as CategoryPicker
    }

    private fun food(): Category {
        return Category(mFood, "Food", IconLoader.parse(ICON), Contract.CategoryType.EXPENSE, null)
    }

    private fun newItemIntent(): Intent {
        val intent = Intent(mContext, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }

    private fun editIntent(transaction: Long): Intent {
        val intent = Intent(mContext, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, transaction)
        return intent
    }

    private fun insertWallet(name: String, currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.getValue())
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun insertRule(pattern: String, category: Long) {
        val values = ContentValues()
        values.put(Contract.CategoryRule.PATTERN, pattern)
        values.put(Contract.CategoryRule.CATEGORY_ID, category)
        mResolver.insert(DataContentProvider.CONTENT_CATEGORY_RULES, values)
    }

    private fun insertTransaction(category: Long): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, 1000L)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(Date()))
        values.put(Contract.Transaction.DESCRIPTION, "")
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, mWallet)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }
}
