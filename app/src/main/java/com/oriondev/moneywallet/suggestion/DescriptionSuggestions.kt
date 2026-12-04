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

package com.oriondev.moneywallet.suggestion

import java.text.Normalizer
import java.util.EnumSet
import java.util.Locale

data class PastDescription(val text: String, val count: Int, val lastDate: String)

internal data class FoldedDescription(val description: PastDescription, val folded: String)

object DescriptionSuggestions {

    private const val MIN_LENGTH = 2
    private const val LIMIT = 5

    private val ACCENTED_SCRIPTS = EnumSet.of(
            Character.UnicodeScript.LATIN,
            Character.UnicodeScript.GREEK,
            Character.UnicodeScript.CYRILLIC,
            Character.UnicodeScript.HEBREW,
            Character.UnicodeScript.ARABIC)

    private val MARK_TYPES = setOf(
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt())

    private val SPELLING = compareByDescending<PastDescription> { it.lastDate }
            .thenByDescending { it.count }
            .thenBy { it.text }

    private val ORDER = compareByDescending<PastDescription> { it.count }
            .thenByDescending { it.lastDate }
            .thenBy { it.text }

    private fun fold(text: String): String {
        val lowered = text.lowercase(Locale.ROOT).replace('ς', 'σ')
        val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        val folded = StringBuilder(decomposed.length)
        var script: Character.UnicodeScript? = null
        var index = 0
        while (index < decomposed.length) {
            val codePoint = decomposed.codePointAt(index)
            index += Character.charCount(codePoint)
            if (Character.getType(codePoint) == Character.NON_SPACING_MARK.toInt()) {
                if (script !in ACCENTED_SCRIPTS) {
                    folded.appendCodePoint(codePoint)
                }
                continue
            }
            script = Character.UnicodeScript.of(codePoint)
            if (Character.isBmpCodePoint(codePoint) && codePoint.toChar().isWhitespace()) {
                if (folded.isEmpty() || folded[folded.length - 1] != ' ') {
                    folded.append(' ')
                }
            } else {
                folded.appendCodePoint(codePoint)
            }
        }
        return folded.toString()
    }

    /**
     * The past descriptions trimmed, blanks left out, and merged by their folded form: lower case,
     * nonspacing marks after a Latin, Greek, Cyrillic, Hebrew or Arabic letter removed, and each
     * run of whitespace as one space. A merged row carries the newest spelling, the summed count
     * and the newest date, and the rows come ordered by count, then last date, then text.
     */
    internal fun prepare(past: List<PastDescription>): List<FoldedDescription> {
        return past.map { PastDescription(it.text.trim(), it.count, it.lastDate) }
                .filter { it.text.isNotEmpty() }
                .groupBy { fold(it.text) }
                .map { (folded, rows) -> FoldedDescription(mergeSpellings(rows), folded) }
                .sortedWith(compareBy(ORDER) { it.description })
    }

    /**
     * The prepared descriptions with a word that starts with the folded typed text, in their
     * prepared order and at most [LIMIT] of them. Nothing is offered under [MIN_LENGTH]
     * characters, and a description spelled exactly as the trimmed typed text is left out.
     */
    internal fun match(prepared: List<FoldedDescription>, typed: String): List<PastDescription> {
        val trimmed = typed.trim()
        if (trimmed.length < MIN_LENGTH) {
            return emptyList()
        }
        val query = fold(trimmed)
        return prepared.asSequence()
                .filter { it.description.text != trimmed && startsAWord(it.folded, query) }
                .map { it.description }
                .take(LIMIT)
                .toList()
    }

    private fun mergeSpellings(rows: List<PastDescription>): PastDescription {
        val spellings = rows.groupBy { it.text }.map { (text, same) ->
            PastDescription(text, same.sumOf { it.count }, same.maxOf { it.lastDate })
        }
        val shown = spellings.minWith(SPELLING)
        return PastDescription(shown.text, spellings.sumOf { it.count }, spellings.maxOf { it.lastDate })
    }

    private fun startsAWord(text: String, query: String): Boolean {
        var index = text.indexOf(query)
        while (index >= 0) {
            if (index == 0) {
                return true
            }
            val before = text.codePointBefore(index)
            if (!Character.isLetterOrDigit(before) && Character.getType(before) !in MARK_TYPES) {
                return true
            }
            index = text.indexOf(query, index + 1)
        }
        return false
    }
}
