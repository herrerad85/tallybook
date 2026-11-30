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

package com.oriondev.moneywallet.ui.fragment.single

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.AboutActivity
import com.oriondev.moneywallet.utils.BugReport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowPausedAsyncTask

@RunWith(RobolectricTestRunner::class)
class ReportBugDialogTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ShadowPausedAsyncTask.overrideExecutor { it.run() }
    }

    @Test
    fun tappingReportABugShowsWhatGoesInThePublicIssue() {
        launch { activity ->
            val dialog = tapReportABug(activity)
            assertEquals(context.getString(R.string.about_hint_report_bug),
                    dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)!!.text.toString())
            assertEquals(context.getString(R.string.message_report_bug) + "\n\n" + BugReport.body(), messageOf(dialog))
            assertNull(shadowOf(activity).nextStartedActivity)
        }
    }

    @Test
    fun theDialogOffersOpenAndCancel() {
        launch { activity ->
            val dialog = tapReportABug(activity)
            val open = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            val cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            assertEquals(View.VISIBLE, open.visibility)
            assertEquals(context.getString(R.string.action_open), open.text.toString())
            assertEquals(View.VISIBLE, cancel.visibility)
            assertEquals(context.getString(android.R.string.cancel), cancel.text.toString())
        }
    }

    @Test
    fun theDialogCannotBeCapturedWhileTheLockIsOn() {
        launch { activity ->
            PreferenceManager.setCurrentLockMode(LockMode.PIN)
            val dialog = tapReportABug(activity)
            assertTrue((dialog.window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0)
        }
    }

    @Test
    fun openStartsTheBrowserOnANewIssueWithTheShownBody() {
        launch { activity ->
            val dialog = tapReportABug(activity)
            val shown = messageOf(dialog).substringAfter("\n\n")
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            val started = shadowOf(activity).nextStartedActivity
            assertNotNull(started)
            assertEquals(Intent.ACTION_VIEW, started.action)
            assertEquals(Uri.parse("https://github.com/herrerad85/tallybook/issues/new").buildUpon()
                    .appendQueryParameter("body", BugReport.body())
                    .build(), started.data)
            assertEquals(shown, started.data!!.getQueryParameter("body"))
            assertNull(shadowOf(activity).nextStartedActivity)
        }
    }

    @Test
    fun openOnADeviceWithNoBrowserOpensNothingAndKeepsTheAppRunning() {
        launch { activity ->
            shadowOf(activity.application).checkActivities(true)
            val dialog = tapReportABug(activity)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertNull(shadowOf(activity).nextStartedActivity)
        }
    }

    @Test
    fun cancelOpensNothing() {
        launch { activity ->
            val dialog = tapReportABug(activity)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertNull(shadowOf(activity).nextStartedActivity)
        }
    }

    private fun launch(action: (AboutActivity) -> Unit) {
        ActivityScenario.launch(AboutActivity::class.java).use { scenario ->
            scenario.onActivity { action(it) }
        }
    }

    private fun tapReportABug(activity: AboutActivity): AlertDialog {
        shadowOf(Looper.getMainLooper()).idle()
        val text = findText(activity.window.decorView, context.getString(R.string.about_hint_report_bug))
        assertNotNull(text)
        var row: View = text!!
        while (!row.hasOnClickListeners()) {
            row = row.parent as View
        }
        row.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        return dialog as AlertDialog
    }

    private fun findText(view: View, text: String): TextView? {
        if (view is TextView && view.text.toString() == text) {
            return view
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findText(view.getChildAt(i), text)
                if (found != null) {
                    return found
                }
            }
        }
        return null
    }

    private fun messageOf(dialog: AlertDialog): String = dialog.findViewById<TextView>(android.R.id.message)!!.text.toString()
}
