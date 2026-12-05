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

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.MoneyPicker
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
import org.robolectric.shadows.ShadowDialog

import java.time.Duration
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class NewEditTransactionRuleFillTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val CATEGORY_PICKER = "NewEditTransactionActivity::Tag::CategoryPicker"
        private const val MONEY_PICKER = "NewEditTransactionActivity::Tag::MoneyPicker"
        private const val PART_CATEGORY_PICKER = "NewEditTransactionActivity::Tag::PartCategoryPicker"
        private const val PART_MONEY_PICKER = "NewEditTransactionActivity::Tag::PartMoneyPicker"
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

    @Test
    fun aTickedPickWritesOneRuleForTheTrimmedDescriptionOnSave() {
        val before = countTransactions()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "  Starbucks  ")
                pick(activity, mFood, true)
                assertCategory(activity, mFood, "Food")
                assertEquals(listOf("fuel" to mFuel), rules())
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(before + 1, countTransactions())
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to mFood), rules())
    }

    @Test
    fun theRuleKeepsTheTextTickedAndNotADescriptionEditedAfterThePick() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                type(activity, "Amazon")
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to mFood), rules())
    }

    @Test
    fun anUntickedPickOfTheSameCategoryAfterATickedOneWritesNoRule() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                pick(activity, mFood, false)
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun aTickedTapOnACategoryThatIsGoneFollowedByTheRuleFillWritesNoRule() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks fuel")
                val picker = openPicker(activity)
                assertEquals(1, mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, mFood), null, null))
                val (resultCode, data) = pickInPicker(picker, mFood, true)
                shadowOf(activity).receiveResult(picker, resultCode, data)
                assertNoCategory(activity)
                advance(500L)
                assertCategory(activity, mFuel, "Fuel")
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun aDiscardedTransactionWritesNoRule() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                activity.onBackPressedDispatcher.onBackPressed()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(activity.getString(R.string.action_discard), dialog.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue("discard left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun aSaveThatFailsValidationWritesNoRule() {
        val before = countTransactions()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                save(activity)
                assertFalse(activity.isFinishing)
                assertDialogMessage(activity, R.string.error_input_missing_amount)
            }
        }
        assertEquals(before, countTransactions())
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun aSaveTheDatabaseRefusesWritesNoRule() {
        val spare = insertCategory("Spare")
        val before = countTransactions()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                (activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker).setMoney(9000L)
                activity.findViewById<View>(R.id.split_edit_text).performClick()
                (activity.supportFragmentManager.findFragmentByTag(PART_CATEGORY_PICKER) as CategoryPicker)
                        .setCategory(Category(spare, "Spare", IconLoader.parse(ICON), Contract.CategoryType.EXPENSE, null))
                (activity.supportFragmentManager.findFragmentByTag(PART_MONEY_PICKER) as MoneyPicker).setMoney(2000L)
                assertEquals(1, mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, spare), null, null))
                save(activity)
                assertFalse(activity.isFinishing)
                assertDialogMessage(activity, R.string.error_split_not_saved)
            }
        }
        assertEquals(before, countTransactions())
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun aNewTransactionWhoseInsertGivesNoRowWritesNoRule() {
        val before = countTransactions()
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                assertEquals(1, mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, mWallet), null, null))
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                assertNull(shadowOf(activity).resultIntent)
            }
        }
        assertEquals(before, countTransactions())
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun aCanceledPickKeepsTheTickedRule() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                val picker = openPicker(activity)
                shadowOf(activity).receiveResult(picker, Activity.RESULT_CANCELED, null)
                assertCategory(activity, mFood, "Food")
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to mFood), rules())
    }

    @Test
    fun aRecreateBetweenOpeningThePickerAndItsResultStillWritesTheTickedText() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            var requestCode = 0
            lateinit var picker: Intent
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                activity.findViewById<View>(R.id.category_edit_text).performClick()
                val started = shadowOf(activity).nextStartedActivityForResult
                requestCode = started.requestCode
                picker = started.intent
            }
            val (resultCode, data) = pickInPicker(picker, mFood, true)
            scenario.recreate()
            scenario.onActivity { activity ->
                activity.activityResultRegistry.dispatchResult(requestCode, resultCode, data)
                shadowOf(Looper.getMainLooper()).idle()
                assertCategory(activity, mFood, "Food")
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to mFood), rules())
    }

    @Test
    fun aTickedPickSurvivesARecreateOfTheEditorAndIsWrittenOnSave() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertCategory(activity, mFood, "Food")
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to mFood), rules())
    }

    @Test
    fun aTickedPickOnTheCategoryAlreadyShownStillAsksBeforeBackAfterARecreate() {
        val transaction = insertTransaction(mFood, "Starbucks")
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(transaction)).use { scenario ->
            scenario.onActivity { activity ->
                pick(activity, mFood, true)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertCategory(activity, mFood, "Food")
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse("back closed the editor without asking", activity.isFinishing)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(activity.getString(R.string.action_discard), dialog.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
            }
        }
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun tickingOnTheCategoryAlreadyShownAsksBeforeBackDiscardsIt() {
        val transaction = insertTransaction(mFood, "Starbucks")
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(transaction)).use { scenario ->
            scenario.onActivity { activity ->
                assertCategory(activity, mFood, "Food")
                pick(activity, mFood, true)
                assertCategory(activity, mFood, "Food")
                activity.onBackPressedDispatcher.onBackPressed()
                assertFalse("back closed the editor without asking", activity.isFinishing)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(activity.getString(R.string.action_discard), dialog.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
                assertEquals(activity.getString(R.string.action_keep_editing), dialog.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString())
            }
        }
        assertEquals(listOf("fuel" to mFuel), rules())
    }

    @Test
    fun anEditedTransactionWritesTheRuleOnSave() {
        val transaction = insertTransaction(mFuel, "Starbucks")
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(transaction)).use { scenario ->
            scenario.onActivity { activity ->
                pick(activity, mFood, true)
                save(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to mFood), rules())
    }

    @Test
    fun aCategoryMadeWithThePickerFabWhileTheBoxIsTickedGetsTheRule() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                val picker = openPicker(activity)
                var resultCode = Activity.RESULT_CANCELED
                var data: Intent? = null
                ActivityScenario.launch<CategoryPickerActivity>(picker).use { pickerScenario ->
                    pickerScenario.onActivity { pickerActivity ->
                        pickerActivity.findViewById<android.widget.CompoundButton>(R.id.rule_check_box).isChecked = true
                        pickerActivity.findViewById<EditText>(R.id.search_edit_text).setText("Coffee")
                        pickerActivity.findViewById<View>(R.id.floating_action_button).performClick()
                        val editor = shadowOf(pickerActivity).nextStartedActivityForResult.intent
                        val coffee = insertCategory("Coffee")
                        shadowOf(pickerActivity).receiveResult(editor, Activity.RESULT_OK,
                                Intent().putExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, coffee))
                        resultCode = shadowOf(pickerActivity).resultCode
                        data = shadowOf(pickerActivity).resultIntent
                    }
                }
                shadowOf(activity).receiveResult(picker, resultCode, data)
                assertEquals("Coffee", activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        val coffee = categoryNamed("Coffee")
        assertEquals(listOf("fuel" to mFuel, "Starbucks" to coffee), rules())
    }

    @Test
    fun aRuleWrittenFromThePickerFillsTheNextTransactionWhoseDescriptionContainsIt() {
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks")
                pick(activity, mFood, true)
                saveWithMoney(activity)
                assertTrue("save left the editor open", activity.isFinishing)
            }
        }
        ActivityScenario.launch<NewEditTransactionActivity>(newItemIntent()).use { scenario ->
            scenario.onActivity { activity ->
                type(activity, "Starbucks Reserve")
                advance(500L)
                assertCategory(activity, mFood, "Food")
            }
        }
    }

    private fun openPicker(activity: NewEditTransactionActivity): Intent {
        activity.findViewById<View>(R.id.category_edit_text).performClick()
        val started = shadowOf(activity).nextStartedActivityForResult
        assertEquals(CategoryPickerActivity::class.java.name, started.intent.component!!.className)
        return started.intent
    }

    private fun pickInPicker(picker: Intent, category: Long, tick: Boolean): Pair<Int, Intent?> {
        var resultCode = Activity.RESULT_CANCELED
        var data: Intent? = null
        ActivityScenario.launch<CategoryPickerActivity>(picker).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<android.widget.CompoundButton>(R.id.rule_check_box).isChecked = tick
                activity.onCategoryClick(category)
                resultCode = shadowOf(activity).resultCode
                data = shadowOf(activity).resultIntent
            }
        }
        return resultCode to data
    }

    private fun pick(activity: NewEditTransactionActivity, category: Long, tick: Boolean) {
        val picker = openPicker(activity)
        val (resultCode, data) = pickInPicker(picker, category, tick)
        shadowOf(activity).receiveResult(picker, resultCode, data)
    }

    private fun save(activity: NewEditTransactionActivity) {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_save_changes, 0)
    }

    private fun saveWithMoney(activity: NewEditTransactionActivity) {
        (activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker).setMoney(1000L)
        save(activity)
    }

    private fun assertDialogMessage(activity: NewEditTransactionActivity, message: Int) {
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        assertEquals(activity.getString(message), dialog.findViewById<TextView>(android.R.id.message)!!.text.toString())
    }

    private fun rules(): List<Pair<String, Long>> {
        val rules = mutableListOf<Pair<String, Long>>()
        mResolver.query(DataContentProvider.CONTENT_CATEGORY_RULES, arrayOf(Contract.CategoryRule.PATTERN, Contract.CategoryRule.CATEGORY_ID),
                null, null, Contract.CategoryRule.INDEX + " ASC, " + Contract.CategoryRule.ID + " ASC")!!.use { cursor ->
            while (cursor.moveToNext()) {
                rules.add(cursor.getString(0) to cursor.getLong(1))
            }
        }
        return rules
    }

    private fun countTransactions(): Int {
        mResolver.query(DataContentProvider.CONTENT_TRANSACTIONS, arrayOf(Contract.Transaction.ID), null, null, null)!!.use { cursor ->
            return cursor.count
        }
    }

    private fun categoryNamed(name: String): Long {
        mResolver.query(DataContentProvider.CONTENT_CATEGORIES, arrayOf(Contract.Category.ID), Contract.Category.NAME + " = ?",
                arrayOf(name), null)!!.use { cursor ->
            assertTrue("no category $name", cursor.moveToFirst())
            return cursor.getLong(0)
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

    private fun insertTransaction(category: Long, description: String = ""): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, 1000L)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(Date()))
        values.put(Contract.Transaction.DESCRIPTION, description)
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, mWallet)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }
}
