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

package com.oriondev.moneywallet.ui.activity

import androidx.test.core.app.ActivityScenario

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * About must keep its content through a recreate that swaps the panel layout, which changes the
 * id of the panel container.
 */
@RunWith(RobolectricTestRunner::class)
class AboutActivityRotationTest {

    @Test
    @Config(qualifiers = "w400dp-h800dp")
    fun contentSurvivesGoingToTheCard() {
        checkRecreate("w700dp-h500dp")
    }

    @Test
    @Config(qualifiers = "w700dp-h500dp")
    fun contentSurvivesLeavingTheCard() {
        checkRecreate("w400dp-h800dp")
    }

    private fun checkRecreate(newQualifiers: String) {
        ActivityScenario.launch(AboutActivity::class.java).use { scenario ->
            RuntimeEnvironment.setQualifiers(newQualifiers)
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals(1, activity.supportFragmentManager.fragments.size)
                val fragment = activity.supportFragmentManager.fragments[0]
                val view = fragment.requireView()
                assertNotNull(view.parent)
                assertTrue(view.isAttachedToWindow)
            }
        }
    }
}
