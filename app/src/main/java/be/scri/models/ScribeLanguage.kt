// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.models

import be.scri.R

/**
 * Represents the supported languages in Scribe.
 *
 * @property displayName The human-readable name of the language (e.g., "English").
 * @property isoCode The two-letter ISO code for the language (e.g., "EN").
 * @property defaultLayout The default keyboard layout (e.g., "QWERTY", "AZERTY", "QWERTZ", "ЙЦУКЕН").
 * @property localizedNameRes The Scribe-i18n string for the language's localized name.
 */
enum class ScribeLanguage(
    val displayName: String,
    val isoCode: String,
    val defaultLayout: String,
    val localizedNameRes: Int,
) {
    ENGLISH("English", "EN", "QWERTY", R.string.i18n_app__global_english),
    FRENCH("French", "FR", "AZERTY", R.string.i18n_app__global_french),
    GERMAN("German", "DE", "QWERTZ", R.string.i18n_app__global_german),
    ITALIAN("Italian", "IT", "QWERTY", R.string.i18n_app__global_italian),
    PORTUGUESE("Portuguese", "PT", "QWERTY", R.string.i18n_app__global_portuguese),
    RUSSIAN("Russian", "RU", "ЙЦУКЕН", R.string.i18n_app__global_russian),
    SPANISH("Spanish", "ES", "QWERTY", R.string.i18n_app__global_spanish),
    SWEDISH("Swedish", "SV", "QWERTY", R.string.i18n_app__global_swedish),
    ;

    companion object {
        /**
         * Resolves a [ScribeLanguage] from a display name, ISO code, or string representation.
         * Case-insensitive matching. Defaults to [ENGLISH] if not found.
         *
         * @param value The string name or code to parse.
         * @return The matching [ScribeLanguage], or [ENGLISH] as fallback.
         */
        fun fromString(value: String?): ScribeLanguage {
            if (value.isNullOrBlank()) return ENGLISH
            val trimmed = value.trim()
            return entries.firstOrNull { lang ->
                lang.displayName.equals(trimmed, ignoreCase = true) ||
                    lang.isoCode.equals(trimmed, ignoreCase = true) ||
                    lang.name.equals(trimmed, ignoreCase = true)
            } ?: ENGLISH
        }

        /**
         * Resolves a [ScribeLanguage] from a display name (e.g., "English", "French").
         */
        fun fromDisplayName(displayName: String?): ScribeLanguage = fromString(displayName)

        /**
         * Resolves a [ScribeLanguage] from a two-letter ISO code (e.g., "EN", "FR").
         */
        fun fromIsoCode(isoCode: String?): ScribeLanguage = fromString(isoCode)

        /**
         * Returns the localized name resource for [isoCode], or null when Scribe has no such language.
         * Unlike [fromIsoCode], an unknown code is not treated as English.
         */
        fun nameResForIsoCode(isoCode: String?): Int? {
            if (isoCode.isNullOrBlank()) return null
            return entries
                .firstOrNull { it.isoCode.equals(isoCode.trim(), ignoreCase = true) }
                ?.localizedNameRes
        }

        /**
         * Returns the localized name for [isoCode], or the uppercase code when the language is unknown.
         */
        fun localizedNameOrCode(
            isoCode: String,
            localizedName: (Int) -> String,
        ): String = nameResForIsoCode(isoCode)?.let(localizedName) ?: isoCode.uppercase()
    }
}
