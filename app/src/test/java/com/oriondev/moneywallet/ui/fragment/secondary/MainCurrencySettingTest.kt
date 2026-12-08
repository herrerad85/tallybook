package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.service.AbstractCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.preference.ThemedListPreference
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class MainCurrencySettingTest {

    companion object {

        private const val TAG_FRAGMENT = "MainCurrencySettingTest::Fragment"
    }

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        PreferenceManager.setMainCurrency(context, null)
    }

    @Test
    fun theRowSitsRightAfterTheDailyUpdateSwitchAndListsNoneThenTheCurrenciesByName() {
        onSetting { row, daily, _ ->
            assertNotNull("the row has no category", row.parent)
            assertSame(daily.parent, row.parent)
            val category = row.parent!!
            var dailyPosition = -1
            var rowPosition = -1
            for (index in 0 until category.preferenceCount) {
                if (category.getPreference(index) === daily) {
                    dailyPosition = index
                }
                if (category.getPreference(index) === row) {
                    rowPosition = index
                }
            }
            assertEquals(dailyPosition + 1, rowPosition)
            assertEquals("Main currency", row.title.toString())
            assertEquals("None", row.summary.toString())
            val shown = entries(open(row))
            assertEquals("None", shown[0])
            assertEquals("Afghan Afghani", shown[1])
            val pound = shown.indexOf("British Pound Sterling")
            val euro = shown.indexOf("Euro")
            val franc = shown.indexOf("Swiss Franc")
            assertTrue("the pound is not listed", pound > 0)
            assertTrue("the pound at $pound is not before the euro at $euro", pound < euro)
            assertTrue("the euro at $euro is not before the franc at $franc", euro < franc)
        }
    }

    @Test
    fun withDollarsStoredTheSummaryIsTheDollarLabel() {
        PreferenceManager.setMainCurrency(context, "USD")
        onSetting { row, _, _ ->
            assertEquals(CurrencyManager.getCurrency("USD")!!.name, row.summary.toString())
        }
    }

    @Test
    fun aStoredIsoTheTableDoesNotKnowShowsNone() {
        assertNull(CurrencyManager.getCurrency("XYZ"))
        PreferenceManager.setMainCurrency(context, "XYZ")
        onSetting { row, _, _ ->
            assertEquals("None", row.summary.toString())
        }
    }

    @Test
    fun pickingDollarsInTheDialogStoresThemAndStartsOneRateUpdate() {
        onSetting { row, _, activity ->
            val application = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(application).clearStartedServices()
            choose(row, "US Dollar")
            assertEquals("USD", PreferenceManager.getMainCurrency())
            assertEquals("US Dollar", row.summary.toString())
            val started = shadowOf(application).nextStartedService
            assertNotNull("choosing a currency started no rate update", started)
            assertEquals(AbstractCurrencyRateDownloadIntentService.buildIntent(activity).component, started.component)
            assertNull(shadowOf(application).nextStartedService)
        }
    }

    @Test
    fun pickingNoneInTheDialogStoresNothingAndStartsNoRateUpdate() {
        PreferenceManager.setMainCurrency(context, "USD")
        onSetting { row, _, _ ->
            val application = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(application).clearStartedServices()
            choose(row, "None")
            assertNull(PreferenceManager.getMainCurrency())
            assertEquals("None", row.summary.toString())
            assertNull(shadowOf(application).nextStartedService)
        }
    }

    @Test
    fun pickingTheStoredDollarsAgainInTheDialogStartsNoRateUpdateAndKeepsThem() {
        PreferenceManager.setMainCurrency(context, "USD")
        onSetting { row, _, _ ->
            val application = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(application).clearStartedServices()
            choose(row, "US Dollar")
            assertEquals("USD", PreferenceManager.getMainCurrency())
            assertNull(shadowOf(application).nextStartedService)
        }
    }

    @Test
    fun aDeletedMainCurrencyIsClearedOnResumeAndStaysClearedWhenItIsAddedBack() {
        PreferenceManager.setMainCurrency(context, "JPY")
        onScreen { scenario, row ->
            assertEquals("Japanese Yen", row.summary.toString())
            deleteCurrency("JPY")
            pauseAndResume(scenario)
            assertNull(PreferenceManager.getMainCurrency())
            assertEquals("None", row.summary.toString())
            insertCurrency("JPY", "Japanese Yen", 0)
            assertNotNull(CurrencyManager.getCurrency("JPY"))
            assertNull(PreferenceManager.getMainCurrency())
        }
    }

    @Test
    fun aDeletedMainCurrencyLeavesTheRowAndTheDialogOnNoneAfterResume() {
        PreferenceManager.setMainCurrency(context, "JPY")
        onScreen { scenario, row ->
            assertEquals("Japanese Yen", row.summary.toString())
            deleteCurrency("JPY")
            pauseAndResume(scenario)
            assertEquals("None", row.summary.toString())
            val dialog = open(row)
            assertEquals(0, dialog.listView.checkedItemPosition)
            assertFalse("the deleted yen is still offered", entries(dialog).contains("Japanese Yen"))
        }
    }

    @Test
    fun aCurrencyAddedWhileTheScreenIsOpenIsOfferedAfterResume() {
        onScreen { scenario, row ->
            insertCurrency("ZZQ", "Zed", 2)
            pauseAndResume(scenario)
            assertTrue("the added currency is not offered", entries(open(row)).contains("Zed"))
        }
    }

    @Test
    fun aRenamedMainCurrencyShowsItsNewNameAfterResume() {
        PreferenceManager.setMainCurrency(context, "USD")
        onScreen { scenario, row ->
            assertEquals("US Dollar", row.summary.toString())
            val values = ContentValues()
            values.put(Contract.Currency.NAME, "Greenback")
            context.contentResolver.update(Uri.withAppendedPath(DataContentProvider.CONTENT_CURRENCIES, "USD"), values, null, null)
            CurrencyManager.invalidateCache(context)
            pauseAndResume(scenario)
            assertEquals("Greenback", row.summary.toString())
        }
    }

    @Test
    fun aCurrencyDeletedWhileTheScreenIsOpenIsNoLongerOfferedAfterResume() {
        insertCurrency("ZZQ", "Zed", 2)
        onScreen { scenario, row ->
            assertTrue("the currency is not offered before it is deleted", entries(open(row)).contains("Zed"))
            ShadowDialog.getLatestDialog().dismiss()
            deleteCurrency("ZZQ")
            pauseAndResume(scenario)
            assertFalse("the deleted currency is still offered", entries(open(row)).contains("Zed"))
        }
    }

    private fun onSetting(check: (ThemedListPreference, Preference, BackupListActivity) -> Unit) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UtilitySettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val row = fragment.findPreference<ThemedListPreference>("main_currency")
                val daily = fragment.findPreference<Preference>("exchange_rate_daily_update")
                assertNotNull("the settings screen has no main currency row", row)
                assertNotNull("the settings screen has no daily update row", daily)
                check(row!!, daily!!, activity)
            }
        }
    }

    private fun onScreen(check: (ActivityScenario<BackupListActivity>, ThemedListPreference) -> Unit) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            var row: ThemedListPreference? = null
            scenario.onActivity { activity ->
                val fragment = UtilitySettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                row = fragment.findPreference("main_currency")
            }
            assertNotNull("the settings screen has no main currency row", row)
            check(scenario, row!!)
        }
    }

    private fun pauseAndResume(scenario: ActivityScenario<BackupListActivity>) {
        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
    }

    private fun insertCurrency(iso: String, name: String, decimals: Int) {
        val values = ContentValues()
        values.put(Contract.Currency.ISO, iso)
        values.put(Contract.Currency.NAME, name)
        values.put(Contract.Currency.DECIMALS, decimals)
        assertNotNull("the currency $iso was not inserted", context.contentResolver.insert(DataContentProvider.CONTENT_CURRENCIES, values))
        CurrencyManager.invalidateCache(context)
    }

    private fun deleteCurrency(iso: String) {
        assertEquals(1, context.contentResolver.delete(Uri.withAppendedPath(DataContentProvider.CONTENT_CURRENCIES, iso), null, null))
        CurrencyManager.invalidateCache(context)
    }

    private fun entries(dialog: AlertDialog): List<String> {
        val list = dialog.listView.adapter
        val shown = ArrayList<String>()
        for (position in 0 until list.count) {
            shown.add(list.getItem(position).toString())
        }
        return shown
    }

    private fun choose(row: ThemedListPreference, entry: String) {
        val dialog = open(row)
        val position = entries(dialog).indexOf(entry)
        assertTrue("$entry is not offered", position >= 0)
        dialog.listView.performItemClick(null, position, position.toLong())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun open(row: ThemedListPreference): AlertDialog {
        row.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
        assertNotNull("tapping the row opened no dialog", dialog)
        return dialog!!
    }
}
