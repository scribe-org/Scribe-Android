// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.os.Handler
import android.os.Looper
import be.scri.models.ScribeState

/**
 * Handles autocompletion when user is typing.
 *
 * @property ime The [KeyboardIMEContext] instance this handler is associated with.
 * @property handler The [Handler] used to schedule autocompletion tasks.
 */
class AutocompletionHandler(
    private val ime: KeyboardIMEContext,
    private val handler: Handler = Handler(Looper.getMainLooper()),
) {
    private var autocompleteRunnable: Runnable? = null
    var isAutocompleteActive: Boolean = false
        private set

    companion object {
        private const val AUTOCOMPLETE_DELAY_MS = 150L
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

        if (ime.currentState != ScribeState.IDLE || currentWord.isNullOrEmpty() || ime.isSensitiveInput) {
            clearAutocomplete()
            return
        }

        isAutocompleteActive = true
        ime.updateTypedWordSuggestion(currentWord)

        autocompleteRunnable =
            Runnable {
                // Recheck, since the user may have moved to a sensitive field before this queued lookup runs.
                if (ime.currentState != ScribeState.IDLE || ime.isSensitiveInput) return@Runnable

                val previousWord = ime.getPreviousWordBeforeCursor()
                val completions = ime.getAutocompletions(currentWord, previousWord, limit = MAX_COMPLETIONS + 1)

                val shownCompletions = buildCompletions(currentWord, completions)
                // Highlight the typed word if it's a real word, else the only possible completion.
                val highlightedSuggestion =
                    when {
                        ime.isValidWord(currentWord) -> currentWord
                        completions.size == 1 -> shownCompletions.firstOrNull()
                        else -> null
                    }
                ime.updateAutocompleteCompletions(shownCompletions, highlightedSuggestion)
            }.also { handler.postDelayed(it, AUTOCOMPLETE_DELAY_MS) }
    }

    /**
     * Immediately cancels any scheduled autocomplete task
     * and clears autocomplete suggestions from the keyboard.
     */
    fun clearAutocomplete() {
        autocompleteRunnable?.let { handler.removeCallbacks(it) }
        isAutocompleteActive = false
        ime.clearAutocomplete()
    }

    /**
     * Cancels any scheduled autocomplete task and clears the strip only if
     * autocomplete is currently active, preserving linguistic/next-word hints.
     */
    fun clearAutocompleteIfActive() {
        autocompleteRunnable?.let { handler.removeCallbacks(it) }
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
        isAutocompleteActive = false
    }
}
