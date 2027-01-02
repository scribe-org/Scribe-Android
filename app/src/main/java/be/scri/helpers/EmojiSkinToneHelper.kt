// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context

/**
 * Persists the user's preferred skin-tone variant for each base emoji.
 */
object EmojiSkinToneHelper {
    internal const val PREFS_NAME = "emoji_skin_tones"

    /**
     * Returns the saved skin-tone variant for [emojiData], or [EmojiData.emoji] if none is saved
     * or the saved value is no longer in [EmojiData.variants].
     */
    fun getPreferredEmoji(
        context: Context,
        emojiData: EmojiData,
    ): String {
        if (emojiData.variants.isEmpty()) return emojiData.emoji
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(emojiData.emoji, null)
        return if (saved != null && saved in emojiData.variants) saved else emojiData.emoji
    }

    /**
     * Saves [selectedEmoji] as the preferred variant for [baseEmoji].
     * Selecting [baseEmoji] itself clears the stored preference.
     */
    fun savePreferredEmoji(
        context: Context,
        baseEmoji: String,
        selectedEmoji: String,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (selectedEmoji == baseEmoji) {
            editor.remove(baseEmoji)
        } else {
            editor.putString(baseEmoji, selectedEmoji)
        }
        editor.apply()
    }
}
