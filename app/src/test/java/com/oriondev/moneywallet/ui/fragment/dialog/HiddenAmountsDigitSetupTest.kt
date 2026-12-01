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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.widget.TextView

import androidx.appcompat.app.AppCompatActivity

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class HiddenAmountsDigitSetupTest {

    @Test
    fun theDigitSetupSampleShowsRealDigitsWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val dialog = CustomDigitSetupDialog.newInstance()
            dialog.show(controller.get().supportFragmentManager, "HiddenAmountsDigitSetupTest::Dialog")
            controller.get().supportFragmentManager.executePendingTransactions()
            val sample = dialog.requireDialog().findViewById<TextView>(R.id.display_text_view)
            assertEquals(CurrencyManager.getDefaultCurrency()!!.symbolOrIso + " 12,589.72", sample.text.toString())
        } finally {
            controller.close()
        }
    }
}
