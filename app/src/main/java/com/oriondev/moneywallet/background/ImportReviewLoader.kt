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

package com.oriondev.moneywallet.background

import android.content.Context

import com.oriondev.moneywallet.storage.database.data.csv.CSVDataImporter
import com.oriondev.moneywallet.storage.database.data.csv.CsvImportMapping
import com.oriondev.moneywallet.storage.database.data.csv.ImportReview

import java.io.File

/**
 * Reads the rows of a staged import file for review, through an importer built for that alone.
 * A failure comes back as the result.
 */
class ImportReviewLoader : AbstractGenericLoader<Result<ImportReview>> {

    private val mFile: File
    private val mMapping: CsvImportMapping?

    constructor(context: Context, file: File, mapping: CsvImportMapping?) : super(context) {
        mFile = file
        mMapping = mapping
    }

    override fun loadInBackground(): Result<ImportReview> {
        return try {
            val importer = CSVDataImporter(context, mFile, mMapping)
            try {
                Result.success(importer.review())
            } finally {
                importer.close()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
