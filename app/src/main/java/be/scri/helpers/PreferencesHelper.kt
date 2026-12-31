// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import android.content.Context.MODE_PRIVATE
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import be.scri.models.ScribeLanguage

/**
 * A helper to facilitate setting preferences for individual language keyboards.
 */
@Suppress("TooManyFunctions")
object PreferencesHelper {
    const val SCRIBE_PREFS = "app_preferences"
    private const val PERIOD_ON_DOUBLE_TAP = "period_on_double_tap"
    private const val AUTO_SPACE_AFTER_PUNCTUATION = "auto_space_after_punctuation"
    private const val VIBRATE_ON_KEYPRESS = "vibrate_on_keypress"
    private const val SOUND_ON_KEYPRESS = "sound_on_keypress"
    private const val SHOW_POPUP_ON_KEYPRESS = "show_popup_on_keypress"
    private const val PERIOD_AND_COMMA = "period_and_comma"
    private const val SHOW_NUMBER_ROW = "show_number_row"
    private const val TRANSLATION_SOURCE = "translation_source"
    private const val EMOJI_SUGGESTIONS = "emoji_suggestions"
    private const val DISABLE_ACCENT_CHARACTER = "disable_accent_character"
    private const val WORD_BY_WORD_DELETION = "word_by_word_deletion"
    private const val DEFAULT_CURRENCY = "default_currency"
    private const val DEFAULT_KEYBOARD_LAYOUT = "default_keyboard_layout"
    private const val HOLD_FOR_ALT_KEYS = "hold_for_alt_keys"
    private const val INCREASE_TEXT_SIZE = "increase_text_size"
    private const val REGULARLY_CHECK_FOR_DATA_UPDATES = "regularly_check_for_data_updates"
    private const val LAST_NOTIFIED_DATA_UPDATE_PREFIX = "last_notified_data_update_"
    const val CLIPBOARD_ENABLED = "clipboard_enabled"
    const val CLIPBOARD_DEFAULTS_SEEDED = "clipboard_defaults_seeded"

    /**
     * The currencies offered in the default currency setting, mapped to the symbol the currency key types.
     */
    val CURRENCY_SYMBOLS: Map<String, String> =
        mapOf(
            "Dollar" to "$",
            "Euro" to "€",
            "Krona" to "kr",
            "Pound" to "£",
            "Real" to "R$",
            "Rouble" to "₽",
            "Rupee" to "₹",
            "Won" to "₩",
            "Yen" to "¥",
        )

    /**
     * Sets the translation source language for a given language.
     *
     * @param context The application context.
     * @param language The language for which to set the translation source.
     * @param translationSource The source language to set for translation.
     */
    fun setTranslationSourceLanguage(
        context: Context,
        language: String,
        translationSource: String,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putString(getLanguageSpecificPreferenceKey(TRANSLATION_SOURCE, language), translationSource) }
    }

    /**
     * Retrieves the translation source language for a given language.
     *
     * @param context The application context.
     * @param language The language for which to get the translation source.
     *
     * @return The translation source language.
     */
    fun getTranslationSourceLanguage(
        context: Context,
        language: String,
    ): String {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getString(
            getLanguageSpecificPreferenceKey(TRANSLATION_SOURCE, language),
            "English",
        ) ?: "English"
    }

    /**
     * Generates a language-specific preference key for storing preferences.
     *
     * @param key The base key.
     * @param language The language for which to generate the preference key.
     *
     * @return The generated language-specific preference key.
     */
    fun getLanguageSpecificPreferenceKey(
        key: String,
        language: String,
    ): String = "${key}_$language"

    /**
     * Sets the preference for enabling or disabling the period on spacebar double tap.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldEnablePeriodOnSpaceBarDoubleTap Whether to enable or disable the feature.
     */
    fun setPeriodOnSpaceBarDoubleTapPreference(
        context: Context,
        language: String,
        shouldEnablePeriodOnSpaceBarDoubleTap: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(
                getLanguageSpecificPreferenceKey(PERIOD_ON_DOUBLE_TAP, language),
                shouldEnablePeriodOnSpaceBarDoubleTap,
            )
        }
    }

    /**
     * Sets the preference for enabling or disabling auto spacing after punctuation.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldEnableAutoSpaceAfterPunctuation Whether to enable or disable the feature.
     */
    fun setAutoSpaceAfterPunctuationPreference(
        context: Context,
        language: String,
        shouldEnableAutoSpaceAfterPunctuation: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(
                getLanguageSpecificPreferenceKey(AUTO_SPACE_AFTER_PUNCTUATION, language),
                shouldEnableAutoSpaceAfterPunctuation,
            )
        }
    }

    /**
     * Sets the preference for disabling or enabling accent characters for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldDisableAccentCharacter Whether to disable or enable accent characters.
     */
    fun setAccentCharacterPreference(
        context: Context,
        language: String,
        shouldDisableAccentCharacter: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(
                getLanguageSpecificPreferenceKey(DISABLE_ACCENT_CHARACTER, language),
                shouldDisableAccentCharacter,
            )
        }
    }

    /**
     * Sets the preference for enabling or disabling emoji auto-suggestions for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldShowEmojiSuggestions Whether to show or hide emoji suggestions.
     */
    fun setEmojiAutoSuggestionsPreference(
        context: Context,
        language: String,
        shouldShowEmojiSuggestions: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(EMOJI_SUGGESTIONS, language), shouldShowEmojiSuggestions)
        }
    }

    /**
     * Sets the preference for enabling or disabling period and comma on the ABC keyboard layout for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldEnablePeriodAndComma Whether to enable or disable the period and comma feature.
     */
    fun setCommaAndPeriodPreference(
        context: Context,
        language: String,
        shouldEnablePeriodAndComma: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(PERIOD_AND_COMMA, language), shouldEnablePeriodAndComma)
        }
    }

    /**
     * Sets whether a dedicated number row is shown above the letter keys for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param showNumberRow Whether to show the dedicated number row.
     */
    fun setShowNumberRowPreference(
        context: Context,
        language: String,
        showNumberRow: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(SHOW_NUMBER_ROW, language), showNumberRow)
        }
    }

    /**
     * Returns whether a dedicated number row is shown above the letter keys for a language.
     *
     * @param context The application context.
     * @param language The language for which to read the preference.
     * @return `true` if the number row is enabled, `false` otherwise.
     */
    fun getIsNumberRowEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getBoolean(getLanguageSpecificPreferenceKey(SHOW_NUMBER_ROW, language), false)
    }

    /**
     * Sets the preference for enabling or disabling vibration on keypress for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldVibrateOnKeypress Whether to enable or disable vibration on keypress.
     */
    fun setVibrateOnKeypress(
        context: Context,
        language: String,
        shouldVibrateOnKeypress: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(VIBRATE_ON_KEYPRESS, language), shouldVibrateOnKeypress)
        }
    }

    fun setSoundOnKeypress(
        context: Context,
        language: String,
        shouldSoundOnKeypress: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(SOUND_ON_KEYPRESS, language), shouldSoundOnKeypress)
        }
    }

    /**
     * Sets the preference for showing or hiding the popup on keypress for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldShowPopupOnKeypress Whether to show or hide the popup on keypress.
     */
    fun setShowPopupOnKeypress(
        context: Context,
        language: String,
        shouldShowPopupOnKeypress: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(SHOW_POPUP_ON_KEYPRESS, language), shouldShowPopupOnKeypress)
        }
    }

    /**
     * Sets the preference for enabling or disabling word-by-word deletion for a language.
     *
     * @param context The application context.
     * @param language The language for which to set the preference.
     * @param shouldEnableWordByWordDeletion Whether to enable or disable word-by-word deletion.
     */
    fun setWordByWordDeletionPreference(
        context: Context,
        language: String,
        shouldEnableWordByWordDeletion: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(
                getLanguageSpecificPreferenceKey(WORD_BY_WORD_DELETION, language),
                shouldEnableWordByWordDeletion,
            )
        }
    }

    /**
     * Sets the preference for enabling or disabling light/dark mode.
     *
     * @param context The application context.
     * @param darkMode Whether to enable or disable dark mode.
     */
    fun setLightDarkModePreference(
        context: Context,
        darkMode: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean("dark_mode", darkMode)
        }
    }

    /**
     * Retrieves the user's dark mode preference.
     *
     * @param context The application context.
     *
     * @return The dark mode setting as an integer value (AppCompatDelegate.MODE_NIGHT_YES or MODE_NIGHT_NO).
     */
    fun getUserDarkModePreference(context: Context): Int {
        val isUserDarkMode = getIsDarkModeOrNot(context)
        return if (isUserDarkMode) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
    }

    /**
     * Retrieves whether accent characters are disabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if accent characters are disabled, false otherwise.
     */
    fun getIsAccentCharacterDisabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isAccentCharacterDisabled =
            sharedPref.getBoolean(getLanguageSpecificPreferenceKey(DISABLE_ACCENT_CHARACTER, language), false)
        return isAccentCharacterDisabled
    }

    /**
     * Retrieves whether the preview feature is enabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if the preview feature is enabled, false otherwise.
     */
    fun isShowPopupOnKeypressEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isPreviewEnabled =
            sharedPref.getBoolean(getLanguageSpecificPreferenceKey(SHOW_POPUP_ON_KEYPRESS, language), true)
        return isPreviewEnabled
    }

    /**
     * Retrieves whether vibration on key press is enabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if vibration on key press is enabled, false otherwise.
     */
    fun getIsVibrateEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isPreviewEnabled =
            sharedPref.getBoolean(getLanguageSpecificPreferenceKey(VIBRATE_ON_KEYPRESS, language), true)
        return isPreviewEnabled
    }

    fun getIsSoundEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isSoundEnabled =
            sharedPref.getBoolean(getLanguageSpecificPreferenceKey(SOUND_ON_KEYPRESS, language), false)
        return isSoundEnabled
    }

    /**
     * Retrieves whether period and comma are enabled on the ABC keyboard layout for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if period and comma are enabled, false otherwise.
     */
    fun getEnablePeriodAndCommaABC(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isEnabledPeriodAndCommaABC =
            sharedPref.getBoolean(getLanguageSpecificPreferenceKey(PERIOD_AND_COMMA, language), true)
        return isEnabledPeriodAndCommaABC
    }

    /**
     * Retrieves whether period after double tap on space enabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if double tap on space enabled for a given language, false otherwise.
     */
    fun getEnablePeriodOnSpaceBarDoubleTap(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        return sharedPref.getBoolean(getLanguageSpecificPreferenceKey(PERIOD_ON_DOUBLE_TAP, language), true)
    }

    /**
     * Retrieves whether auto spacing after punctuation is enabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if auto spacing after punctuation is enabled, false otherwise.
     */
    fun getAutoSpaceAfterPunctuationPreference(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        return sharedPref.getBoolean(getLanguageSpecificPreferenceKey(AUTO_SPACE_AFTER_PUNCTUATION, language), true)
    }

    /**
     * Retrieves whether dark mode is enabled based on user preferences or system settings.
     *
     * @param context The application context.
     *
     * @return true if dark mode is enabled, false otherwise.
     */
    fun getIsDarkModeOrNot(context: Context): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val currentNightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isSystemDarkMode = currentNightMode == Configuration.UI_MODE_NIGHT_YES

        val lastSystemTheme = sharedPref.getBoolean("last_system_dark_mode", isSystemDarkMode)
        var isUserDarkMode = sharedPref.getBoolean("dark_mode", isSystemDarkMode)

        if (!sharedPref.contains("last_system_dark_mode") || lastSystemTheme != isSystemDarkMode) {
            isUserDarkMode = isSystemDarkMode
            sharedPref
                .edit()
                .putBoolean("dark_mode", isUserDarkMode)
                .putBoolean("last_system_dark_mode", isSystemDarkMode)
                .apply()
        }

        return isUserDarkMode
    }

    /**
     * Retrieves whether emoji suggestions are enabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if emoji suggestions are enabled, false otherwise.
     */
    fun getIsEmojiSuggestionsEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isEnabled = sharedPref.getBoolean(getLanguageSpecificPreferenceKey(EMOJI_SUGGESTIONS, language), true)
        return isEnabled
    }

    /**
     * Retrieves whether word-by-word deletion is enabled for a given language.
     *
     * @param context The application context.
     * @param language The language for which to check the preference.
     *
     * @return true if word-by-word deletion is enabled, false otherwise.
     */
    fun getIsWordByWordDeletionEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        val isEnabled = sharedPref.getBoolean(getLanguageSpecificPreferenceKey(WORD_BY_WORD_DELETION, language), false)
        return isEnabled
    }

    /**
     * Retrieves the preferred translation language for a given language.
     *
     * @param context The application context.
     * @param language The language for which to get the preferred translation language.
     *
     * @return The preferred translation language.
     * */
    fun getPreferredTranslationLanguage(
        context: Context,
        language: String,
    ): String? {
        val prefs = context.getSharedPreferences(SCRIBE_PREFS, MODE_PRIVATE)
        return prefs.getString(
            getLanguageSpecificPreferenceKey(TRANSLATION_SOURCE, language),
            "English",
        )
    }

    /**
     * Sets the default currency symbol preference for a specific language.
     *
     * @param context The application context.
     * @param language The language for which to set the currency preference.
     * @param currencyName The name of the currency (e.g., "Dollar", "Euro").
     */
    fun setDefaultCurrencySymbol(
        context: Context,
        language: String,
        currencyName: String,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putString(getLanguageSpecificPreferenceKey(DEFAULT_CURRENCY, language), currencyName)
        }
    }

    /**
     * Retrieves the default currency symbol preference for a specific language.
     *
     * @param context The application context.
     * @param language The language for which to get the currency preference.
     *
     * @return The currency symbol (e.g., "$", "€").
     */
    fun getDefaultCurrencySymbol(
        context: Context,
        language: String,
    ): String = CURRENCY_SYMBOLS.getValue(getDefaultCurrencyName(context, language))

    /**
     * Retrieves the default currency name preference for a specific language.
     * If the user has not chosen one, or the saved one is not an option, the language's own currency is returned.
     *
     * @param context The application context.
     * @param language The language for which to get the currency preference.
     *
     * @return The currency name (e.g., "Dollar", "Euro").
     */
    fun getDefaultCurrencyName(
        context: Context,
        language: String,
    ): String {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        val languageDefault = getLanguageDefaultCurrencyName(language)
        val savedCurrency = sharedPref.getString(getLanguageSpecificPreferenceKey(DEFAULT_CURRENCY, language), null)
        return savedCurrency?.takeIf { it in CURRENCY_SYMBOLS } ?: languageDefault
    }

    /**
     * Returns the currency a keyboard uses before the user chooses one.
     *
     * @param language The keyboard language (e.g., "German").
     *
     * @return The currency name (e.g., "Euro"), a key of [CURRENCY_SYMBOLS].
     */
    fun getLanguageDefaultCurrencyName(language: String): String =
        when (ScribeLanguage.fromString(language)) {
            ScribeLanguage.FRENCH, ScribeLanguage.GERMAN, ScribeLanguage.ITALIAN -> "Euro"
            ScribeLanguage.PORTUGUESE -> "Real"
            ScribeLanguage.RUSSIAN -> "Rouble"
            ScribeLanguage.SWEDISH -> "Krona"
            ScribeLanguage.ENGLISH, ScribeLanguage.SPANISH -> "Dollar"
        }

    /**
     * Retrieves the default keyboard layout preference for a specific language.
     *
     * @param context The application context.
     * @param language The language for which to get the keyboard layout preference.
     *
     * @return The default keyboard layout (e.g., "QWERTY", "AZERTY", "QWERTZ", "ЙЦУКЕН").
     */
    fun getDefaultKeyboardLayout(
        context: Context,
        language: String,
    ): String {
        val defaultLayout = ScribeLanguage.fromDisplayName(language).defaultLayout
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getString(
            getLanguageSpecificPreferenceKey(DEFAULT_KEYBOARD_LAYOUT, language),
            defaultLayout,
        ) ?: defaultLayout
    }

    /**
     * Sets the default keyboard layout preference for a specific language.
     *
     * @param context The application context.
     * @param language The language for which to set the keyboard layout preference.
     * @param layout The layout name (e.g., "QWERTY", "AZERTY").
     */
    fun setDefaultKeyboardLayout(
        context: Context,
        language: String,
        layout: String,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putString(getLanguageSpecificPreferenceKey(DEFAULT_KEYBOARD_LAYOUT, language), layout)
        }
    }

    /**
     * Sets the state of hold key style for a specific language.
     *
     * @param context The application context.
     * @param language The language for which to get the currency preference.
     * @param holdForAltKeys Whether to disable swipe selection on hold key.
     */
    fun setHoldKeyStyle(
        context: Context,
        language: String,
        holdForAltKeys: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit {
            putBoolean(getLanguageSpecificPreferenceKey(HOLD_FOR_ALT_KEYS, language), holdForAltKeys)
        }
    }

    /**
     * Retrieves the state of hold key style for a specific language.
     *
     * @param context The application context.
     * @param language The language for which to get the currency preference.
     *
     * @return The state of hold key style.
     */
    fun getHoldKeyStyle(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getBoolean(getLanguageSpecificPreferenceKey(HOLD_FOR_ALT_KEYS, language), true)
    }

    /**
     * Resets the application hints, marking them as not shown in the shared preferences.
     *
     * @param context The context used to access shared preferences.
     */
    fun resetHints(context: Context) {
        val sharedPref = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putBoolean("hint_shown_main", false)
            putBoolean("hint_shown_settings", false)
            putBoolean("hint_shown_about", false)
            apply()
        }
    }

    /** Saves the user's "Increase Text Size" preference.
     *
     * @param context The application context used to access SharedPreferences.
     * @param increaseTextSize `true` to enable larger text size, `false` to use default size.
     */
    fun setIncreaseTextSizePreference(
        context: Context,
        increaseTextSize: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        sharedPref.edit { putBoolean(INCREASE_TEXT_SIZE, increaseTextSize) }
    }

    /**
     * Retrieves the user's "Increase Text Size" preference.
     *
     * @param context The application context used to access SharedPreferences.
     * @return `true` if larger text size is enabled, `false` otherwise.
     */
    fun getIncreaseTextSizePreference(context: Context): Boolean {
        val sharedPref = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        return sharedPref.getBoolean(INCREASE_TEXT_SIZE, false)
    }

    /**
     * Saves whether this install should check for new language data in the background.
     * The default is off. The check notifies the user and does not download the data.
     */
    fun setRegularlyCheckForDataUpdates(
        context: Context,
        enabled: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putBoolean(REGULARLY_CHECK_FOR_DATA_UPDATES, enabled) }
    }

    /**
     * Returns whether background data checks are enabled. Missing values are off.
     */
    fun getRegularlyCheckForDataUpdates(context: Context): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getBoolean(REGULARLY_CHECK_FOR_DATA_UPDATES, false)
    }

    /**
     * Saves the server date of the data update the user was last notified about for [languageCode].
     * It keeps a pending update from being announced again every month.
     */
    fun setLastNotifiedDataUpdate(
        context: Context,
        languageCode: String,
        serverDate: String,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putString("$LAST_NOTIFIED_DATA_UPDATE_PREFIX$languageCode", serverDate) }
    }

    /**
     * Returns the server date of the data update last announced for [languageCode], or null if none was.
     */
    fun getLastNotifiedDataUpdate(
        context: Context,
        languageCode: String,
    ): String? {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getString("$LAST_NOTIFIED_DATA_UPDATE_PREFIX$languageCode", null)
    }

    /** Saves the user's "Clipboard Enabled" preference.
     *
     * @param context The application context used to access SharedPreferences.
     * @param enabled `true` to enable the clipboard feature, `false` to disable it.
     */
    fun setClipboardEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        sharedPref.edit { putBoolean(CLIPBOARD_ENABLED, enabled) }
    }

    /**
     * Retrieves the user's "Clipboard Enabled" preference.
     *
     * @param context The application context used to access SharedPreferences.
     * @return `true` if the clipboard feature is enabled (default), `false` otherwise.
     */
    fun getIsClipboardEnabled(context: Context): Boolean {
        val sharedPref = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        return sharedPref.getBoolean(CLIPBOARD_ENABLED, true)
    }

    /**
     * Saves whether default onboarding clips have been seeded into the clipboard.
     *
     * @param context The application context used to access SharedPreferences.
     * @param seeded `true` if the default clips have already been seeded, `false` otherwise.
     */
    fun setClipboardDefaultsSeeded(
        context: Context,
        seeded: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putBoolean(CLIPBOARD_DEFAULTS_SEEDED, seeded) }
    }

    /**
     * Retrieves whether default onboarding clips have been seeded into the clipboard.
     *
     * @param context The application context used to access SharedPreferences.
     * @return `true` if the default clips have been seeded, `false` otherwise.
     */
    fun getIsClipboardDefaultsSeeded(context: Context): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getBoolean(CLIPBOARD_DEFAULTS_SEEDED, false)
    }

    // MARK: Floating Keyboard Preferences

    private const val FLOATING_MODE_ENABLED = "floating_mode_enabled"
    private const val FLOATING_X = "floating_x"
    private const val FLOATING_Y = "floating_y"
    private const val FLOATING_SCALE = "floating_scale"
    private const val FLOATING_SCALE_X = "floating_scale_x"
    private const val FLOATING_SCALE_Y = "floating_scale_y"

    fun setIsFloatingModeEnabled(
        context: Context,
        language: String,
        enabled: Boolean,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putBoolean(getLanguageSpecificPreferenceKey(FLOATING_MODE_ENABLED, language), enabled) }
    }

    fun getIsFloatingModeEnabled(
        context: Context,
        language: String,
    ): Boolean {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getBoolean(getLanguageSpecificPreferenceKey(FLOATING_MODE_ENABLED, language), false)
    }

    fun setFloatingX(
        context: Context,
        language: String,
        x: Float,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putFloat(getLanguageSpecificPreferenceKey(FLOATING_X, language), x) }
    }

    fun getFloatingX(
        context: Context,
        language: String,
    ): Float {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getFloat(getLanguageSpecificPreferenceKey(FLOATING_X, language), 0f)
    }

    fun setFloatingY(
        context: Context,
        language: String,
        y: Float,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putFloat(getLanguageSpecificPreferenceKey(FLOATING_Y, language), y) }
    }

    fun getFloatingY(
        context: Context,
        language: String,
    ): Float {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getFloat(getLanguageSpecificPreferenceKey(FLOATING_Y, language), 0f)
    }

    fun setFloatingScale(
        context: Context,
        language: String,
        scale: Float,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putFloat(getLanguageSpecificPreferenceKey(FLOATING_SCALE, language), scale) }
    }

    fun getFloatingScale(
        context: Context,
        language: String,
    ): Float {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        return sharedPref.getFloat(getLanguageSpecificPreferenceKey(FLOATING_SCALE, language), 1.0f)
    }

    fun setFloatingScaleX(
        context: Context,
        language: String,
        scaleX: Float,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putFloat(getLanguageSpecificPreferenceKey(FLOATING_SCALE_X, language), scaleX) }
    }

    fun getFloatingScaleX(
        context: Context,
        language: String,
    ): Float {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        val defaultScale = getFloatingScale(context, language)
        return sharedPref.getFloat(getLanguageSpecificPreferenceKey(FLOATING_SCALE_X, language), defaultScale)
    }

    fun setFloatingScaleY(
        context: Context,
        language: String,
        scaleY: Float,
    ) {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPref.edit { putFloat(getLanguageSpecificPreferenceKey(FLOATING_SCALE_Y, language), scaleY) }
    }

    fun getFloatingScaleY(
        context: Context,
        language: String,
    ): Float {
        val sharedPref = context.getSharedPreferences(SCRIBE_PREFS, Context.MODE_PRIVATE)
        val defaultScale = getFloatingScale(context, language)
        return sharedPref.getFloat(getLanguageSpecificPreferenceKey(FLOATING_SCALE_Y, language), defaultScale)
    }

    fun updateKeyboardIndex(
        context: Context,
        prefKey: String,
        delta: Int,
    ): Int {
        val prefs = context.getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)
        val current = prefs.getInt(prefKey, 0)
        val newValue = current + delta
        prefs.edit { putInt(prefKey, newValue) }
        return newValue
    }
}
