package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.Context
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.preference.ThemedListPreference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class ExchangeRateSourceSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "ExchangeRateSourceSettingTest::Fragment"
    }

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
    }

    @Test
    fun theListOffersTheCurrencyApiFirstAndOpenExchangeRatesSecond() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_CURRENCY_API)
        onSetting { source, _ ->
            val list = open(source).listView.adapter
            assertEquals(2, list.count)
            assertEquals("fawazahmed0 currency API", list.getItem(0).toString())
            assertEquals("OpenExchangeRates.org", list.getItem(1).toString())
            source.setValue(0)
            assertEquals("2", source.getValue())
            source.setValue(1)
            assertEquals("1", source.getValue())
        }
    }

    @Test
    fun onTheCurrencyApiTheRowNamesItAndTheKeyRowIsHidden() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_CURRENCY_API)
        onSetting { source, key ->
            assertEquals("fawazahmed0 currency API", source.summary.toString())
            assertFalse(key.isVisible)
        }
    }

    @Test
    fun onOpenExchangeRatesWithoutABuildKeyTheRowNamesItAndTheKeyRowShows() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        assertFalse(PreferenceManager.hasCurrentExchangeRateServiceDefaultApiKey())
        onSetting { source, key ->
            assertEquals("OpenExchangeRates.org", source.summary.toString())
            assertTrue(key.isVisible)
        }
    }

    @Test
    fun pickingASourceInTheListStoresItAndShowsOrHidesTheKeyRow() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_CURRENCY_API)
        onSetting { source, key ->
            choose(source, 1)
            assertEquals(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, PreferenceManager.getCurrentExchangeRateService())
            assertTrue(key.isVisible)
            choose(source, 0)
            assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())
            assertFalse(key.isVisible)
        }
    }

    @Test
    fun onOpenExchangeRatesTheListTicksItAndPickingTheCurrencyApiStoresIt() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        onSetting { source, _ ->
            assertEquals(1, open(source).listView.checkedItemPosition)
            choose(source, 0)
            assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())
        }
    }

    private fun onSetting(check: (ThemedListPreference, Preference) -> Unit) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UtilitySettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val source = fragment.findPreference<ThemedListPreference>("exchange_rate_source")
                val key = fragment.findPreference<Preference>("exchange_rate_api_key")
                assertNotNull("the settings screen has no exchange rate source row", source)
                assertNotNull("the settings screen has no api key row", key)
                check(source!!, key!!)
            }
        }
    }

    private fun open(source: ThemedListPreference): AlertDialog {
        source.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
        assertNotNull("tapping the row opened no dialog", dialog)
        return dialog!!
    }

    private fun choose(source: ThemedListPreference, position: Int) {
        val dialog = open(source)
        dialog.listView.performItemClick(null, position, position.toLong())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
}
