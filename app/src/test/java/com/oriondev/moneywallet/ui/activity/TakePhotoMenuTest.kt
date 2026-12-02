package com.oriondev.moneywallet.ui.activity

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.MediaStore
import androidx.appcompat.widget.Toolbar
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class TakePhotoMenuTest {

    @Before
    fun setUp() {
        forgetFileProviderRoots()
        TestDatabases.useFreshDatabase(context())
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Cash")
        values.put(Contract.Wallet.ICON, "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}")
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        context().contentResolver.insert(DataContentProvider.CONTENT_WALLETS, values)
    }

    @Test
    fun theTransactionEditorOffersTakePhotoWhenACameraAppIsInstalled() {
        installCameraApp()
        assertTakePhotoStartsTheCamera(NewEditTransactionActivity::class.java)
    }

    @Test
    fun theTransferEditorOffersTakePhotoWhenACameraAppIsInstalled() {
        installCameraApp()
        assertTakePhotoStartsTheCamera(NewEditTransferActivity::class.java)
    }

    @Test
    fun theTransactionEditorHidesTakePhotoWhenNoCameraAppIsInstalled() {
        assertTakePhotoHidden(NewEditTransactionActivity::class.java)
    }

    @Test
    fun theTransferEditorHidesTakePhotoWhenNoCameraAppIsInstalled() {
        assertTakePhotoHidden(NewEditTransferActivity::class.java)
    }

    @Test
    fun chooseFileInTheTransactionEditorStillOpensTheFileChooser() {
        installCameraApp()
        assertChooseFileOpensTheFileChooser(NewEditTransactionActivity::class.java)
    }

    @Test
    fun chooseFileInTheTransferEditorStillOpensTheFileChooser() {
        installCameraApp()
        assertChooseFileOpensTheFileChooser(NewEditTransferActivity::class.java)
    }

    private fun forgetFileProviderRoots() {
        (FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as HashMap<*, *>).clear()
    }

    private fun assertTakePhotoStartsTheCamera(editor: Class<out NewEditItemActivity>) {
        ActivityScenario.launch<NewEditItemActivity>(newIntent(editor)).use { scenario ->
            scenario.onActivity { activity ->
                val menu = activity.findViewById<Toolbar>(R.id.primary_toolbar).menu
                assertTrue(menu.findItem(R.id.action_attach).isVisible)
                assertTrue(menu.findItem(R.id.action_take_photo).isVisible)
                assertTrue(menu.findItem(R.id.action_attach_file).isVisible)
                menu.performIdentifierAction(R.id.action_take_photo, 0)
                val request = shadowOf(activity).nextStartedActivityForResult
                assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, request.intent.action)
            }
        }
    }

    private fun assertTakePhotoHidden(editor: Class<out NewEditItemActivity>) {
        ActivityScenario.launch<NewEditItemActivity>(newIntent(editor)).use { scenario ->
            scenario.onActivity { activity ->
                val menu = activity.findViewById<Toolbar>(R.id.primary_toolbar).menu
                assertTrue(menu.findItem(R.id.action_attach).isVisible)
                assertFalse(menu.findItem(R.id.action_take_photo).isVisible)
                assertTrue(menu.findItem(R.id.action_attach_file).isVisible)
            }
        }
    }

    private fun assertChooseFileOpensTheFileChooser(editor: Class<out NewEditItemActivity>) {
        ActivityScenario.launch<NewEditItemActivity>(newIntent(editor)).use { scenario ->
            scenario.onActivity { activity ->
                val menu = activity.findViewById<Toolbar>(R.id.primary_toolbar).menu
                assertTrue(menu.findItem(R.id.action_attach).isVisible)
                assertTrue(menu.findItem(R.id.action_take_photo).isVisible)
                assertTrue(menu.findItem(R.id.action_attach_file).isVisible)
                menu.performIdentifierAction(R.id.action_attach_file, 0)
                val request = shadowOf(activity).nextStartedActivityForResult
                assertEquals(Intent.ACTION_GET_CONTENT, request.intent.action)
                assertEquals("*/*", request.intent.type)
                assertTrue(request.intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
            }
        }
    }

    private fun installCameraApp() {
        val camera = ComponentName("com.example.camera", "com.example.camera.CaptureActivity")
        val filter = IntentFilter(MediaStore.ACTION_IMAGE_CAPTURE)
        filter.addCategory(Intent.CATEGORY_DEFAULT)
        val packageManager = shadowOf(context().packageManager)
        packageManager.addActivityIfNotPresent(camera)
        packageManager.addIntentFilterForActivity(camera, filter)
    }

    private fun context(): Context {
        return ApplicationProvider.getApplicationContext()
    }

    private fun newIntent(editor: Class<out NewEditItemActivity>): Intent {
        val intent = Intent(context(), editor)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }
}
