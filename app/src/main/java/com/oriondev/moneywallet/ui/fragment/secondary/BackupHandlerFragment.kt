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

package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.EditText
import androidx.annotation.MenuRes
import com.google.android.material.floatingactionbutton.FloatingActionButton
import androidx.fragment.app.Fragment
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.appcompat.widget.Toolbar
import android.text.InputType
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.api.BackendException
import com.oriondev.moneywallet.api.AbstractBackendServiceDelegate
import com.oriondev.moneywallet.api.BackendServiceFactory
import com.oriondev.moneywallet.api.webdav.ClientCertificateMissingException
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.IFile
import com.oriondev.moneywallet.service.BackupHandlerIntentService
import com.oriondev.moneywallet.storage.database.backup.BackupManager
import com.oriondev.moneywallet.ui.adapter.recycler.BackupFileAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.base.NavigableFragment
import com.oriondev.moneywallet.ui.fragment.dialog.AutoBackupSettingDialog
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import java.util.ArrayList

/**
 * Created by andrea on 21/11/18.
 */
class BackupHandlerFragment : Fragment(), BackupFileAdapter.Controller, SwipeRefreshLayout.OnRefreshListener, Toolbar.OnMenuItemClickListener, AbstractBackendServiceDelegate.BackendServiceStatusListener {

    companion object {

        private const val ARG_ALLOW_BACKUP = "BackupHandlerFragment::Arguments::AllowBackup"
        private const val ARG_ALLOW_RESTORE = "BackupHandlerFragment::Arguments::AllowRestore"
        private const val ARG_BACKEND_ID = "BackupHandlerFragment::Arguments::BackendId"

        const val BACKUP_SERVICE_CALLER_ID = "BackupHandlerFragment"

        private val ROOT_FOLDER: IFile? = null

        @JvmStatic
        fun newInstance(backendId: String?, allowBackup: Boolean, allowRestore: Boolean): BackupHandlerFragment {
            val fragment = BackupHandlerFragment()
            val arguments = Bundle()
            arguments.putBoolean(ARG_ALLOW_BACKUP, allowBackup)
            arguments.putBoolean(ARG_ALLOW_RESTORE, allowRestore)
            arguments.putString(ARG_BACKEND_ID, backendId)
            fragment.setArguments(arguments)
            return fragment
        }
    }

    private var mAllowBackup: Boolean = false
    private var mAllowRestore: Boolean = false
    private var mBackendService: AbstractBackendServiceDelegate? = null
    private var mFileStack: MutableList<IFile>? = null

    private var mAdvancedRecyclerView: AdvancedRecyclerView? = null
    private var mBackupAdapter: BackupFileAdapter? = null

    private var mCoverLayout: View? = null
    private var mPrimaryLayout: View? = null

    private var mToolbar: Toolbar? = null
    private var mCoverToolbar: Toolbar? = null

    private var mAutoBackupSettingDialog: AutoBackupSettingDialog? = null

    private var mLocalBroadcastManager: LocalBroadcastManager? = null

    private var mCountPending: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val arguments: Bundle? = arguments
        if (arguments != null) {
            mAllowBackup = arguments.getBoolean(ARG_ALLOW_BACKUP, true)
            mAllowRestore = arguments.getBoolean(ARG_ALLOW_RESTORE, true)
            val backendId: String? = arguments.getString(ARG_BACKEND_ID, null)
            mBackendService = BackendServiceFactory.getServiceById(backendId, this)
            if (mBackendService != null) {
                mBackendService!!.registerLaunchers(this)
            }
            mFileStack = ArrayList()
            openOnDefaultFolder()
        } else {
            throw IllegalStateException("Arguments bundle is null, please instantiate the fragment using the newInstance() method instead.")
        }
        // initialize the dialog fragment used to schedule auto-backups
        mAutoBackupSettingDialog = AutoBackupSettingDialog()
        // bind to local broadcast manager to get notified of background operations
        val activity: Activity? = activity
        if (activity != null) {
            val intentFilter = IntentFilter()
            intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_STARTED)
            intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_FINISHED)
            intentFilter.addAction(LocalAction.ACTION_BACKUP_SERVICE_FAILED)
            mLocalBroadcastManager = LocalBroadcastManager.getInstance(activity)
            mLocalBroadcastManager!!.registerReceiver(mLocalBroadcastReceiver, intentFilter)
        }
    }

    override fun onResume() {
        super.onResume()
        if (mBackendService != null) {
            if (mBackendService!!.isServiceEnabled(activity)) {
                hideCoverView()
                loadCurrentFolder()
            } else {
                showCoverView()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (mLocalBroadcastManager != null) {
            mLocalBroadcastManager!!.unregisterReceiver(mLocalBroadcastReceiver)
        }
    }

    public override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_secondary_panel_backup_list, container, false) as ViewGroup
        mPrimaryLayout = view.findViewById(R.id.primary_layout)
        mToolbar = view.findViewById(R.id.secondary_toolbar)
        mCoverLayout = view.findViewById(R.id.cover_layout)
        mCoverToolbar = view.findViewById(R.id.cover_toolbar)
        mToolbar!!.setTitle(getTitle())
        val parent: Fragment? = parentFragment
        if (parent is MultiPanelFragment && !parent.isExtendedLayout()) {
            mToolbar!!.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
            mToolbar!!.setNavigationContentDescription(R.string.hint_navigate_up)
            mToolbar!!.setNavigationOnClickListener(object : View.OnClickListener {

                override fun onClick(v: View) {
                    val parent: Fragment? = parentFragment
                    if (parent is NavigableFragment) {
                        parent.navigateBack()
                    }
                }

            })
            mToolbar!!.inflateMenu(R.menu.menu_backup_service_remote)
            mToolbar!!.setOnMenuItemClickListener(this)
            if (mCoverToolbar != null) {
                mCoverToolbar!!.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
                mCoverToolbar!!.setNavigationContentDescription(R.string.hint_navigate_up)
                mCoverToolbar!!.setNavigationOnClickListener(object : View.OnClickListener {

                    override fun onClick(v: View) {
                        val parent: Fragment? = parentFragment
                        if (parent is NavigableFragment) {
                            parent.navigateBack()
                        }
                    }

                })
            }
        }
        mAdvancedRecyclerView = view.findViewById(R.id.advanced_recycler_view)
        val floatingActionButton = view.findViewById<FloatingActionButton>(R.id.floating_action_button)
        mAdvancedRecyclerView!!.setLayoutManager(LinearLayoutManager(activity))
        mBackupAdapter = BackupFileAdapter(this)
        mAdvancedRecyclerView!!.setEmptyText(R.string.message_no_file_found)
        mAdvancedRecyclerView!!.setAdapter(mBackupAdapter)
        mAdvancedRecyclerView!!.setOnRefreshListener(this)
        if (mAllowBackup) {
            floatingActionButton.setOnClickListener(object : View.OnClickListener {

                override fun onClick(v: View) {
                    val inputView = LayoutInflater.from(v.context).inflate(R.layout.dialog_input, null)
                    val inputEditText = inputView.findViewById<EditText>(R.id.dialog_input_edit_text)
                    inputEditText.setHint(R.string.hint_password)
                    inputEditText.setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
                    val dialog = ThemedDialog.buildMaterialDialog(v.context)
                            .setTitle(R.string.title_backup_create)
                            .setMessage(R.string.message_backup_create)
                            .setView(inputView)
                            .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                                override fun onClick(dialog: DialogInterface?, which: Int) {
                                    val activity: Activity? = activity
                                    if (activity != null) {
                                        val input = inputEditText.text
                                        val folder: IFile? = if (mFileStack!!.isEmpty()) ROOT_FOLDER else mFileStack!!.get(mFileStack!!.size - 1)
                                        val intent = Intent(activity, BackupHandlerIntentService::class.java)
                                        intent.putExtra(BackupHandlerIntentService.BACKEND_ID, mBackendService!!.getId())
                                        intent.putExtra(BackupHandlerIntentService.ACTION, BackupHandlerIntentService.ACTION_BACKUP)
                                        intent.putExtra(BackupHandlerIntentService.PARENT_FOLDER, folder)
                                        if (input.length > 0) {
                                            intent.putExtra(BackupHandlerIntentService.PASSWORD, input.toString())
                                        }
                                        intent.putExtra(BackupHandlerIntentService.CALLER_ID, BACKUP_SERVICE_CALLER_ID)
                                        activity.startService(intent)
                                    }
                                }

                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .create()
                    // the three argument input() allowed an empty value, so an empty password is valid here
                    ThemedDialog.showWithInput(dialog, inputEditText, true)
                }

            })
        } else {
            floatingActionButton.visibility = View.GONE
        }
        val coverTextView = view.findViewById<TextView>(R.id.cover_text_view)
        val coverActionButton = view.findViewById<Button>(R.id.cover_action_button)
        if (mBackendService != null) {
            coverTextView.setText(mBackendService!!.getBackupCoverMessage())
            coverActionButton.setText(mBackendService!!.getBackupCoverAction())
            coverActionButton.setOnClickListener(object : View.OnClickListener {

                override fun onClick(v: View) {
                    try {
                        mBackendService!!.setup(activity)
                    } catch (e: BackendException) {
                        e.printStackTrace()
                    }
                }

            })
        }
        return view
    }

    protected fun showCoverView() {
        if (mCoverLayout != null) {
            mPrimaryLayout!!.visibility = View.GONE
            mCoverLayout!!.visibility = View.VISIBLE
        }
    }

    protected fun hideCoverView() {
        if (mCoverLayout != null) {
            // setup menu item visibility
            setMenuItemVisibility(R.id.action_disconnect, mBackendService!!.isDisconnectable())
            setMenuItemVisibility(R.id.action_change_folder, mBackendService!!.isFolderChangeable())
            // setup layout visibility
            mCoverLayout!!.visibility = View.GONE
            mPrimaryLayout!!.visibility = View.VISIBLE
            showLocation()
        }
    }

    private fun showLocation() {
        // a WebDAV check can finish after this fragment is detached
        if (context == null) {
            return
        }
        val context: Context? = (context as Context).applicationContext
        val backendService: AbstractBackendServiceDelegate? = mBackendService
        Thread({
            val location = backendService!!.describeLocation(context)
            mToolbar!!.post { mToolbar!!.setSubtitle(location) }
        }, "backup-location").start()
    }

    protected fun getTitle(): Int {
        return if (mBackendService != null) mBackendService!!.getName() else 0
    }

    @MenuRes
    protected fun onInflateMenu(): Int {
        return R.menu.menu_backup_service_remote
    }

    protected fun setMenuItemVisibility(id: Int, visible: Boolean) {
        val menu: Menu? = mToolbar!!.menu
        if (menu != null) {
            val menuItem: MenuItem? = menu.findItem(id)
            if (menuItem != null) {
                menuItem.setVisible(visible)
            }
        }
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val menuId = item.itemId
        if (menuId == R.id.action_disconnect) {
            try {
                mBackendService!!.teardown(activity)
            } catch (e: BackendException) {
                e.printStackTrace()
            }
        } else if (menuId == R.id.action_change_folder) {
            // the folders on the stack belong to the folder being replaced
            mFileStack!!.clear()
            try {
                mBackendService!!.setup(activity)
            } catch (e: BackendException) {
                e.printStackTrace()
            }
        } else if (menuId == R.id.action_auto_backup) {
            val tag = tag + "::AutoBackupSettingDialog"
            mAutoBackupSettingDialog!!.show(childFragmentManager, tag, mBackendService!!.getId())
        }
        return false
    }

    protected fun isStackEmpty(): Boolean {
        return mFileStack!!.isEmpty()
    }

    fun loadCurrentFolder() {
        loadFolder(if (mFileStack!!.isEmpty()) ROOT_FOLDER else mFileStack!!.get(mFileStack!!.size - 1))
    }

    protected fun loadFolder(folder: IFile?) {
        val activity: Activity? = activity
        if (activity != null) {
            val intent = Intent(activity, BackupHandlerIntentService::class.java)
            intent.putExtra(BackupHandlerIntentService.BACKEND_ID, mBackendService!!.getId())
            intent.putExtra(BackupHandlerIntentService.ACTION, BackupHandlerIntentService.ACTION_LIST)
            intent.putExtra(BackupHandlerIntentService.PARENT_FOLDER, folder)
            intent.putExtra(BackupHandlerIntentService.CALLER_ID, BACKUP_SERVICE_CALLER_ID)
            activity.startService(intent)
        }
    }

    override fun navigateBack() {
        val stackSize = mFileStack!!.size
        if (stackSize > 0) {
            mFileStack!!.removeAt(stackSize - 1)
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
            loadCurrentFolder()
        }
    }

    override fun onFileClick(file: IFile?) {
        if (file!!.isDirectory()) {
            mFileStack!!.add(file)
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
            loadFolder(file)
        } else {
            val activity: Activity? = activity
            if (mAllowRestore && activity != null && !mCountPending) {
                if (file.getName()!!.endsWith(BackupManager.BACKUP_EXTENSION_STANDARD)) {
                    startCount(activity, file, null)
                } else if (file.getName()!!.endsWith(BackupManager.BACKUP_EXTENSION_PROTECTED)) {
                    val inputView = LayoutInflater.from(activity).inflate(R.layout.dialog_input, null)
                    val inputEditText = inputView.findViewById<EditText>(R.id.dialog_input_edit_text)
                    inputEditText.setHint(R.string.hint_password)
                    inputEditText.setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
                    val dialog = ThemedDialog.buildMaterialDialog(activity)
                            .setTitle(R.string.title_backup_restore)
                            .setMessage(R.string.message_backup_restore_protected)
                            .setView(inputView)
                            .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                                override fun onClick(dialog: DialogInterface?, which: Int) {
                                    if (!mCountPending) {
                                        startCount(getActivity(), file, inputEditText.text.toString())
                                    }
                                }

                            })
                            .create()
                    ThemedDialog.showWithInput(dialog, inputEditText, false)
                } else if (file.getName()!!.endsWith(BackupManager.BACKUP_EXTENSION_LEGACY)) {
                    ThemedDialog.buildMaterialDialog(activity)
                            .setTitle(R.string.title_backup_restore)
                            .setMessage(R.string.message_backup_restore_legacy)
                            .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                                override fun onClick(dialog: DialogInterface?, which: Int) {
                                    if (!mCountPending) {
                                        val intent = Intent(getActivity(), BackupHandlerIntentService::class.java)
                                        intent.putExtra(BackupHandlerIntentService.BACKEND_ID, mBackendService!!.getId())
                                        intent.putExtra(BackupHandlerIntentService.ACTION, BackupHandlerIntentService.ACTION_RESTORE)
                                        intent.putExtra(BackupHandlerIntentService.BACKUP_FILE, file)
                                        intent.putExtra(BackupHandlerIntentService.CALLER_ID, BACKUP_SERVICE_CALLER_ID)
                                        (getActivity() as Activity).startService(intent)
                                    }
                                }

                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .show()
                }
            }
        }
    }

    override fun onRefresh() {
        loadCurrentFolder()
    }

    override fun onBackendStatusChange(enabled: Boolean) {
        if (enabled) {
            hideCoverView()
            if (isStackEmpty()) {
                // asked again here: at onCreate the backend may not have been usable yet,
                // and a default resolved then can have come back empty handed
                openOnDefaultFolder()
                loadCurrentFolder()
            }
        } else {
            showCoverView()
        }
    }

    private fun openOnDefaultFolder() {
        if (!mFileStack!!.isEmpty() || mBackendService == null) {
            return
        }
        val defaultFolder: IFile? = BackendServiceFactory.getFile(mBackendService!!.getId(), null)
        if (defaultFolder != null) {
            mFileStack!!.add(defaultFolder)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        if (!mBackendService!!.handlePermissionsResult(activity, requestCode, permissions, grantResults)) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!mBackendService!!.handleActivityResult(activity, requestCode, resultCode, data)) {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    private fun startCount(activity: Activity?, file: IFile, password: String?) {
        val intent = Intent(activity, BackupHandlerIntentService::class.java)
        intent.putExtra(BackupHandlerIntentService.BACKEND_ID, mBackendService!!.getId())
        intent.putExtra(BackupHandlerIntentService.ACTION, BackupHandlerIntentService.ACTION_COUNT)
        intent.putExtra(BackupHandlerIntentService.BACKUP_FILE, file)
        if (password != null) {
            intent.putExtra(BackupHandlerIntentService.PASSWORD, password)
        }
        intent.putExtra(BackupHandlerIntentService.CALLER_ID, BACKUP_SERVICE_CALLER_ID)
        (activity as Activity).startService(intent)
        mCountPending = true
    }

    private fun showRestoreDialog(intent: Intent) {
        val activity: Activity? = activity
        if (activity == null) {
            return
        }
        val file: IFile? = intent.getParcelableExtra(BackupHandlerIntentService.BACKUP_FILE)
        val password: String? = intent.getStringExtra(BackupHandlerIntentService.PASSWORD)
        val backupTransactions = intent.getIntExtra(BackupHandlerIntentService.BACKUP_TRANSACTIONS, 0)
        val backupWallets = intent.getIntExtra(BackupHandlerIntentService.BACKUP_WALLETS, 0)
        val currentTransactions = intent.getIntExtra(BackupHandlerIntentService.CURRENT_TRANSACTIONS, 0)
        val currentWallets = intent.getIntExtra(BackupHandlerIntentService.CURRENT_WALLETS, 0)
        var message = file!!.getName() + "\n\n" + getString(R.string.message_backup_restore_counts,
                resources.getQuantityString(R.plurals.message_backup_restore_transactions, backupTransactions, backupTransactions),
                resources.getQuantityString(R.plurals.message_backup_restore_wallets, backupWallets, backupWallets),
                resources.getQuantityString(R.plurals.message_backup_restore_transactions, currentTransactions, currentTransactions),
                resources.getQuantityString(R.plurals.message_backup_restore_wallets, currentWallets, currentWallets))
        if (backupTransactions == 0 && currentTransactions > 0) {
            message += "\n\n" + getString(R.string.message_backup_restore_no_transactions)
        }
        message += "\n\n" + getString(R.string.message_backup_restore_standard)
        ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.title_backup_restore)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val intent = Intent(getActivity(), BackupHandlerIntentService::class.java)
                        intent.putExtra(BackupHandlerIntentService.BACKEND_ID, mBackendService!!.getId())
                        intent.putExtra(BackupHandlerIntentService.ACTION, BackupHandlerIntentService.ACTION_RESTORE)
                        intent.putExtra(BackupHandlerIntentService.BACKUP_FILE, file)
                        if (password != null) {
                            intent.putExtra(BackupHandlerIntentService.PASSWORD, password)
                        }
                        intent.putExtra(BackupHandlerIntentService.CALLER_ID, BACKUP_SERVICE_CALLER_ID)
                        (getActivity() as Activity).startService(intent)
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    private var mLocalBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            val action = intent!!.action
            val callerId = intent.getStringExtra(BackupHandlerIntentService.CALLER_ID)
            if (BACKUP_SERVICE_CALLER_ID != callerId) {
                // the service has sent a message using the local broadcast manager but it
                // is not directed to this fragment. we can simply ignore it. this is useful
                // to avoid that the dialog appear when the auto backup is fired by the
                // system and the user is browsing the backup section of the application.
                return
            }
            if (TextUtils.equals(action, LocalAction.ACTION_BACKUP_SERVICE_STARTED)) {
                val operation = intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)
                if (operation == BackupHandlerIntentService.ACTION_LIST) {
                    mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
                }
            } else if (TextUtils.equals(action, LocalAction.ACTION_BACKUP_SERVICE_FINISHED)) {
                val operation = intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)
                if (operation == BackupHandlerIntentService.ACTION_LIST) {
                    val files: MutableList<IFile?>? = intent.getParcelableArrayListExtra(BackupHandlerIntentService.FOLDER_CONTENT)
                    mBackupAdapter!!.setFileList(files, mFileStack!!.size > 0)
                    if (mBackupAdapter!!.itemCount == 0) {
                        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.EMPTY)
                    } else {
                        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.READY)
                    }
                } else if (operation == BackupHandlerIntentService.ACTION_BACKUP) {
                    val backup: IFile? = intent.getParcelableExtra(BackupHandlerIntentService.BACKUP_FILE)
                    mBackupAdapter!!.addFileToList(backup)
                    // reveal the list in case the folder was empty before this backup,
                    // otherwise the empty state keeps hiding the newly created file
                    if (mBackupAdapter!!.itemCount > 0) {
                        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.READY)
                    }
                } else if (operation == BackupHandlerIntentService.ACTION_RESTORE) {
                    loadCurrentFolder()
                } else if (operation == BackupHandlerIntentService.ACTION_COUNT) {
                    if (mBackendService != null && TextUtils.equals(mBackendService!!.getId(), intent.getStringExtra(BackupHandlerIntentService.BACKEND_ID))) {
                        mCountPending = false
                        showRestoreDialog(intent)
                    }
                }
            } else if (TextUtils.equals(action, LocalAction.ACTION_BACKUP_SERVICE_FAILED)) {
                val operation = intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)
                if (operation == BackupHandlerIntentService.ACTION_RESTORE) {
                    if (intent.hasExtra(BackupHandlerIntentService.BEFORE_RESTORE_COPY)) {
                        loadCurrentFolder()
                    }
                } else if (operation == BackupHandlerIntentService.ACTION_COUNT) {
                    if (mBackendService != null && TextUtils.equals(mBackendService!!.getId(), intent.getStringExtra(BackupHandlerIntentService.BACKEND_ID))) {
                        mCountPending = false
                    }
                } else if (operation == BackupHandlerIntentService.ACTION_LIST) {
                    val exception = intent.getSerializableExtra(BackupHandlerIntentService.EXCEPTION) as Exception?
                    if (exception is BackendException && exception.isRecoverable()) {
                        mBackupAdapter!!.setFileList(null, false)
                        mAdvancedRecyclerView!!.setErrorText(if (exception is ClientCertificateMissingException)
                                R.string.message_webdav_certificate_missing
                                else R.string.message_error_backend_recoverable)
                        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.ERROR)
                    } else {
                        try {
                            mBackendService!!.teardown(activity)
                        } catch (e: BackendException) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        }

    }
}
