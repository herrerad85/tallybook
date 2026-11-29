/*
 * Copyright (c) 2018.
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

package com.oriondev.moneywallet.ui.activity.base

import android.content.Intent

import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.LockActivity

/**
 * Created by andrea on 24/07/18.
 */
abstract class BaseActivity : ThemedActivity() {

    companion object {

        private const val REQUEST_CODE_LOCK_ACTIVITY = 20

        private const val MAX_LOCK_TIME_INTERVAL = 1000L
    }

    private var mActivityLocked = true
    private var mActivityLockEnabled = true
    private var mActivityResultOk = true

    override fun onResume() {
        super.onResume()
        if (PreferenceManager.getCurrentLockMode() != LockMode.NONE) {
            if ((System.currentTimeMillis() - PreferenceManager.getLastLockTime()) > MAX_LOCK_TIME_INTERVAL) {
                mActivityLocked = true
                if (mActivityResultOk) {
                    val intent = Intent(this, LockActivity::class.java)
                    startActivityForResult(Intent(this, LockActivity::class.java), REQUEST_CODE_LOCK_ACTIVITY)
                } else {
                    mActivityResultOk = true
                }
            } else {
                mActivityLocked = false
            }
            mActivityLockEnabled = true
        } else {
            mActivityLocked = false
            mActivityLockEnabled = false
        }
    }

    /**
     * Whether the lock screen is being shown over this activity. Only meaningful from onResume
     * onwards, after the check above has run.
     */
    protected fun isActivityLocked(): Boolean {
        return mActivityLocked
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_CODE_LOCK_ACTIVITY) {
            if (resultCode != RESULT_OK) {
                moveTaskToBack(true)
                mActivityResultOk = false
            } else {
                mActivityResultOk = true
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onPause() {
        super.onPause()
        if (mActivityLockEnabled && !mActivityLocked) {
            PreferenceManager.setLastLockTime(System.currentTimeMillis())
        }
    }
}
