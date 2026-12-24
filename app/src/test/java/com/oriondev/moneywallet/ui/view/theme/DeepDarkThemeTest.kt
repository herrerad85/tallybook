/*
 * Copyright (c) 2018.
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

package com.oriondev.moneywallet.ui.view.theme

import android.app.ActivityManager
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.DialogFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.andrognito.patternlockview.PatternLockView
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.shape.MaterialShapeDrawable
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.activity.CalculatorActivity
import com.oriondev.moneywallet.ui.activity.CurrencyConverterActivity
import com.oriondev.moneywallet.ui.activity.LockActivity
import com.oriondev.moneywallet.ui.activity.MainActivity

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class DeepDarkThemeTest {

    companion object {

        private const val YELLOW = 0xFFFFEB3B.toInt()
    }

    private lateinit var mOriginalMode: ThemeEngine.Mode

    @Before
    fun saveTheMode() {
        mOriginalMode = ThemeEngine.getTheme().mode
    }

    @After
    fun restoreTheMode() {
        ThemeEngine.setMode(mOriginalMode)
    }

    @Test
    fun deepDarkPaintsTheCardTheWindowAndTheDrawerBlack() {
        val theme: ITheme = ThemeEngine.getTheme()

        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        assertEquals(0xFFFFFFFF.toInt(), theme.colorCardBackground)
        assertEquals(0xFFFAFAFA.toInt(), theme.colorWindowBackground)
        assertEquals(0xFFF9F9F9.toInt(), theme.drawerBackgroundColor)
        assertEquals(0xFFE8E8E8.toInt(), theme.drawerSelectedItemColor)

        ThemeEngine.setMode(ThemeEngine.Mode.DARK)
        assertEquals(0xFF424242.toInt(), theme.colorCardBackground)
        assertEquals(0xFF212121.toInt(), theme.colorWindowBackground)
        assertEquals(0xFF303030.toInt(), theme.drawerBackgroundColor)
        assertEquals(0xFF202020.toInt(), theme.drawerSelectedItemColor)

        ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
        assertEquals(0xFF000000.toInt(), theme.colorCardBackground)
        assertEquals(0xFF000000.toInt(), theme.colorWindowBackground)
        assertEquals(0xFF000000.toInt(), theme.drawerBackgroundColor)
        assertEquals(0xFF202020.toInt(), theme.drawerSelectedItemColor)
    }

    @Test
    fun deepDarkPaintsThePrimaryBackgroundBlackAndKeepsThePrimary() {
        val original = ThemeEngine.getSavedColorPrimary()
        ThemeEngine.setColorPrimary(YELLOW)
        try {
            val theme: ITheme = ThemeEngine.getTheme()

            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
            assertEquals(YELLOW, theme.colorPrimaryBackground)

            ThemeEngine.setMode(ThemeEngine.Mode.DARK)
            assertEquals(YELLOW, theme.colorPrimaryBackground)

            ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
            assertEquals(0xFF000000.toInt(), theme.colorPrimaryBackground)
            assertEquals(YELLOW, theme.colorPrimary)
        } finally {
            ThemeEngine.setColorPrimary(original)
        }
    }

    /** A yellow primary takes dark text and dark system bar icons, so a header left yellow fails. */
    @Test
    fun deepDarkPaintsTheHeaderKeypadAndSystemBarsBlack() {
        val original = ThemeEngine.getSavedColorPrimary()
        ThemeEngine.setColorPrimary(YELLOW)
        ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
        try {
            ActivityScenario.launch(CalculatorActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val toolbar: Toolbar = activity.findViewById(R.id.primary_toolbar)
                    assertEquals(0xFF000000.toInt(), backgroundColor(toolbar))
                    val title: TextView = ReflectionHelpers.getField<TextView>(toolbar, "mTitleTextView")
                    assertEquals(0xFFFFFFFF.toInt(), title.currentTextColor)
                    assertEquals(0xFF000000.toInt(), backgroundColor(activity.findViewById(R.id.app_bar_container)))
                    assertEquals(0xFF000000.toInt(), backgroundColor(activity.findViewById(R.id.keypad_container)))
                    val key: TextView = activity.findViewById(R.id.keyboard_clear_button)
                    assertEquals(0xFF000000.toInt(), backgroundColor(key))
                    assertEquals(0xFFFFFFFF.toInt(), key.currentTextColor)
                    assertFalse(bars(activity).isAppearanceLightStatusBars)
                    assertFalse(bars(activity).isAppearanceLightNavigationBars)
                    val description: ActivityManager.TaskDescription = ReflectionHelpers.getField(activity, "mTaskDescription")
                    assertEquals(0xFF000000.toInt(), description.primaryColor)

                    val inflater: LayoutInflater = activity.layoutInflater
                    val tabs = inflater.inflate(R.layout.view_multi_panel_view_pager_app_bar, null)
                    ThemeEngine.applyTheme(tabs, true)
                    assertEquals(0xFF000000.toInt(), backgroundColor(tabs))
                    val header = inflater.inflate(R.layout.layout_header_show_icon_name_item,
                            FrameLayout(activity), true)
                    ThemeEngine.applyTheme(header, true)
                    assertEquals(0xFFFFFFFF.toInt(), (header.findViewById<View>(R.id.name_text_view) as TextView).currentTextColor)
                }
            }
        } finally {
            ThemeEngine.setColorPrimary(original)
        }
    }

    @Test
    fun lightKeepsThePrimaryInTheTaskDescription() {
        val original = ThemeEngine.getSavedColorPrimary()
        ThemeEngine.setColorPrimary(YELLOW)
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        try {
            ActivityScenario.launch(CalculatorActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val description: ActivityManager.TaskDescription = ReflectionHelpers.getField(activity, "mTaskDescription")
                    assertEquals(YELLOW, description.primaryColor)
                }
            }
        } finally {
            ThemeEngine.setColorPrimary(original)
        }
    }

    @Test
    fun deepDarkPaintsTheConverterLockScreenAndDrawerHeaderBlack() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        val original = ThemeEngine.getSavedColorPrimary()
        ThemeEngine.setColorPrimary(YELLOW)
        ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
        try {
            val lock = arrayOfNulls<Intent>(1)
            ActivityScenario.launch(CurrencyConverterActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    assertFalse(bars(activity).isAppearanceLightNavigationBars)
                    lock[0] = LockActivity.enableLock(activity, LockMode.SEQUENCE)
                }
            }
            ActivityScenario.launch<LockActivity>(lock[0]).use { scenario ->
                scenario.onActivity { activity ->
                    assertFalse(bars(activity).isAppearanceLightStatusBars)
                    assertFalse(bars(activity).isAppearanceLightNavigationBars)
                    val pattern: PatternLockView = activity.findViewById(R.id.pattern_lock_view)
                    assertEquals(0xFFFFFFFF.toInt(), pattern.normalStateColor)
                }
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    assertEquals(0xFF000000.toInt(), backgroundColor(activity.findViewById(R.id.navigation_drawer_header)))
                    assertEquals(0xFFFFFFFF.toInt(), (activity.findViewById<View>(R.id.wallet_name_text_view) as TextView).currentTextColor)
                }
            }
        } finally {
            ThemeEngine.setColorPrimary(original)
        }
    }

    @Test
    fun deepDarkDialogsTakeTheDeepDarkStylesAndDarkKeepsTheDarkOnes() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()

            ThemeEngine.setMode(ThemeEngine.Mode.DARK)
            assertEquals(R.style.MoneyWalletAlertDialogDark, alertDialogStyle(activity))
            assertEquals(R.style.MoneyWalletBottomSheetDark, bottomSheetStyle(activity))
            assertEquals(R.style.MoneyWalletDatePickerDark, datePickerStyle())
            assertEquals(R.style.MoneyWalletTimePickerDark, timePickerStyle())

            ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
            assertEquals(R.style.MoneyWalletAlertDialogDeepDark, alertDialogStyle(activity))
            assertEquals(R.style.MoneyWalletBottomSheetDeepDark, bottomSheetStyle(activity))
            assertEquals(R.style.MoneyWalletDatePickerDeepDark, datePickerStyle())
            assertEquals(R.style.MoneyWalletTimePickerDeepDark, timePickerStyle())
        } finally {
            controller.close()
        }
    }

    @Test
    fun deepDarkStylesPaintTheirSurfaceBlack() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()
            val high = com.google.android.material.R.attr.colorSurfaceContainerHigh
            assertEquals(0xFF000000.toInt(), color(activity, R.style.MoneyWalletAlertDialogDeepDark, high))
            assertEquals(0xFF000000.toInt(), color(activity, R.style.MoneyWalletDatePickerDeepDark, high))
            assertEquals(0xFF000000.toInt(), color(activity, R.style.MoneyWalletTimePickerDeepDark, high))
            assertEquals(0xFF202020.toInt(), color(activity, R.style.MoneyWalletTimePickerDeepDark,
                    com.google.android.material.R.attr.colorSurfaceContainerHighest))
            assertEquals(0xFF000000.toInt(), color(activity, R.style.MoneyWalletBottomSheetDeepDark,
                    com.google.android.material.R.attr.colorSurfaceContainerLow))
        } finally {
            controller.close()
        }
    }

    @Test
    @Config(qualifiers = "xxhdpi")
    fun deepDarkThemeAndOverlayPaintEverySurfaceContainerBlack() {
        val resources: Resources = Robolectric.buildActivity(AppCompatActivity::class.java).get().resources
        val theme: Resources.Theme = resources.newTheme()
        theme.applyStyle(R.style.MoneyWalletAppThemeDeepDark, true)
        assertSurfacesBlack(theme)
        val value = TypedValue()
        assertTrue(theme.resolveAttribute(com.google.android.material.R.attr.popupMenuBackground, value, true))
        assertEquals(R.drawable.popup_background_deep_dark, value.resourceId)
        val themed: Context = ContextThemeWrapper(Robolectric.buildActivity(AppCompatActivity::class.java).setup().get(),
                R.style.MoneyWalletAppThemeDeepDark)
        assertOutlinedPopup(themed, themed.getDrawable(value.resourceId))

        // The overlay goes on after the seeded or system colors, which bring their own containers.
        val overlaid: Resources.Theme = resources.newTheme()
        overlaid.applyStyle(R.style.MoneyWalletAppThemeDark, true)
        overlaid.applyStyle(R.style.ThemeOverlay_MoneyWallet_DeepDark, true)
        assertSurfacesBlack(overlaid)
    }

    @Test
    fun lightAndDarkThemesKeepTheirPopupAndContainers() {
        val activity: Context = Robolectric.buildActivity(AppCompatActivity::class.java).setup().get()
        for (style in intArrayOf(R.style.MoneyWalletAppTheme, R.style.MoneyWalletAppThemeDark)) {
            val themed: Context = ContextThemeWrapper(activity, style)
            val value = TypedValue()
            assertTrue(themed.theme.resolveAttribute(
                    com.google.android.material.R.attr.popupMenuBackground, value, true))
            assertNotEquals(R.drawable.popup_background_deep_dark, value.resourceId)
            assertNotEquals(0xFF000000.toInt(), MaterialColors.getColor(themed,
                    com.google.android.material.R.attr.colorSurfaceContainer, 0))
        }
    }

    @Test
    @Config(qualifiers = "xxhdpi")
    fun deepDarkOutlinesTheAlertDialogAndDarkDoesNot() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val activity = controller.get()

            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
            assertEquals(0f, outline(ThemedDialog.buildMaterialDialog(activity).create()).strokeWidth, 0f)

            ThemeEngine.setMode(ThemeEngine.Mode.DARK)
            assertEquals(0f, outline(ThemedDialog.buildMaterialDialog(activity).create()).strokeWidth, 0f)

            ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
            val outline = outline(ThemedDialog.buildMaterialDialog(activity).create())
            assertEquals(3f, outline.strokeWidth, 0f)
            assertEquals(MaterialColors.getColor(activity, com.google.android.material.R.attr.colorOutline, 0),
                    outline.strokeColor!!.defaultColor)
        } finally {
            controller.close()
        }
    }

    @Test
    fun deepDarkOutlinesBothPickersAgainAfterARecreate() {
        ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
        for (picker in arrayOf("DatePicker", "TimePicker")) {
            val controller: ActivityController<AppCompatActivity> =
                    Robolectric.buildActivity(AppCompatActivity::class.java).setup()
            try {
                val activity = controller.get()
                val dateTimePicker = DateTimePicker.createPicker(activity.supportFragmentManager, "dt", null)
                activity.supportFragmentManager.executePendingTransactions()
                if (picker == "DatePicker") {
                    dateTimePicker.showDatePicker()
                } else {
                    dateTimePicker.showTimePicker()
                }
                val density = activity.resources.displayMetrics.density
                assertEquals(picker, density, outline(shownPicker(activity, picker)).strokeWidth, 0f)

                controller.recreate()
                assertEquals(picker, density, outline(shownPicker(controller.get(), picker)).strokeWidth, 0f)
            } finally {
                controller.close()
            }
        }
    }

    @Test
    @Config(qualifiers = "xxhdpi")
    fun deepDarkOutlinesTheJalaliDatePickerAgainAfterARecreateAndDarkDoesNot() = JalaliInTehran.run {
        for ((mode, stroke) in listOf(ThemeEngine.Mode.DARK to 0f, ThemeEngine.Mode.DEEP_DARK to 3f)) {
            ThemeEngine.setMode(mode)
            val controller: ActivityController<AppCompatActivity> =
                    Robolectric.buildActivity(AppCompatActivity::class.java).setup()
            try {
                val activity = controller.get()
                val dateTimePicker = DateTimePicker.createPicker(activity.supportFragmentManager, "dt", null)
                activity.supportFragmentManager.executePendingTransactions()
                dateTimePicker.showDatePicker()
                assertFalse(shownPicker(activity, "DatePicker") is MaterialDatePicker<*>)
                assertEquals("$mode", stroke, outline(shownPicker(activity, "DatePicker")).strokeWidth, 0f)

                controller.recreate()
                assertEquals("$mode", stroke, outline(shownPicker(controller.get(), "DatePicker")).strokeWidth, 0f)
            } finally {
                controller.close()
            }
        }
    }

    @Test
    @Config(qualifiers = "xxhdpi")
    fun deepDarkGivesTheSpinnerTheOutlinedPopupAndDarkKeepsTheGrayOne() {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val spinner = ThemedSpinner(controller.get())

            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
            spinner.onApplyTheme(ThemeEngine.getTheme())
            assertEquals(0xFFFFFFFF.toInt(), (spinner.popupBackground as ColorDrawable).color)

            ThemeEngine.setMode(ThemeEngine.Mode.DARK)
            spinner.onApplyTheme(ThemeEngine.getTheme())
            assertEquals(0xFF424242.toInt(), (spinner.popupBackground as ColorDrawable).color)

            ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
            spinner.onApplyTheme(ThemeEngine.getTheme())
            assertOutlinedPopup(spinner.context, spinner.popupBackground)
        } finally {
            controller.close()
        }
    }

    /** Runs at xxhdpi, where the 1dp stroke is 3px and a stroke fixed at 1px fails. */
    private fun assertOutlinedPopup(context: Context, popup: Drawable?) {
        val shape = popup as GradientDrawable
        assertEquals(0xFF000000.toInt(), shape.color!!.defaultColor)
        val state: Any? = shape.constantState
        assertEquals(3, ReflectionHelpers.getField<Int>(state, "mStrokeWidth"))
        assertEquals(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOutline, 0),
                ReflectionHelpers.getField<ColorStateList>(state, "mStrokeColors").defaultColor)
        val padding = Rect()
        shape.getPadding(padding)
        assertEquals(Rect(0, 24, 0, 24), padding)
    }

    private fun assertSurfacesBlack(theme: Resources.Theme) {
        val attrs = intArrayOf(
                com.google.android.material.R.attr.colorSurfaceContainerLowest,
                com.google.android.material.R.attr.colorSurfaceContainerLow,
                com.google.android.material.R.attr.colorSurfaceContainer,
                com.google.android.material.R.attr.colorSurfaceContainerHigh,
                com.google.android.material.R.attr.colorSurfaceContainerHighest,
                com.google.android.material.R.attr.colorSurfaceVariant)
        val value = TypedValue()
        for (attr in attrs) {
            assertTrue(theme.resolveAttribute(attr, value, true))
            assertEquals(0xFF000000.toInt(), value.data)
        }
    }

    private fun bars(activity: AppCompatActivity): WindowInsetsControllerCompat {
        return WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    }

    /** AppBarLayout wraps the color it is given in a MaterialShapeDrawable. */
    private fun backgroundColor(view: View): Int {
        val background: Drawable? = view.background
        if (background is MaterialShapeDrawable) {
            return background.fillColor!!.defaultColor
        }
        return (background as ColorDrawable).color
    }

    private fun color(context: Context, style: Int, attr: Int): Int {
        return MaterialColors.getColor(ContextThemeWrapper(context, style), attr, 0)
    }

    private fun shownPicker(activity: AppCompatActivity, picker: String): DialogFragment {
        activity.supportFragmentManager.executePendingTransactions()
        val dateTimePicker = activity.supportFragmentManager.findFragmentByTag("dt") as DateTimePicker
        dateTimePicker.childFragmentManager.executePendingTransactions()
        ShadowLooper.idleMainLooper()
        return dateTimePicker.childFragmentManager.findFragmentByTag("dt::" + picker) as DialogFragment
    }

    private fun outline(picker: DialogFragment): MaterialShapeDrawable {
        return outline(picker.dialog)
    }

    private fun outline(dialog: Dialog?): MaterialShapeDrawable {
        var background: Drawable? = dialog!!.window!!.decorView.background
        if (background is InsetDrawable) {
            background = background.drawable
        }
        return background as MaterialShapeDrawable
    }

    private fun alertDialogStyle(context: Context): Int {
        return themeResId(ThemedDialog.buildMaterialDialog(context).context)
    }

    private fun bottomSheetStyle(context: Context): Int {
        return themeResId(ThemedDialog.buildBottomSheet(context).createDialog().context)
    }

    /** Both dialogs wrap their context in android.view.ContextThemeWrapper, whose getThemeResId is hidden. */
    private fun themeResId(context: Context): Int {
        return ReflectionHelpers.callInstanceMethod<Int>(context, "getThemeResId")
    }

    private fun datePickerStyle(): Int {
        return ThemedDialog.buildDatePickerDialog(0).requireArguments().getInt("OVERRIDE_THEME_RES_ID")
    }

    private fun timePickerStyle(): Int {
        return ThemedDialog.buildTimePickerDialog(true, 0, 0).requireArguments()
                .getInt("TIME_PICKER_OVERRIDE_THEME_RES_ID")
    }
}
