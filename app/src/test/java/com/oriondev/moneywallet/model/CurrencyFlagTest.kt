package com.oriondev.moneywallet.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.oriondev.moneywallet.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CurrencyFlagTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun aReplacedCodeShowsTheFlagOfTheCodeItReplaced() {
        assertEquals(R.drawable.ic_flag_std, CurrencyUnit.getCurrencyFlag(context, "STN"))
        assertEquals(R.drawable.ic_flag_vef, CurrencyUnit.getCurrencyFlag(context, "VES"))
        assertEquals(R.drawable.ic_flag_sll, CurrencyUnit.getCurrencyFlag(context, "SLE"))
        assertEquals(R.drawable.ic_flag_zwd, CurrencyUnit.getCurrencyFlag(context, "ZWG"))
    }

    @Test
    fun aCodeWithItsOwnFlagKeepsItAndOneWithoutHasNone() {
        assertEquals(R.drawable.ic_flag_eur, CurrencyUnit.getCurrencyFlag(context, "EUR"))
        assertEquals(0, CurrencyUnit.getCurrencyFlag(context, "MRU"))
        assertEquals(0, CurrencyUnit.getCurrencyFlag(context, "XCG"))
        assertEquals(0, CurrencyUnit.getCurrencyFlag(context, "SSP"))
    }
}
