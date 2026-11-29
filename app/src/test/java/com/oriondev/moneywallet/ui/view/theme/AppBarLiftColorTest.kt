package com.oriondev.moneywallet.ui.view.theme

import android.content.Context
import android.os.Looper
import android.view.ContextThemeWrapper

import androidx.test.core.app.ApplicationProvider

import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.shape.MaterialShapeDrawable
import com.oriondev.moneywallet.R

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.time.Duration

import org.junit.Assert.assertEquals
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AppBarLiftColorTest {

    companion object {

        private const val HEADER = 0xFF3F51B5.toInt()
    }

    @Test
    fun liftingKeepsTheHeaderColorInEveryTheme() {
        val themes = intArrayOf(R.style.MoneyWalletAppTheme, R.style.MoneyWalletAppThemeDark,
                R.style.MoneyWalletAppThemeDeepDark)
        for (theme in themes) {
            val context: Context = ContextThemeWrapper(ApplicationProvider.getApplicationContext(), theme)
            val appBar = AppBarLayout(context)
            appBar.setBackgroundColor(HEADER)

            appBar.setLifted(true)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

            val background = appBar.background as MaterialShapeDrawable
            assertEquals(context.resources.getResourceEntryName(theme),
                    HEADER, background.fillColor!!.defaultColor)
        }
    }
}
