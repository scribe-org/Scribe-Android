// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.os.Handler
import android.os.Looper
import be.scri.models.ScribeState
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Handles autocompletion when user is typing.
 *
 * @property ime The [KeyboardIMEContext] instance this handler is associated with.
 * @property handler The [Handler] used to post UI updates back to the main thread.
 * @property lookupExecutor Single-threaded [Executor] used for off-main-thread dictionary lookups.
 * @property debounceDelayMs Optional coalescing delay before dispatching a lookup.
 */
class AutocompletionHandler(
    private val ime: KeyboardIMEContext,
    private val handler: Handler = Handler(Looper.getMainLooper()),
    private val lookupExecutor: Executor =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "scribe-autocomplete-lookup").apply { isDaemon = true }
        },
    private val debounceDelayMs: Long = AUTOCOMPLETE_DELAY_MS,
) {
    private var autocompleteRunnable: Runnable? = null
    private val sequenceNumber = AtomicLong(0L)
    var isAutocompleteActive: Boolean = false
        private set

    companion object {
        // One-frame coalescing delay; lookups themselves run off the main thread.
        internal const val AUTOCOMPLETE_DELAY_MS = 16L
        private const val MAX_COMPLETIONS = 2

        /**
         * Filters dictionary/engine [completions] down to the ones worth showing
         * alongside the word the user already typed: no duplicate of [typedWord],
         * capped at [MAX_COMPLETIONS] (the word itself takes the remaining slot).
         */
        internal fun buildCompletions(
            typedWord: String,
            completions: List<String>,
        ): List<String> =
            completions
                .filterNot { it.equals(typedWord, ignoreCase = true) }
                .take(MAX_COMPLETIONS)
    }

    /**
     * Processes the current word for autocompletion.
     *
     * This function is called whenever the user types. The word being typed is
     * shown immediately (it's already known, no lookup needed), while the
     * dictionary/engine completions are debounced to avoid excessive lookups.
     * Nothing is shown or looked up in password and no-suggestions fields.
     *
     * @param currentWord The word currently being typed by the user.
     */
    fun processAutocomplete(currentWord: String?) {
        autocompleteRunnable?.let { handler.removeCallbacks(it) }
        val requestSeq = sequenceNumber.incrementAndGet()

        if (ime.currentState != ScribeState.IDLE || currentWord.isNullOrEmpty() || ime.isSensitiveInput) {
            clearAutocomplete()
            return
        }

        isAutocompleteActive = true
        ime.updateTypedWordSuggestion(currentWord)

        val dispatchLookup =
            Runnable {
                lookupExecutor.execute {
                    // Skip stale work before hitting the native engine.
                    if (requestSeq != sequenceNumber.get()) return@execute
                    if (ime.currentState != ScribeState.IDLE || ime.isSensitiveInput) return@execute

                    val policyDecision = ime.decideAutocompleteStrip(currentWord)
                    val shownCompletions: List<String>
                    val highlightedSuggestion: String?
                    if (policyDecision != null) {
                        shownCompletions = listOfNotNull(policyDecision.centerSlot, policyDecision.rightSlot)
                        highlightedSuggestion = policyDecision.highlightedReplacement
                    } else {
                        val previousWord = ime.getPreviousWordBeforeCursor()
                        val completions = ime.getAutocompletions(currentWord, previousWord, limit = MAX_COMPLETIONS + 1)
                        val isTypedValid = ime.isValidWord(currentWord)
                        shownCompletions = buildCompletions(currentWord, completions)
                        // Highlight the typed word if it's a real word, else the only possible completion.
                        highlightedSuggestion =
                            when {
                                isTypedValid -> currentWord
                                completions.size == 1 -> shownCompletions.firstOrNull()
                                else -> null
                            }
                    }

                    // Discard stale results computed while the user kept typing.
                    if (requestSeq != sequenceNumber.get()) return@execute

                    handler.post {
                        if (requestSeq != sequenceNumber.get()) return@post
                        if (ime.currentState != ScribeState.IDLE || ime.isSensitiveInput) return@post
                        ime.updateAutocompleteCompletions(shownCompletions, highlightedSuggestion)
                    }
                }
            }

        autocompleteRunnable = dispatchLookup
        if (debounceDelayMs > 0L) {
            handler.postDelayed(dispatchLookup, debounceDelayMs)
        } else {
            dispatchLookup.run()
        }
    }

    /**
     * Immediately cancels any scheduled or in-flight autocomplete task
     * and clears autocomplete suggestions from the keyboard.
     */
    fun clearAutocomplete() {
        autocompleteRunnable?.let { handler.removeCallbacks(it) }
        sequenceNumber.incrementAndGet()
        isAutocompleteActive = false
        ime.clearAutocomplete()
    }

    /**
     * Cancels any scheduled or in-flight autocomplete task and clears the strip only if
     * autocomplete is currently active, preserving linguistic/next-word hints.
     */
    fun clearAutocompleteIfActive() {
        autocompleteRunnable?.let { handler.removeCallbacks(it) }
        sequenceNumber.incrementAndGet()
        if (isAutocompleteActive) {
            isAutocompleteActive = false
            ime.clearAutocomplete()
        }
    }

    /**
     * Marks autocomplete as inactive when another suggestion mode (e.g. linguistic
     * or next-word suggestions) takes over the suggestion strip.
     */
    fun markAutocompleteInactive() {
        sequenceNumber.incrementAndGet()
        isAutocompleteActive = false
    }

    /**
     * Releases the background lookup executor if it is an [ExecutorService].
     */
    fun close() {
        autocompleteRunnable?.let { handler.removeCallbacks(it) }
        sequenceNumber.incrementAndGet()
        (lookupExecutor as? ExecutorService)?.shutdownNow()
    }
}
