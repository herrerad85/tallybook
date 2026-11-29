package com.oriondev.moneywallet.ui.view.theme

import android.graphics.Color
import android.view.View
import android.widget.EditText
import android.widget.TextView

import androidx.appcompat.app.AppCompatActivity

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.fragment.dialog.GenericProgressDialog

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * Holds the two dialog layouts that are inflated outside a dialog's own themed context to the dark
 * surface they land on.
 */
@RunWith(RobolectricTestRunner::class)
class ThemedDialogDarkModeTest {

    companion object {

        private const val TAG_DIALOG = "ThemedDialogDarkModeTest::Dialog"
    }

    /** The mode lives in shared preferences the engine holds open, so it outlives the test. */
    @After
    fun restoreLightMode() {
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
    }

    @Test
    fun aTintedInputTakesItsTextAndHintFromTheDialogSurface() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()

            val lightCard = switchTo(ThemeEngine.Mode.LIGHT)
            val onLight = inflateInput(activity)
            ThemedDialog.tintInput(onLight)
            assertDarker("light mode text", onLight.currentTextColor, lightCard)
            assertDarker("light mode hint", onLight.currentHintTextColor, lightCard)
            assertFadedHint("light mode", onLight)

            val darkCard = switchTo(ThemeEngine.Mode.DARK)
            assertNotEquals("the card background did not change with the mode", lightCard, darkCard)
            val onDark = inflateInput(activity)
            ThemedDialog.tintInput(onDark)
            assertLighter("dark mode text", onDark.currentTextColor, darkCard)
            assertLighter("dark mode hint", onDark.currentHintTextColor, darkCard)
            assertFadedHint("dark mode", onDark)
        } finally {
            controller.close()
        }
    }

    @Test
    fun aProgressDialogInDarkModeDrawsItsMessageOnTheDarkSurface() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()
            val darkCard = switchTo(ThemeEngine.Mode.DARK)
            val dialog = GenericProgressDialog.newInstance(
                    R.string.title_backup_creation, R.string.message_async_init, false)
            dialog.show(activity.supportFragmentManager, TAG_DIALOG)
            activity.supportFragmentManager.executePendingTransactions()
            assertNotNull(dialog.dialog)
            val message: TextView = dialog.dialog!!.findViewById(R.id.dialog_progress_message)
            assertNotNull(message)
            assertLighter("progress message", message.currentTextColor, darkCard)
        } finally {
            controller.close()
        }
    }

    @Test
    fun aProgressDialogInLightModeDrawsItsMessageOnTheLightSurface() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()
            val lightCard = switchTo(ThemeEngine.Mode.LIGHT)
            val dialog = GenericProgressDialog.newInstance(
                    R.string.title_backup_creation, R.string.message_async_init, false)
            dialog.show(activity.supportFragmentManager, TAG_DIALOG)
            activity.supportFragmentManager.executePendingTransactions()
            assertNotNull(dialog.dialog)
            val message: TextView = dialog.dialog!!.findViewById(R.id.dialog_progress_message)
            assertNotNull(message)
            assertDarker("progress message", message.currentTextColor, lightCard)
        } finally {
            controller.close()
        }
    }

    /**
     * The WebDAV form is the one wrapped layout carrying plain widgets, so its colors come from
     * whatever context inflateScrollableView hands the inflater.
     */
    @Test
    fun theWebdavFormTakesItsColorsFromTheDialogSurface() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()

            val darkCard = switchTo(ThemeEngine.Mode.DARK)
            val onDark: View = ThemedDialog.inflateScrollableView(activity, R.layout.dialog_webdav_setup)
            val darkUrl: EditText = onDark.findViewById(R.id.webdav_url_edit_text)
            val darkNote: TextView = onDark.findViewById(R.id.webdav_hint_text_view)
            assertNotNull(darkUrl)
            assertNotNull(darkNote)
            assertLighter("dark mode url text", darkUrl.currentTextColor, darkCard)
            assertLighter("dark mode url hint", darkUrl.currentHintTextColor, darkCard)
            assertLighter("dark mode note", darkNote.currentTextColor, darkCard)

            val lightCard = switchTo(ThemeEngine.Mode.LIGHT)
            val onLight: View = ThemedDialog.inflateScrollableView(activity, R.layout.dialog_webdav_setup)
            val lightUrl: EditText = onLight.findViewById(R.id.webdav_url_edit_text)
            val lightNote: TextView = onLight.findViewById(R.id.webdav_hint_text_view)
            assertDarker("light mode url text", lightUrl.currentTextColor, lightCard)
            assertDarker("light mode url hint", lightUrl.currentHintTextColor, lightCard)
            assertDarker("light mode note", lightNote.currentTextColor, lightCard)
        } finally {
            controller.close()
        }
    }

    /**
     * Robolectric runs in touch mode, and View.isDefaultFocusHighlightNeeded returns false on that
     * gate before it ever reads the flag, so the flag is what a test here can assert in place of
     * the highlight the framework would otherwise paint over a focused root.
     */
    @Test
    fun theFocusableDialogRootsSuppressTheDefaultFocusHighlight() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()

            val chooser = activity.layoutInflater.inflate(R.layout.dialog_color_chooser, null)
            assertFalse("the color chooser root still takes the highlight",
                    chooser.defaultFocusHighlightEnabled)

            val scroller = ThemedDialog.inflateScrollableView(activity, R.layout.dialog_webdav_setup)
            assertFalse("the wrapping scroller still takes the highlight",
                    scroller.defaultFocusHighlightEnabled)

            val recycler = activity.layoutInflater.inflate(R.layout.dialog_recycler_view, null)
            assertFalse("the recycler root still takes the highlight",
                    recycler.defaultFocusHighlightEnabled)
        } finally {
            controller.close()
        }
    }

    /** The inflater a caller reaches for, which carries the activity's theme and not a dialog's. */
    private fun inflateInput(activity: AppCompatActivity): EditText {
        return activity.layoutInflater
                .inflate(R.layout.dialog_input, null)
                .findViewById(R.id.dialog_input_edit_text)
    }

    /** Switches the engine's mode and hands back the card background that mode carries. */
    private fun switchTo(mode: ThemeEngine.Mode): Int {
        ThemeEngine.setMode(mode)
        return ThemeEngine.getTheme().colorCardBackground
    }

    // Util.isColorLight is the single test getBestTextColor and getBestHintColor branch on, so a
    // color and a background landing on opposite sides of it is what the engine calls readable.

    private fun assertLighter(what: String, color: Int, background: Int) {
        assertFalse(what + ": the background is not dark", Util.isColorLight(background))
        assertTrue(what + ": the color is not light on it", Util.isColorLight(color))
    }

    private fun assertDarker(what: String, color: Int, background: Int) {
        assertTrue(what + ": the background is not light", Util.isColorLight(background))
        assertFalse(what + ": the color is not dark on it", Util.isColorLight(color))
    }

    /** A hint that carries as much alpha as the typed text stops reading as a hint. */
    private fun assertFadedHint(what: String, editText: EditText) {
        assertTrue(what + ": the hint is faded past reading",
                Color.alpha(editText.currentHintTextColor) >= 64)
        assertTrue(what + ": the hint is not faded below the text",
                Color.alpha(editText.currentHintTextColor)
                        < Color.alpha(editText.currentTextColor))
    }
}
