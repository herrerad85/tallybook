package com.oriondev.moneywallet.picker

import android.app.Activity
import android.content.Intent
import android.view.Menu
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.DialogFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.VectorIcon
import com.oriondev.moneywallet.ui.activity.IconListActivity
import com.oriondev.moneywallet.ui.fragment.dialog.EmojiInputDialog
import com.oriondev.moneywallet.utils.IconLoader

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class IconPickerEmojiTest {

    companion object {

        private const val TAG = "icon"
        private const val GRINNING = "😀"
        private const val PIZZA = "🍕"
        private const val PINK_GRINNING = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"$GRINNING\",\"emoji\":true}"
        private const val ABACUS = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\"}"
        private const val ABACUS_GRINNING = "{\"type\":\"color\",\"color\":\"#4A90A4\",\"name\":\"$GRINNING\",\"emoji\":true}"
        private const val TAG_EMOJI_INPUT = "IconPicker::Tag::EmojiInputDialog"
    }

    @Test
    fun typingANameKeepsAnEmojiIcon() {
        withPicker(emoji()) { activity, picker ->
            val editText = EditText(activity)
            picker.listenOn(editText)
            editText.setText("Groceries")
            assertEquals(PINK_GRINNING, picker.getCurrentIcon().toString())
        }
    }

    @Test
    fun typingANameStillRewritesTheLettersOfALetterIcon() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            val editText = EditText(activity)
            picker.listenOn(editText)
            editText.setText("Groceries")
            assertEquals("{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"G\"}", picker.getCurrentIcon().toString())
        }
    }

    @Test
    fun aColorPickedForAnEmojiKeepsTheEmojiOnTheNewColor() {
        withPicker(emoji()) { activity, picker ->
            val editText = EditText(activity)
            picker.listenOn(editText)
            editText.setText("Groceries")
            picker.onColorSelection(null, 0xFFFFEB3B.toInt())
            val stored = JSONObject(picker.getCurrentIcon().toString())
            assertEquals(GRINNING, stored.getString("name"))
            assertTrue(stored.getBoolean("emoji"))
            assertEquals(0xFFFFEB3B.toInt(), (picker.getCurrentIcon() as ColorIcon).getColor())
        }
    }

    @Test
    fun theIconWithoutLettersOfAnEmojiIsTheEmoji() {
        withPicker(emoji()) { _, picker ->
            assertEquals(PINK_GRINNING, picker.getCurrentIconWithoutLetters().toString())
        }
    }

    @Test
    fun removingAnEmojiGivesALetterIconOnTheEmojiColor() {
        withPicker(emoji()) { activity, picker ->
            val editText = EditText(activity)
            editText.setText("Rent")
            picker.listenOn(editText)
            deliverAction(activity, picker, IconListActivity.ACTION_REMOVE_ICON)
            val icon = picker.getCurrentIcon()
            assertTrue("not a color icon: $icon", icon is ColorIcon)
            assertFalse((icon as ColorIcon).isEmoji())
            assertEquals("R", JSONObject(icon.toString()).getString("name"))
            assertFalse(JSONObject(icon.toString()).has("emoji"))
            assertEquals(0xFFE91E63.toInt(), icon.getColor())
        }
    }

    @Test
    fun removingAnIconGivesTheLettersThatTypingTheNameGives() {
        for (name in listOf("Food $PIZZA", "$PIZZA Food", PIZZA, "Eating out", "rent", "")) {
            withPicker(emoji()) { activity, picker ->
                val editText = EditText(activity)
                editText.setText(name)
                picker.listenOn(editText)
                deliverAction(activity, picker, IconListActivity.ACTION_REMOVE_ICON)
                val removed = picker.getCurrentIcon().toString()
                editText.setText(name)
                assertEquals(name, picker.getCurrentIcon().toString(), removed)
                assertEquals(name, IconLoader.getColorIconString(name), JSONObject(removed).getString("name"))
            }
        }
    }

    @Test
    fun anEmojiChosenOverALetterIconTakesItsColor() {
        withPicker(ColorIcon("#E91E63", "T")) { _, picker ->
            picker.onEmojiSelection(null, GRINNING)
            assertEquals(PINK_GRINNING, picker.getCurrentIcon().toString())
        }
    }

    @Test
    fun anEmojiChosenOverAPicturePickedAfterLettersTakesThePictureDisc() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            pick(activity, picker, VectorIcon(JSONObject(ABACUS)))
            assertEquals(ABACUS, picker.getCurrentIcon().toString())
            picker.onEmojiSelection(null, GRINNING)
            assertEquals(ABACUS_GRINNING, picker.getCurrentIcon().toString())
        }
    }

    @Test
    fun anEmojiChosenOverAnUncoloredPictureIconTakesItsDisc() {
        withPicker(VectorIcon(JSONObject(ABACUS))) { _, picker ->
            picker.onEmojiSelection(null, GRINNING)
            assertEquals(ABACUS_GRINNING, picker.getCurrentIcon().toString())
        }
    }

    @Test
    fun removingAnEmojiChosenOverAPictureGivesLettersOnTheSameColor() {
        withPicker(VectorIcon(JSONObject(ABACUS))) { activity, picker ->
            val editText = EditText(activity)
            editText.setText("Rent")
            picker.listenOn(editText)
            picker.onEmojiSelection(null, GRINNING)
            deliverAction(activity, picker, IconListActivity.ACTION_REMOVE_ICON)
            val icon = picker.getCurrentIcon()
            assertTrue("not a color icon: $icon", icon is ColorIcon)
            assertFalse((icon as ColorIcon).isEmoji())
            assertEquals("R", JSONObject(icon.toString()).getString("name"))
            assertFalse(JSONObject(icon.toString()).has("emoji"))
            assertEquals(0xFF4A90A4.toInt(), icon.getColor())
        }
    }

    @Test
    fun theIconListIsToldWhenTheCurrentIconIsAnEmoji() {
        withPicker(emoji()) { activity, picker ->
            picker.showPicker()
            val request = shadowOf(activity).nextStartedActivityForResult
            assertTrue(request.intent.getBooleanExtra(IconListActivity.CURRENT_ICON_EMOJI, false))
        }
    }

    @Test
    fun theIconListIsToldWhenTheCurrentIconIsLetters() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            picker.showPicker()
            val request = shadowOf(activity).nextStartedActivityForResult
            assertTrue(request.intent.hasExtra(IconListActivity.CURRENT_ICON_EMOJI))
            assertFalse(request.intent.getBooleanExtra(IconListActivity.CURRENT_ICON_EMOJI, true))
        }
    }

    @Test
    fun theIconListOffersToRemoveAnEmoji() {
        withIconList(Icon.Type.COLOR, true) { activity ->
            assertTrue(menu(activity).findItem(R.id.action_remove_icon).isVisible)
        }
    }

    @Test
    fun theIconListDoesNotOfferToRemoveLetters() {
        withIconList(Icon.Type.COLOR, false) { activity ->
            assertFalse(menu(activity).findItem(R.id.action_remove_icon).isVisible)
        }
    }

    @Test
    fun theIconListOffersAnEmojiForLettersPicturesAndNoIcon() {
        withIconList(Icon.Type.COLOR, null) { activity ->
            assertTrue(menu(activity).findItem(R.id.action_use_emoji).isVisible)
        }
        withIconList(Icon.Type.RESOURCE, null) { activity ->
            assertTrue(menu(activity).findItem(R.id.action_use_emoji).isVisible)
        }
        withIconList(null, null) { activity ->
            assertTrue(menu(activity).findItem(R.id.action_use_emoji).isVisible)
        }
    }

    @Test
    fun theEmojiItemFinishesTheIconListWithItsAction() {
        withIconList(Icon.Type.COLOR, null) { activity ->
            assertTrue(menu(activity).performIdentifierAction(R.id.action_use_emoji, 0))
            assertTrue(activity.isFinishing)
            assertEquals(IconListActivity.ACTION_USE_EMOJI,
                    shadowOf(activity).resultIntent.getStringExtra(IconListActivity.RESULT_ACTION))
        }
    }

    @Test
    fun theEmojiActionDeliveredTwiceOpensOneDialog() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            picker.showPicker()
            picker.showPicker()
            val first = shadowOf(activity).nextStartedActivityForResult
            val second = shadowOf(activity).nextStartedActivityForResult
            val result = Intent()
            result.putExtra(IconListActivity.RESULT_ACTION, IconListActivity.ACTION_USE_EMOJI)
            shadowOf(activity).receiveResult(first.intent, Activity.RESULT_OK, result)
            shadowOf(activity).receiveResult(second.intent, Activity.RESULT_OK, result)
            assertEquals(1, picker.childFragmentManager.fragments.count { it is EmojiInputDialog })
        }
    }

    @Test
    fun theDialogOpensOnTheCurrentEmoji() {
        withPicker(emoji()) { activity, picker ->
            deliverAction(activity, picker, IconListActivity.ACTION_USE_EMOJI)
            val editText = field(dialog(picker))
            assertEquals(GRINNING, editText.text.toString())
            assertEquals(0, editText.selectionStart)
            assertEquals(GRINNING.length, editText.selectionEnd)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theDialogOkIsEnabledOnlyForAnEmojiAndGivesAnEmojiIcon() {
        withPicker(ColorIcon("#E91E63", "T")) { activity, picker ->
            deliverAction(activity, picker, IconListActivity.ACTION_USE_EMOJI)
            val dialog = dialog(picker)
            val editText = field(dialog)
            val ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            assertEquals("", editText.text.toString())
            assertFalse(ok.isEnabled)
            editText.setText("A")
            assertFalse(ok.isEnabled)
            editText.setText(PIZZA)
            assertTrue(ok.isEnabled)
            ok.performClick()
            ShadowLooper.idleMainLooper()
            val stored = JSONObject(picker.getCurrentIcon().toString())
            assertEquals(PIZZA, stored.getString("name"))
            assertTrue(stored.getBoolean("emoji"))
            assertEquals("#E91E63", stored.getString("color"))
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theDialogKeepsItsTextAcrossARecreation() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val picker = IconPicker.createPicker(controller.get().supportFragmentManager, TAG, ColorIcon("#E91E63", "T"))
            controller.get().supportFragmentManager.executePendingTransactions()
            deliverAction(controller.get(), picker, IconListActivity.ACTION_USE_EMOJI)
            field(dialog(picker)).setText(PIZZA)
            controller.recreate()
            val restored = controller.get().supportFragmentManager.findFragmentByTag(TAG) as IconPicker
            val dialog = dialog(restored)
            assertEquals(PIZZA, field(dialog).text.toString())
            assertTrue(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled)
        } finally {
            controller.close()
        }
    }

    private fun emoji(): ColorIcon = ColorIcon(JSONObject(PINK_GRINNING))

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

    private fun withIconList(type: Icon.Type?, emoji: Boolean?, block: (IconListActivity) -> Unit) {
        val intent = Intent(ApplicationProvider.getApplicationContext(), IconListActivity::class.java)
        if (type != null) {
            intent.putExtra(IconListActivity.CURRENT_ICON_TYPE, type)
        }
        if (emoji != null) {
            intent.putExtra(IconListActivity.CURRENT_ICON_EMOJI, emoji)
        }
        ActivityScenario.launch<IconListActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                block(activity)
            }
        }
    }

    private fun menu(activity: IconListActivity): Menu = activity.findViewById<Toolbar>(R.id.primary_toolbar).menu

    private fun pick(activity: AppCompatActivity, picker: IconPicker, icon: Icon) {
        picker.showPicker()
        val request = shadowOf(activity).nextStartedActivityForResult
        val result = Intent()
        result.putExtra(IconListActivity.RESULT_ICON, icon)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun deliverAction(activity: AppCompatActivity, picker: IconPicker, action: String) {
        picker.showPicker()
        val request = shadowOf(activity).nextStartedActivityForResult
        val result = Intent()
        result.putExtra(IconListActivity.RESULT_ACTION, action)
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun dialog(picker: IconPicker): AlertDialog {
        val fragment = picker.childFragmentManager.findFragmentByTag(TAG_EMOJI_INPUT)
        assertTrue("no emoji dialog: $fragment", fragment is EmojiInputDialog)
        val dialog = (fragment as DialogFragment).dialog
        assertNotNull(dialog)
        return dialog as AlertDialog
    }

    private fun field(dialog: AlertDialog): EditText {
        val editText = dialog.findViewById<EditText>(R.id.dialog_input_edit_text)
        assertNotNull(editText)
        return editText!!
    }
}
