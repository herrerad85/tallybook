package com.oriondev.moneywallet.ui.fragment.secondary

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.provider.DocumentsContract
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.api.BackendException
import com.oriondev.moneywallet.api.BackendServiceFactory
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.SAFFile
import com.oriondev.moneywallet.service.AutoBackupJobService
import com.oriondev.moneywallet.service.BackupHandlerIntentService
import com.oriondev.moneywallet.storage.preference.BackendManager
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.fragment.dialog.AutoBackupSettingDialog

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.robolectric.shadows.ShadowDialog

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * Every test drives the backup screen inside a resumed activity, which is where a backend used
 * to register its launcher and where AndroidX refuses a registration.
 */
@RunWith(RobolectricTestRunner::class)
class BackupHandlerFragmentTest {

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext<Context>())
        SlowFolderProvider.entered = CountDownLatch(1)
        SlowFolderProvider.release = CountDownLatch(1)
        Robolectric.setupContentProvider(SlowFolderProvider::class.java, SLOW_FOLDER.authority)
        SecondSlowFolderProvider.entered = CountDownLatch(1)
        SecondSlowFolderProvider.release = CountDownLatch(1)
        Robolectric.setupContentProvider(SecondSlowFolderProvider::class.java, SECOND_SLOW_FOLDER.authority)
    }

    @Test
    @Config(sdk = [32])
    fun theExternalMemoryCoverButtonAsksForStoragePermission() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                clickTheCoverButton(activity, BackendServiceFactory.SERVICE_ID_EXTERNAL_MEMORY)
                val request = shadowOf(activity).lastRequestedPermission
                assertNotNull(request)
                assertEquals(Manifest.permission.WRITE_EXTERNAL_STORAGE, request.requestedPermissions[0])
            }
        }
    }

    @Test
    @Config(sdk = [33, 36])
    fun theExternalMemoryScreenOpensFromAndroid13WithoutTheStoragePermission() {
        assertCoverVisibility(BackendServiceFactory.SERVICE_ID_EXTERNAL_MEMORY, View.GONE, View.VISIBLE)
    }

    @Test
    @Config(sdk = [32])
    fun theExternalMemoryScreenStaysCoveredWithoutTheStoragePermissionBelowAndroid13() {
        assertCoverVisibility(BackendServiceFactory.SERVICE_ID_EXTERNAL_MEMORY, View.VISIBLE, View.GONE)
    }

    @Test
    fun theLocalFolderCoverButtonOpensTheFolderPicker() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                clickTheCoverButton(activity, BackendServiceFactory.SERVICE_ID_SAF)
                val picker = shadowOf(activity).nextStartedActivity
                assertNotNull(picker)
                assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, picker.action)
            }
        }
    }

    @Test
    fun changingTheLocalFolderSwitchesToTheNewOneAndReleasesTheOld() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        pickFromChangeFolder(NEW_FOLDER)
        joinFolderChange()
        assertEquals(NEW_FOLDER.toString(), storedLocalFolder(context))
        assertEquals(Collections.singletonList(NEW_FOLDER), persistedUris(context))
    }

    @Test
    fun changingTheLocalFolderMovesAutoBackupToTheNewOne() {
        Robolectric.setupContentProvider(NamedFolderProvider::class.java, NEW_FOLDER.authority)
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        pickFromChangeFolder(NEW_FOLDER)
        joinFolderChange()
        val folder = SAFFile.decode(BackendManager.getAutoBackupFolder(BackendServiceFactory.SERVICE_ID_SAF))
        assertNotNull(folder)
        assertEquals(DocumentsContract.buildDocumentUriUsingTree(NEW_FOLDER,
                DocumentsContract.getTreeDocumentId(NEW_FOLDER)).toString(), folder!!.getUri().toString())
        assertTrue(BackendManager.isAutoBackupEnabled(BackendServiceFactory.SERVICE_ID_SAF))
        assertEquals(Collections.singletonList(NEW_FOLDER), persistedUris(context))
    }

    @Test
    fun aNewFolderWithNoReadableNameTurnsAutoBackupOffAsAFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        // no provider answers for the new folder, so its name comes back null
        pickFromChangeFolder(NEW_FOLDER)
        joinFolderChange()
        assertFalse(BackendManager.isAutoBackupEnabled(BackendServiceFactory.SERVICE_ID_SAF))
        assertTrue(BackendManager.isAutoBackupDisabledByFailure(BackendServiceFactory.SERVICE_ID_SAF))
        assertNull(BackendManager.getAutoBackupFolder(BackendServiceFactory.SERVICE_ID_SAF))
        assertEquals(Collections.singletonList(NEW_FOLDER), persistedUris(context))
    }

    @Test
    fun theOldFolderKeepsItsPermissionUntilAutoBackupHasMoved() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            pickFromChangeFolder(SLOW_FOLDER)
            assertTrue(SlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            assertTrue(persistedUris(context).contains(OLD_FOLDER))
        } finally {
            SlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        assertEquals(Collections.singletonList(SLOW_FOLDER), persistedUris(context))
    }

    @Test
    fun aSecondChangeDuringASlowFirstOneEndsOnTheSecondFolder() {
        Robolectric.setupContentProvider(NamedFolderProvider::class.java, NEW_FOLDER.authority)
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            pickFromChangeFolder(SLOW_FOLDER)
            assertTrue(SlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            pickFromChangeFolder(NEW_FOLDER)
        } finally {
            SlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        val folder = SAFFile.decode(BackendManager.getAutoBackupFolder(BackendServiceFactory.SERVICE_ID_SAF))
        assertNotNull(folder)
        assertEquals(DocumentsContract.buildDocumentUriUsingTree(NEW_FOLDER,
                DocumentsContract.getTreeDocumentId(NEW_FOLDER)).toString(), folder!!.getUri().toString())
        assertEquals(Collections.singletonList(NEW_FOLDER), persistedUris(context))
    }

    @Test
    fun changingBackDuringASlowChangeKeepsThePermissionOnTheFolderInUse() {
        Robolectric.setupContentProvider(NamedFolderProvider::class.java, OLD_FOLDER.authority)
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            pickFromChangeFolder(SLOW_FOLDER)
            assertTrue(SlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            pickFromChangeFolder(OLD_FOLDER)
        } finally {
            SlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        assertEquals(OLD_FOLDER.toString(), storedLocalFolder(context))
        assertEquals(Collections.singletonList(OLD_FOLDER), persistedUris(context))
        val folder = SAFFile.decode(BackendManager.getAutoBackupFolder(BackendServiceFactory.SERVICE_ID_SAF))
        assertNotNull(folder)
        assertEquals("Backups", folder!!.getName())
    }

    @Test
    fun aDisconnectDuringTheSecondOfTwoChangesReleasesEveryFolder() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            pickFromChangeFolder(SLOW_FOLDER)
            assertTrue(SlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            pickFromChangeFolder(SECOND_SLOW_FOLDER)
            SlowFolderProvider.release.countDown()
            assertTrue(SecondSlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            // what the teardown dialog does
            context.contentResolver.releasePersistableUriPermission(SECOND_SLOW_FOLDER, READ_WRITE)
            context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE).edit().clear().commit()
        } finally {
            SlowFolderProvider.release.countDown()
            SecondSlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        assertEquals(Collections.emptyList<Any>(), persistedUris(context))
    }

    @Test
    fun aFolderPickedAfterADisconnectDuringAChangeIsTheOnlyOneHeld() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            pickFromChangeFolder(SLOW_FOLDER)
            assertTrue(SlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            // what the teardown dialog does, then a pick from the cover button
            context.contentResolver.releasePersistableUriPermission(SLOW_FOLDER, READ_WRITE)
            context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE).edit().clear().commit()
            useLocalFolder(context, NEW_FOLDER)
        } finally {
            SlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        assertEquals(Collections.singletonList(NEW_FOLDER), persistedUris(context))
    }

    @Test
    fun aDisconnectDuringASlowChangeReleasesTheOldFolder() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            pickFromChangeFolder(SLOW_FOLDER)
            assertTrue(SlowFolderProvider.entered.await(5, TimeUnit.SECONDS))
            // what the teardown dialog does
            context.contentResolver.releasePersistableUriPermission(SLOW_FOLDER, READ_WRITE)
            context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE).edit().clear().commit()
        } finally {
            SlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        assertEquals(Collections.emptyList<Any>(), persistedUris(context))
    }

    @Test
    fun aChangeAfterOneCutShortReleasesTheFolderAutoBackupWasLeftIn() {
        Robolectric.setupContentProvider(NamedFolderProvider::class.java, NEW_FOLDER.authority)
        val context = ApplicationProvider.getApplicationContext<Context>()
        // what a process death leaves between storing the picked folder and moving auto backup
        context.contentResolver.takePersistableUriPermission(OLD_FOLDER, READ_WRITE)
        useLocalFolder(context, NEW_FOLDER)
        useAutoBackupFolderInsideOld()
        pickFromChangeFolder(THIRD_FOLDER)
        joinFolderChange()
        assertEquals(Collections.singletonList(THIRD_FOLDER), persistedUris(context))
    }

    @Test
    fun pickingTheSameLocalFolderAgainKeepsItsPermission() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        pickFromChangeFolder(OLD_FOLDER)
        joinFolderChange()
        assertEquals(Collections.singletonList(OLD_FOLDER), persistedUris(context))
    }

    @Test
    fun aDisconnectConfirmedAfterAPickReleasesThePickedFolder() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        try {
            ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val fragment = showBackupHandler(activity, BackendServiceFactory.SERVICE_ID_SAF) as BackupHandlerFragment
                    fragment.onMenuItemClick(RoboMenuItem(R.id.action_change_folder))
                    val picker = shadowOf(activity).nextStartedActivity
                    // a listing of the old folder fails while the picker is open
                    val failure = Intent(LocalAction.ACTION_BACKUP_SERVICE_FAILED)
                            .putExtra(BackupHandlerIntentService.CALLER_ID, BackupHandlerFragment.BACKUP_SERVICE_CALLER_ID)
                            .putExtra(BackupHandlerIntentService.ACTION, BackupHandlerIntentService.ACTION_LIST)
                            .putExtra(BackupHandlerIntentService.EXCEPTION, BackendException("listing", false))
                    LocalBroadcastManager.getInstance(activity).sendBroadcastSync(failure)
                    val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
                    assertNotNull(dialog)
                    shadowOf(activity).receiveResult(picker, Activity.RESULT_OK, Intent().setData(SLOW_FOLDER))
                    dialog!!.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                }
            }
        } finally {
            SlowFolderProvider.release.countDown()
        }
        joinFolderChange()
        assertNull(storedLocalFolder(context))
        assertEquals(Collections.emptyList<Any>(), persistedUris(context))
    }

    @Test
    fun theAutoBackupDialogShowsAFolderInAReplacedTreeAsUnavailable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // what a disconnect and then a pick from the cover button leave behind
        useLocalFolder(context, NEW_FOLDER)
        useAutoBackupFolderInsideOld()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog = showAutoBackupSettings(activity)
                val folder = dialog!!.findViewById<TextView>(R.id.auto_backup_folder_text_view)
                assertEquals(activity.getString(R.string.hint_auto_backup_folder_unavailable), folder!!.text.toString())
            }
        }
    }

    @Test
    fun anOpenAutoBackupDialogRefusesAFolderLeftByADisconnect() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        // the failed listing that raises the disconnect prompt turns auto backup off first
        BackendManager.setAutoBackupEnabled(BackendServiceFactory.SERVICE_ID_SAF, false)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog = showAutoBackupSettings(activity)
                // what the teardown dialog does
                context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE).edit().clear().commit()
                val enabled = dialog!!.findViewById<SwitchCompat>(R.id.auto_backup_enable_switch)
                enabled!!.isChecked = true
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
                assertTrue(dialog.isShowing)
                val folder = dialog.findViewById<TextView>(R.id.auto_backup_folder_text_view)
                assertEquals(activity.getString(R.string.hint_auto_backup_folder_unavailable), folder!!.text.toString())
            }
        }
        assertFalse(BackendManager.isAutoBackupEnabled(BackendServiceFactory.SERVICE_ID_SAF))
    }

    @Test
    fun theAutoBackupDialogShowsAFolderInTheConnectedTreeByName() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog = showAutoBackupSettings(activity)
                val folder = dialog!!.findViewById<TextView>(R.id.auto_backup_folder_text_view)
                assertEquals("Backups", folder!!.text.toString())
                dialog.dismiss()
            }
        }
        // the same tree id under another provider is another tree
        useLocalFolder(context, Uri.parse("content://com.example.other/tree/primary%3AOld"))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog = showAutoBackupSettings(activity)
                val folder = dialog!!.findViewById<TextView>(R.id.auto_backup_folder_text_view)
                assertEquals(activity.getString(R.string.hint_auto_backup_folder_unavailable), folder!!.text.toString())
            }
        }
    }

    @Test
    fun aRestoredAutoBackupDialogShowsAFolderLeftByADisconnectAsUnavailable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        useAutoBackupFolderInsideOld()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                showAutoBackupSettings(activity)
                context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE).edit().clear().commit()
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                val settings = activity.supportFragmentManager
                        .findFragmentByTag("AutoBackupSettingDialog") as AutoBackupSettingDialog
                val folder = settings.dialog!!.findViewById<TextView>(R.id.auto_backup_folder_text_view)
                assertEquals(activity.getString(R.string.hint_auto_backup_folder_unavailable), folder.text.toString())
            }
        }
    }

    @Test
    fun theSweepReportsAFolderInAReplacedTreeAsUnavailable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, NEW_FOLDER)
        useAutoBackupFolderInsideOld()
        // due now, whether or not the data changed
        BackendManager.setAutoBackupLastTime(BackendServiceFactory.SERVICE_ID_SAF, 0)
        BackendManager.setAutoBackupWhenDataIsChangedOnly(BackendServiceFactory.SERVICE_ID_SAF, false)
        AutoBackupJobService.runSweep(context)
        val texts: MutableList<String> = ArrayList()
        for (notification in shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications) {
            texts.add(java.lang.String.valueOf(notification.extras.getCharSequence(Notification.EXTRA_TEXT)))
        }
        assertEquals(Collections.singletonList(context.getString(R.string.notification_content_backup_error_location)), texts)
    }

    @Test
    fun cancellingChangeFolderKeepsTheFolderInUse() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        useLocalFolder(context, OLD_FOLDER)
        val primary = pickFromChangeFolder(null)
        assertEquals(OLD_FOLDER.toString(), storedLocalFolder(context))
        assertEquals(View.VISIBLE.toLong(), primary!!.visibility.toLong())
    }

    @Test
    fun aWebDavCheckFinishingAfterTheScreenIsGoneDoesNotCrash() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showBackupHandler(activity, BackendServiceFactory.SERVICE_ID_WEBDAV) as BackupHandlerFragment
                activity.supportFragmentManager.beginTransaction().remove(fragment).commitNow()
                // what WebDAVBackendService.verifyAndStore reaches when the check succeeds
                fragment.onBackendStatusChange(true)
            }
        }
    }

    companion object {

        private val OLD_FOLDER = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AOld")
        private val NEW_FOLDER = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ANew")
        private val THIRD_FOLDER = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AThird")
        private val SLOW_FOLDER = Uri.parse("content://com.example.slow/tree/Slow")
        private val SECOND_SLOW_FOLDER = Uri.parse("content://com.example.slow2/tree/Slow2")
        private const val READ_WRITE =Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }

    private fun useAutoBackupFolderInsideOld() {
        val folder = "{\"uri\":\"content://com.android.externalstorage.documents/tree/primary%3AOld/document/primary%3AOld%2FBackups\"," +
                "\"name\":\"Backups\",\"size\":0,\"isDir\":true}"
        BackendManager.setAutoBackupFolder(BackendServiceFactory.SERVICE_ID_SAF, folder)
        BackendManager.setAutoBackupEnabled(BackendServiceFactory.SERVICE_ID_SAF, true)
    }

    /**
     * The folder change finishes on its own thread, after the picker result has returned.
     */
    private fun joinFolderChange() {
        for (thread in Thread.getAllStackTraces().keys) {
            if ("saf-auto-backup-folder" == thread.name) {
                try {
                    thread.join(5000)
                } catch (e: InterruptedException) {
                    throw AssertionError(e)
                }
                assertFalse("the folder change is still running", thread.isAlive)
            }
        }
    }

    /**
     * Answers the document queries a `DocumentFile` makes, naming every document "New".
     */
    open class NamedFolderProvider : ContentProvider() {

        override fun onCreate(): Boolean {
            return true
        }

        open override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
            val cursor = MatrixCursor(projection!!)
            val row = arrayOfNulls<Any>(projection.size)
            for (i in 0 until projection.size) {
                when (projection[i]) {
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME ->
                        row[i] = "New"
                    DocumentsContract.Document.COLUMN_MIME_TYPE ->
                        row[i] = DocumentsContract.Document.MIME_TYPE_DIR
                    else ->
                        row[i] = 0
                }
            }
            cursor.addRow(row)
            return cursor
        }

        override fun getType(uri: Uri): String? {
            return null
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri? {
            return null
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int {
            return 0
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int {
            return 0
        }
    }

    /**
     * Holds the folder change thread inside its first query until [release] opens, the
     * way a slow cloud provider would. Other threads are answered at once.
     */
    class SlowFolderProvider : NamedFolderProvider() {

        companion object {

            lateinit var entered: CountDownLatch
            lateinit var release: CountDownLatch
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
            if ("saf-auto-backup-folder" == Thread.currentThread().name) {
                entered.countDown()
                try {
                    release.await(5, TimeUnit.SECONDS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            return super.query(uri, projection, selection, selectionArgs, sortOrder)
        }
    }

    /**
     * The same as [SlowFolderProvider], with latches of its own for a second folder.
     */
    class SecondSlowFolderProvider : NamedFolderProvider() {

        companion object {

            lateinit var entered: CountDownLatch
            lateinit var release: CountDownLatch
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
            if ("saf-auto-backup-folder" == Thread.currentThread().name) {
                entered.countDown()
                try {
                    release.await(5, TimeUnit.SECONDS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            return super.query(uri, projection, selection, selectionArgs, sortOrder)
        }
    }

    private fun useLocalFolder(context: Context, folder: Uri) {
        context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE)
                .edit().putString("uri", folder.toString()).commit()
        context.contentResolver.takePersistableUriPermission(folder, READ_WRITE)
    }

    private fun storedLocalFolder(context: Context): String? {
        return context.getSharedPreferences("storage_access_framework", Context.MODE_PRIVATE)
                .getString("uri", null)
    }

    private fun persistedUris(context: Context): List<Uri> {
        val uris: MutableList<Uri> = ArrayList()
        for (permission in context.contentResolver.persistedUriPermissions) {
            uris.add(permission.uri)
        }
        return uris
    }

    /**
     * Opens the Local folder screen on a folder already in use, taps Change folder and answers
     * the picker with the given folder, or cancels it when that is null. Returns the list layout.
     */
    private fun pickFromChangeFolder(picked: Uri?): View? {
        val primary = arrayOfNulls<View>(1)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showBackupHandler(activity, BackendServiceFactory.SERVICE_ID_SAF) as BackupHandlerFragment
                fragment.onMenuItemClick(RoboMenuItem(R.id.action_change_folder))
                val picker = shadowOf(activity).nextStartedActivity
                assertNotNull(picker)
                assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, picker.action)
                val result = if (picked != null) Intent().setData(picked) else null
                shadowOf(activity).receiveResult(picker, if (picked != null) Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
                primary[0] = fragment.requireView().findViewById(R.id.primary_layout)
            }
        }
        return primary[0]
    }

    private fun showAutoBackupSettings(activity: FragmentActivity): AlertDialog? {
        val settings = AutoBackupSettingDialog()
        settings.show(activity.supportFragmentManager, "AutoBackupSettingDialog", BackendServiceFactory.SERVICE_ID_SAF)
        activity.supportFragmentManager.executePendingTransactions()
        shadowOf(Looper.getMainLooper()).idle()
        return settings.dialog as AlertDialog?
    }

    private fun clickTheCoverButton(activity: FragmentActivity, backendId: String) {
        val fragment = showBackupHandler(activity, backendId)
        val coverActionButton = fragment.requireView().findViewById<View>(R.id.cover_action_button)
        assertNotNull(coverActionButton)
        coverActionButton.performClick()
    }

    private fun showBackupHandler(activity: FragmentActivity, backendId: String): Fragment {
        val fragment: Fragment = BackupHandlerFragment.newInstance(backendId, true, true)
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment, "BackupHandlerFragmentTest")
                .commitNow()
        return fragment
    }

    private fun assertCoverVisibility(backendId: String, expectedCover: Int, expectedPrimary: Int) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showBackupHandler(activity, backendId)
                val cover = fragment.requireView().findViewById<View>(R.id.cover_layout)
                val primary = fragment.requireView().findViewById<View>(R.id.primary_layout)
                assertEquals(expectedCover.toLong(), cover.visibility.toLong())
                assertEquals(expectedPrimary.toLong(), primary.visibility.toLong())
            }
        }
    }
}
