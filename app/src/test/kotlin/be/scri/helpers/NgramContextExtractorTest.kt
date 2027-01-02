// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NgramContextExtractorTest {
    @Test
    fun extract_returnsUpToThreePreviousWordsMostRecentFirst() {
        val ctx = NgramContextExtractor.extract("one two three four fi")

        assertEquals(listOf("four", "three", "two"), ctx.previousWords)
        assertFalse(ctx.isBeginningOfSentence)
    }

    @Test
    fun extract_detectsBeginningOfSentenceAtStartAndAfterPunctuation() {
        val start = NgramContextExtractor.extract("hel")
        assertTrue(start.previousWords.isEmpty())
        assertTrue(start.isBeginningOfSentence)

        val afterPeriod = NgramContextExtractor.extract("Hello world. Th")
        assertTrue(afterPeriod.previousWords.isEmpty())
        assertTrue(afterPeriod.isBeginningOfSentence)

        val midSentenceAfterPeriod = NgramContextExtractor.extract("Hello world. This is")
        assertEquals(listOf("This"), midSentenceAfterPeriod.previousWords)
        assertFalse(midSentenceAfterPeriod.isBeginningOfSentence)
    }

    @Test
    fun extract_forNextWordIncludesLastCompletedWord() {
        val ctx = NgramContextExtractor.extract("I am interested in ", includeCurrentTokenAsPrevious = true)

        assertEquals(listOf("in", "interested", "am"), ctx.previousWords)
        assertFalse(ctx.isBeginningOfSentence)
    }

    @Test
    fun extract_resetsContextAcrossNewline() {
        val ctx = NgramContextExtractor.extract("Previous line\nStart")

        assertTrue(ctx.previousWords.isEmpty())
        assertTrue(ctx.isBeginningOfSentence)
    }
}
