// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import java.util.Locale

/**
 * The letter case in which verbs and their conjugations are shown on the Conjugate screens.
 */
enum class ConjugationCase {
    LOWER,
    CAPITALIZED,
    UPPER,
    ;

    /**
     * Returns [text] in this case. Lower case keeps the text as it is stored, as the verb data is lower case.
     *
     * @param text The verb or conjugation to change.
     * @param locale The locale of the verb's language, for letters such as the Turkish dotted i.
     */
    fun apply(
        text: String,
        locale: Locale = Locale.ROOT,
    ): String =
        when (this) {
            LOWER -> text
            CAPITALIZED -> text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            UPPER -> text.uppercase(locale)
        }

    /**
     * The case after a single press of the Capitalize Conjugations Button,
     * which switches between lower case and capitalized.
     */
    fun next(): ConjugationCase = if (this == LOWER) CAPITALIZED else LOWER

    companion object {
        /**
         * The case of a search query: upper case when it has at least two letters and all are upper case,
         * capitalized when its first letter is upper case, and lower case otherwise.
         */
        fun fromQuery(query: String): ConjugationCase {
            val letters = query.filter { it.isLetter() }
            return when {
                letters.isEmpty() -> LOWER
                letters.length > 1 && letters.all { it.isUpperCase() } -> UPPER
                letters.first().isUpperCase() -> CAPITALIZED
                else -> LOWER
            }
        }

        /**
         * The case with the given [name], or lower case for an unknown or missing name.
         */
        fun fromName(name: String?): ConjugationCase = entries.firstOrNull { it.name == name } ?: LOWER

        /**
         * The locale for a language alias such as "DE", used to change the case of its verbs.
         */
        fun localeFor(languageAlias: String): Locale = Locale.forLanguageTag(languageAlias.lowercase(Locale.ROOT))
    }
}
