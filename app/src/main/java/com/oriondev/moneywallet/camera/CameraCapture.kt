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

package com.oriondev.moneywallet.camera

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object CameraCapture {

    private const val FOLDER_NAME = "camera"

    @JvmStatic
    fun isCameraAvailable(context: Context): Boolean {
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(context.packageManager) != null
    }

    fun createPhotoFile(context: Context, date: Date): File {
        val folder = File(context.cacheDir, FOLDER_NAME)
        folder.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(date)
        var file = File(folder, "receipt_$stamp.jpg")
        var index = 2
        while (!file.createNewFile()) {
            file = File(folder, "receipt_${stamp}_$index.jpg")
            index++
        }
        return file
    }

    fun deleteOldPhotos(context: Context, date: Date) {
        val files: Array<File>? = File(context.cacheDir, FOLDER_NAME).listFiles()
        if (files != null) {
            val limit = date.time - TimeUnit.DAYS.toMillis(1)
            for (file in files) {
                if (file.isFile && file.lastModified() < limit) {
                    file.delete()
                }
            }
        }
    }

    fun getPhotoUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, context.packageName + ".storage.file", file)
    }

    fun createCaptureIntent(uri: Uri): Intent {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri)
        intent.clipData = ClipData.newRawUri("", uri)
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return intent
    }
}
