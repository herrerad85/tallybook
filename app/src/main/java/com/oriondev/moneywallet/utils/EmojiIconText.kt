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

import android.graphics.Paint

object EmojiIconText {

    private const val COMBINING_ENCLOSING_KEYCAP = 0x20E3

    /**
     * True when the device's fonts draw the whole text as one glyph and the text is neither
     * whitespace nor led by a letter or a digit, so an emoji or a symbol. A keycap sequence such
     * as 1️⃣ is accepted although it starts with a digit.
     */
    @JvmStatic
    fun isSingleSymbol(text: CharSequence?): Boolean {
        if (text.isNullOrEmpty()) {
            return false
        }
        val value = text.toString()
        if (!Paint().hasGlyph(value)) {
            return false
        }
        if (value.isBlank()) {
            return false
        }
        val keycap = value.codePoints().anyMatch { it == COMBINING_ENCLOSING_KEYCAP }
        return keycap || !Character.isLetterOrDigit(value.codePointAt(0))
    }
}
