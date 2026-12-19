// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("ktlint:standard:kdoc")
/**
 * Testing for PreferencesHelper.
 */

package be.scri.helpers

import android.content.Context
import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PreferencesHelperTest {
    @Test
    fun testGetLanguageSpecificPreferenceKey() {
        assertEquals("KEY_English", PreferencesHelper.getLanguageSpecificPreferenceKey("KEY", "English"))
    }

    @Test
    fun testGetLanguageSpecificPreferenceKeyForKeyboardLayout() {
        assertEquals(
            "default_keyboard_layout_German",
            PreferencesHelper.getLanguageSpecificPreferenceKey("default_keyboard_layout", "German"),
        )
    }

    @Test
    fun testClipboardEnabledPreference() {
        val context = mockk<Context>()
        val sharedPreferences = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>()

        var storedValue: Boolean? = null
        every { context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE) } returns sharedPreferences
        every { sharedPreferences.getBoolean(PreferencesHelper.CLIPBOARD_ENABLED, true) } answers { storedValue ?: true }
        every { sharedPreferences.edit() } returns editor
        every { editor.putBoolean(PreferencesHelper.CLIPBOARD_ENABLED, any()) } answers {
            storedValue = secondArg()
            editor
        }
        every { editor.apply() } returns Unit

        // Default is true
        assertEquals(true, PreferencesHelper.getIsClipboardEnabled(context))

        // Set false then get
        PreferencesHelper.setClipboardEnabled(context, false)
        assertEquals(false, PreferencesHelper.getIsClipboardEnabled(context))

        // Set true then get
        PreferencesHelper.setClipboardEnabled(context, true)
        assertEquals(true, PreferencesHelper.getIsClipboardEnabled(context))
    }

    @Test
    fun testClipboardDefaultsSeededPreference() {
        val context = mockk<Context>()
        val sharedPreferences = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>()

        var storedValue: Boolean? = null
        every { context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE) } returns sharedPreferences
        every { sharedPreferences.getBoolean(PreferencesHelper.CLIPBOARD_DEFAULTS_SEEDED, false) } answers {
            storedValue ?: false
        }
        every { sharedPreferences.edit() } returns editor
        every { editor.putBoolean(PreferencesHelper.CLIPBOARD_DEFAULTS_SEEDED, any()) } answers {
            storedValue = secondArg()
            editor
        }
        every { editor.apply() } returns Unit

        // Default is false
        assertEquals(false, PreferencesHelper.getIsClipboardDefaultsSeeded(context))

        // Set true then get
        PreferencesHelper.setClipboardDefaultsSeeded(context, true)
        assertEquals(true, PreferencesHelper.getIsClipboardDefaultsSeeded(context))

        // Set false then get
        PreferencesHelper.setClipboardDefaultsSeeded(context, false)
        assertEquals(false, PreferencesHelper.getIsClipboardDefaultsSeeded(context))
    }
}
