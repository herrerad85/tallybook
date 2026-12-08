package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.job.JobScheduler
import android.content.Context
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity

import org.junit.After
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

@RunWith(RobolectricTestRunner::class)
class ExchangeRateDailyUpdateSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "ExchangeRateDailyUpdateSettingTest::Fragment"
        private const val JOB_ID = 3566
    }

    private lateinit var scheduler: JobScheduler

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        scheduler = context.getSystemService(JobScheduler::class.java)
        scheduler.cancelAll()
    }

    @After
    fun tearDown() {
        scheduler.cancelAll()
    }

    @Test
    fun theSwitchSitsRightAfterTheUpdateRowUncheckedWithItsTitleAndSummary() {
        onSetting { row, update ->
            assertNotNull("the row has no category", row.parent)
            assertSame(update.parent, row.parent)
            val category = row.parent!!
            var position = -1
            for (index in 0 until category.preferenceCount) {
                if (category.getPreference(index) === update) {
                    position = index
                }
            }
            assertTrue("the update row is not in the category", position >= 0)
            assertSame(row, category.getPreference(position + 1))
            assertEquals("Update every day", row.title.toString())
            assertEquals("Once a day, while your wallets and main currency use more than one currency", row.summary.toString())
            assertFalse(row.isChecked)
        }
    }

    @Test
    fun theSwitchIsCheckedWhenTheStoredValueIsOn() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        onSetting { row, _ ->
            assertTrue(row.isChecked)
        }
    }

    @Test
    fun turningTheSwitchOnStoresItAndQueuesTheJobAndTurningItOffUndoesBoth() {
        onSetting { row, _ ->
            row.performClick()

            assertTrue(PreferenceManager.isExchangeRateDailyUpdateEnabled())
            assertTrue(row.isChecked)
            assertNotNull("no job was queued", scheduler.getPendingJob(JOB_ID))

            row.performClick()

            assertFalse(PreferenceManager.isExchangeRateDailyUpdateEnabled())
            assertFalse(row.isChecked)
            assertNull(scheduler.getPendingJob(JOB_ID))
        }
    }

    private fun onSetting(check: (SwitchPreferenceCompat, Preference) -> Unit) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UtilitySettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val row = fragment.findPreference<SwitchPreferenceCompat>("exchange_rate_daily_update")
                val update = fragment.findPreference<Preference>("exchange_rate_update")
                assertNotNull("the settings screen has no daily update row", row)
                assertNotNull("the settings screen has no update row", update)
                check(row!!, update!!)
            }
        }
    }
}
