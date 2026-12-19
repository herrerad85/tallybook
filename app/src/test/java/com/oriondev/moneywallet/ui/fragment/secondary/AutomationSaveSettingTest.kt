package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Dialog
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Looper
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AutomationSaveSettingTest {

    companion object {

        private const val TAG_FRAGMENT = "AutomationSaveSettingTest::Fragment"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
    }

    @Test
    fun theSwitchStartsOffWithItsCodeRowDisabled() {
        withSettings { fragment ->
            assertFalse(automationSave(fragment).isChecked)
            assertFalse(automationCode(fragment).isEnabled)
            assertNull(PreferenceManager.getAutomationCode())
        }
    }

    @Test
    fun turningTheSwitchOnStoresANewCodeAndShowsIt() {
        withSettings { fragment ->
            automationSave(fragment).callChangeListener(true)
            val code = PreferenceManager.getAutomationCode()
            assertNotNull(code)
            assertTrue(code.matches(Regex("[0-9a-f]{32}")))
            assertTrue(PreferenceManager.isAutomationSaveEnabled())
            assertTrue(automationSave(fragment).isChecked)
            assertTrue(automationCode(fragment).isEnabled)
            assertTrue(message(latestDialog()).contains(code))
        }
    }

    @Test
    fun turningTheSwitchOffDeletesTheCode() {
        withSettings { fragment ->
            automationSave(fragment).callChangeListener(true)
            latestDialog().dismiss()
            automationSave(fragment).callChangeListener(false)
            assertNull(PreferenceManager.getAutomationCode())
            assertFalse(PreferenceManager.isAutomationSaveEnabled())
            assertFalse(automationSave(fragment).isChecked)
            assertFalse(automationCode(fragment).isEnabled)
        }
    }

    @Test
    fun newCodeReplacesTheStoredCodeAndUpdatesTheOpenDialog() {
        withSettings { fragment ->
            automationSave(fragment).callChangeListener(true)
            val oldCode = PreferenceManager.getAutomationCode()
            val dialog = latestDialog()
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
            val newCode = PreferenceManager.getAutomationCode()
            assertNotEquals(oldCode, newCode)
            assertTrue(newCode.matches(Regex("[0-9a-f]{32}")))
            assertTrue(dialog.isShowing)
            assertTrue(message(dialog).contains(newCode))
            assertFalse(message(dialog).contains(oldCode))
        }
    }

    @Test
    fun theCodeRowShowsTheStoredCodeAgain() {
        withSettings { fragment ->
            automationSave(fragment).callChangeListener(true)
            latestDialog().dismiss()
            val storedCode = PreferenceManager.getAutomationCode()
            automationCode(fragment).onPreferenceClickListener!!.onPreferenceClick(automationCode(fragment))
            val dialog = latestDialog()
            assertEquals(storedCode, PreferenceManager.getAutomationCode())
            assertTrue(dialog.isShowing)
            assertTrue(message(dialog).contains(storedCode))
        }
    }

    @Test
    fun aSwitchLeftOnShowsCheckedWithItsCodeRowEnabled() {
        PreferenceManager.setAutomationSaveEnabled(true)
        PreferenceManager.setAutomationCode("0123456789abcdef0123456789abcdef")
        withSettings { fragment ->
            assertTrue(automationSave(fragment).isChecked)
            assertTrue(automationCode(fragment).isEnabled)
        }
    }

    @Test
    fun copyPutsTheCodeOnTheClipboardMarkedSensitive() {
        withSettings { fragment ->
            automationSave(fragment).callChangeListener(true)
            val dialog = latestDialog()
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            val clipboard = fragment.requireContext()
                    .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip: ClipData? = clipboard.primaryClip
            assertNotNull(clip)
            assertEquals(PreferenceManager.getAutomationCode(), clip!!.getItemAt(0).text.toString())
            assertNotNull(clip.description.extras)
            assertTrue(clip.description.extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        }
    }

    private fun interface SettingsCheck {
        fun run(fragment: UtilitySettingFragment)
    }

    private fun withSettings(check: SettingsCheck) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = UtilitySettingFragment()
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                check.run(fragment)
            }
        }
    }

    private fun automationSave(fragment: UtilitySettingFragment): SwitchPreferenceCompat {
        val preference = fragment.findPreference<SwitchPreferenceCompat>("automation_save")
        assertNotNull("the settings screen has no automation switch", preference)
        return preference!!
    }

    private fun automationCode(fragment: UtilitySettingFragment): Preference {
        val preference = fragment.findPreference<Preference>("automation_code")
        assertNotNull("the settings screen has no automation code row", preference)
        return preference!!
    }

    private fun latestDialog(): AlertDialog {
        val dialog: Dialog? = ShadowDialog.getLatestDialog()
        assertNotNull("no dialog is showing", dialog)
        return dialog as AlertDialog
    }

    private fun message(dialog: AlertDialog): String {
        val message = dialog.findViewById<TextView>(android.R.id.message)
        assertNotNull(message)
        return message!!.text.toString()
    }
}
