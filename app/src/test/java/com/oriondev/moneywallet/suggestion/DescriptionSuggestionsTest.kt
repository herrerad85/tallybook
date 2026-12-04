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

import org.junit.Assert.assertEquals
import org.junit.Test

class DescriptionSuggestionsTest {

    companion object {

        private const val JANUARY = "2026-01-10 09:00:00"
        private const val FEBRUARY = "2026-02-10 09:00:00"
        private const val MARCH = "2026-03-10 09:00:00"
    }

    @Test
    fun theTypedTextMatchesTheStartOfAnyWordButNotTheMiddleOfOne() {
        val station = PastDescription("Shell Station", 1, JANUARY)
        assertEquals(listOf(station), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(station)), "st"))
        assertEquals(emptyList<PastDescription>(), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(station)), "ell"))
        assertEquals(listOf(station), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(station)), "sh"))
    }

    @Test
    fun caseAndAccentsAreIgnoredOnBothSides() {
        val accented = PastDescription("Café Luna", 1, JANUARY)
        val shouted = PastDescription("CAFÉ luna", 1, JANUARY)
        val plain = PastDescription("café", 1, JANUARY)
        assertEquals(listOf(accented), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(accented)), "cafe"))
        assertEquals(listOf(shouted), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(shouted)), "cafe"))
        assertEquals(listOf(plain), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(plain)), "CAF"))
        assertEquals(listOf(accented), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(accented)), "cafe lu"))
        val unaccented = PastDescription("Cafe bar", 1, JANUARY)
        assertEquals(listOf(unaccented), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(unaccented)), "CAFÉ"))
    }

    @Test
    fun spellingsThatFoldTheSameMergeIntoTheNewestTrimmedSpelling() {
        val past = listOf(
                PastDescription("Café Luna", 2, JANUARY),
                PastDescription("cafe luna ", 1, FEBRUARY))
        assertEquals(listOf(PastDescription("cafe luna", 3, FEBRUARY)),
                DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "caf"))
    }

    @Test
    fun suggestionsAreOrderedByCountThenLastDateThenText() {
        val past = listOf(
                PastDescription("Shop epsilon", 1, FEBRUARY),
                PastDescription("Shop gamma", 2, FEBRUARY),
                PastDescription("Shop alpha", 3, JANUARY),
                PastDescription("Shop delta", 1, FEBRUARY),
                PastDescription("Shop beta", 2, MARCH))
        assertEquals(listOf(
                PastDescription("Shop alpha", 3, JANUARY),
                PastDescription("Shop beta", 2, MARCH),
                PastDescription("Shop gamma", 2, FEBRUARY),
                PastDescription("Shop delta", 1, FEBRUARY),
                PastDescription("Shop epsilon", 1, FEBRUARY)),
                DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "shop"))
    }

    @Test
    fun atMostFiveSuggestionsComeBackAndTheyAreTheBestFive() {
        val past = listOf(
                PastDescription("Shop three", 3, JANUARY),
                PastDescription("Shop seven", 7, JANUARY),
                PastDescription("Shop one", 1, JANUARY),
                PastDescription("Shop five", 5, JANUARY),
                PastDescription("Shop two", 2, JANUARY),
                PastDescription("Shop six", 6, JANUARY),
                PastDescription("Shop four", 4, JANUARY))
        assertEquals(listOf(
                PastDescription("Shop seven", 7, JANUARY),
                PastDescription("Shop six", 6, JANUARY),
                PastDescription("Shop five", 5, JANUARY),
                PastDescription("Shop four", 4, JANUARY),
                PastDescription("Shop three", 3, JANUARY)),
                DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "shop"))
    }

    @Test
    fun onlyADescriptionSpelledExactlyAsTheTrimmedTypedTextIsLeftOut() {
        val past = listOf(
                PastDescription("Café", 2, FEBRUARY),
                PastDescription("shell", 5, MARCH),
                PastDescription("Shell Station", 1, JANUARY))
        assertEquals(listOf(PastDescription("Café", 2, FEBRUARY)),
                DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "cafe"))
        assertEquals(listOf(PastDescription("shell", 5, MARCH), PastDescription("Shell Station", 1, JANUARY)),
                DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "Shell"))
        assertEquals(listOf(PastDescription("Shell Station", 1, JANUARY)),
                DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "shell "))
    }

    @Test
    fun lessThanTwoCharactersShowNothingAndBlankDescriptionsNeverAppear() {
        val past = listOf(
                PastDescription("Shop", 1, JANUARY),
                PastDescription("   ", 9, MARCH),
                PastDescription("", 9, MARCH))
        assertEquals(emptyList<PastDescription>(), DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "s"))
        assertEquals(emptyList<PastDescription>(), DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), " s "))
        assertEquals(listOf(PastDescription("Shop", 1, JANUARY)), DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "sh"))
    }

    @Test
    fun aWordOnTheSecondLineOfADescriptionMatches() {
        val past = listOf(PastDescription("Fuel\nShell motorway", 1, JANUARY))
        assertEquals(past, DescriptionSuggestions.match(DescriptionSuggestions.prepare(past), "she"))
    }

    @Test
    fun thaiAndJapaneseMarksAreKeptSoWordsThatDifferOnlyByThemStayApart() {
        val thai = DescriptionSuggestions.prepare(listOf(
                PastDescription("\u0e02\u0e49\u0e32\u0e27", 1, JANUARY),
                PastDescription("\u0e02\u0e32\u0e27", 1, FEBRUARY)))
        assertEquals(listOf(
                PastDescription("\u0e02\u0e32\u0e27", 1, FEBRUARY),
                PastDescription("\u0e02\u0e49\u0e32\u0e27", 1, JANUARY)),
                thai.map { it.description })
        assertEquals(listOf(PastDescription("\u0e02\u0e32\u0e27", 1, FEBRUARY)),
                DescriptionSuggestions.match(thai, "\u0e02\u0e32"))
        val japanese = DescriptionSuggestions.prepare(listOf(
                PastDescription("\u304c\u3063\u3053\u3046", 1, JANUARY),
                PastDescription("\u304b\u3063\u3053\u3046", 1, FEBRUARY)))
        assertEquals(listOf(
                PastDescription("\u304b\u3063\u3053\u3046", 1, FEBRUARY),
                PastDescription("\u304c\u3063\u3053\u3046", 1, JANUARY)),
                japanese.map { it.description })
        assertEquals(listOf(PastDescription("\u304c\u3063\u3053\u3046", 1, JANUARY)),
                DescriptionSuggestions.match(japanese, "\u304c\u3063"))
    }

    @Test
    fun aGreekSigmaMatchesWhetherItEndsTheTypedTextOrTheStoredWord() {
        val castle = PastDescription("Καστρο", 1, JANUARY)
        assertEquals(listOf(castle), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(castle)), "ΚΑΣ"))
        val cafe = PastDescription("ΑΣ ΚΑΦΕ", 1, JANUARY)
        assertEquals(listOf(cafe), DescriptionSuggestions.match(DescriptionSuggestions.prepare(listOf(cafe)), "Ασ"))
    }

    @Test
    fun aMatchRightAfterAKeptThaiMarkIsInsideTheWord() {
        val past = DescriptionSuggestions.prepare(listOf(PastDescription("\u0e02\u0e49\u0e32\u0e27", 1, JANUARY)))
        assertEquals(emptyList<PastDescription>(), DescriptionSuggestions.match(past, "\u0e32\u0e27"))
    }

    @Test
    fun hebrewAndArabicPointsAreIgnoredLikeAccents() {
        val hebrew = DescriptionSuggestions.prepare(listOf(
                PastDescription("\u05e9\u05c1\u05b8\u05dc\u05d5\u05b9\u05dd", 1, JANUARY),
                PastDescription("\u05e9\u05dc\u05d5\u05dd", 2, FEBRUARY)))
        assertEquals(listOf(PastDescription("\u05e9\u05dc\u05d5\u05dd", 3, FEBRUARY)), hebrew.map { it.description })
        assertEquals(listOf(PastDescription("\u05e9\u05dc\u05d5\u05dd", 3, FEBRUARY)),
                DescriptionSuggestions.match(hebrew, "\u05e9\u05dc"))
        val arabic = DescriptionSuggestions.prepare(listOf(
                PastDescription("\u0645\u064f\u062d\u064e\u0645\u0651\u064e\u062f", 1, JANUARY),
                PastDescription("\u0645\u062d\u0645\u062f", 2, FEBRUARY)))
        assertEquals(listOf(PastDescription("\u0645\u062d\u0645\u062f", 3, FEBRUARY)), arabic.map { it.description })
        assertEquals(listOf(PastDescription("\u0645\u062d\u0645\u062f", 3, FEBRUARY)),
                DescriptionSuggestions.match(arabic, "\u0645\u062d"))
    }

    @Test
    fun runsOfSpacesTabsNewlinesAndNoBreakSpacesInsideADescriptionFoldToOneSpace() {
        val spaces = DescriptionSuggestions.prepare(listOf(
                PastDescription("Cafe  Luna", 2, JANUARY),
                PastDescription("cafe luna", 1, FEBRUARY)))
        assertEquals(listOf(PastDescription("cafe luna", 3, FEBRUARY)), spaces.map { it.description })
        assertEquals(listOf(PastDescription("cafe luna", 3, FEBRUARY)),
                DescriptionSuggestions.match(spaces, "cafe  lu"))
        val others = DescriptionSuggestions.prepare(listOf(
                PastDescription("Fuel\tShell", 1, JANUARY),
                PastDescription("Fuel\nShell", 1, FEBRUARY),
                PastDescription("Fuel\u00a0Shell", 1, MARCH),
                PastDescription("Fuel Shell", 1, JANUARY)))
        assertEquals(listOf(PastDescription("Fuel\u00a0Shell", 4, MARCH)), others.map { it.description })
    }
}
