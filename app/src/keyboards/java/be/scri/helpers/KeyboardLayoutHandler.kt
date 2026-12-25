// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_DATETIME
import android.text.InputType.TYPE_CLASS_NUMBER
import android.text.InputType.TYPE_CLASS_PHONE
import android.text.InputType.TYPE_MASK_CLASS
import be.scri.BuildConfig
import be.scri.R
import be.scri.models.ScribeState

private const val DATA_SIZE_2 = 2
private const val DATA_SIZE_3 = 3

/**
 * Encapsulates keyboard XML layout resolution, symbol layout mapping,
 * keyboard width calculations, state-based layout XML selection, and view re-creation.
 */
class KeyboardLayoutHandler(
    private val ime: KeyboardIMEContext,
) {
    /**
     * Resolves the XML resource ID for the active keyboard layout.
     *
     * @return The XML layout resource ID.
     */
    fun getCurrentKeyboardLayoutXML(): Int =
        when (ime.keyboardMode) {
            ime.keyboardSymbols -> getPrimarySymbolKeyboardLayoutXML()
            ime.keyboardSymbolShift -> R.xml.keys_symbols_shift
            else -> getActiveLetterKeyboardLayoutXML()
        }

    /**
     * Resolves the letter keyboard XML for the current state. During [ScribeState.TRANSLATE],
     * switches to the configured translation source language's layout (matching Scribe-iOS).
     */
    fun getActiveLetterKeyboardLayoutXML(): Int =
        if (ime.currentState == ScribeState.TRANSLATE) {
            getTranslationSourceLayoutXML()
        } else {
            ime.getKeyboardLayoutXML()
        }

    /**
     * Resolves the letter keyboard XML for the active keyboard's translation source language,
     * falling back to the current keyboard's own layout when the source language matches or
     * is unrecognized.
     */
    fun getTranslationSourceLayoutXML(): Int {
        val sourceLanguage = PreferencesHelper.getTranslationSourceLanguage(ime.imeContext, ime.language)
        if (sourceLanguage.equals(ime.language, ignoreCase = true)) {
            return ime.getKeyboardLayoutXML()
        }
        val smallestWidthDp = ime.getImeResources().configuration.smallestScreenWidthDp
        val isTablet = smallestWidthDp >= TABLET_SMALLEST_WIDTH_DP
        val isPeriodAndCommaEnabled =
            PreferencesHelper.getEnablePeriodAndCommaABC(ime.imeContext, sourceLanguage) ||
                ime.isSearchBar()
        val isAccentCharacterDisabled =
            PreferencesHelper.getIsAccentCharacterDisabled(ime.imeContext, sourceLanguage)
        return resolveLetterLayoutXML(
            language = sourceLanguage,
            isTablet = isTablet,
            isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
            isAccentCharacterDisabled = isAccentCharacterDisabled,
        ) ?: ime.getKeyboardLayoutXML()
    }

    /**
     * Resolves the primary symbol or numeric layout XML resource ID.
     *
     * @return The XML layout resource ID.
     */
    fun getPrimarySymbolKeyboardLayoutXML(): Int =
        if (ime.isNumericKeyboardActive()) {
            R.xml.keys_numeric
        } else {
            R.xml.keys_symbols
        }

    /**
     * Determines which keyboard layout XML to use based on the current [ScribeState].
     *
     * @param state The current state of the Scribe keyboard.
     * @param isSubsequentArea true if this is for a secondary conjugation view.
     * @param dataSize The number of items to display, used to select an appropriate layout.
     * @return The resource ID of the keyboard layout XML.
     */
    fun getKeyboardLayoutForState(
        state: ScribeState,
        isSubsequentArea: Boolean = false,
        dataSize: Int = 0,
    ): Int =
        when (state) {
            ScribeState.SELECT_VERB_CONJUNCTION -> {
                ime.saveConjugateModeType(ime.language)
                if (!isSubsequentArea && dataSize == 0) {
                    ime.defaultConjugateLayoutXML
                } else {
                    when (dataSize) {
                        DATA_SIZE_2 -> R.xml.conjugate_view_2x1
                        DATA_SIZE_3 -> R.xml.conjugate_view_1x3
                        else -> R.xml.conjugate_view_2x2
                    }
                }
            }

            else -> {
                ime.getKeyboardLayoutXML()
            }
        }

    /**
     * Calculates the width of the keyboard container.
     *
     * @return The keyboard width in pixels.
     */
    fun getKeyboardWidth(): Int =
        if (ime.isFloatingMode) {
            val density = ime.getImeResources().displayMetrics.density
            val screenWidth = ime.getImeResources().displayMetrics.widthPixels
            val floatWidth = (320f * density).toInt()
            Math.min(floatWidth, (screenWidth * 0.85f).toInt())
        } else {
            ime.getImeResources().displayMetrics.widthPixels
        }

    /**
     * Re-instantiates the [KeyboardBase] and applies the updated shift state and layout.
     */
    fun recreateKeyboard() {
        if (!ime.isUiManagerInitialized) return

        val xmlId = getCurrentKeyboardLayoutXML()
        val currentShiftState = ime.keyboard?.mShiftState ?: SHIFT_OFF
        ime.keyboard =
            KeyboardBase(ime.imeContext, xmlId, ime.enterKeyType, getKeyboardWidth())
                .also {
                    it.setShifted(currentShiftState)
                    ime.keyboardView?.setKeyboard(it)
                }
        if (BuildConfig.DEBUG && ime.keyboardView?.mKeyboard != null) {
            check(ime.keyboard === ime.keyboardView?.mKeyboard) {
                "Invariant violated: ime.keyboard !== keyboardView.mKeyboard"
            }
        }

        if (xmlId == R.xml.keys_symbols) {
            val currencyLanguage =
                if (ime.currentState == ScribeState.TRANSLATE) {
                    PreferencesHelper.getTranslationSourceLanguage(ime.imeContext, ime.language)
                } else {
                    ime.language
                }
            ime.uiManager.setupCurrencySymbol(currencyLanguage)
        }
        ime.keyboardView?.invalidateAllKeys()
    }

    companion object {
        private const val TABLET_SMALLEST_WIDTH_DP = 600

        /**
         * Resolves the letter keyboard layout XML resource ID for [language], respecting
         * tablet, period/comma, and accent character preferences.
         *
         * @return The matching XML resource ID, or null if [language] is unsupported.
         */
        fun resolveLetterLayoutXML(
            language: String,
            isTablet: Boolean,
            isPeriodAndCommaEnabled: Boolean,
            isAccentCharacterDisabled: Boolean,
        ): Int? =
            when (language) {
                "English" -> {
                    resolveSimpleLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        tablet = R.xml.keys_letters_english_tablet,
                        withPeriodComma = R.xml.keys_letters_english,
                        withoutPeriodComma = R.xml.keys_letters_english_without_period_and_comma,
                    )
                }

                "French" -> {
                    resolveSimpleLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        tablet = R.xml.keys_letters_french_tablet,
                        withPeriodComma = R.xml.keys_letters_french,
                        withoutPeriodComma = R.xml.keys_letter_french_without_period_and_comma,
                    )
                }

                "German" -> {
                    resolveAccentedLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        isAccentCharacterDisabled = isAccentCharacterDisabled,
                        tablet = R.xml.keys_letters_german_tablet,
                        default = R.xml.keys_letters_german,
                        noPeriodComma = R.xml.keys_letter_german_without_period_and_comma,
                        noAccent = R.xml.keys_letter_german_without_accent_characters,
                        noAccentNoPeriodComma = R.xml.keys_letter_german_without_accent_characters_and_without_period_and_comma,
                    )
                }

                "Italian" -> {
                    resolveSimpleLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        tablet = R.xml.keys_letters_italian_tablet,
                        withPeriodComma = R.xml.keys_letters_italian,
                        withoutPeriodComma = R.xml.keys_letter_italian_without_period_and_comma,
                    )
                }

                "Portuguese" -> {
                    resolveSimpleLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        tablet = R.xml.keys_letters_portuguese_tablet,
                        withPeriodComma = R.xml.keys_letters_portuguese,
                        withoutPeriodComma = R.xml.keys_letters_portuguese_without_period_and_comma,
                    )
                }

                "Russian" -> {
                    resolveSimpleLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        tablet = R.xml.keys_letters_russian_tablet,
                        withPeriodComma = R.xml.keys_letters_russian,
                        withoutPeriodComma = R.xml.keys_letters_russian_without_period_and_comma,
                    )
                }

                "Spanish" -> {
                    resolveAccentedLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        isAccentCharacterDisabled = isAccentCharacterDisabled,
                        tablet = R.xml.keys_letters_spanish_tablet,
                        default = R.xml.keys_letters_spanish,
                        noPeriodComma = R.xml.keys_letter_spanish_without_period_and_comma,
                        noAccent = R.xml.keys_letter_spanish_without_accent_character,
                        noAccentNoPeriodComma = R.xml.keys_letter_spanish_without_accent_characters_and_without_period_and_comma,
                    )
                }

                "Swedish" -> {
                    resolveAccentedLayoutXML(
                        isTablet = isTablet,
                        isPeriodAndCommaEnabled = isPeriodAndCommaEnabled,
                        isAccentCharacterDisabled = isAccentCharacterDisabled,
                        tablet = R.xml.keys_letters_swedish_tablet,
                        default = R.xml.keys_letters_swedish,
                        noPeriodComma = R.xml.keys_letter_swedish_without_period_and_comma,
                        noAccent = R.xml.keys_letter_swedish_without_accent_characters,
                        noAccentNoPeriodComma = R.xml.keys_letter_swedish_without_accent_characters_and_without_period_and_comma,
                    )
                }

                else -> {
                    null
                }
            }

        private fun resolveSimpleLayoutXML(
            isTablet: Boolean,
            isPeriodAndCommaEnabled: Boolean,
            tablet: Int,
            withPeriodComma: Int,
            withoutPeriodComma: Int,
        ): Int =
            when {
                isTablet -> tablet
                isPeriodAndCommaEnabled -> withPeriodComma
                else -> withoutPeriodComma
            }

        @Suppress("LongParameterList")
        private fun resolveAccentedLayoutXML(
            isTablet: Boolean,
            isPeriodAndCommaEnabled: Boolean,
            isAccentCharacterDisabled: Boolean,
            tablet: Int,
            default: Int,
            noPeriodComma: Int,
            noAccent: Int,
            noAccentNoPeriodComma: Int,
        ): Int =
            when {
                isTablet -> tablet
                isAccentCharacterDisabled && !isPeriodAndCommaEnabled -> noAccentNoPeriodComma
                !isAccentCharacterDisabled && isPeriodAndCommaEnabled -> default
                isAccentCharacterDisabled && isPeriodAndCommaEnabled -> noAccent
                else -> noPeriodComma
            }

        /**
         * Returns true if the given [inputType] requires a numeric keyboard layout.
         */
        fun shouldUseNumericKeyboard(inputType: Int): Boolean =
            when (inputType and TYPE_MASK_CLASS) {
                TYPE_CLASS_NUMBER, TYPE_CLASS_DATETIME, TYPE_CLASS_PHONE -> true
                else -> false
            }

        /**
         * Returns the appropriate keyboard layout XML resource ID for the given [inputType].
         * Falls back to [letterKeyboardLayoutXML] when a numeric layout is not required.
         */
        fun getKeyboardLayoutXMLForInputType(
            inputType: Int,
            letterKeyboardLayoutXML: Int,
        ): Int =
            if (shouldUseNumericKeyboard(inputType)) {
                R.xml.keys_numeric
            } else {
                letterKeyboardLayoutXML
            }
    }
}
