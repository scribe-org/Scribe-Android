// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

/**
 * Context extracted from text before the cursor for n-gram scoring/prediction.
 *
 * @property previousWords Up to [MAX_PREVIOUS_WORDS] completed words ordered
 *   **most-recent-first** (index 0 = immediately preceding word).
 * @property isBeginningOfSentence `true` if the current word starts a new sentence
 *   (start of field, after newline, or after `.`, `!`, or `?`).
 */
data class ExtractedNgramContext(
    val previousWords: List<String>,
    val isBeginningOfSentence: Boolean,
)

/**
 * Pure extractor for up to 3 previous words plus sentence-start detection.
 */
object NgramContextExtractor {
    const val MAX_PREVIOUS_WORDS = 3
    private val sentenceTerminators = setOf('.', '!', '?')
    private val whitespaceRegex = Regex("\\s+")

    /**
     * Extracts n-gram context from [textBeforeCursor].
     *
     * @param textBeforeCursor Text immediately preceding the cursor.
     * @param includeCurrentTokenAsPrevious Set to `true` for next-word predictions
     *   (right after space), where the last completed token is already before the cursor.
     */
    fun extract(
        textBeforeCursor: String?,
        includeCurrentTokenAsPrevious: Boolean = false,
    ): ExtractedNgramContext {
        if (textBeforeCursor.isNullOrBlank()) {
            return ExtractedNgramContext(previousWords = emptyList(), isBeginningOfSentence = true)
        }

        val trimmedEnd = textBeforeCursor.trimEnd()
        val rawTokens = trimmedEnd.split(whitespaceRegex).filter { it.isNotBlank() }
        val completedTokens =
            if (includeCurrentTokenAsPrevious) {
                rawTokens
            } else {
                rawTokens.dropLast(1)
            }

        if (completedTokens.isEmpty()) {
            return ExtractedNgramContext(previousWords = emptyList(), isBeginningOfSentence = true)
        }

        val previousWords = ArrayList<String>(MAX_PREVIOUS_WORDS)
        var isBeginningOfSentence = false

        var idx = completedTokens.lastIndex
        while (idx >= 0 && previousWords.size < MAX_PREVIOUS_WORDS) {
            val token = completedTokens[idx]
            val endsSentence = token.lastOrNull() in sentenceTerminators
            if (endsSentence) {
                isBeginningOfSentence = previousWords.isEmpty()
                break
            }
            val cleaned = token.trim { !it.isLetterOrDigit() && it != '\'' }
            if (cleaned.isNotEmpty()) {
                previousWords.add(cleaned)
            }
            idx -= 1
        }

        if (previousWords.isEmpty() && completedTokens.size == 1 && completedTokens[0].lastOrNull() in sentenceTerminators) {
            isBeginningOfSentence = true
        }

        // Check for newline separating the previous word from the current word.
        val lastLineBreak = textBeforeCursor.lastIndexOf('\n')
        if (lastLineBreak >= 0) {
            val afterBreak = textBeforeCursor.substring(lastLineBreak + 1)
            val afterTokens = afterBreak.trim().split(whitespaceRegex).filter { it.isNotBlank() }
            if (if (includeCurrentTokenAsPrevious) afterTokens.isEmpty() else afterTokens.size <= 1) {
                return ExtractedNgramContext(previousWords = emptyList(), isBeginningOfSentence = true)
            }
        }

        return ExtractedNgramContext(
            previousWords = previousWords,
            isBeginningOfSentence = isBeginningOfSentence,
        )
    }
}
