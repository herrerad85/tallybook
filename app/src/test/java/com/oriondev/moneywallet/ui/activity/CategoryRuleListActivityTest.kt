package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.view.View

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.idleMainLooper
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.shownDialogMessages
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.snackbarText
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.snackbarsOf
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.undoOf
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.utils.IconLoader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivity
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class CategoryRuleListActivityTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val DATE = "2026-01-05 12:00:00"
        private const val CATEGORY_PICKER = "NewEditCategoryRuleActivity::Tag::CategoryPicker"
        private const val REQUEST_CATEGORY_RULE = 376
        private const val REQUEST_CODE_LOCK_ACTIVITY = 20
    }

    private lateinit var context: Context
    private lateinit var mResolver: ContentResolver
    private var wallet = 0L
    private var groceries = 0L
    private var shop = 0L
    private var bigShop = 0L
    private var cornerShop = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
        wallet = insertWallet()
        groceries = insertCategory("Groceries")
        shop = insertCategory("Shop")
        bigShop = insertTransaction("Big shop")
        cornerShop = insertTransaction("Corner shop")
    }

    @Test
    fun savingANewRuleReturnsTheIdOfTheStoredRow() {
        ActivityScenario.launch<NewEditCategoryRuleActivity>(editorIntent(NewEditItemActivity.Mode.NEW_ITEM, null)).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<MaterialEditText>(R.id.pattern_edit_text).setText("shop")
                (activity.supportFragmentManager.findFragmentByTag(CATEGORY_PICKER) as CategoryPicker)
                        .setCategory(Category(shop, "Shop", IconLoader.parse(ICON), Contract.CategoryType.EXPENSE))
                save(activity)
                assertTrue("save left the editor open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                val result = shadowOf(activity).resultIntent
                assertNotNull("save returned no data", result)
                assertEquals(storedRuleId("shop"), result.getLongExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, 0L))
            }
        }
    }

    @Test
    fun savingAStoredRuleReturnsItsOwnId() {
        val rule = insertRule("market")
        ActivityScenario.launch<NewEditCategoryRuleActivity>(editorIntent(NewEditItemActivity.Mode.EDIT_ITEM, rule)).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<MaterialEditText>(R.id.pattern_edit_text).setText("shop")
                save(activity)
                assertTrue("save left the editor open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                val result = shadowOf(activity).resultIntent
                assertNotNull("save returned no data", result)
                assertEquals(rule, result.getLongExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, 0L))
                assertEquals(rule, storedRuleId("shop"))
            }
        }
    }

    @Test
    fun theFabAndARowClickStartTheEditorForAResult() {
        val rule = insertRule("shop")
        launch { activity ->
            val added = clickFab(activity)
            assertEquals(NewEditCategoryRuleActivity::class.java.name, added.intent.component!!.className)
            assertEquals(REQUEST_CATEGORY_RULE, added.requestCode)
            assertEquals(NewEditItemActivity.Mode.NEW_ITEM, added.intent.getSerializableExtra(NewEditItemActivity.MODE))

            activity.onCategoryRuleClick(rule)
            val opened = shadowOf(activity).nextStartedActivityForResult
            assertNotNull("a row click started nothing for a result", opened)
            assertEquals(NewEditCategoryRuleActivity::class.java.name, opened.intent.component!!.className)
            assertEquals(REQUEST_CATEGORY_RULE, opened.requestCode)
            assertEquals(NewEditItemActivity.Mode.EDIT_ITEM, opened.intent.getSerializableExtra(NewEditItemActivity.MODE))
            assertEquals(rule, opened.intent.getLongExtra(NewEditItemActivity.ID, 0L))
        }
    }

    @Test
    fun aRuleTheEditorSavedWithPastTransactionsOffersToApplyItWithTheirCount() {
        ActivityScenario.launch(CategoryRuleListActivity::class.java).use { scenario ->
            lateinit var editor: Intent
            scenario.onActivity { activity ->
                idleMainLooper()
                editor = clickFab(activity).intent
            }
            var resultCode = Activity.RESULT_CANCELED
            var data: Intent? = null
            ActivityScenario.launch<NewEditCategoryRuleActivity>(editor).use { editorScenario ->
                editorScenario.onActivity { activity ->
                    activity.findViewById<MaterialEditText>(R.id.pattern_edit_text).setText("shop")
                    (activity.supportFragmentManager.findFragmentByTag(CATEGORY_PICKER) as CategoryPicker)
                            .setCategory(Category(shop, "Shop", IconLoader.parse(ICON), Contract.CategoryType.EXPENSE))
                    save(activity)
                    resultCode = shadowOf(activity).resultCode
                    data = shadowOf(activity).resultIntent
                }
            }
            scenario.onActivity { activity ->
                shadowOf(activity).receiveResult(editor, resultCode, data)
                idleMainLooper()
                assertEquals(listOf(context.resources.getQuantityString(R.plurals.message_apply_category_rule, 2, 2)),
                        shownDialogMessages())
                assertEquals("Apply this rule to 2 past transactions?", shownDialogMessages().single())
                assertEquals(context.getString(R.string.action_apply), button(DialogInterface.BUTTON_POSITIVE).text.toString())
                assertEquals(context.getString(R.string.action_not_now), button(DialogInterface.BUTTON_NEGATIVE).text.toString())
            }
        }
    }

    @Test
    fun noOfferIsShownWithoutPastTransactionsACanceledEditorOrAnId() {
        val empty = insertRule("tea")
        val rule = insertRule("shop")
        launch { activity ->
            returnFromEditor(activity, Activity.RESULT_OK, empty)
            returnFromEditor(activity, Activity.RESULT_CANCELED, rule)
            returnFromEditor(activity, Activity.RESULT_CANCELED, null)
            returnFromEditor(activity, Activity.RESULT_OK, null)
            assertEquals(0, ShadowDialog.getShownDialogs().size)
            assertEquals(listOf(groceries, groceries), categoriesOf(bigShop, cornerShop))
        }
    }

    @Test
    fun applyChangesTheRowsAndUndoOnTheSnackbarPutsThemBack() {
        val rule = insertRule("shop")
        val before = transactionRows()
        launch { activity ->
            returnFromEditor(activity, Activity.RESULT_OK, rule)
            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()

            assertEquals(listOf(shop, shop), categoriesOf(bigShop, cornerShop))
            val snackbar = snackbarsOf(activity).single()
            assertEquals(context.resources.getQuantityString(R.plurals.snackbar_message_category_rule_applied, 2, 2), snackbarText(snackbar))
            assertEquals("2 transactions changed", snackbarText(snackbar))
            val undo = undoOf(snackbar)
            assertEquals(context.getString(R.string.action_undo), undo.text.toString())

            undo.performClick()
            idleMainLooper()

            assertEquals(before, transactionRows())
            assertEquals(emptyList<String>(), shownDialogMessages())
        }
    }

    @Test
    fun undoTappedTwicePutsTheRowsBackOnceAndShowsNoError() {
        val rule = insertRule("shop")
        val before = transactionRows()
        launch { activity ->
            returnFromEditor(activity, Activity.RESULT_OK, rule)
            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            assertEquals(listOf(shop, shop), categoriesOf(bigShop, cornerShop))

            val undo = undoOf(snackbarsOf(activity).single())
            undo.performClick()
            undo.performClick()
            idleMainLooper()

            assertEquals(before, transactionRows())
            assertEquals(emptyList<String>(), shownDialogMessages())
        }
    }

    @Test
    @Config(qualifiers = "w800dp-h600dp")
    fun applyOnAWideScreenShowsTheSnackbarToo() {
        val rule = insertRule("shop")
        launch { activity ->
            assertNull(activity.findViewById<View>(R.id.primary_panel_container_frame_layout))
            returnFromEditor(activity, Activity.RESULT_OK, rule)
            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()

            assertEquals(listOf(shop, shop), categoriesOf(bigShop, cornerShop))
            assertEquals("2 transactions changed", snackbarText(snackbarsOf(activity).single()))
        }
    }

    @Test
    fun anUndoThatPutsNothingBackSaysSo() {
        val rule = insertRule("shop")
        launch { activity ->
            returnFromEditor(activity, Activity.RESULT_OK, rule)
            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            for (transaction in listOf(bigShop, cornerShop)) {
                mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, transaction),
                        ContentValues().apply { put(Contract.Transaction.CATEGORY_ID, groceries) }, null, null)
            }
            val edited = transactionRows()

            undoOf(snackbarsOf(activity).single()).performClick()
            idleMainLooper()

            assertEquals(edited, transactionRows())
            assertEquals(listOf(context.getString(R.string.message_error_restore_category_rule)), shownDialogMessages())
        }
    }

    @Test
    fun notNowChangesNothingAndTheRuleStaysSaved() {
        val rule = insertRule("shop")
        val before = transactionRows()
        launch { activity ->
            returnFromEditor(activity, Activity.RESULT_OK, rule)
            button(DialogInterface.BUTTON_NEGATIVE).performClick()
            idleMainLooper()

            assertEquals(before, transactionRows())
            assertEquals(rule, storedRuleId("shop"))
            assertTrue("a snackbar was shown", snackbarsOf(activity).isEmpty())
        }
    }

    @Test
    fun applyAfterEveryRowWasRecategorizedShowsNoSnackbarAndChangesNothing() {
        val rule = insertRule("shop")
        launch { activity ->
            returnFromEditor(activity, Activity.RESULT_OK, rule)
            for (transaction in listOf(bigShop, cornerShop)) {
                mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, transaction),
                        ContentValues().apply { put(Contract.Transaction.CATEGORY_ID, shop) }, null, null)
            }
            val recategorized = transactionRows()

            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()

            assertEquals(recategorized, transactionRows())
            assertTrue("a snackbar was shown", snackbarsOf(activity).isEmpty())
        }
    }

    @Test
    fun aLockScreenResultStillReachesTheBaseActivity() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        PreferenceManager.setLastLockTime(0L)
        try {
            ActivityScenario.launch(CategoryRuleListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val started = shadowOf(activity).nextStartedActivityForResult
                    assertEquals(LockActivity::class.java.name, started.intent.component!!.className)
                    assertEquals(REQUEST_CODE_LOCK_ACTIVITY, started.requestCode)
                    assertEquals(LockActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
                    shadowOf(activity).receiveResult(started.intent, Activity.RESULT_CANCELED, null)
                }
                scenario.moveToState(Lifecycle.State.STARTED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                scenario.onActivity { activity ->
                    assertNull("a canceled lock screen was not seen by the base activity",
                            shadowOf(activity).nextStartedActivity)
                }
            }
        } finally {
            PreferenceManager.setCurrentLockMode(LockMode.NONE)
        }
    }

    private fun launch(body: (CategoryRuleListActivity) -> Unit) {
        ActivityScenario.launch(CategoryRuleListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                idleMainLooper()
                body(activity)
            }
        }
    }

    private fun clickFab(activity: CategoryRuleListActivity): ShadowActivity.IntentForResult {
        activity.findViewById<View>(R.id.floating_action_button).performClick()
        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("the fab started nothing for a result", started)
        return started
    }

    private fun returnFromEditor(activity: CategoryRuleListActivity, resultCode: Int, rule: Long?) {
        val editor = clickFab(activity).intent
        val data = rule?.let { Intent().putExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, it) }
        shadowOf(activity).receiveResult(editor, resultCode, data)
        idleMainLooper()
    }

    private fun button(which: Int) = (ShadowDialog.getLatestDialog() as AlertDialog).getButton(which)

    private fun save(activity: NewEditCategoryRuleActivity) {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_save_changes, 0)
    }

    private fun editorIntent(mode: NewEditItemActivity.Mode, id: Long?): Intent {
        val intent = Intent(context, NewEditCategoryRuleActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, mode)
        if (id != null) {
            intent.putExtra(NewEditItemActivity.ID, id)
        }
        return intent
    }

    private fun storedRuleId(pattern: String): Long =
            mResolver.query(DataContentProvider.CONTENT_CATEGORY_RULES, arrayOf(Contract.CategoryRule.ID),
                    Contract.CategoryRule.PATTERN + " = ?", arrayOf(pattern), null)!!.use {
                assertEquals(1, it.count)
                it.moveToFirst()
                it.getLong(0)
            }

    private fun categoriesOf(vararg transactions: Long): List<Long> = transactions.map { transaction ->
        mResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, transaction),
                arrayOf(Contract.Transaction.CATEGORY_ID), null, null, null)!!.use {
            assertTrue(it.moveToFirst())
            it.getLong(0)
        }
    }

    private fun transactionRows(): List<Map<String, Any?>> =
            mResolver.query(DataContentProvider.CONTENT_TRANSACTIONS, null, null, null, Contract.Transaction.ID)!!.use {
                val rows = mutableListOf<Map<String, Any?>>()
                while (it.moveToNext()) {
                    rows.add(it.columnNames.indices.associate { index -> it.getColumnName(index) to it.getString(index) })
                }
                rows
            }

    private fun insertWallet(): Long = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, ContentValues().apply {
        put(Contract.Wallet.NAME, "Cash")
        put(Contract.Wallet.ICON, ICON)
        put(Contract.Wallet.CURRENCY, "EUR")
        put(Contract.Wallet.START_MONEY, 0L)
        put(Contract.Wallet.COUNT_IN_TOTAL, true)
        put(Contract.Wallet.ARCHIVED, false)
    })!!)

    private fun insertCategory(name: String): Long = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, ContentValues().apply {
        put(Contract.Category.NAME, name)
        put(Contract.Category.ICON, ICON)
        put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        put(Contract.Category.SHOW_REPORT, true)
    })!!)

    private fun insertRule(pattern: String): Long = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORY_RULES, ContentValues().apply {
        put(Contract.CategoryRule.PATTERN, pattern)
        put(Contract.CategoryRule.CATEGORY_ID, shop)
    })!!)

    private fun insertTransaction(description: String): Long = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, ContentValues().apply {
        put(Contract.Transaction.MONEY, 900L)
        put(Contract.Transaction.DATE, DATE)
        put(Contract.Transaction.DESCRIPTION, description)
        put(Contract.Transaction.CATEGORY_ID, groceries)
        put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        put(Contract.Transaction.TYPE, Contract.TransactionType.STANDARD)
        put(Contract.Transaction.WALLET_ID, wallet)
        put(Contract.Transaction.CONFIRMED, true)
        put(Contract.Transaction.COUNT_IN_TOTAL, true)
    })!!)
}
