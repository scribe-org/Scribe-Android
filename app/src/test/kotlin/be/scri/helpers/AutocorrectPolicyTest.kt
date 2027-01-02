// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutocorrectPolicyTest {
    @Test
    fun contractionWhitelist_mapsExplicitContractionsAndSkipsAmbiguousWords() {
        assertEquals("I'm", ContractionWhitelist.lookup("English", "im"))
        assertEquals("I'm", ContractionWhitelist.lookup("English", "Im"))
        assertEquals("don't", ContractionWhitelist.lookup("English", "dont"))
        assertEquals("Don't", ContractionWhitelist.lookup("English", "Dont"))

        assertNull(ContractionWhitelist.lookup("English", "ill"))
        assertNull(ContractionWhitelist.lookup("English", "well"))
        assertNull(ContractionWhitelist.lookup("English", "were"))
        assertNull(ContractionWhitelist.lookup("English", "hell"))
        assertNull(ContractionWhitelist.lookup("English", "id"))
    }

    @Test
    fun isExcludedToken_excludesUrlsEmailsAndDigits() {
        assertTrue(AutocorrectPolicy.isExcludedToken("https://example.com"))
        assertTrue(AutocorrectPolicy.isExcludedToken("www.scribe.org"))
        assertTrue(AutocorrectPolicy.isExcludedToken("user@example.com"))
        assertTrue(AutocorrectPolicy.isExcludedToken("v2"))
        assertTrue(AutocorrectPolicy.isExcludedToken("a.b.c"))
        assertFalse(AutocorrectPolicy.isExcludedToken("intrested"))
        assertFalse(AutocorrectPolicy.isExcludedToken("Im"))
    }

    @Test
    fun decideStrip_neverReplacesValidWordExceptWhitelist() {
        val validWordDecision =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "thus",
                candidates =
                    listOf(
                        RankedCandidate(
                            "this",
                            579_117,
                            CandidateKind.CORRECTION,
                            appropriateForAutocorrect = true,
                            normalizedScore = 0.4343f,
                        ),
                    ),
                isTypedValidWord = true,
                isAutocorrectEnabled = true,
                isSensitiveOrNoLearning = false,
            )
        assertNull(validWordDecision.highlightedReplacement)
        assertEquals("this", validWordDecision.centerSlot)

        val contractionDecision =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "Im",
                candidates =
                    listOf(
                        RankedCandidate(
                            "in",
                            548_695,
                            CandidateKind.CORRECTION,
                            appropriateForAutocorrect = true,
                            normalizedScore = 0.2743f,
                        ),
                    ),
                isTypedValidWord = true,
                isAutocorrectEnabled = true,
                isSensitiveOrNoLearning = false,
            )
        assertEquals("I'm", contractionDecision.highlightedReplacement)
        assertEquals("I'm", contractionDecision.centerSlot)
        assertEquals("in", contractionDecision.rightSlot)
    }

    @Test
    fun decideStrip_respectsThresholdSensitiveFlagDisabledSettingAndRestoredWords() {
        val correction =
            RankedCandidate(
                "interested",
                479_120,
                CandidateKind.CORRECTION,
                appropriateForAutocorrect = true,
                normalizedScore = 0.4312f,
            )

        val applied =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "intrested",
                candidates = listOf(correction),
                isTypedValidWord = false,
                isAutocorrectEnabled = true,
                isSensitiveOrNoLearning = false,
                normalizedScoreThreshold = 0.25f,
            )
        assertEquals("interested", applied.highlightedReplacement)

        val belowThreshold =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "intrested",
                candidates = listOf(correction.copy(normalizedScore = 0.12f)),
                isTypedValidWord = false,
                isAutocorrectEnabled = true,
                isSensitiveOrNoLearning = false,
                normalizedScoreThreshold = 0.25f,
            )
        assertNull(belowThreshold.highlightedReplacement)

        val sensitive =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "intrested",
                candidates = listOf(correction),
                isTypedValidWord = false,
                isAutocorrectEnabled = true,
                isSensitiveOrNoLearning = true,
            )
        assertNull(sensitive.highlightedReplacement)

        val disabled =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "intrested",
                candidates = listOf(correction),
                isTypedValidWord = false,
                isAutocorrectEnabled = false,
                isSensitiveOrNoLearning = false,
            )
        assertNull(disabled.highlightedReplacement)

        val restored =
            AutocorrectPolicy.decideStrip(
                language = "English",
                typedWord = "intrested",
                candidates = listOf(correction),
                isTypedValidWord = false,
                isAutocorrectEnabled = true,
                isSensitiveOrNoLearning = false,
                restoredWords = setOf("intrested"),
            )
        assertNull(restored.highlightedReplacement)
    }

    @Test
    fun undoTracker_restoresOnceAndSuppressesUntilFieldReset() {
        val tracker = AutocorrectUndoTracker()
        tracker.recordAutoReplace("intrested", "interested", " ")

        val entry = tracker.consumeUndoAndSuppress()
        assertEquals("intrested", entry?.originalWord)
        assertTrue("intrested" in tracker.suppressedWords())
        assertNull(tracker.consumeUndoAndSuppress())

        tracker.resetField()
        assertTrue(tracker.suppressedWords().isEmpty())
    }
}
