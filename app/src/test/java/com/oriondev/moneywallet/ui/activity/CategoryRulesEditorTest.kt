package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.view.View
import android.view.ViewGroup

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class CategoryRulesEditorTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val DATE = "2026-01-05 12:00:00"
        private const val REQUEST_CODE_LOCK_ACTIVITY = 20
    }

    private lateinit var context: Context
    private lateinit var mResolver: ContentResolver
    private var wallet = 0L
    private var groceries = 0L
    private var shop = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
        wallet = insertWallet()
        groceries = insertCategory("Groceries")
        shop = insertCategory("Shop")
    }

    @Test
    fun onlyTheRulesOfTheCategoryAreListedInTheOrderTheyAreMatched() {
        insertRule("later", shop, 7)
        insertRule("milk", groceries, 3)
        insertRule("sooner", shop, 1)
        launch { activity ->
            assertEquals(View.VISIBLE, section(activity).visibility)
            assertEquals(listOf("sooner", "later"), listed(activity))
            assertEquals("Remove “sooner”", removeButton(activity, 0).contentDescription)
        }
    }

    @Test
    fun aNewCategoryHasNoList() {
        insertRule("milk", groceries, 0)
        val intent = Intent(context, NewEditCategoryActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        ActivityScenario.launch<NewEditCategoryActivity>(intent).use { scenario ->
            scenario.onActivity { assertEquals(View.GONE, section(it).visibility) }
        }
    }

    @Test
    fun aSystemCategoryHasNoListBeforeOrAfterARotation() {
        val system = mResolver.query(DataContentProvider.CONTENT_CATEGORIES, arrayOf(Contract.Category.ID),
                Contract.Category.TYPE + " = ?", arrayOf(Contract.CategoryType.SYSTEM.value.toString()), null)!!.use {
            assertTrue("the database has no system category", it.moveToFirst())
            it.getLong(0)
        }
        ActivityScenario.launch<NewEditCategoryActivity>(categoryIntent(system)).use { scenario ->
            scenario.onActivity { assertEquals(View.GONE, section(it).visibility) }
            scenario.recreate()
            scenario.onActivity { assertEquals(View.GONE, section(it).visibility) }
        }
    }

    @Test
    fun theListIsReadAgainAfterARotation() {
        insertRule("sooner", shop, 0)
        insertRule("later", shop, 1)
        ActivityScenario.launch<NewEditCategoryActivity>(categoryIntent(shop)).use { scenario ->
            scenario.recreate()
            scenario.onActivity { assertEquals(listOf("sooner", "later"), listed(it)) }
        }
    }

    @Test
    fun theListIsReadAgainWhenTheScreenComesBack() {
        val moved = insertRule("coffee", shop, 0)
        insertRule("bakery", shop, 1)
        ActivityScenario.launch<NewEditCategoryActivity>(categoryIntent(shop)).use { scenario ->
            scenario.onActivity { assertEquals(listOf("coffee", "bakery"), listed(it)) }
            scenario.moveToState(Lifecycle.State.STARTED)
            mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORY_RULES, moved), ContentValues().apply {
                put(Contract.CategoryRule.PATTERN, "coffee")
                put(Contract.CategoryRule.CATEGORY_ID, groceries)
            }, null, null)
            insertRule("market", shop, 2)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { assertEquals(listOf("bakery", "market"), listed(it)) }
        }
        assertEquals(groceries, match("coffee"))
    }

    @Test
    fun aRowOpensItsOwnRule() {
        insertRule("sooner", shop, 0)
        val later = insertRule("later", shop, 1)
        launch { activity ->
            rows(activity)[1].findViewById<View>(R.id.rule_pattern_edit_text).performClick()
            val opened = shadowOf(activity).nextStartedActivityForResult.intent
            assertEquals(NewEditCategoryRuleActivity::class.java.name, opened.component!!.className)
            assertEquals(NewEditItemActivity.Mode.EDIT_ITEM, opened.getSerializableExtra(NewEditItemActivity.MODE))
            assertEquals(later, opened.getLongExtra(NewEditItemActivity.ID, 0L))
        }
    }

    @Test
    fun theAddRowOpensANewRuleWithTheCategoryFilledInAndBackDoesNotAsk() {
        ActivityScenario.launch<NewEditCategoryRuleActivity>(addIntent()).use { scenario ->
            scenario.onActivity { activity ->
                idleMainLooper()
                assertEquals("Shop", activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
                activity.onBackPressed()
                assertTrue("back left the editor open", activity.isFinishing)
                assertNull("back asked about an editor nothing was changed in", ShadowDialog.getLatestDialog())
            }
        }
    }

    @Test
    fun aPhraseNobodyHoldsIsSavedUnderTheCategory() {
        val id = add("bakery")
        assertEquals(listOf(Triple(id, "bakery", shop)), rules())
    }

    @Test
    fun aPhraseAnotherCategoryHoldsMovesHere() {
        val rule = insertRule("Coffee", groceries, 0)
        val id = add("coffee")
        assertEquals(rule, id)
        assertEquals(listOf(Triple(rule, "Coffee", shop)), rules())
        assertEquals(shop, match("morning coffee"))
    }

    @Test
    fun aPhraseAShorterOneElsewhereWinsGoesAheadOfIt() {
        val broad = insertRule("coffee", groceries, 0)
        val id = add("coffee shop")
        assertEquals(listOf(Triple(id, "coffee shop", shop), Triple(broad, "coffee", groceries)), rules())
        assertEquals(shop, match("the coffee shop"))
        assertEquals(groceries, match("coffee beans"))
    }

    @Test
    fun aPhraseTheCategoryAlreadyHoldsIsNotListedTwice() {
        val rule = insertRule("coffee", shop, 0)
        assertEquals(rule, add("Coffee"))
        assertEquals(listOf(Triple(rule, "coffee", shop)), rules())
    }

    @Test
    fun aLongerPhraseTheCategoryAlreadyWinsIsStillAdded() {
        val rule = insertRule("coffee", shop, 0)
        val id = add("coffee beans")
        assertEquals(listOf(Triple(rule, "coffee", shop), Triple(id, "coffee beans", shop)), rules())
    }

    @Test
    fun aPhraseHeldElsewhereThatTheCategoryAlreadyWinsIsStillAdded() {
        val mine = insertRule("coffee", shop, 0)
        val theirs = insertRule("coffee beans", groceries, 1)
        val id = add("coffee beans")
        assertEquals(listOf(Triple(mine, "coffee", shop), Triple(theirs, "coffee beans", groceries),
                Triple(id, "coffee beans", shop)), rules())
    }

    @Test
    fun aNewRuleFromSettingsStillGoesLast() {
        val broad = insertRule("coffee", groceries, 0)
        val intent = addIntent()
        intent.removeExtra(NewEditCategoryRuleActivity.CATEGORY_ID)
        ActivityScenario.launch<NewEditCategoryRuleActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("", activity.findViewById<MaterialEditText>(R.id.category_edit_text).getTextAsString())
                activity.findViewById<MaterialEditText>(R.id.pattern_edit_text).setText("coffee shop")
                (activity.supportFragmentManager.findFragmentByTag("NewEditCategoryRuleActivity::Tag::CategoryPicker")
                        as CategoryPicker).setCategory(
                        Category(shop, "Shop",
                                IconLoader.parse(ICON), Contract.CategoryType.EXPENSE))
                save(activity)
            }
        }
        assertEquals(listOf(broad to groceries, "coffee shop" to shop),
                rules().map { if (it.first == broad) broad to it.third else it.second to it.third })
        assertEquals(groceries, match("the coffee shop"))
    }

    @Test
    fun removingAsksFirstAndTakesOnlyThatRuleAway() {
        val sooner = insertRule("sooner", shop, 0)
        val later = insertRule("later", shop, 1)
        launch { activity ->
            removeButton(activity, 0).performClick()
            assertEquals(listOf("Are you sure you want to delete the rule for sooner?"), shownDialogMessages())
            assertEquals(listOf(sooner, later), rules().map { it.first })
            button(DialogInterface.BUTTON_NEGATIVE).performClick()
            idleMainLooper()
            assertEquals(listOf("sooner", "later"), listed(activity))

            removeButton(activity, 0).performClick()
            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            assertEquals(listOf("later"), listed(activity))
            assertEquals(listOf(later), rules().map { it.first })
        }
    }

    @Test
    fun aSavedRuleShowsUpAndCanBeAppliedToPastTransactionsAndUndone() = applyAndUndo()

    @Test
    @Config(qualifiers = "w800dp-h600dp")
    fun aSavedRuleCanBeAppliedAndUndoneOnAWideScreen() = applyAndUndo()

    private fun applyAndUndo() {
        val bigShop = insertTransaction("Big shop")
        val cornerShop = insertTransaction("Corner shop")
        launch { activity ->
            addButton(activity).performClick()
            val editor = shadowOf(activity).nextStartedActivityForResult.intent
            val rule = insertRule("shop", shop, 0)
            comeBack(activity, editor, Activity.RESULT_OK,
                    Intent().putExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, rule))
            idleMainLooper()
            assertEquals(listOf("shop"), listed(activity))
            assertEquals(listOf("Apply this rule to 2 past transactions?"), shownDialogMessages())

            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            assertEquals(listOf(shop, shop), listOf(bigShop, cornerShop).map { categoryOf(it) })
            val snackbar = snackbarsOf(activity).single()
            assertEquals("2 transactions changed", snackbarText(snackbar))

            undoOf(snackbar).performClick()
            idleMainLooper()
            assertEquals(listOf(groceries, groceries), listOf(bigShop, cornerShop).map { categoryOf(it) })
            assertEquals(listOf("shop"), listed(activity))
        }
    }

    @Test
    fun aWordChangeAloneDoesNotMakeBackAskAndIsKept() {
        insertRule("sooner", shop, 0)
        insertRule("later", shop, 1)
        launch { activity ->
            removeButton(activity, 0).performClick()
            button(DialogInterface.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            val shown = ShadowDialog.getShownDialogs().size
            activity.onBackPressed()
            assertTrue("back left the editor open", activity.isFinishing)
            assertEquals("back asked about a change that was saved", shown, ShadowDialog.getShownDialogs().size)
        }
        assertEquals(listOf("later"), rules().map { it.second })
    }

    @Test
    fun anUnsavedNameSurvivesAWordChange() {
        launch { activity ->
            activity.findViewById<MaterialEditText>(R.id.name_edit_text).setText("Corner shop")
            addButton(activity).performClick()
            val editor = shadowOf(activity).nextStartedActivityForResult.intent
            insertRule("bakery", shop, 0)
            comeBack(activity, editor, Activity.RESULT_CANCELED, null)
            assertEquals("Corner shop", activity.findViewById<MaterialEditText>(R.id.name_edit_text).getTextAsString())
            assertEquals(listOf("bakery"), listed(activity))
            assertFalse(activity.isFinishing)
        }
    }

    @Test
    fun aLockScreenResultStillReachesTheBaseActivity() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        PreferenceManager.setLastLockTime(0L)
        try {
            ActivityScenario.launch<NewEditCategoryActivity>(categoryIntent(shop)).use { scenario ->
                scenario.onActivity { activity ->
                    val started = shadowOf(activity).nextStartedActivityForResult
                    assertEquals(REQUEST_CODE_LOCK_ACTIVITY, started.requestCode)
                    assertNotNull(shadowOf(activity).nextStartedActivity)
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

    private fun launch(body: (NewEditCategoryActivity) -> Unit) {
        ActivityScenario.launch<NewEditCategoryActivity>(categoryIntent(shop)).use { scenario ->
            scenario.onActivity { activity ->
                idleMainLooper()
                body(activity)
            }
        }
    }

    private fun comeBack(activity: Activity, request: Intent, resultCode: Int, data: Intent?) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.callActivityOnPause(activity)
        shadowOf(activity).receiveResult(request, resultCode, data)
        instrumentation.callActivityOnResume(activity)
    }

    private fun categoryIntent(id: Long): Intent = Intent(context, NewEditCategoryActivity::class.java)
            .putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
            .putExtra(NewEditItemActivity.ID, id)

    private fun addIntent(): Intent {
        var intent: Intent? = null
        launch { activity ->
            addButton(activity).performClick()
            intent = shadowOf(activity).nextStartedActivityForResult.intent
        }
        assertEquals(NewEditItemActivity.Mode.NEW_ITEM, intent!!.getSerializableExtra(NewEditItemActivity.MODE))
        return intent
    }

    private fun add(pattern: String): Long {
        var id = 0L
        ActivityScenario.launch<NewEditCategoryRuleActivity>(addIntent()).use { scenario ->
            scenario.onActivity { activity ->
                idleMainLooper()
                activity.findViewById<MaterialEditText>(R.id.pattern_edit_text).setText(pattern)
                save(activity)
                assertTrue("save left the editor open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                id = shadowOf(activity).resultIntent.getLongExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, 0L)
            }
        }
        return id
    }

    private fun save(activity: NewEditItemActivity) {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_save_changes, 0)
    }

    private fun section(activity: Activity): View = activity.findViewById(R.id.category_rules_layout)

    private fun addButton(activity: Activity): View = activity.findViewById(R.id.add_category_rule_edit_text)

    private fun rows(activity: Activity): List<View> {
        val list = activity.findViewById<ViewGroup>(R.id.category_rule_list_layout)
        return (0 until list.childCount).map { list.getChildAt(it) }
    }

    private fun listed(activity: Activity): List<String> =
            rows(activity).map { it.findViewById<MaterialEditText>(R.id.rule_pattern_edit_text).getTextAsString() }

    private fun removeButton(activity: Activity, row: Int): View = rows(activity)[row].findViewById(R.id.remove_rule_image_view)

    private fun button(which: Int) = (ShadowDialog.getLatestDialog() as AlertDialog).getButton(which)

    private fun match(description: String): Long =
            mResolver.query(DataContentProvider.CONTENT_CATEGORY_RULES.buildUpon().appendPath("match").appendPath(description).build(),
                    null, null, null, null)!!.use {
                assertTrue("no rule matches $description", it.moveToFirst())
                it.getLong(0)
            }

    private fun rules(): List<Triple<Long, String, Long>> =
            mResolver.query(DataContentProvider.CONTENT_CATEGORY_RULES,
                    arrayOf(Contract.CategoryRule.ID, Contract.CategoryRule.PATTERN, Contract.CategoryRule.CATEGORY_ID),
                    null, null, Contract.CategoryRule.INDEX + ", " + Contract.CategoryRule.ID)!!.use {
                val rules = mutableListOf<Triple<Long, String, Long>>()
                while (it.moveToNext()) {
                    rules.add(Triple(it.getLong(0), it.getString(1), it.getLong(2)))
                }
                rules
            }

    private fun categoryOf(transaction: Long): Long =
            mResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, transaction),
                    arrayOf(Contract.Transaction.CATEGORY_ID), null, null, null)!!.use {
                assertTrue(it.moveToFirst())
                it.getLong(0)
            }

    private fun insertRule(pattern: String, category: Long, index: Int): Long =
            ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORY_RULES, ContentValues().apply {
                put(Contract.CategoryRule.PATTERN, pattern)
                put(Contract.CategoryRule.CATEGORY_ID, category)
                put(Contract.CategoryRule.INDEX, index)
            })!!)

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
