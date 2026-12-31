package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Color
import android.view.View
import android.widget.RadioButton

import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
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
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class NewEditCategoryActivityTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val ICON_PICKER = "NewEditCategoryActivity::Tag::IconPicker"
        private const val PARENT_PICKER = "NewEditCategoryActivity::Tag::CategoryPicker"

        internal fun assertLocked(activity: NewEditCategoryActivity) {
            assertEquals(View.GONE, activity.findViewById<View>(R.id.category_type).visibility)
            assertTrue("the income radio is not checked", activity.findViewById<RadioButton>(R.id.income_radio_button).isChecked)
            assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.parent_category_edit_text).visibility)
        }

        internal fun save(activity: NewEditCategoryActivity) {
            val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
            toolbar.menu.performIdentifierAction(R.id.action_save_changes, 0)
        }
    }

    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
    }

    @Test
    fun aNameFromThePickerFillsTheFieldAndTheIconLetters() {
        ActivityScenario.launch<NewEditCategoryActivity>(namedIntent("Coffee")).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("Coffee", nameField(activity).getTextAsString())
                val icon = iconPicker(activity).getCurrentIcon()
                assertTrue("the icon is not a color icon: $icon", icon is ColorIcon)
                assertEquals(Color.parseColor(IconPicker.DEFAULT_BACKGROUND_COLOR), (icon as ColorIcon).getColor())
                assertEquals(defaultIcon(IconLoader.getColorIconString("Coffee")), icon.toString())
            }
        }
    }

    @Test
    fun aNameFromThePickerIsSavedWithItsLettersAndNotAQuestionMark() {
        ActivityScenario.launch<NewEditCategoryActivity>(namedIntent("Coffee")).use { scenario ->
            scenario.onActivity { save(it) }
        }
        val icon = storedValue(storedId("Coffee"), Contract.Category.ICON).toString()
        assertEquals(defaultIcon(IconLoader.getColorIconString("Coffee")), icon)
        assertFalse("the stored icon reads a question mark: $icon", icon.contains("\"?\""))
    }

    @Test
    fun aNameThatEndsInAnEmojiIsSavedWithAnIconTheAppCanRead() {
        ActivityScenario.launch<NewEditCategoryActivity>(namedIntent("Snacks 🎁")).use { scenario ->
            scenario.onActivity { save(it) }
        }
        val icon = storedValue(storedId("Snacks 🎁"), Contract.Category.ICON).toString()
        assertEquals("S🎁", (IconLoader.parse(icon) as ColorIcon).getName())
    }

    @Test
    fun aNameFromThePickerLeftAloneClosesOnBackWithoutAsking() {
        ActivityScenario.launch<NewEditCategoryActivity>(namedIntent("Coffee")).use { scenario ->
            scenario.onActivity { activity ->
                activity.onBackPressed()
                assertTrue("back left the editor open", activity.isFinishing)
                assertNull("back asked about an editor nothing was changed in", ShadowDialog.getLatestDialog())
            }
        }
    }

    @Test
    fun savingANewCategoryReturnsTheIdOfTheStoredRow() {
        ActivityScenario.launch<NewEditCategoryActivity>(namedIntent("Coffee")).use { scenario ->
            scenario.onActivity { activity ->
                save(activity)
                assertTrue("save left the editor open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                val result = shadowOf(activity).resultIntent
                assertNotNull("save returned no data", result)
                assertTrue("save returned no category id", result.hasExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID))
                assertEquals(storedId("Coffee"), result.getLongExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, 0L))
            }
        }
    }

    @Test
    fun anInsertTheProviderRefusesStillClosesWithOkAndNoId() {
        val parent = insertCategory("Work", Contract.CategoryType.INCOME)
        val intent = namedIntent("Bonus")
        intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.INCOME)
        ActivityScenario.launch<NewEditCategoryActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                (activity.supportFragmentManager.findFragmentByTag(PARENT_PICKER) as CategoryPicker)
                        .setCategory(Category(parent, "Work", IconLoader.parse(ICON), Contract.CategoryType.INCOME))
                assertEquals(1, mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, parent), null, null))
                assertNull(storedValue(parent, Contract.Category.NAME))
                save(activity)
                assertTrue("save left the editor open", activity.isFinishing)
                assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
                val result = shadowOf(activity).resultIntent
                assertFalse("a refused insert returned an id",
                        result != null && result.hasExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID))
                assertEquals(0, countNamed("Bonus"))
            }
        }
    }

    @Test
    fun aLockedTypeStaysHiddenAfterARotation() {
        val intent = namedIntent("Bonus")
        intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.INCOME)
        intent.putExtra(NewEditCategoryActivity.LOCK_TYPE, true)
        ActivityScenario.launch<NewEditCategoryActivity>(intent).use { scenario ->
            scenario.recreate()
            scenario.onActivity { assertLocked(it) }
        }
    }

    @Test
    fun anEditorOpenedWithoutANameStartsEmptyWithAQuestionMark() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), NewEditCategoryActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        ActivityScenario.launch<NewEditCategoryActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("", nameField(activity).getTextAsString())
                assertEquals(defaultIcon("?"), iconPicker(activity).getCurrentIcon().toString())
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.category_type).visibility)
            }
        }
    }

    private fun nameField(activity: NewEditCategoryActivity): MaterialEditText {
        return activity.findViewById(R.id.name_edit_text)
    }

    private fun iconPicker(activity: NewEditCategoryActivity): IconPicker {
        return activity.supportFragmentManager.findFragmentByTag(ICON_PICKER) as IconPicker
    }

    private fun defaultIcon(letters: String): String {
        return ColorIcon(IconPicker.DEFAULT_BACKGROUND_COLOR, letters).toString()
    }

    private fun namedIntent(name: String): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(), NewEditCategoryActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        intent.putExtra(NewEditCategoryActivity.NAME, name)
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

    private fun countNamed(name: String): Int {
        mResolver.query(DataContentProvider.CONTENT_CATEGORIES, arrayOf(Contract.Category.ID),
                Contract.Category.NAME + " = ?", arrayOf(name), null)!!.use { cursor ->
            return cursor.count
        }
    }

    private fun storedId(name: String): Long {
        mResolver.query(DataContentProvider.CONTENT_CATEGORIES, arrayOf(Contract.Category.ID),
                Contract.Category.NAME + " = ?", arrayOf(name), null)!!.use { cursor ->
            assertEquals("rows named $name", 1, cursor.count)
            cursor.moveToFirst()
            return cursor.getLong(0)
        }
    }

    private fun storedValue(id: Long, column: String): Any? {
        mResolver.query(ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, id),
                arrayOf(column), null, null, null)!!.use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            return if (cursor.getType(0) == Cursor.FIELD_TYPE_INTEGER) cursor.getLong(0) else cursor.getString(0)
        }
    }
}
