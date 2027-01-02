// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmojiSkinToneHelperTest {
    private lateinit var context: Context
    private val waveEmoji =
        EmojiData(
            category = "people_body",
            emoji = "👋",
            variants = listOf("👋🏻", "👋🏼", "👋🏽", "👋🏾", "👋🏿"),
        )
    private val smileEmoji =
        EmojiData(
            category = "smileys_emotion",
            emoji = "😀",
            variants = emptyList(),
        )

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context
            .getSharedPreferences(EmojiSkinToneHelper.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun getPreferredEmoji_nothingSaved_returnsBaseEmoji() {
        assertEquals("👋", EmojiSkinToneHelper.getPreferredEmoji(context, waveEmoji))
    }

    @Test
    fun getPreferredEmoji_noVariants_returnsBaseEmoji() {
        EmojiSkinToneHelper.savePreferredEmoji(context, "😀", "👋🏽")
        assertEquals("😀", EmojiSkinToneHelper.getPreferredEmoji(context, smileEmoji))
    }

    @Test
    fun saveAndGetPreferredEmoji_validVariant_persistsSelection() {
        EmojiSkinToneHelper.savePreferredEmoji(context, "👋", "👋🏽")
        assertEquals("👋🏽", EmojiSkinToneHelper.getPreferredEmoji(context, waveEmoji))
    }

    @Test
    fun savePreferredEmoji_baseEmoji_clearsPreference() {
        EmojiSkinToneHelper.savePreferredEmoji(context, "👋", "👋🏽")
        EmojiSkinToneHelper.savePreferredEmoji(context, "👋", "👋")
        assertEquals("👋", EmojiSkinToneHelper.getPreferredEmoji(context, waveEmoji))
    }

    @Test
    fun getPreferredEmoji_invalidSavedVariant_fallsBackToBase() {
        context
            .getSharedPreferences(EmojiSkinToneHelper.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("👋", "👍🏽")
            .commit()
        assertEquals("👋", EmojiSkinToneHelper.getPreferredEmoji(context, waveEmoji))
    }
}
