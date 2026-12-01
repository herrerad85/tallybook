package com.oriondev.moneywallet.ui.adapter.recycler

import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.ContextThemeWrapper
import android.widget.FrameLayout

import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class HeaderBackgroundTest {

    companion object {

        private val GREEN = Color.parseColor("#4CAF50")
    }

    private fun headerHolder(headerOpensReport: Boolean): RecyclerView.ViewHolder {
        val adapter = TransactionCursorAdapter(RecordsNothing(), headerOpensReport)
        val parent = FrameLayout(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
        return adapter.onCreateViewHolder(parent, TransactionHeaderCursor.TYPE_HEADER)
    }

    private fun headerBackground(headerOpensReport: Boolean): Drawable {
        return headerHolder(headerOpensReport).itemView.background
    }

    private fun headerColor(): Int {
        return when (ThemeEngine.getTheme().mode) {
            ThemeEngine.Mode.DARK, ThemeEngine.Mode.DEEP_DARK ->
                ColorUtils.setAlphaComponent(Color.WHITE, 0x1F)
            else ->
                ColorUtils.setAlphaComponent(ThemeEngine.getTheme().colorPrimary, 0x29)
        }
    }

    @Test
    fun aHeaderThatOpensTheReportKeepsItsRippleOverTheColor() {
        val background = headerBackground(true)
        assertEquals(LayerDrawable::class.java, background.javaClass)
        val layers = background as LayerDrawable
        assertEquals(2, layers.numberOfLayers)
        assertTrue(layers.getDrawable(0) is ColorDrawable)
        assertEquals(headerColor(), (layers.getDrawable(0) as ColorDrawable).color)
        assertTrue(layers.getDrawable(1) is RippleDrawable)
    }

    @Test
    fun theRippleOfAHeaderThatOpensTheReportRedrawsThroughTheLayers() {
        val holder = headerHolder(true)
        val layers = holder.itemView.background as LayerDrawable
        val ripple = layers.getDrawable(1)
        assertNotNull(ripple.callback)
        assertSame(layers, ripple.callback)
        assertSame(holder.itemView, layers.callback)
    }

    @Test
    fun aHeaderThatOpensNothingHasTheColorAlone() {
        val background = headerBackground(false)
        assertTrue(background is ColorDrawable)
        assertEquals(headerColor(), (background as ColorDrawable).color)
    }

    @Test
    fun theColorFollowsTheStoredPrimary() {
        val primary = ThemeEngine.getSavedColorPrimary()
        val preferences = ReflectionHelpers.getField<SharedPreferences>(
                ReflectionHelpers.getStaticField<Any>(ThemeEngine::class.java, "sInstance"), "mPreferences")
        val colorPrimaryDark = ReflectionHelpers.getStaticField<String>(ThemeEngine::class.java, "COLOR_PRIMARY_DARK")
        val primaryDarkStored = preferences.contains(colorPrimaryDark)
        val primaryDark = preferences.getInt(colorPrimaryDark, 0)
        try {
            ThemeEngine.setColorPrimary(GREEN)
            assertEquals(GREEN, ThemeEngine.getTheme().colorPrimary)
            val background = headerBackground(false)
            assertEquals(ColorUtils.setAlphaComponent(GREEN, 0x29), (background as ColorDrawable).color)
        } finally {
            ThemeEngine.setColorPrimary(primary)
            if (primaryDarkStored) {
                preferences.edit().putInt(colorPrimaryDark, primaryDark).apply()
            } else {
                preferences.edit().remove(colorPrimaryDark).apply()
            }
        }
    }

    @Test
    fun deepDarkTintsTheHeaderWithWhiteAndNotWithThePrimary() {
        val mode = ThemeEngine.getTheme().mode
        try {
            ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
            assertNotEquals(ColorUtils.setAlphaComponent(ThemeEngine.getTheme().colorPrimary, 0x1F), headerColor())
            val background = headerBackground(false)
            assertEquals(headerColor(), (background as ColorDrawable).color)
        } finally {
            ThemeEngine.setMode(mode)
        }
    }

    @Test
    fun darkTintsTheHeaderWithWhiteAndNotWithThePrimary() {
        val mode = ThemeEngine.getTheme().mode
        try {
            ThemeEngine.setMode(ThemeEngine.Mode.DARK)
            val white = ColorUtils.setAlphaComponent(Color.WHITE, 0x1F)
            assertNotEquals(ColorUtils.setAlphaComponent(ThemeEngine.getTheme().colorPrimary, 0x1F), white)
            assertNotEquals(ColorUtils.setAlphaComponent(ThemeEngine.getTheme().colorPrimary, 0x3D), white)
            val background = headerBackground(false)
            assertEquals(white, (background as ColorDrawable).color)
        } finally {
            ThemeEngine.setMode(mode)
        }
    }

    private class RecordsNothing : TransactionCursorAdapter.ActionListener {

        override fun onHeaderClick(startDate: Date, endDate: Date) {
        }

        override fun onTransactionClick(id: Long) {
        }

        override fun onSelectionChanged(count: Int) {
        }
    }
}
