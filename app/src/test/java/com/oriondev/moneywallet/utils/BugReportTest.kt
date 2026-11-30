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

package com.oriondev.moneywallet.utils

import com.oriondev.moneywallet.BuildConfig

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
class BugReportTest {

    @Before
    fun setUp() {
        ShadowBuild.setManufacturer("Google")
        ShadowBuild.setModel("Pixel 8")
        ShadowBuild.setVersionRelease("14")
    }

    @Test
    @Config(sdk = [33])
    fun theBodyNamesTheAppVersionTheAndroidVersionAndTheDevice() {
        assertEquals("App version: " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")\n"
                + "Android: 14 (API 33)\n"
                + "Device: Google Pixel 8", BugReport.body())
    }

    @Test
    fun theNewIssueIsOpenedOnTheRepositoryIssues() {
        val uri = BugReport.newIssueUri("https://github.com/herrerad85/tallybook/issues")
        assertEquals("https", uri.scheme)
        assertEquals("github.com", uri.host)
        assertEquals("/herrerad85/tallybook/issues/new", uri.path)
    }

    @Test
    fun theNewIssueBodyIsTheReportTextWithItsNewlines() {
        val uri = BugReport.newIssueUri("https://github.com/herrerad85/tallybook/issues")
        assertEquals(BugReport.body(), uri.getQueryParameter("body"))
    }

    @Test
    fun theNewIssueBodyKeepsSymbolsInTheDeviceName() {
        ShadowBuild.setManufacturer("Acme")
        ShadowBuild.setModel("A&B #1+2%25")
        val uri = BugReport.newIssueUri("https://github.com/herrerad85/tallybook/issues")
        assertEquals(BugReport.body(), uri.getQueryParameter("body"))
    }
}
