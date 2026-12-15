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

package com.oriondev.moneywallet.utils

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat

import java.util.Collections

/**
 * Recoloring of a picture icon, a disc of one color under a white glyph.
 */
object IconRecolor {

    private const val TAG = "IconRecolor"
    private const val DISC_COLOR_PREFIX = "icon_disc_"

    private val sMissingDiscColors: MutableSet<String> = Collections.synchronizedSet(HashSet())

    /**
     * The 20 values of a color matrix that turns the disc color into the chosen color and white
     * into the glyph color, blending linearly in between. A white disc gives the identity.
     */
    @JvmStatic
    fun matrix(discColor: Int, color: Int, glyphColor: Int): FloatArray {
        val disc = channels(discColor)
        val chosen = channels(color)
        val glyph = channels(glyphColor)
        var source = 0
        for (channel in 1..2) {
            if (disc[channel] < disc[source]) {
                source = channel
            }
        }
        val values = FloatArray(20)
        values[3 * 5 + 3] = 1f
        val range = 255 - disc[source]
        if (range == 0) {
            for (row in 0..2) {
                values[row * 5 + row] = 1f
            }
            return values
        }
        for (row in 0..2) {
            val scale = (glyph[row] - chosen[row]).toFloat() / range
            values[row * 5 + source] = scale
            values[row * 5 + 4] = chosen[row] - scale * disc[source]
        }
        return values
    }

    private fun channels(color: Int): IntArray {
        return intArrayOf((color shr 16) and 0xFF, (color shr 8) and 0xFF, color and 0xFF)
    }

    /**
     * The disc color an icon resource is drawn with, or 0 when it has no entry.
     */
    @JvmStatic
    @ColorInt
    @SuppressLint("DiscouragedApi")
    fun getDiscColor(context: Context, resourceName: String?): Int {
        val colorId = context.resources.getIdentifier(DISC_COLOR_PREFIX + resourceName, "color", context.packageName)
        if (colorId == 0) {
            if (resourceName != null && sMissingDiscColors.add(resourceName)) {
                Log.w(TAG, "no disc color for $resourceName")
            }
            return 0
        }
        return ContextCompat.getColor(context, colorId)
    }
}
