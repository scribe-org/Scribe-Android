// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_MASK_CLASS
import android.text.InputType.TYPE_MASK_VARIATION
import android.text.InputType.TYPE_TEXT_VARIATION_URI
import android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
import android.view.inputmethod.EditorInfo.IME_MASK_ACTION

/**
 * Detects search and address bars, including browser address bars that do not use the search action.
 */
object SearchBarHelper {
    /** Whole words in a hint that mark a search or web address bar, e.g. "Search…" or "Enter URL". */
    private val SEARCH_HINT_REGEX = Regex("\\b(search|url|web address)\\b", RegexOption.IGNORE_CASE)

    /**
     * Returns true if the field is likely a search or address bar. It checks:
     * 1. the search IME action,
     * 2. the URI input type of a text field (used by address bars),
     * 3. a hint with the whole word "search", "url" or "web address".
     *
     * Input type variations are values, not bit flags, so the variation is compared as a whole.
     *
     * @param inputType The field's [android.view.inputmethod.EditorInfo.inputType].
     * @param imeOptions The field's IME options or the action taken from them.
     * @param hintText The field's hint, if any.
     */
    fun isSearchBar(
        inputType: Int,
        imeOptions: Int,
        hintText: CharSequence?,
    ): Boolean {
        val isActionSearch = (imeOptions and IME_MASK_ACTION) == IME_ACTION_SEARCH
        val isUriType =
            (inputType and TYPE_MASK_CLASS) == TYPE_CLASS_TEXT &&
                (inputType and TYPE_MASK_VARIATION) == TYPE_TEXT_VARIATION_URI
        val hasSearchHint = hintText?.let { SEARCH_HINT_REGEX.containsMatchIn(it) } == true
        return isActionSearch || isUriType || hasSearchHint
    }
}
