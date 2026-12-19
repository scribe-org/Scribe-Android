// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.Context
import androidx.annotation.StringRes
import be.scri.R

/**
 * Stable keys and string resource mappings for onboarding clipboard tips.
 */
object ClipboardTips {
    const val KEY_COPIED = "copied"
    const val KEY_TAP = "tap"
    const val KEY_LONG_PRESS = "long_press"
    const val KEY_EXPIRY = "expiry"

    private val entries: List<Pair<String, Int>> =
        listOf(
            KEY_COPIED to R.string.i18n_app_keyboard_clipboard_tip_copied,
            KEY_TAP to R.string.i18n_app_keyboard_clipboard_tip_tap,
            KEY_LONG_PRESS to R.string.i18n_app_keyboard_clipboard_tip_long_press,
            KEY_EXPIRY to R.string.i18n_app_keyboard_clipboard_tip_expiry,
        )

    private val keyToRes: Map<String, Int> = entries.toMap()

    /**
     * Ordered tip keys used when seeding default onboarding clips.
     */
    val orderedKeys: List<String> = entries.map { it.first }

    /**
     * Returns the localized text for [key] using [context], or `null` if [key] is null or unknown.
     */
    fun textFor(
        context: Context,
        key: String?,
    ): String? {
        @StringRes val resId = key?.let { keyToRes[it] } ?: return null
        return context.getString(resId)
    }
}
