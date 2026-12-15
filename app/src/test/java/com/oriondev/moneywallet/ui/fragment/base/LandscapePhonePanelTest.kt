/*
 * Copyright (c) 2026.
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

package com.oriondev.moneywallet.ui.fragment.base

import android.view.View

import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.BackupListActivity

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/**
 * A phone on its side is wider than 600dp, and wider than 840dp on a large one, but shorter than
 * 480dp. It gets the full width panel of a phone held upright, not the card or the two panels.
 */
@RunWith(RobolectricTestRunner::class)
class LandscapePhonePanelTest {

    @Test
    @Config(qualifiers = "w832dp-h384dp-land")
    fun aLandscapePhoneGetsNoCard() {
        checkFullWidthPanel()
    }

    @Test
    @Config(qualifiers = "w914dp-h411dp-land")
    fun aLargeLandscapePhoneGetsOnePanel() {
        checkFullWidthPanel()
    }

    private fun checkFullWidthPanel() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val host = MultiPanelSelectionTest.Host()
                activity.supportFragmentManager.beginTransaction()
                        .add(android.R.id.content, host)
                        .commitNow()
                val root = host.requireView()
                assertFalse(host.isExtendedLayout())
                assertNotNull(root.findViewById<View>(R.id.primary_panel_body_container_frame_layout))
                assertNull(root.findViewById<View>(R.id.primary_panel_body_container_card_view))
                assertTrue(activity.resources.getBoolean(R.bool.panel_fills_window))
                assertTrue(activity.resources.getBoolean(R.bool.secondary_panel_fills_window))
            }
        }
    }
}
