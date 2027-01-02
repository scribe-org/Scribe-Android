// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeSuggestionEngineTest {
    @Test
    fun rankSuggestions_ascendingInput_returnsHighestScoredFirst() {
        val raw =
            listOf(
                "immediate" to -93765,
                "impacts" to -90976,
                "in" to 94873,
                "I'm" to 260607,
            )

        val result = NativeSuggestionEngine.rankSuggestions(raw, limit = 3)

        assertEquals(listOf("I'm", "in", "impacts"), result)
    }

    @Test
    fun rankSuggestions_duplicateCandidates_keepsHighestScored() {
        val raw =
            listOf(
                "I'm" to -125444,
                "interested" to 281999,
                "In" to 495446,
                "I'm" to 537405,
                "in" to 548695,
                "interested" to 479120,
            )

        val result = NativeSuggestionEngine.rankSuggestions(raw, limit = 5)

        assertEquals(listOf("in", "I'm", "interested"), result)
    }

    @Test
    fun rankSuggestions_emptyAndNullInput_returnsEmptyList() {
        assertEquals(emptyList<String>(), NativeSuggestionEngine.rankSuggestions(emptyList(), limit = 3))
        assertEquals(emptyList<String>(), NativeSuggestionEngine.rankSuggestions(null, limit = 3))
    }

    @Test
    fun rankSuggestions_respectsLimitAndNonPositiveLimit() {
        val raw =
            listOf(
                "first" to 10,
                "second" to 20,
                "third" to 30,
                "fourth" to 40,
            )

        assertEquals(listOf("fourth", "third"), NativeSuggestionEngine.rankSuggestions(raw, limit = 2))
        assertEquals(emptyList<String>(), NativeSuggestionEngine.rankSuggestions(raw, limit = 0))
        assertEquals(emptyList<String>(), NativeSuggestionEngine.rankSuggestions(raw, limit = -1))
    }

    @Test
    fun rankSuggestions_filtersBeforeLimitingAndDedupesAfterTransform() {
        val raw =
            listOf(
                "don't-buy" to 100,
                "other" to 500,
                "don't" to 300,
                "done" to 200,
            )

        val result =
            NativeSuggestionEngine.rankSuggestions(
                suggestions = raw,
                limit = 2,
                filter = { it.startsWith("do", ignoreCase = true) },
                transform = { it.substringBefore("-") },
            )

        assertEquals(listOf("don't", "done"), result)
    }
}
