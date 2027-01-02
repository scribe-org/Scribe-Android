// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_NUMBER
import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_MASK_CLASS
import android.text.InputType.TYPE_MASK_VARIATION
import android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
import android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_URI
import android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
import android.view.inputmethod.EditorInfo

/**
 * Detects input fields where the keyboard must not show or look up what the user types.
 */
object SensitiveInputHelper {
    private val textPasswordVariations =
        setOf(
            TYPE_TEXT_VARIATION_PASSWORD,
            TYPE_TEXT_VARIATION_WEB_PASSWORD,
            TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        )

    private val nonProseVariations =
        setOf(
            TYPE_TEXT_VARIATION_URI,
            TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        )

    /**
     * Returns true if [imeOptions] requests no personalized learning.
     */
    fun isNoLearning(imeOptions: Int): Boolean = (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0

    /**
     * Returns true if [inputType] is a URL or email field where autocorrection
     * should never modify the user's input.
     */
    fun isNonProseInput(inputType: Int): Boolean =
        (inputType and TYPE_MASK_CLASS) == TYPE_CLASS_TEXT &&
            (inputType and TYPE_MASK_VARIATION) in nonProseVariations

    /**
     * Returns true if [inputType] is a password field or a text field that asks for no suggestions.
     * In these fields the typed word, autocompletions and suggestions are not shown.
     */
    fun isSensitiveInput(inputType: Int): Boolean =
        isPasswordInput(inputType) ||
            ((inputType and TYPE_MASK_CLASS) == TYPE_CLASS_TEXT && (inputType and TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0)

    fun isPasswordInput(inputType: Int): Boolean {
        val inputClass = inputType and TYPE_MASK_CLASS
        val variation = inputType and TYPE_MASK_VARIATION
        return when (inputClass) {
            TYPE_CLASS_TEXT -> {
                variation in textPasswordVariations
            }

            TYPE_CLASS_NUMBER -> {
                variation == TYPE_NUMBER_VARIATION_PASSWORD
            }

            else -> {
                false
            }
        }
    }
}
