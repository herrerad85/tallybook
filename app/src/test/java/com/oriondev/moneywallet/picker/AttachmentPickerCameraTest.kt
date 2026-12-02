package com.oriondev.moneywallet.picker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.provider.MediaStore
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.Attachment
import com.oriondev.moneywallet.service.AttachmentHandlerIntentService

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivity
import org.robolectric.shadows.ShadowLog

import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class AttachmentPickerCameraTest {

    companion object {

        private const val TAG = "AttachmentPickerCameraTest::Picker"
        private val PHOTO_NAME = Regex("receipt_[0-9]{8}_[0-9]{6}\\.jpg")
    }

    @Before
    fun setUp() {
        forgetFileProviderRoots()
    }

    @Test
    fun takePhotoAsksTheCameraAppToWriteIntoACacheFileItMayReadAndWrite() {
        withPicker { activity, picker ->
            picker.takePhoto()
            val intent = shadowOf(activity).nextStartedActivityForResult.intent
            assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, intent.action)
            val uri = outputOf(intent)
            assertEquals("content", uri.scheme)
            assertEquals(activity.packageName + ".storage.file", uri.authority)
            val file = File(File(activity.cacheDir, "camera"), uri.lastPathSegment!!)
            assertTrue(file.exists())
            assertEquals(uri, FileProvider.getUriForFile(activity, activity.packageName + ".storage.file", file))
            assertTrue(file.name, PHOTO_NAME.matches(file.name))
            assertEquals(1, intent.clipData!!.itemCount)
            assertEquals(uri, intent.clipData!!.getItemAt(0).uri)
            assertTrue("no write grant", intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
            assertTrue("no read grant", intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        }
    }

    @Test
    @Config(qualifiers = "fa-rIR")
    fun aPhotoTakenUnderPersianStillGetsLatinDigitsInItsName() {
        assertEquals("fa", Locale.getDefault().language)
        withPicker { activity, picker ->
            picker.takePhoto()
            val file = photoFileOf(activity, shadowOf(activity).nextStartedActivityForResult.intent)
            assertTrue(file.name, PHOTO_NAME.matches(file.name))
        }
    }

    @Test
    fun aPhotoTheCameraWroteBecomesOnePendingAttachmentCopiedLikeAPickedFile() {
        withPicker { activity, picker ->
            picker.takePhoto()
            val request = shadowOf(activity).nextStartedActivityForResult
            val uri = outputOf(request.intent)
            val file = photoFileOf(activity, request.intent)
            file.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7))
            shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, Intent())
            val attachments = picker.getCurrentAttachments()
            assertEquals(1, attachments.size)
            assertEquals(file.name, attachments[0].getName())
            assertEquals(7L, attachments[0].getSize())
            assertEquals(Attachment.Status.PENDING, attachments[0].getStatus())
            val service = shadowOf(activity.application).nextStartedService
            assertEquals(AttachmentHandlerIntentService::class.java.name, service.component!!.className)
            assertEquals(AttachmentHandlerIntentService.ACTION_CREATE, service.getIntExtra(AttachmentHandlerIntentService.ACTION, 0))
            assertEquals(uri, service.data)
            assertEquals(attachments[0], service.getParcelableExtra<Attachment>(AttachmentHandlerIntentService.ATTACHMENT))
            assertNull(shadowOf(activity.application).nextStartedService)
        }
    }

    @Test
    fun aCameraThatReturnsNoResultIntentStillAddsThePhoto() {
        withPicker { activity, picker ->
            picker.takePhoto()
            val request = shadowOf(activity).nextStartedActivityForResult
            photoFileOf(activity, request.intent).writeBytes(byteArrayOf(1, 2, 3))
            shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, null)
            assertEquals(1, picker.getCurrentAttachments().size)
        }
    }

    @Test
    fun aCancelledCaptureAddsNothingAndDeletesThePhotoFile() {
        withPicker { activity, picker ->
            picker.takePhoto()
            val request = shadowOf(activity).nextStartedActivityForResult
            val file = photoFileOf(activity, request.intent)
            file.writeBytes(byteArrayOf(1, 2, 3))
            shadowOf(activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null)
            assertEquals(0, picker.getCurrentAttachments().size)
            assertFalse(file.exists())
            assertNull(shadowOf(activity.application).nextStartedService)
        }
    }

    @Test
    fun aCaptureThatLeftTheFileEmptyAddsNothingAndDeletesThePhotoFile() {
        withPicker { activity, picker ->
            picker.takePhoto()
            val request = shadowOf(activity).nextStartedActivityForResult
            val file = photoFileOf(activity, request.intent)
            assertEquals(0L, file.length())
            shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, null)
            assertEquals(0, picker.getCurrentAttachments().size)
            assertFalse(file.exists())
            assertNull(shadowOf(activity.application).nextStartedService)
        }
    }

    @Test
    fun aPhotoDeliveredAfterTheEditorWasRecreatedIsStillAdded() {
        assertPhotoAddedAfterRecreate(false)
    }

    @Test
    fun aPhotoDeliveredAfterTheEditorWasRestoredFromAParcelIsStillAdded() {
        assertPhotoAddedAfterRecreate(true)
    }

    @Test
    fun thePhotoFileIsKeptUntilTheCopyFinishesAndThenDeleted() {
        assertPhotoFileDeletedWhen(LocalAction.ACTION_ATTACHMENT_OP_FINISHED)
    }

    @Test
    fun thePhotoFileIsKeptUntilTheCopyFailsAndThenDeleted() {
        assertPhotoFileDeletedWhen(LocalAction.ACTION_ATTACHMENT_OP_FAILED)
    }

    @Test
    fun thePhotoFileOfACopyStillRunningWhenTheEditorWasRestoredIsDeletedWhenItFinishes() {
        val first = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val picker = createPicker(first.get())
        picker.takePhoto()
        val request = shadowOf(first.get()).nextStartedActivityForResult
        val file = photoFileOf(first.get(), request.intent)
        file.writeBytes(byteArrayOf(1, 2, 3))
        shadowOf(first.get()).receiveResult(request.intent, Activity.RESULT_OK, null)
        val held = picker.getCurrentAttachments()[0]
        val second = recreate(first, true)
        try {
            assertTrue(file.exists())
            send(second.get(), LocalAction.ACTION_ATTACHMENT_OP_FINISHED, copyOf(held, 41L))
            assertFalse(file.exists())
        } finally {
            second.close()
        }
    }

    @Test
    fun aCameraFolderThatCannotBeCreatedLogsAWarningAndStartsNoCamera() {
        withPicker { activity, picker ->
            val folder = File(activity.cacheDir, "camera")
            assertFalse(folder.exists())
            assertTrue(folder.createNewFile())
            picker.takePhoto()
            assertNull(shadowOf(activity).nextStartedActivityForResult)
            assertNull(shadowOf(activity).nextStartedActivity)
            assertEquals(0, picker.getCurrentAttachments().size)
            assertNull(shadowOf(activity.application).nextStartedService)
            val logs = ShadowLog.getLogsForTag("AttachmentPicker")
            assertEquals(1, logs.size)
            assertEquals(Log.WARN, logs[0].type)
            assertTrue(logs[0].throwable.toString(), logs[0].throwable is IOException)
            assertTrue(logs[0].throwable.stackTrace.any { it.className == File::class.java.name && it.methodName == "createNewFile" })
            assertTrue(folder.isFile)
        }
    }

    @Test
    fun takingAPhotoDeletesPhotosLeftMoreThanADayAgoAndKeepsYoungerOnes() {
        withPicker { activity, picker ->
            val folder = File(activity.cacheDir, "camera")
            assertTrue(folder.mkdirs())
            val now = System.currentTimeMillis()
            val old = File(folder, "receipt_20261101_120000.jpg")
            assertTrue(old.createNewFile())
            assertTrue(old.setLastModified(now - TimeUnit.DAYS.toMillis(2)))
            val young = File(folder, "receipt_20261201_120000.jpg")
            assertTrue(young.createNewFile())
            assertTrue(young.setLastModified(now - TimeUnit.HOURS.toMillis(20)))
            picker.takePhoto()
            val file = photoFileOf(activity, shadowOf(activity).nextStartedActivityForResult.intent)
            assertFalse(old.exists())
            assertTrue(young.exists())
            assertTrue(file.exists())
        }
    }

    private fun forgetFileProviderRoots() {
        (FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as HashMap<*, *>).clear()
    }

    private fun assertPhotoAddedAfterRecreate(throughParcel: Boolean) {
        val first = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val picker = createPicker(first.get())
        picker.takePhoto()
        val request = shadowOf(first.get()).nextStartedActivityForResult
        val file = photoFileOf(first.get(), request.intent)
        file.writeBytes(byteArrayOf(1, 2, 3, 4))
        val second = recreate(first, throughParcel)
        try {
            second.get().activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK, null)
            shadowOf(Looper.getMainLooper()).idle()
            val restored = second.get().supportFragmentManager.findFragmentByTag(TAG) as AttachmentPicker
            val attachments = restored.getCurrentAttachments()
            assertEquals(1, attachments.size)
            assertEquals(file.name, attachments[0].getName())
            assertEquals(4L, attachments[0].getSize())
            assertTrue(file.exists())
        } finally {
            second.close()
        }
    }

    private fun assertPhotoFileDeletedWhen(action: String) {
        withPicker { activity, picker ->
            picker.takePhoto()
            val request = shadowOf(activity).nextStartedActivityForResult
            val file = photoFileOf(activity, request.intent)
            file.writeBytes(byteArrayOf(1, 2, 3))
            shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, null)
            val held = picker.getCurrentAttachments()[0]
            assertTrue(file.exists())
            send(activity, LocalAction.ACTION_ATTACHMENT_OP_STARTED, copyOf(held, 0L))
            assertTrue(file.exists())
            send(activity, action, copyOf(held, 41L))
            assertFalse(file.exists())
        }
    }

    private fun withPicker(body: (AppCompatActivity, AttachmentPicker) -> Unit) {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            body(controller.get(), createPicker(controller.get()))
        } finally {
            controller.close()
        }
    }

    private fun createPicker(activity: AppCompatActivity): AttachmentPicker {
        val fragmentManager = activity.supportFragmentManager
        val picker = AttachmentPicker.createPicker(fragmentManager, TAG, null)
        fragmentManager.executePendingTransactions()
        shadowOf(Looper.getMainLooper()).idle()
        return picker
    }

    private fun recreate(first: ActivityController<AppCompatActivity>, throughParcel: Boolean): ActivityController<AppCompatActivity> {
        val outState = Bundle()
        first.pause().stop().saveInstanceState(outState).destroy()
        val savedState = if (throughParcel) parceled(outState) else outState
        return Robolectric.buildActivity(AppCompatActivity::class.java).setup(savedState)
    }

    private fun parceled(bundle: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(bundle)
            parcel.setDataPosition(0)
            return parcel.readBundle(ApplicationProvider.getApplicationContext<Context>().classLoader)!!
        } finally {
            parcel.recycle()
        }
    }

    private fun outputOf(intent: Intent): Uri {
        return intent.getParcelableExtra<Uri>(MediaStore.EXTRA_OUTPUT)!!
    }

    private fun photoFileOf(context: Context, intent: Intent): File {
        return File(File(context.cacheDir, "camera"), outputOf(intent).lastPathSegment!!)
    }

    private fun copyOf(held: Attachment, id: Long): Attachment {
        return Attachment(id, held.getFile(), held.getName(), held.getType(), held.getSize(), Attachment.Status.PENDING)
    }

    private fun send(activity: AppCompatActivity, action: String, attachment: Attachment) {
        val intent = Intent(action)
        intent.putExtra(AttachmentHandlerIntentService.ATTACHMENT, attachment)
        intent.putExtra(AttachmentHandlerIntentService.ACTION, AttachmentHandlerIntentService.ACTION_CREATE)
        LocalBroadcastManager.getInstance(activity).sendBroadcast(intent)
        shadowOf(Looper.getMainLooper()).idle()
    }
}
