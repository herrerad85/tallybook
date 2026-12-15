package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.CheckBox

import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.BackupListActivity

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * The reports keep a transaction only when its category and its parent are both included, so a
 * subcategory under a hidden parent reaches no report however its own box reads. This screen used
 * to read that box alone and say the category was in the reports when none of its money was.
 *
 * What each case reads is the line the screen actually shows, so a branch that picks the wrong one
 * of the three fails here whatever the stored settings say.
 */
@RunWith(RobolectricTestRunner::class)
class CategoryItemFragmentTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val TAG_FRAGMENT = "CategoryItemFragmentTest::Fragment"
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
    }

    @Test
    fun aTopLevelCategoryInTheReportsSaysSo() {
        val groceries = insertCategory("Groceries", null, true)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val box = showCategory(activity, groceries)
                assertTrue(box.isChecked)
                assertEquals(mContext.getString(R.string.hint_show_category_report_on),
                        box.text.toString())
            }
        }
    }

    @Test
    fun aTopLevelCategoryKeptOutSaysSo() {
        val groceries = insertCategory("Groceries", null, false)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val box = showCategory(activity, groceries)
                assertFalse(box.isChecked)
                assertEquals(mContext.getString(R.string.hint_show_category_report_off),
                        box.text.toString())
            }
        }
    }

    @Test
    fun aSubcategoryUnderAnIncludedParentSaysItIsIn() {
        val groceries = insertCategory("Groceries", null, true)
        val snacks = insertCategory("Snacks", groceries, true)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val box = showCategory(activity, snacks)
                assertTrue(box.isChecked)
                assertEquals(mContext.getString(R.string.hint_show_category_report_on),
                        box.text.toString())
            }
        }
    }

    /**
     * The one the issue is about. The box stays ticked because that is the stored setting, and the
     * line beside it names the category holding the money out.
     */
    @Test
    fun aSubcategoryUnderAHiddenParentNamesTheParent() {
        val groceries = insertCategory("Groceries", null, false)
        val snacks = insertCategory("Snacks", groceries, true)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val box = showCategory(activity, snacks)
                assertTrue(box.isChecked)
                assertEquals(mContext.getString(R.string.hint_show_category_report_off_parent,
                        "Groceries"), box.text.toString())
                // both sides of the line above read the same resource, so they move together and
                // a reword that dropped the parent would pass. This is what pins that the name
                // of the category holding the money out actually reaches the screen.
                assertTrue(box.text.toString().contains("Groceries"))
            }
        }
    }

    /**
     * Its own setting already answers the question, so naming the parent here would tell the user
     * about a second reason they cannot act on from this screen.
     */
    @Test
    fun aSubcategoryKeptOutOnItsOwnDoesNotNameTheParent() {
        val groceries = insertCategory("Groceries", null, false)
        val snacks = insertCategory("Snacks", groceries, false)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val box = showCategory(activity, snacks)
                assertFalse(box.isChecked)
                assertEquals(mContext.getString(R.string.hint_show_category_report_off),
                        box.text.toString())
            }
        }
    }

    private fun showCategory(activity: FragmentActivity, categoryId: Long): CheckBox {
        val fragment = CategoryItemFragment()
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment, TAG_FRAGMENT)
                .commitNow()
        fragment.showItemId(categoryId)
        // the query runs on a background thread, and the wheel goes away only once its result lands
        val wheel = fragment.view!!.findViewById<View>(R.id.secondary_panel_progress_wheel)
        var i = 0
        while (i < 200 && wheel.visibility != View.GONE) {
            shadowOf(Looper.getMainLooper()).idle()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
            i++
        }
        assertEquals("the category never loaded", View.GONE, wheel.visibility)
        return fragment.view!!.findViewById(R.id.show_report_check_box)
    }

    private fun insertCategory(name: String, parent: Long?, showReport: Boolean): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, showReport)
        if (parent != null) {
            values.put(Contract.Category.PARENT, parent)
        }
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }
}
