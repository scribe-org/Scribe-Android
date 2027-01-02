// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import java.util.Locale

/**
 * Type of suggestion candidate surfaced by the native dictionary engine or policy layer.
 */
enum class CandidateKind {
    TYPED,
    COMPLETION,
    CORRECTION,
    CONTRACTION,
}

/**
 * A single ranked candidate retaining its native score and kind.
 */
data class RankedCandidate(
    val word: String,
    val score: Int,
    val kind: CandidateKind,
    val autoCommitConfidence: Int = -1,
    val appropriateForAutocorrect: Boolean = false,
    val normalizedScore: Float = 0.0f,
)

/**
 * Result of deciding which suggestion chip (if any) should be highlighted and
 * applied when the user presses Space or committing punctuation.
 */
data class StripDecision(
    val typedWord: String,
    val centerSlot: String?,
    val rightSlot: String?,
    val highlightedReplacement: String?,
)

/**
 * Per-language explicit contraction / apostrophe whitelist.
 * Ambiguous English words (ill, well, were, hell, shell, id, wed, wont) are
 * intentionally omitted so they are never unexpectedly auto-replaced.
 */
object ContractionWhitelist {
    private val english: Map<String, String> =
        mapOf(
            "im" to "I'm",
            "ive" to "I've",
            "dont" to "don't",
            "doesnt" to "doesn't",
            "didnt" to "didn't",
            "cant" to "can't",
            "isnt" to "isn't",
            "arent" to "aren't",
            "wasnt" to "wasn't",
            "werent" to "weren't",
            "havent" to "haven't",
            "hasnt" to "hasn't",
            "hadnt" to "hadn't",
            "shouldnt" to "shouldn't",
            "wouldnt" to "wouldn't",
            "couldnt" to "couldn't",
            "youre" to "you're",
            "youve" to "you've",
            "theyre" to "they're",
            "theyve" to "they've",
            "weve" to "we've",
            "thats" to "that's",
            "whats" to "what's",
            "whos" to "who's",
            "aint" to "ain't",
        )

    private val french: Map<String, String> =
        mapOf(
            "cest" to "c'est",
            "nest" to "n'est",
            "quon" to "qu'on",
            "quil" to "qu'il",
            "quelle" to "qu'elle",
            "jai" to "j'ai",
            "sest" to "s'est",
            "lhomme" to "l'homme",
            "aujourdhui" to "aujourd'hui",
        )

    private val italian: Map<String, String> =
        mapOf(
            "po" to "po'",
            "ce" to "c'è",
            "unpo" to "un po'",
        )

    private val byLanguage: Map<String, Map<String, String>> =
        mapOf(
            "english" to english,
            "french" to french,
            "italian" to italian,
        )

    /**
     * Returns the whitelisted contraction replacement for [typedWord] in [language],
     * preserving case where appropriate, or `null` if not whitelisted.
     */
    fun lookup(
        language: String,
        typedWord: String,
    ): String? {
        val map = byLanguage[language.lowercase(Locale.ROOT)] ?: return null
        val target = map[typedWord.lowercase(Locale.ROOT)] ?: return null
        return if (typedWord.length > 1 && typedWord.all { it.isUpperCase() }) {
            target.uppercase(Locale.ROOT)
        } else if (typedWord.firstOrNull()?.isUpperCase() == true && target.firstOrNull()?.isLowerCase() == true) {
            target.replaceFirstChar { it.uppercaseChar() }
        } else {
            target
        }
    }
}

/**
 * Pure decision logic for autocorrection safety exclusions, 3-slot strip layout,
 * and threshold gating.
 */
object AutocorrectPolicy {
    /**
     * Normalized-score floor (matching native `AutocorrectionThresholdUtils::calcNormalizedScore`)
     * for auto-replacing an invalid typed word with a native correction candidate.
     * Calibrated on real `main_en-US.dict` scores with QWERTY geometry:
     * `teh -> the` = 0.3186, `recieve -> receive` = 0.3320, `Im -> I'm` = 0.3583,
     * `intrested -> interested` = 0.4312, `dont -> don't` = 0.6381.
     */
    const val DEFAULT_NORMALIZED_SCORE_THRESHOLD = 0.25f

    private val urlOrEmailRegex = Regex("""(://|www\.|@)""", RegexOption.IGNORE_CASE)

    /**
     * Returns `true` when [word] should never be auto-replaced because it looks
     * like a URL, email address, or contains digits.
     */
    fun isExcludedToken(word: String): Boolean {
        if (word.isBlank()) return true
        if (word.any { it.isDigit() }) return true
        if (urlOrEmailRegex.containsMatchIn(word)) return true
        if (word.count { it == '.' } >= 2) return true
        return false
    }

    /**
     * Chooses the 3 suggestion strip slots (`typedWord | centerSlot | rightSlot`)
     * and the single candidate (if any) eligible to apply on Space/punctuation.
     */
    fun decideStrip(
        language: String,
        typedWord: String,
        candidates: List<RankedCandidate>,
        isTypedValidWord: Boolean,
        isAutocorrectEnabled: Boolean,
        isSensitiveOrNoLearning: Boolean,
        restoredWords: Set<String> = emptySet(),
        normalizedScoreThreshold: Float = DEFAULT_NORMALIZED_SCORE_THRESHOLD,
    ): StripDecision {
        val loweredTyped = typedWord.lowercase(Locale.ROOT)
        val deduped =
            candidates
                .sortedWith(compareByDescending<RankedCandidate> { it.normalizedScore }.thenByDescending { it.score })
                .filter { it.word.isNotBlank() && it.word.lowercase(Locale.ROOT) != loweredTyped }
                .distinctBy { it.word.lowercase(Locale.ROOT) }

        val canAutoReplace =
            isAutocorrectEnabled &&
                !isSensitiveOrNoLearning &&
                loweredTyped !in restoredWords &&
                !isExcludedToken(typedWord)

        val whitelistHit =
            if (canAutoReplace) {
                ContractionWhitelist.lookup(language, typedWord)
            } else {
                null
            }

        val orderedWords =
            buildList {
                if (whitelistHit != null) add(whitelistHit)
                for (c in deduped) {
                    if (none { it.equals(c.word, ignoreCase = true) }) {
                        add(c.word)
                    }
                    if (size >= 2) break
                }
            }

        val topCorrection =
            deduped.firstOrNull {
                it.kind == CandidateKind.CORRECTION &&
                    it.appropriateForAutocorrect &&
                    it.normalizedScore >= normalizedScoreThreshold
            }

        val highlighted =
            when {
                !canAutoReplace -> null
                whitelistHit != null -> whitelistHit
                isTypedValidWord -> null
                topCorrection != null -> topCorrection.word
                else -> null
            }

        return StripDecision(
            typedWord = typedWord,
            centerSlot = orderedWords.getOrNull(0),
            rightSlot = orderedWords.getOrNull(1),
            highlightedReplacement = highlighted,
        )
    }
}

/**
 * Tracks the most recent auto-replacement so an immediate Backspace restores
 * the user's original typed word and suppresses further autocorrection for it
 * within the current input field.
 */
class AutocorrectUndoTracker {
    data class UndoEntry(
        val originalWord: String,
        val committedReplacement: String,
        val trailingText: String,
    )

    private var pendingUndo: UndoEntry? = null
    private val suppressedWords = HashSet<String>()

    fun recordAutoReplace(
        originalWord: String,
        committedReplacement: String,
        trailingText: String,
    ) {
        pendingUndo = UndoEntry(originalWord, committedReplacement, trailingText)
    }

    /**
     * Clears the pending undo entry when the user moves the cursor or types another key.
     */
    fun clearPendingUndo() {
        pendingUndo = null
    }

    /**
     * Consumes the pending undo entry (if any) and records the original word as
     * suppressed for the remainder of the current field.
     */
    fun consumeUndoAndSuppress(): UndoEntry? {
        val entry = pendingUndo ?: return null
        pendingUndo = null
        suppressedWords.add(entry.originalWord.lowercase(Locale.ROOT))
        return entry
    }

    fun suppressWord(word: String) {
        if (word.isNotBlank()) {
            suppressedWords.add(word.lowercase(Locale.ROOT))
        }
    }

    fun suppressedWords(): Set<String> = suppressedWords.toSet()

    fun resetField() {
        pendingUndo = null
        suppressedWords.clear()
    }
}
