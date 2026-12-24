package com.oriondev.moneywallet.ui.view.theme

import android.app.Dialog
import android.view.WindowManager

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.DialogFragment

import com.google.android.material.datepicker.MaterialDatePicker
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.JalaliInTehran

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class ThemedDialogSecureFlagTest {

    companion object {

        private const val TAG_PICKER = "ThemedDialogSecureFlagTest::Picker"
    }

    private lateinit var mController: ActivityController<AppCompatActivity>

    @Before
    fun setUp() {
        mController = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
    }

    @After
    fun tearDown() {
        mController.close()
    }

    @Test
    fun anAlertDialogIsSecureWhileTheLockIsOn() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        assertTrue(isSecure(ThemedDialog.buildMaterialDialog(mController.get()).create()))
    }

    @Test
    fun anAlertDialogIsNotSecureWhileTheLockIsOff() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        assertFalse(isSecure(ThemedDialog.buildMaterialDialog(mController.get()).create()))
    }

    @Test
    fun theDatePickerIsSecureWhileTheLockIsOn() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        assertTrue(isSecure(showPicker("DatePicker").dialog))
    }

    @Test
    fun theDatePickerIsNotSecureWhileTheLockIsOff() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        assertFalse(isSecure(showPicker("DatePicker").dialog))
    }

    @Test
    fun theTimePickerIsSecureWhileTheLockIsOn() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        assertTrue(isSecure(showPicker("TimePicker").dialog))
    }

    @Test
    fun theTimePickerIsNotSecureWhileTheLockIsOff() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        assertFalse(isSecure(showPicker("TimePicker").dialog))
    }

    @Test
    fun theDatePickerIsStillSecureAfterARecreate() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        val shown = showPicker("DatePicker")
        mController.recreate()
        val rebuilt = shownPicker("DatePicker")
        assertNotSame(shown, rebuilt)
        assertTrue(isSecure(rebuilt.dialog))
    }

    @Test
    fun theTimePickerIsStillSecureAfterARecreate() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        val shown = showPicker("TimePicker")
        mController.recreate()
        val rebuilt = shownPicker("TimePicker")
        assertNotSame(shown, rebuilt)
        assertTrue(isSecure(rebuilt.dialog))
    }

    @Test
    fun theJalaliDatePickerIsSecureWhileTheLockIsOnAndStillAfterARecreate() = JalaliInTehran.run {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        val shown = showPicker("DatePicker")
        assertFalse(shown is MaterialDatePicker<*>)
        assertTrue(isSecure(shown.dialog))
        mController.recreate()
        val rebuilt = shownPicker("DatePicker")
        assertNotSame(shown, rebuilt)
        assertTrue(isSecure(rebuilt.dialog))
    }

    @Test
    fun theJalaliDatePickerIsNotSecureWhileTheLockIsOff() = JalaliInTehran.run {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        val shown = showPicker("DatePicker")
        assertFalse(shown is MaterialDatePicker<*>)
        assertFalse(isSecure(shown.dialog))
    }

    private fun showPicker(picker: String): DialogFragment {
        val activity = mController.get()
        val dateTimePicker = DateTimePicker.createPicker(activity.supportFragmentManager, TAG_PICKER, null)
        activity.supportFragmentManager.executePendingTransactions()
        if (picker == "DatePicker") {
            dateTimePicker.showDatePicker()
        } else {
            dateTimePicker.showTimePicker()
        }
        return shownPicker(picker)
    }

    private fun shownPicker(picker: String): DialogFragment {
        val activity = mController.get()
        activity.supportFragmentManager.executePendingTransactions()
        val dateTimePicker = activity.supportFragmentManager.findFragmentByTag(TAG_PICKER) as DateTimePicker
        dateTimePicker.childFragmentManager.executePendingTransactions()
        ShadowLooper.idleMainLooper()
        val shown = dateTimePicker.childFragmentManager.findFragmentByTag(TAG_PICKER + "::" + picker) as DialogFragment?
        assertNotNull(picker, shown)
        return shown!!
    }

    private fun isSecure(dialog: Dialog?): Boolean {
        return (dialog!!.window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
    }
}
