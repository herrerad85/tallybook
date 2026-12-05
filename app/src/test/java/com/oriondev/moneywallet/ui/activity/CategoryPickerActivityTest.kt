package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.EditText

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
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
import org.robolectric.shadows.ShadowActivity

@RunWith(RobolectricTestRunner::class)
class CategoryPickerActivityTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val PARENT_PICKER = "NewEditCategoryActivity::Tag::CategoryPicker"
        private const val REQUEST_NEW_CATEGORY = 375
        private const val REQUEST_CODE_LOCK_ACTIVITY = 20
    }

    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
    }

    @Test
    fun theFabCarriesTheTrimmedSearchToANewCategoryStartedForAResult() {
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { scenario ->
            scenario.onActivity { activity ->
                search(activity, "  Coffee  ")
                val started = clickFab(activity)
                assertEquals(NewEditCategoryActivity::class.java.name, started.intent.component!!.className)
                assertEquals(REQUEST_NEW_CATEGORY, started.requestCode)
                assertEquals("Coffee", started.intent.getStringExtra(NewEditCategoryActivity.NAME))
                assertEquals(NewEditItemActivity.Mode.NEW_ITEM, started.intent.getSerializableExtra(NewEditItemActivity.MODE))
                assertEquals(Contract.CategoryType.EXPENSE, started.intent.getSerializableExtra(NewEditCategoryActivity.TYPE))
                assertFalse(started.intent.hasExtra(NewEditCategoryActivity.LOCK_TYPE))
            }
        }
    }

    @Test
    fun theFabCarriesTheTypeOfTheIncomePage() {
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<ViewPager>(R.id.view_pager).currentItem = 0
                search(activity, "Salary")
                val started = clickFab(activity)
                assertEquals(REQUEST_NEW_CATEGORY, started.requestCode)
                assertEquals("Salary", started.intent.getStringExtra(NewEditCategoryActivity.NAME))
                assertEquals(Contract.CategoryType.INCOME, started.intent.getSerializableExtra(NewEditCategoryActivity.TYPE))
            }
        }
    }

    @Test
    fun theFabCarriesNoNameForAnEmptyOrBlankSearch() {
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { scenario ->
            scenario.onActivity { activity ->
                var started = clickFab(activity)
                assertEquals(REQUEST_NEW_CATEGORY, started.requestCode)
                assertFalse(started.intent.hasExtra(NewEditCategoryActivity.NAME))
                search(activity, "   ")
                started = clickFab(activity)
                assertEquals(REQUEST_NEW_CATEGORY, started.requestCode)
                assertFalse(started.intent.hasExtra(NewEditCategoryActivity.NAME))
            }
        }
    }

    @Test
    fun aNewCategoryFromTheEditorIsReturnedAsATapReturnsIt() {
        val coffee = insertCategory("Coffee", Contract.CategoryType.EXPENSE)
        lateinit var tapped: Category
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { scenario ->
            scenario.onActivity { activity ->
                activity.onCategoryClick(coffee)
                tapped = resultCategory(activity)
            }
        }
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { scenario ->
            scenario.onActivity { activity ->
                search(activity, "Coffee")
                val editor = clickFab(activity).intent
                shadowOf(activity).receiveResult(editor, Activity.RESULT_OK,
                        Intent().putExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, coffee))
                assertTrue("the picker stayed open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                val category = resultCategory(activity)
                assertEquals(coffee, category.getId())
                assertEquals("Coffee", category.name)
                assertEquals(ICON, category.icon.toString())
                assertEquals(Contract.CategoryType.EXPENSE, category.type)
                assertEquals(tapped.getId(), category.getId())
                assertEquals(tapped.name, category.name)
                assertEquals(tapped.icon.toString(), category.icon.toString())
                assertEquals(tapped.type, category.type)
            }
        }
    }

    @Test
    fun aCanceledEditorLeavesThePickerOpenWithItsSearchAndPage() {
        assertStaysOpen(pickerIntent(null), Activity.RESULT_CANCELED, null)
    }

    @Test
    fun anEditorResultWithoutAnIdLeavesThePickerOpenWithItsSearchAndPage() {
        assertStaysOpen(pickerIntent(null), Activity.RESULT_OK, Intent())
        assertStaysOpen(pickerIntent(null), Activity.RESULT_OK, null)
    }

    @Test
    fun aPickerOfOneTypeRefusesANewCategoryOfTheOtherType() {
        val coffee = insertCategory("Coffee", Contract.CategoryType.EXPENSE)
        assertStaysOpen(pickerIntent(Contract.CategoryType.INCOME), Activity.RESULT_OK,
                Intent().putExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, coffee))
    }

    @Test
    fun aRefusedInsertInTheEditorLeavesThePickerOpen() {
        val parent = insertCategory("Food", Contract.CategoryType.EXPENSE)
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { picker ->
            lateinit var editor: Intent
            picker.onActivity { activity ->
                search(activity, "Coffee")
                editor = clickFab(activity).intent
            }
            var resultCode = 0
            var result: Intent? = null
            ActivityScenario.launch<NewEditCategoryActivity>(editor).use { scenario ->
                scenario.onActivity { activity ->
                    (activity.supportFragmentManager.findFragmentByTag(PARENT_PICKER) as CategoryPicker)
                            .setCategory(Category(parent, "Food", IconLoader.parse(ICON), Contract.CategoryType.EXPENSE))
                    assertEquals(1, mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, parent), null, null))
                    NewEditCategoryActivityTest.save(activity)
                    assertTrue("save left the editor open", activity.isFinishing)
                    resultCode = shadowOf(activity).resultCode
                    result = shadowOf(activity).resultIntent
                }
            }
            assertEquals(Activity.RESULT_OK, resultCode)
            assertFalse("a refused insert returned an id",
                    result?.hasExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID) == true)
            picker.onActivity { activity ->
                shadowOf(activity).receiveResult(editor, resultCode, result)
                assertFalse("the picker closed", activity.isFinishing)
                assertNull(shadowOf(activity).resultIntent)
                assertEquals("Coffee", activity.categoryQuery)
            }
        }
    }

    @Test
    fun aPickerOfOneTypeLocksTheTypeOfTheNewCategoryAndReturnsIt() {
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(Contract.CategoryType.INCOME)).use { picker ->
            lateinit var editor: Intent
            picker.onActivity { activity ->
                search(activity, "Bonus")
                val started = clickFab(activity)
                assertEquals(REQUEST_NEW_CATEGORY, started.requestCode)
                assertTrue(started.intent.getBooleanExtra(NewEditCategoryActivity.LOCK_TYPE, false))
                assertEquals(Contract.CategoryType.INCOME, started.intent.getSerializableExtra(NewEditCategoryActivity.TYPE))
                assertEquals("Bonus", started.intent.getStringExtra(NewEditCategoryActivity.NAME))
                editor = started.intent
            }
            var result: Intent? = null
            ActivityScenario.launch<NewEditCategoryActivity>(editor).use { scenario ->
                scenario.onActivity { activity ->
                    NewEditCategoryActivityTest.assertLocked(activity)
                    NewEditCategoryActivityTest.save(activity)
                    assertTrue("save left the editor open", activity.isFinishing)
                    assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                    result = shadowOf(activity).resultIntent
                }
            }
            assertNotNull("save returned no data", result)
            val bonus = result!!.getLongExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, 0L)
            assertEquals(Contract.CategoryType.INCOME.value, storedType(bonus))
            picker.onActivity { activity ->
                shadowOf(activity).receiveResult(editor, Activity.RESULT_OK, result)
                assertTrue("the picker stayed open", activity.isFinishing)
                val category = resultCategory(activity)
                assertEquals(bonus, category.getId())
                assertEquals(Contract.CategoryType.INCOME, category.type)
            }
        }
    }

    @Test
    fun aLockScreenResultStillReachesTheBaseActivity() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        PreferenceManager.setLastLockTime(0L)
        try {
            ActivityScenario.launch<CategoryPickerActivity>(pickerIntent(null)).use { scenario ->
                lateinit var lock: Intent
                scenario.onActivity { activity ->
                    val started = shadowOf(activity).nextStartedActivityForResult
                    assertEquals(LockActivity::class.java.name, started.intent.component!!.className)
                    assertEquals(REQUEST_CODE_LOCK_ACTIVITY, started.requestCode)
                    assertEquals(LockActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
                    lock = started.intent
                    shadowOf(activity).receiveResult(lock, Activity.RESULT_CANCELED, null)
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

    private fun assertStaysOpen(pickerIntent: Intent, resultCode: Int, data: Intent?) {
        ActivityScenario.launch<CategoryPickerActivity>(pickerIntent).use { scenario ->
            scenario.onActivity { activity ->
                val pager = activity.findViewById<ViewPager>(R.id.view_pager)
                pager.currentItem = 0
                search(activity, "Coffee")
                val editor = clickFab(activity).intent
                shadowOf(activity).receiveResult(editor, resultCode, data)
                assertFalse("the picker closed", activity.isFinishing)
                assertNull(shadowOf(activity).resultIntent)
                assertEquals("Coffee", activity.categoryQuery)
                assertEquals("Coffee", activity.findViewById<EditText>(R.id.search_edit_text).text.toString())
                assertEquals(0, pager.currentItem)
            }
        }
    }

    private fun search(activity: CategoryPickerActivity, query: String) {
        activity.findViewById<EditText>(R.id.search_edit_text).setText(query)
    }

    private fun clickFab(activity: CategoryPickerActivity): ShadowActivity.IntentForResult {
        activity.findViewById<View>(R.id.floating_action_button).performClick()
        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("the fab started nothing", started)
        return started
    }

    private fun resultCategory(activity: CategoryPickerActivity): Category {
        val result = shadowOf(activity).resultIntent
        assertNotNull("the picker returned no data", result)
        val category = result.getParcelableExtra<Category>(CategoryPickerActivity.RESULT_CATEGORY)
        assertNotNull("the picker returned no category", category)
        return category!!
    }

    private fun pickerIntent(onlyType: Contract.CategoryType?): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(), CategoryPickerActivity::class.java)
        intent.putExtra(CategoryPickerActivity.SHOW_SUB_CATEGORIES, true)
        intent.putExtra(CategoryPickerActivity.SHOW_SYSTEM_CATEGORIES, false)
        if (onlyType != null) {
            intent.putExtra(CategoryPickerActivity.ONLY_TYPE, onlyType)
        }
        return intent
    }

    private fun insertCategory(name: String, type: Contract.CategoryType): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, type.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun storedType(id: Long): Int {
        mResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, id),
                arrayOf(Contract.Category.TYPE), null, null, null)!!.use { cursor ->
            assertTrue("no row with id $id", cursor.moveToFirst())
            return cursor.getInt(0)
        }
    }
}
