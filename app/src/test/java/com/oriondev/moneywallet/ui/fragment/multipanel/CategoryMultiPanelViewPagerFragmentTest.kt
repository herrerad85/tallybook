package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.google.android.material.navigation.NavigationView
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.MainActivity
import com.oriondev.moneywallet.ui.activity.NewEditCategoryActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.view.text.MaterialEditText

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CategoryMultiPanelViewPagerFragmentTest {

    companion object {
        private const val ICON_PICKER = "NewEditCategoryActivity::Tag::IconPicker"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
    }

    @Test
    fun theCategoryListFabStillOpensAnEmptyEditorNotForAResult() {
        lateinit var editor: Intent
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = openCategories(activity)
                fragment.requireView().findViewById<View>(R.id.floating_action_button).performClick()
                val started = shadowOf(activity).nextStartedActivityForResult
                assertNotNull("the fab started nothing", started)
                assertEquals(NewEditCategoryActivity::class.java.name, started.intent.component!!.className)
                assertEquals(-1, started.requestCode)
                assertEquals(NewEditItemActivity.Mode.NEW_ITEM, started.intent.getSerializableExtra(NewEditItemActivity.MODE))
                assertFalse(started.intent.hasExtra(NewEditCategoryActivity.NAME))
                assertFalse(started.intent.hasExtra(NewEditCategoryActivity.LOCK_TYPE))
                editor = started.intent
            }
        }
        ActivityScenario.launch<NewEditCategoryActivity>(editor).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("", activity.findViewById<MaterialEditText>(R.id.name_edit_text).getTextAsString())
                val iconPicker = activity.supportFragmentManager.findFragmentByTag(ICON_PICKER) as IconPicker
                assertEquals(ColorIcon(IconPicker.DEFAULT_BACKGROUND_COLOR, "?").toString(),
                        iconPicker.getCurrentIcon().toString())
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.category_type).visibility)
            }
        }
    }

    private fun openCategories(activity: MainActivity): CategoryMultiPanelViewPagerFragment {
        val menu = activity.findViewById<NavigationView>(R.id.navigation_view).menu
        for (i in 0 until menu.size()) {
            if (activity.getString(R.string.menu_category) == menu.getItem(i).title.toString()) {
                activity.onNavigationItemSelected(menu.getItem(i))
            }
        }
        activity.supportFragmentManager.executePendingTransactions()
        shadowOf(Looper.getMainLooper()).idle()
        return activity.supportFragmentManager
                .findFragmentById(R.id.fragment_container) as CategoryMultiPanelViewPagerFragment
    }
}
