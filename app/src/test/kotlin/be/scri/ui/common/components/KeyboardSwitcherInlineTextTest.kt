// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.common.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyboardSwitcherInlineTextTest {
    private fun iconAlternateTexts(context: Context): Map<String, String> =
        mapOf(
            "globe_icon" to context.getString(R.string.i18n_app_accessibility_globe_icon),
            "keyboard_icon" to context.getString(R.string.i18n_app_accessibility_keyboard_icon),
            "mic_icon" to context.getString(R.string.i18n_app_accessibility_mic_icon),
        )

    @Test
    fun buildKeyboardSwitcherAnnotatedString_replacesAllThreePlaceholdersInOrder() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sample =
            "Press {globe_icon}/{keyboard_icon} to select a keyboard (or long-hold {mic_icon})."

        val annotated = buildKeyboardSwitcherAnnotatedString(sample, iconAlternateTexts(context))
        val inlineIds =
            annotated
                .getStringAnnotations(0, annotated.length)
                .map { it.item }

        assertEquals(listOf("globe_icon", "keyboard_icon", "mic_icon"), inlineIds)
        assertFalse(annotated.text.contains("{globe_icon}"))
        assertFalse(annotated.text.contains("{keyboard_icon}"))
        assertFalse(annotated.text.contains("{mic_icon}"))
        assertFalse(annotated.text.contains("globe_icon"))
        assertFalse(annotated.text.contains("keyboard_icon"))
        assertFalse(annotated.text.contains("mic_icon"))
        assertTrue(annotated.text.contains("globe icon"))
        assertTrue(annotated.text.contains("keyboard icon"))
        assertTrue(annotated.text.contains("microphone icon"))
        assertTrue(annotated.text.startsWith("Press "))
        assertTrue(annotated.text.endsWith(")."))
    }

    @Test
    fun buildKeyboardSwitcherAnnotatedString_leavesPlainTextUnchanged() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val plain = "Plain instruction without icons."

        val annotated = buildKeyboardSwitcherAnnotatedString(plain, iconAlternateTexts(context))

        assertEquals(plain, annotated.text)
        assertTrue(annotated.getStringAnnotations(0, annotated.length).isEmpty())
    }

    @Test
    fun androidIconStrings_resolveFromI18nAndParseAllPlaceholders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alternateTexts = iconAlternateTexts(context)
        val ids =
            listOf(
                R.string.i18n_app_installation_keyboard_select_keyboards_android,
                R.string.i18n_app_keyboard_tutorial_description_android,
                R.string.i18n_app_keyboard_tutorial_select_keyboard_android,
            )

        ids.forEach { resId ->
            val raw = context.getString(resId)
            val annotated = buildKeyboardSwitcherAnnotatedString(raw, alternateTexts)
            val inlineIds =
                annotated
                    .getStringAnnotations(0, annotated.length)
                    .map { it.item }
            assertEquals(listOf("globe_icon", "keyboard_icon", "mic_icon"), inlineIds)
            assertFalse(annotated.text.contains("globe_icon"))
            assertFalse(annotated.text.contains("keyboard_icon"))
            assertFalse(annotated.text.contains("mic_icon"))
            assertTrue(annotated.text.contains("globe icon"))
            assertTrue(annotated.text.contains("keyboard icon"))
            assertTrue(annotated.text.contains("microphone icon"))
        }
    }
}
