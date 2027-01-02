// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import be.scri.R
import be.scri.helpers.PreferencesHelper
import be.scri.ui.common.ScribeBaseScreen
import be.scri.ui.common.components.ItemCardContainerWithTitle
import be.scri.ui.models.ScribeItem
import be.scri.ui.models.ScribeItemList

/**
 * Data class to hold layout settings state and callbacks
 */
private data class LayoutSettings(
    val language: String,
    val togglePeriodAndCommaState: Boolean,
    val onTogglePeriodAndComma: (Boolean) -> Unit,
    val toggleShowNumberRowState: Boolean,
    val onToggleShowNumberRow: (Boolean) -> Unit,
    val toggleDisableAccentCharacter: Boolean,
    val onToggleDisableAccentCharacter: (Boolean) -> Unit,
    val onCurrencySelect: () -> Unit,
    val onDefaultLayoutSelect: () -> Unit = {},
    val defaultLayout: String? = null,
    val defaultCurrencySymbol: String? = null,
)

/**
 * Data class to hold functionality settings state and callbacks
 */
private data class FunctionalitySettings(
    val periodOnDoubleTapState: Boolean,
    val onTogglePeriodOnDoubleTap: (Boolean) -> Unit,
    val autoSpaceAfterPunctuationState: Boolean,
    val onToggleAutoSpaceAfterPunctuation: (Boolean) -> Unit,
    val emojiSuggestionsState: Boolean,
    val onToggleEmojiSuggestions: (Boolean) -> Unit,
    val clipboardEnabledState: Boolean,
    val onToggleClipboardEnabled: (Boolean) -> Unit,
    val togglePopUpOnKeyPress: Boolean,
    val onTogglePopUpOnKeyPress: (Boolean) -> Unit,
    val toggleVibrateOnKeyPress: Boolean,
    val onToggleVibrateOnKeyPress: (Boolean) -> Unit,
    val toggleSoundOnKeyPress: Boolean,
    val onToggleSoundOnKeyPress: (Boolean) -> Unit,
    val wordByWordDeletionState: Boolean,
    val onToggleWordByWordDeletion: (Boolean) -> Unit,
    val holdForAltKeysState: Boolean,
    val onToggleHoldForAltKeys: (Boolean) -> Unit,
)

/**
 * The settings sub menu page for languages that allows for customization of language keyboard interfaces.
 */
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun LanguageSettingsScreen(
    language: String,
    onBackNavigation: () -> Unit,
    onTranslationLanguageSelect: () -> Unit,
    onCurrencySelect: () -> Unit,
    modifier: Modifier = Modifier,
    onDefaultLayoutSelect: () -> Unit = {},
) {
    val context = LocalContext.current

    val scrollState = rememberScrollState()

    val periodOnDoubleTapState =
        remember {
            mutableStateOf(
                PreferencesHelper.getEnablePeriodOnSpaceBarDoubleTap(context, language),
            )
        }

    val autoSpaceAfterPunctuationState =
        remember {
            mutableStateOf(
                PreferencesHelper.getAutoSpaceAfterPunctuationPreference(context, language),
            )
        }

    val emojiSuggestionsState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsEmojiSuggestionsEnabled(context, language),
            )
        }

    val disableAccentCharacterState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsAccentCharacterDisabled(context, language),
            )
        }

    val popupOnKeyPressState =
        remember {
            mutableStateOf(
                PreferencesHelper.isShowPopupOnKeypressEnabled(context, language),
            )
        }

    val vibrateOnKeyPressState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsVibrateEnabled(context, language),
            )
        }

    val soundOnKeyPressState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsSoundEnabled(context, language),
            )
        }

    val periodAndCommaState =
        remember {
            mutableStateOf(
                PreferencesHelper.getEnablePeriodAndCommaABC(context, language),
            )
        }

    val showNumberRowState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsNumberRowEnabled(context, language),
            )
        }

    val wordByWordDeletionState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsWordByWordDeletionEnabled(context, language),
            )
        }

    val holdForAltKeysState =
        remember {
            mutableStateOf(
                PreferencesHelper.getHoldKeyStyle(context, language),
            )
        }

    val clipboardEnabledState =
        remember {
            mutableStateOf(
                PreferencesHelper.getIsClipboardEnabled(context),
            )
        }

    val lifecycleOwner = LocalLifecycleOwner.current

    val translationSourceLanguageState =
        remember {
            mutableStateOf(
                PreferencesHelper.getTranslationSourceLanguage(context, language),
            )
        }

    val defaultLayoutState =
        remember {
            mutableStateOf(
                PreferencesHelper.getDefaultKeyboardLayout(context, language),
            )
        }

    val defaultCurrencySymbolState =
        remember {
            mutableStateOf(
                PreferencesHelper.getDefaultCurrencySymbol(context, language),
            )
        }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    translationSourceLanguageState.value =
                        PreferencesHelper.getTranslationSourceLanguage(context, language)
                    defaultLayoutState.value =
                        PreferencesHelper.getDefaultKeyboardLayout(context, language)
                    defaultCurrencySymbolState.value =
                        PreferencesHelper.getDefaultCurrencySymbol(context, language)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val translationSourceLanguageList =
        ScribeItemList(
            items =
                getTranslationSourceLanguageListData(
                    translationSourceLanguage = translationSourceLanguageState.value,
                ) {
                    onTranslationLanguageSelect()
                },
        )

    val layoutList =
        ScribeItemList(
            items =
                getLayoutListData(
                    LayoutSettings(
                        language = language,
                        togglePeriodAndCommaState = periodAndCommaState.value,
                        onTogglePeriodAndComma = { shouldDisablePeriodAndComma ->
                            periodAndCommaState.value = shouldDisablePeriodAndComma
                            PreferencesHelper.setCommaAndPeriodPreference(
                                context,
                                language,
                                shouldDisablePeriodAndComma,
                            )
                        },
                        toggleShowNumberRowState = showNumberRowState.value,
                        onToggleShowNumberRow = { shouldShowNumberRow ->
                            showNumberRowState.value = shouldShowNumberRow
                            PreferencesHelper.setShowNumberRowPreference(
                                context,
                                language,
                                shouldShowNumberRow,
                            )
                        },
                        toggleDisableAccentCharacter = disableAccentCharacterState.value,
                        onToggleDisableAccentCharacter = { shouldDisableAccentCharacter ->
                            disableAccentCharacterState.value = shouldDisableAccentCharacter
                            PreferencesHelper.setAccentCharacterPreference(
                                context,
                                language,
                                shouldDisableAccentCharacter,
                            )
                        },
                        onCurrencySelect = onCurrencySelect,
                        onDefaultLayoutSelect = onDefaultLayoutSelect,
                        defaultLayout = defaultLayoutState.value,
                        defaultCurrencySymbol = defaultCurrencySymbolState.value,
                    ),
                ),
        )

    // Create functionality settings object.
    val functionalitySettings =
        FunctionalitySettings(
            periodOnDoubleTapState = periodOnDoubleTapState.value,
            onTogglePeriodOnDoubleTap = { isEnabled ->
                periodOnDoubleTapState.value = isEnabled
                PreferencesHelper.setPeriodOnSpaceBarDoubleTapPreference(
                    context,
                    language,
                    isEnabled,
                )
            },
            autoSpaceAfterPunctuationState = autoSpaceAfterPunctuationState.value,
            onToggleAutoSpaceAfterPunctuation = { isEnabled ->
                autoSpaceAfterPunctuationState.value = isEnabled
                PreferencesHelper.setAutoSpaceAfterPunctuationPreference(
                    context,
                    language,
                    isEnabled,
                )
            },
            emojiSuggestionsState = emojiSuggestionsState.value,
            onToggleEmojiSuggestions = { isEnabled ->
                emojiSuggestionsState.value = isEnabled
                PreferencesHelper.setEmojiAutoSuggestionsPreference(
                    context,
                    language,
                    isEnabled,
                )
            },
            clipboardEnabledState = clipboardEnabledState.value,
            onToggleClipboardEnabled = { isEnabled ->
                clipboardEnabledState.value = isEnabled
                PreferencesHelper.setClipboardEnabled(context, isEnabled)
            },
            togglePopUpOnKeyPress = popupOnKeyPressState.value,
            onTogglePopUpOnKeyPress = { isEnabled ->
                popupOnKeyPressState.value = isEnabled
                PreferencesHelper.setShowPopupOnKeypress(
                    context,
                    language,
                    isEnabled,
                )
            },
            toggleVibrateOnKeyPress = vibrateOnKeyPressState.value,
            onToggleVibrateOnKeyPress = { shouldVibrateOnKeyPress ->
                vibrateOnKeyPressState.value = shouldVibrateOnKeyPress
                PreferencesHelper.setVibrateOnKeypress(
                    context,
                    language,
                    shouldVibrateOnKeyPress,
                )
            },
            toggleSoundOnKeyPress = soundOnKeyPressState.value,
            onToggleSoundOnKeyPress = { shouldSoundOnKeyPress ->
                soundOnKeyPressState.value = shouldSoundOnKeyPress
                PreferencesHelper.setSoundOnKeypress(
                    context,
                    language,
                    shouldSoundOnKeyPress,
                )
            },
            wordByWordDeletionState = wordByWordDeletionState.value,
            onToggleWordByWordDeletion = { isEnabled ->
                wordByWordDeletionState.value = isEnabled
                PreferencesHelper.setWordByWordDeletionPreference(
                    context,
                    language,
                    isEnabled,
                )
            },
            holdForAltKeysState = holdForAltKeysState.value,
            onToggleHoldForAltKeys = { holdForAltKeys ->
                holdForAltKeysState.value = holdForAltKeys
                PreferencesHelper.setHoldKeyStyle(
                    context,
                    language,
                    holdForAltKeys,
                )
            },
        )

    val functionalityList =
        ScribeItemList(
            items = getFunctionalityListData(functionalitySettings),
        )

    val pageTitleText = "${stringResource(getLanguageStringFromi18n(language))} ${stringResource(R.string.i18n_app_settings_title).lowercase()}"

    ScribeBaseScreen(
        pageTitle = pageTitleText,
        lastPage = stringResource(R.string.i18n_app_settings_title),
        onBackNavigation = onBackNavigation,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(scrollState),
        ) {
            ItemCardContainerWithTitle(
                title = stringResource(R.string.i18n_app_settings_keyboard_translation_title),
                cardItemsList = translationSourceLanguageList,
            )
            ItemCardContainerWithTitle(
                title = stringResource(R.string.i18n_app_settings_keyboard_layout_title),
                cardItemsList = layoutList,
            )

            ItemCardContainerWithTitle(
                title = stringResource(R.string.i18n_app_settings_keyboard_functionality_title),
                cardItemsList = functionalityList,
                modifier =
                    Modifier
                        .padding(top = 6.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Builds a list of toggleable functionality settings for the keyboard.
 *
 * These settings include:
 * - Double-space for period
 * - Emoji suggestions
 * - Keypress vibration
 * - Popup on keypress
 * - Word by word deletion
 *
 * @param settings The functionality settings containing state and callbacks.
 *
 * @return A list of [ScribeItem]s to be shown in the UI.
 */
@Composable
private fun getFunctionalityListData(settings: FunctionalitySettings): List<ScribeItem> {
    val list =
        listOf(
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_double_space_period,
                desc = R.string.i18n_app_settings_keyboard_functionality_double_space_period_description,
                state = settings.periodOnDoubleTapState,
                onToggle = settings.onTogglePeriodOnDoubleTap,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_auto_space_punctuation,
                desc = R.string.i18n_app_settings_keyboard_functionality_auto_space_punctuation_description,
                state = settings.autoSpaceAfterPunctuationState,
                onToggle = settings.onToggleAutoSpaceAfterPunctuation,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_auto_suggest_emoji,
                desc = R.string.i18n_app_settings_keyboard_functionality_auto_suggest_emoji_description,
                state = settings.emojiSuggestionsState,
                onToggle = settings.onToggleEmojiSuggestions,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_enable_clipboard,
                desc = R.string.i18n_app_settings_keyboard_functionality_enable_clipboard_description,
                state = settings.clipboardEnabledState,
                onToggle = settings.onToggleClipboardEnabled,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_keypress_vibration,
                desc = R.string.i18n_app_settings_keyboard_keypress_vibration_description,
                state = settings.toggleVibrateOnKeyPress,
                onToggle = settings.onToggleVibrateOnKeyPress,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_keypress_sound,
                desc = R.string.i18n_app_settings_keyboard_keypress_sound_description,
                state = settings.toggleSoundOnKeyPress,
                onToggle = settings.onToggleSoundOnKeyPress,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_popup_on_keypress,
                desc = R.string.i18n_app_settings_keyboard_functionality_popup_on_keypress_description,
                state = settings.togglePopUpOnKeyPress,
                onToggle = settings.onTogglePopUpOnKeyPress,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_delete_word_by_word,
                desc = R.string.i18n_app_settings_keyboard_functionality_delete_word_by_word_description,
                state = settings.wordByWordDeletionState,
                onToggle = settings.onToggleWordByWordDeletion,
            ),
            ScribeItem.SwitchItem(
                title = R.string.i18n_app_settings_keyboard_functionality_hold_for_alt_chars,
                desc = R.string.i18n_app_settings_keyboard_functionality_hold_for_alt_chars_description,
                state = settings.holdForAltKeysState,
                onToggle = settings.onToggleHoldForAltKeys,
            ),
        )
    return list
}

/**
 * Returns a list of [ScribeItem]s representing layout-specific settings based on the selected [language].
 *
 * Includes toggles such as:
 * - "Disable accent characters" (conditionally shown for German, Swedish, and Spanish)
 * - "Period and comma" toggle (always included)
 *
 * @param language The currently selected language, used to determine which layout-specific settings to show.
 * @param togglePeriodAndCommaState Current state of the "Period and comma" toggle.
 * @param onTogglePeriodAndComma Callback invoked when the "Period and comma" toggle is changed.
 * @param toggleDisableAccentCharacter Current state of the "Disable accent characters" toggle.
 * @param onToggleDisableAccentCharacter Callback invoked when the "Disable accent characters" toggle is changed.
 *
 * @return A list of [ScribeItem]s to be displayed in the UI.
 */
private fun getLayoutListData(settings: LayoutSettings): List<ScribeItem> {
    val list: MutableList<ScribeItem> = mutableListOf()

    list.add(
        ScribeItem.ClickableItem(
            title = R.string.i18n_app_settings_keyboard_layout_default_layout,
            desc = R.string.i18n_app_settings_keyboard_layout_default_layout_description,
            value = settings.defaultLayout,
            action = {
                settings.onDefaultLayoutSelect()
            },
        ),
    )

    list.add(
        ScribeItem.ClickableItem(
            title = R.string.i18n_app_settings_keyboard_layout_default_currency,
            desc = R.string.i18n_app_settings_keyboard_layout_default_currency_description,
            value = settings.defaultCurrencySymbol,
            action = {
                settings.onCurrencySelect()
            },
        ),
    )

    list.add(
        ScribeItem.SwitchItem(
            title = R.string.i18n_app_settings_keyboard_layout_period_and_comma,
            desc = R.string.i18n_app_settings_keyboard_layout_period_and_comma_description,
            state = settings.togglePeriodAndCommaState,
            onToggle = settings.onTogglePeriodAndComma,
        ),
    )

    list.add(
        ScribeItem.SwitchItem(
            title = R.string.i18n_app_settings_keyboard_layout_number_keys_on_abc,
            desc = R.string.i18n_app_settings_keyboard_layout_number_keys_on_abc_caption,
            state = settings.toggleShowNumberRowState,
            onToggle = settings.onToggleShowNumberRow,
        ),
    )

    when (settings.language) {
        "German", "Swedish", "Spanish" -> {
            list.add(
                ScribeItem.SwitchItem(
                    title = R.string.i18n_app_settings_keyboard_layout_disable_accent_characters,
                    desc = R.string.i18n_app_settings_keyboard_layout_disable_accent_characters_description,
                    state = settings.toggleDisableAccentCharacter,
                    onToggle = settings.onToggleDisableAccentCharacter,
                ),
            )
        }
    }

    return list
}

/**
 * Returns the string resource ID for the localized display name of a given language.
 *
 * If the specified language is not recognized, defaults to the English string resource.
 *
 * @param language The name of the language (e.g., "German", "French").
 *
 * @return The string resource ID corresponding to the localized name.
 */
fun getLanguageStringFromi18n(language: String): Int {
    val languageMap =
        mapOf(
            "German" to R.string.i18n_app__global_german,
            "French" to R.string.i18n_app__global_french,
            "Spanish" to R.string.i18n_app__global_spanish,
            "Italian" to R.string.i18n_app__global_italian,
            "Russian" to R.string.i18n_app__global_russian,
            "Portuguese" to R.string.i18n_app__global_portuguese,
            "Swedish" to R.string.i18n_app__global_swedish,
        )
    return languageMap[language] ?: R.string.i18n_app__global_english
}

/**
 * Builds a list of ScribeItems for the translation source language settings screen.
 *
 * This list contains items that allow users to select the source language used in keyboard translation.
 * When the user selects the source language item, the provided [onTranslationLanguageSelect] callback is triggered.
 *
 * @param onTranslationLanguageSelect A lambda function invoked when the user clicks the "Select Source Language" item.
 *
 * @return A list of [ScribeItem]s to be displayed in the UI.
 */
@Composable
private fun getTranslationSourceLanguageListData(
    translationSourceLanguage: String? = null,
    onTranslationLanguageSelect: () -> Unit,
): List<ScribeItem> {
    val list: MutableList<ScribeItem> = mutableListOf()
    list.add(
        ScribeItem.ClickableItem(
            title = R.string.i18n_app_settings_keyboard_translation_select_source,
            desc = R.string.i18n_app_settings_keyboard_translation_select_source_description,
            value = translationSourceLanguage,
            action = {
                onTranslationLanguageSelect()
            },
        ),
    )

    return list
}
