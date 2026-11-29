// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.settings

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.clipboard.ClipboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** This files handles the state and business logic for the settings screen. */
class SettingsViewModel(
    context: Context,
) : ViewModel() {
    private val _languages = MutableStateFlow<List<String>>(emptyList())
    val languages: StateFlow<List<String>> = _languages

    private val _isKeyboardInstalled = MutableStateFlow(false)
    val isKeyboardInstalled: StateFlow<Boolean> = _isKeyboardInstalled

    private val sharedPrefs = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
    private val _vibrateOnKeypress =
        MutableStateFlow(sharedPrefs.getBoolean("vibrate_on_keypress", false))
    val vibrateOnKeypress: StateFlow<Boolean> = _vibrateOnKeypress

    private val _popupOnKeypress =
        MutableStateFlow(sharedPrefs.getBoolean("show_popup_on_keypress", false))
    val popupOnKeypress: StateFlow<Boolean> = _popupOnKeypress

    private val _isUserDarkMode =
        MutableStateFlow(
            be.scri.helpers.PreferencesHelper
                .getIsDarkModeOrNot(context),
        )
    val isUserDarkMode: StateFlow<Boolean> = _isUserDarkMode

    private val _holdForAltKeys = MutableStateFlow(sharedPrefs.getBoolean("hold_for_alt_keys", false))
    val holdForAltKeys: StateFlow<Boolean> = _holdForAltKeys
    private val _isIncreaseTextSize = MutableStateFlow(sharedPrefs.getBoolean("increase_text_size", false))
    val isIncreaseTextSize: StateFlow<Boolean> = _isIncreaseTextSize

    private val _clipboardEnabled =
        MutableStateFlow(PreferencesHelper.getIsClipboardEnabled(context))
    val clipboardEnabled: StateFlow<Boolean> = _clipboardEnabled

    init {
        viewModelScope.launch { refreshSettings(context) }
    }

    /**
     * Refreshes the settings by reloading the current list of available keyboard languages and
     * checking whether the custom keyboard is installed.
     *
     * @param context The context used to access system services.
     */
    fun refreshSettings(context: Context) {
        _languages.value = SettingsUtil.getKeyboardLanguages(context)
        _isKeyboardInstalled.value = SettingsUtil.checkKeyboardInstallation(context)
        _clipboardEnabled.value = PreferencesHelper.getIsClipboardEnabled(context)
    }

    /**
     * Updates the UI theme mode based on the user's preference.
     *
     * @param value true to enable dark mode, false for light mode.
     */
    fun setLightDarkMode(value: Boolean) {
        _isUserDarkMode.value = value
        sharedPrefs.edit().putBoolean("dark_mode", value).apply()
    }

    /**
     * Updates the text size preference setting.
     *
     * @param value `true` if text size should be increased, `false` otherwise.
     */
    fun setIncreaseTextSize(value: Boolean) {
        _isIncreaseTextSize.value = value
        sharedPrefs.edit { putBoolean("increase_text_size", value) }
    }

    /**
     * Updates the clipboard enabled preference.
     *
     * @param context The application context used to persist the preference.
     * @param value `true` to enable the clipboard, `false` to disable it.
     */
    fun setClipboardEnabled(
        context: Context,
        value: Boolean,
    ) {
        _clipboardEnabled.value = value
        PreferencesHelper.setClipboardEnabled(context, value)
        if (!value) {
            viewModelScope.launch {
                ClipboardRepository.clearHistoryOnDisable(context)
            }
        }
    }
}
