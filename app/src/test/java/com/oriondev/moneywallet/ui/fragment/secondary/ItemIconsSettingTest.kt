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

package com.oriondev.moneywallet.ui.fragment.secondary

import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.activity.ItemIconListActivity

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ItemIconsSettingTest {

    @Test
    fun theIconsRowOpensTheListOfIcons() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UserInterfaceSettingFragment()
                activity.supportFragmentManager.beginTransaction().add(android.R.id.content, fragment).commitNow()
                val preference = fragment.findPreference<Preference>("item_icons")!!
                assertEquals("Icons", preference.title)
                preference.performClick()
                assertEquals(ItemIconListActivity::class.java.name,
                        shadowOf(activity).nextStartedActivity.component!!.className)
            }
        }
    }
}
