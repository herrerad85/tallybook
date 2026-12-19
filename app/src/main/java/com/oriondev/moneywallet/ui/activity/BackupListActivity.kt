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

package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.appcompat.widget.Toolbar
import android.view.View

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.service.BackupHandlerIntentService
import com.oriondev.moneywallet.storage.database.backup.BackupManager
import com.oriondev.moneywallet.ui.activity.base.BaseActivity
import com.oriondev.moneywallet.ui.fragment.base.NavigableFragment
import com.oriondev.moneywallet.ui.fragment.dialog.GenericProgressDialog
import com.oriondev.moneywallet.ui.fragment.multipanel.BackupMultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.secondary.BackupHandlerFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Created by andre on 21/03/2018.
 */
class BackupListActivity : BaseActivity(), ToolbarController {

    companion object {

        const val BACKUP_MODE = "BackupListActivity::BackupMode"

        const val FULL = 0
        const val RESTORE_ONLY = 1

        private const val TAG_FRAGMENT_BACKUP = "BackupListActivity::tag::BackupMultiPanelFragment"
        private const val TAG_PROGRESS_DIALOG = "BackupListActivity::tag::GenericProgressDialog"
    }

    private var mFragment: Fragment? = null
    private var mProgressDialog: GenericProgressDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_root_container)
        val fragmentManager = supportFragmentManager
        mFragment = fragmentManager.findFragmentByTag(TAG_FRAGMENT_BACKUP)
        mProgressDialog = fragmentManager.findFragmentByTag(TAG_PROGRESS_DIALOG) as GenericProgressDialog?
        if (mFragment != null) {
            fragmentManager.beginTransaction().show(mFragment!!).commit()
        } else {
            val intent = intent
            val mode = intent.getIntExtra(BACKUP_MODE, FULL)
            mFragment = BackupMultiPanelFragment.newInstance(mode == FULL, true)
            fragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, mFragment!!, TAG_FRAGMENT_BACKUP)
                    .commit()
        }
        val intentFilter = IntentFilter()
        intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_STARTED)
        intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_RUNNING)
        intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_FINISHED)
        intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_FAILED)
        LocalBroadcastManager.getInstance(this).registerReceiver(mBroadcastReceiver, intentFilter)
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(mBroadcastReceiver)
    }

    override fun onBackPressed() {
        if (mFragment is NavigableFragment) {
            if (!(mFragment as NavigableFragment).navigateBack()) {
                super.onBackPressed()
            }
        }
    }

    override fun setToolbar(toolbar: Toolbar?) {
        toolbar!!.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        toolbar.setNavigationContentDescription(R.string.hint_navigate_up)
        toolbar.setNavigationOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                onBackPressed()
            }

        })
    }

    private fun addBeforeRestoreCopy(message: String, copy: String?): String {
        var message = message
        if (copy != null) {
            message += "\n\n" + getString(R.string.message_backup_restoring_copy_saved, copy)
            if (copy.endsWith(BackupManager.BACKUP_EXTENSION_PROTECTED)) {
                message += "\n\n" + getString(R.string.message_backup_restoring_copy_password)
            }
        }
        return message
    }

    private val mBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            if (intent!!.action != null) {
                val callerId = intent.getStringExtra(BackupHandlerIntentService.CALLER_ID)
                if (BackupHandlerFragment.BACKUP_SERVICE_CALLER_ID != callerId) {
                    // the service has sent a message using the local broadcast manager but it
                    // is not directed to this fragment. we can simply ignore it. this is useful
                    // to avoid that the dialog appear when the auto backup is fired by the
                    // system and the user is browsing the backup section of the application.
                    return
                }
                when (intent.action) {
                    LocalAction.ACTION_BACKUP_SERVICE_STARTED -> {
                        if (mProgressDialog == null) {
                            when (intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)) {
                                BackupHandlerIntentService.ACTION_BACKUP -> {
                                    mProgressDialog = GenericProgressDialog.newInstance(R.string.title_backup_creation, R.string.message_async_init, false)
                                }
                                BackupHandlerIntentService.ACTION_RESTORE -> {
                                    mProgressDialog = GenericProgressDialog.newInstance(R.string.title_backup_restoring, R.string.message_async_init, false)
                                }
                                BackupHandlerIntentService.ACTION_COUNT -> {
                                    mProgressDialog = GenericProgressDialog.newInstance(R.string.title_backup_restore, R.string.message_async_init, false)
                                }
                                else -> {
                                    return
                                }
                            }
                        }
                        mProgressDialog!!.show(supportFragmentManager, TAG_PROGRESS_DIALOG)
                    }
                    LocalAction.ACTION_BACKUP_SERVICE_RUNNING -> {
                        if (mProgressDialog != null) {
                            val status = intent.getIntExtra(BackupHandlerIntentService.PROGRESS_STATUS, 0)
                            val value = intent.getIntExtra(BackupHandlerIntentService.PROGRESS_VALUE, 0)
                            var contentRes = 0
                            when (status) {
                                BackupHandlerIntentService.STATUS_BACKUP_CREATION -> {
                                    contentRes = R.string.message_backup_status_creation
                                }
                                BackupHandlerIntentService.STATUS_BACKUP_UPLOADING -> {
                                    contentRes = R.string.message_backup_status_uploading
                                }
                                BackupHandlerIntentService.STATUS_BACKUP_DOWNLOADING -> {
                                    contentRes = R.string.message_backup_status_downloading
                                }
                                BackupHandlerIntentService.STATUS_BACKUP_RESTORING -> {
                                    contentRes = R.string.message_backup_status_restoring
                                }
                            }
                            mProgressDialog!!.updateProgress(contentRes, value)
                        }
                    }
                    LocalAction.ACTION_BACKUP_SERVICE_FINISHED -> {
                        if (mProgressDialog != null) {
                            mProgressDialog!!.dismissAllowingStateLoss()
                            mProgressDialog = null
                        }
                        val titleRes = R.string.title_success
                        val messageRes: Int
                        var copy: String? = null
                        when (intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)) {
                            BackupHandlerIntentService.ACTION_BACKUP -> {
                                messageRes = R.string.message_backup_creation_success
                            }
                            BackupHandlerIntentService.ACTION_RESTORE -> {
                                messageRes = R.string.message_backup_restoring_success
                                copy = intent.getStringExtra(BackupHandlerIntentService.BEFORE_RESTORE_COPY)
                            }
                            BackupHandlerIntentService.ACTION_COUNT -> {
                                return
                            }
                            else -> {
                                // ACTION_LIST
                                return
                            }
                        }
                        val successMessage = addBeforeRestoreCopy(getString(messageRes), copy)
                        ThemedDialog.buildMaterialDialog(this@BackupListActivity)
                                .setTitle(titleRes)
                                .setMessage(successMessage)
                                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                                    override fun onClick(dialog: DialogInterface?, which: Int) {
                                        val intent = this@BackupListActivity.intent
                                        if (intent != null) {
                                            val mode = intent.getIntExtra(BACKUP_MODE, FULL)
                                            if (mode == RESTORE_ONLY) {
                                                // we are probably waiting for the backup to be restored
                                                // in a parent activity, so we have to return an ok result
                                                this@BackupListActivity.setResult(Activity.RESULT_OK)
                                                finish()
                                            }
                                        }
                                    }

                                })
                                .show()
                    }
                    LocalAction.ACTION_BACKUP_SERVICE_FAILED -> {
                        if (mProgressDialog != null) {
                            mProgressDialog!!.dismissAllowingStateLoss()
                            mProgressDialog = null
                        }
                        val exception = intent.getSerializableExtra(BackupHandlerIntentService.EXCEPTION) as Exception?
                        val message = exception!!.message
                        val titleRes = R.string.title_failed
                        val messageString: String
                        when (intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)) {
                            BackupHandlerIntentService.ACTION_BACKUP -> {
                                messageString = getString(R.string.message_backup_creation_failed, message)
                            }
                            BackupHandlerIntentService.ACTION_RESTORE -> {
                                messageString = addBeforeRestoreCopy(getString(R.string.message_backup_restoring_failed, message),
                                        intent.getStringExtra(BackupHandlerIntentService.BEFORE_RESTORE_COPY))
                            }
                            BackupHandlerIntentService.ACTION_COUNT -> {
                                messageString = getString(R.string.message_backup_restoring_failed, message)
                            }
                            else -> {
                                return
                            }
                        }
                        ThemedDialog.buildMaterialDialog(this@BackupListActivity)
                                .setTitle(titleRes)
                                .setMessage(messageString)
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                    }
                }
            }
        }

    }
}
