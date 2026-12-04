package com.oriondev.moneywallet.ui.activity.base

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.AboutActivity
import com.oriondev.moneywallet.ui.activity.LockActivity

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class ThemedActivitySecureFlagTest {

    private var mController: ActivityController<out Activity>? = null

    @After
    fun tearDown() {
        if (mController != null && !mController!!.get().isDestroyed) {
            mController!!.pause().stop().destroy()
        }
    }

    @Test
    fun aScreenBehindTheLockIsSecureWhileTheLockIsOn() {
        for (mode in arrayOf(LockMode.PIN, LockMode.SEQUENCE, LockMode.FINGERPRINT)) {
            PreferenceManager.setCurrentLockMode(mode)
            assertTrue(mode.name, isSecure(resume(Robolectric.buildActivity(AboutActivity::class.java))))
            mController!!.pause().stop().destroy()
        }
    }

    @Test
    fun aScreenBehindTheLockIsNotSecureWhileTheLockIsOff() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        assertFalse(isSecure(resume(Robolectric.buildActivity(AboutActivity::class.java))))
    }

    @Test
    fun theLockScreenIsSecureWhileTheLockIsOn() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        val intent = Intent(context(), LockActivity::class.java)
        assertTrue(isSecure(resume(Robolectric.buildActivity(LockActivity::class.java, intent))))
    }

    @Test
    fun theLockScreenIsNotSecureWhileTheLockIsOff() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        val intent = Intent(context(), LockActivity::class.java)
                .putExtra(LockActivity.MODE, LockMode.PIN)
                .putExtra(LockActivity.ACTION, LockActivity.ACTION_ENABLE)
        assertFalse(isSecure(resume(Robolectric.buildActivity(LockActivity::class.java, intent))))
    }

    @Test
    fun turningTheLockOffClearsTheFlagOnTheNextResume() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        val activity = resume(Robolectric.buildActivity(AboutActivity::class.java))
        assertTrue(isSecure(activity))
        mController!!.pause()
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        mController!!.resume()
        assertFalse(isSecure(activity))
    }

    @Test
    fun turningTheLockOnSetsTheFlagOnTheNextResume() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        val activity = resume(Robolectric.buildActivity(AboutActivity::class.java))
        assertFalse(isSecure(activity))
        mController!!.pause()
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        mController!!.resume()
        assertTrue(isSecure(activity))
    }

    @Test
    fun aResumeWithTheLockUnchangedLeavesTheWindowAlone() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        val activity = resume(Robolectric.buildActivity(CountingActivity::class.java)) as CountingActivity
        assertFalse(isSecure(activity))
        assertEquals("lock off", 0, changesOverResumes(activity))
        mController!!.pause()
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        mController!!.resume()
        assertTrue(isSecure(activity))
        assertEquals("lock on", 0, changesOverResumes(activity))
    }

    private fun resume(controller: ActivityController<out Activity>): Activity {
        mController = controller
        return controller.setup().get()
    }

    private fun changesOverResumes(activity: CountingActivity): Int {
        activity.mChanges = 0
        for (i in 0 until 5) {
            mController!!.pause()
            mController!!.resume()
        }
        return activity.mChanges
    }

    private fun context(): Context {
        return ApplicationProvider.getApplicationContext()
    }

    private fun isSecure(activity: Activity): Boolean {
        return (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
    }

    class CountingActivity : ThemedActivity() {

        internal var mChanges = 0

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(FrameLayout(this))
        }

        override fun onWindowAttributesChanged(params: WindowManager.LayoutParams) {
            mChanges++
            super.onWindowAttributesChanged(params)
        }
    }
}
