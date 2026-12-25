package com.oriondev.moneywallet.picker

import android.app.Activity
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.VectorIcon
import com.oriondev.moneywallet.ui.activity.IconListActivity
import com.oriondev.moneywallet.ui.fragment.dialog.ColorChooserDialog

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class IconPickerIconColorTest {

    companion object {

        private const val TAG = "icon"
        private const val ABACUS = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\"}"
        private const val PINK_ABACUS = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\",\"color\":\"#E91E63\"}"
        private const val ANCHOR = "{\"type\":\"resource\",\"resource\":\"ic_icon_anchor\"}"
        private const val UNSHIPPED = "{\"type\":\"resource\",\"resource\":\"ic_icon_dollar_bill\"}"
        private const val TAG_COLOR_CHOOSER = "IconPicker::Tag::ColorChooserDialog"
        private const val ARG_PRESELECT_COLOR = "ColorChooserDialog::Arguments::PreselectColor"
    }

    @Test
    fun aColorPickedForAPictureIconColorsThePicture() {
        withPicker(VectorIcon(JSONObject(ABACUS))) { _, picker ->
            picker.onColorSelection(null, 0xFFFFEB3B.toInt())
            val icon = picker.getCurrentIcon()
            assertTrue("not a vector icon: $icon", icon is VectorIcon)
            assertEquals("ic_icon_abacus", (icon as VectorIcon).getResourceName())
            assertEquals("#FFEB3B", icon.getColor())
        }
    }

    @Test
    fun anotherPictureIconPickedAfterAColorKeepsTheColor() {
        withPicker(VectorIcon(JSONObject(PINK_ABACUS))) { activity, picker ->
            pick(activity, picker, VectorIcon(JSONObject(ANCHOR)))
            val icon = picker.getCurrentIcon()
            assertTrue("not a vector icon: $icon", icon is VectorIcon)
            assertEquals("ic_icon_anchor", (icon as VectorIcon).getResourceName())
            assertEquals("#E91E63", icon.getColor())
        }
    }

    @Test
    fun aPictureIconPickedOverALetterIconHasNoColor() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            pick(activity, picker, VectorIcon(JSONObject(ANCHOR)))
            val icon = picker.getCurrentIcon()
            assertTrue("not a vector icon: $icon", icon is VectorIcon)
            assertNull((icon as VectorIcon).getColor())
            assertEquals(ANCHOR, icon.toString())
        }
    }

    @Test
    fun aPictureIconPickedOverAnUncoloredOneHasNoColor() {
        withPicker(VectorIcon(JSONObject(ABACUS))) { activity, picker ->
            pick(activity, picker, VectorIcon(JSONObject(ANCHOR)))
            assertEquals(ANCHOR, picker.getCurrentIcon().toString())
        }
    }

    @Test
    fun removingAColoredPictureIconKeepsItsColor() {
        withPicker(VectorIcon(JSONObject(PINK_ABACUS))) { activity, picker ->
            remove(activity, picker)
            val icon = picker.getCurrentIcon()
            assertTrue("not a color icon: $icon", icon is ColorIcon)
            assertEquals(0xFFE91E63.toInt(), (icon as ColorIcon).getColor())
        }
    }

    @Test
    fun removingAnUncoloredPictureIconGivesTheDefaultColor() {
        withPicker(VectorIcon(JSONObject(ABACUS))) { activity, picker ->
            remove(activity, picker)
            val icon = picker.getCurrentIcon()
            assertTrue("not a color icon: $icon", icon is ColorIcon)
            assertEquals(0xFF000000.toInt(), (icon as ColorIcon).getColor())
        }
    }

    @Test
    fun theColorChooserForAColoredPictureIconOpensOnItsColor() {
        withPicker(VectorIcon(JSONObject(PINK_ABACUS))) { activity, picker ->
            changeColor(activity, picker)
            assertEquals(0xFFE91E63.toInt(), startColor(picker))
        }
    }

    @Test
    fun theColorChooserForAnUncoloredPictureIconOpensOnItsDiscColor() {
        withPicker(VectorIcon(JSONObject(ABACUS))) { activity, picker ->
            changeColor(activity, picker)
            assertEquals(0xFF4A90A4.toInt(), startColor(picker))
        }
    }

    @Test
    fun theColorChooserForAnIconTheAppLacksOpensOnTheDiscColorOfTheClosestOne() {
        withPicker(VectorIcon(JSONObject(UNSHIPPED))) { activity, picker ->
            changeColor(activity, picker)
            assertEquals(0xFF8E44AD.toInt(), startColor(picker))
        }
    }

    @Test
    fun theColorChooserForALetterIconOpensOnItsColor() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            changeColor(activity, picker)
            assertEquals(0xFFE91E63.toInt(), startColor(picker))
        }
    }

    @Test
    fun theIconListOffersAColorForAPictureIcon() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), IconListActivity::class.java)
        intent.putExtra(IconListActivity.CURRENT_ICON_TYPE, Icon.Type.RESOURCE)
        ActivityScenario.launch<IconListActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val menu = activity.findViewById<Toolbar>(R.id.primary_toolbar).menu
                assertTrue(menu.findItem(R.id.action_change_bg_color).isVisible)
                assertTrue(menu.findItem(R.id.action_remove_icon).isVisible)
            }
        }
    }

    private fun withPicker(icon: Icon, block: (AppCompatActivity, IconPicker) -> Unit) {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()
            val picker = IconPicker.createPicker(activity.supportFragmentManager, TAG, icon)
            activity.supportFragmentManager.executePendingTransactions()
            block(activity, picker)
        } finally {
            controller.close()
        }
    }

    private fun pick(activity: AppCompatActivity, picker: IconPicker, icon: Icon) {
        picker.showPicker()
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals(IconListActivity::class.java.name, request.intent.component!!.className)
        val result = Intent()
        result.putExtra(IconListActivity.RESULT_ICON, icon)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun remove(activity: AppCompatActivity, picker: IconPicker) {
        picker.showPicker()
        val request = shadowOf(activity).nextStartedActivityForResult
        val result = Intent()
        result.putExtra(IconListActivity.RESULT_ACTION, IconListActivity.ACTION_REMOVE_ICON)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun changeColor(activity: AppCompatActivity, picker: IconPicker) {
        picker.showPicker()
        val request = shadowOf(activity).nextStartedActivityForResult
        val result = Intent()
        result.putExtra(IconListActivity.RESULT_ACTION, IconListActivity.ACTION_CHANGE_BG_COLOR)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun startColor(picker: IconPicker): Int {
        val dialog = picker.childFragmentManager.findFragmentByTag(TAG_COLOR_CHOOSER)
        assertTrue("no color chooser: $dialog", dialog is ColorChooserDialog)
        val arguments = dialog!!.arguments
        assertNotNull(arguments)
        assertTrue("no preselected color", arguments!!.containsKey(ARG_PRESELECT_COLOR))
        return arguments.getInt(ARG_PRESELECT_COLOR)
    }
}
