package com.oriondev.moneywallet.camera

import android.content.Context
import androidx.test.core.app.ApplicationProvider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class CameraCaptureTest {

    @Test
    fun photosTakenWithinTheSameSecondGetDifferentNames() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val date = Date()
        val first = CameraCapture.createPhotoFile(context, date)
        val second = CameraCapture.createPhotoFile(context, date)
        val third = CameraCapture.createPhotoFile(context, date)
        val stem = first.name.removeSuffix(".jpg")
        assertEquals(stem + "_2.jpg", second.name)
        assertEquals(stem + "_3.jpg", third.name)
        assertEquals(File(context.cacheDir, "camera"), second.parentFile)
        assertTrue(first.exists() && second.exists() && third.exists())
    }

    @Test
    fun aPhotoIsNamedAfterTheYearMonthDayAnd24HourTimeOfItsDate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.MARCH, 5, 13, 30, 5)
        val file = CameraCapture.createPhotoFile(context, calendar.time)
        assertEquals("receipt_20260305_133005.jpg", file.name)
    }

    @Test
    @Config(qualifiers = "fa")
    fun aPhotoTakenUnderPersianIsNamedWithLatinDigits() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale("fa"))
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val calendar = Calendar.getInstance()
            calendar.clear()
            calendar.set(2026, Calendar.MARCH, 5, 13, 30, 5)
            val file = CameraCapture.createPhotoFile(context, calendar.time)
            assertEquals("receipt_20260305_133005.jpg", file.name)
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun aPhotoTakenJustAfterMidnightInTheLastWeekOfDecemberIsNamedAfterItsCalendarYearAndZeroPaddedTime() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(2026, Calendar.DECEMBER, 28, 0, 4, 6)
        val file = CameraCapture.createPhotoFile(context, calendar.time)
        assertEquals("receipt_20261228_000406.jpg", file.name)
    }

    @Test
    fun photosMoreThanADayOlderThanTheDateAreDeletedAndYoungerOnesKept() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val date = Date(1796212800000L)
        val folder = File(context.cacheDir, "camera")
        assertTrue(folder.mkdirs())
        val old = File(folder, "receipt_20261130_120000.jpg")
        assertTrue(old.createNewFile())
        assertTrue(old.setLastModified(date.time - TimeUnit.DAYS.toMillis(1) - 1000L))
        val young = File(folder, "receipt_20261201_120000.jpg")
        assertTrue(young.createNewFile())
        assertTrue(young.setLastModified(date.time - TimeUnit.DAYS.toMillis(1) + 1000L))
        CameraCapture.deleteOldPhotos(context, date)
        assertFalse(old.exists())
        assertTrue(young.exists())
    }

    @Test
    fun deletingOldPhotosDoesNothingWhenTheCameraFolderIsMissingOrIsAFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val folder = File(context.cacheDir, "camera")
        assertFalse(folder.exists())
        CameraCapture.deleteOldPhotos(context, Date())
        assertFalse(folder.exists())
        assertTrue(folder.createNewFile())
        assertTrue(folder.setLastModified(0L))
        CameraCapture.deleteOldPhotos(context, Date())
        assertTrue(folder.isFile)
    }
}
