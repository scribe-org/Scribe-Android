// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("ktlint:standard:kdoc")
/**
 * Testing for PreferencesHelper.
 */

package be.scri.helpers

import android.content.Context
import android.content.SharedPreferences
import be.scri.models.ScribeLanguage
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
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

    @Test
    fun testDefaultCurrencyUsesLanguageCurrencyWhenNothingSaved() {
        val context = mockCurrencyPreferences(savedCurrency = null)

        assertEquals("$", PreferencesHelper.getDefaultCurrencySymbol(context, "English"))
        assertEquals("€", PreferencesHelper.getDefaultCurrencySymbol(context, "French"))
        assertEquals("€", PreferencesHelper.getDefaultCurrencySymbol(context, "German"))
        assertEquals("€", PreferencesHelper.getDefaultCurrencySymbol(context, "Italian"))
        assertEquals("R$", PreferencesHelper.getDefaultCurrencySymbol(context, "Portuguese"))
        assertEquals("₽", PreferencesHelper.getDefaultCurrencySymbol(context, "Russian"))
        assertEquals("$", PreferencesHelper.getDefaultCurrencySymbol(context, "Spanish"))
        assertEquals("kr", PreferencesHelper.getDefaultCurrencySymbol(context, "Swedish"))
        assertEquals("Euro", PreferencesHelper.getDefaultCurrencyName(context, "German"))
    }

    @Test
    fun testDefaultCurrencyUsesSavedCurrency() {
        val context = mockCurrencyPreferences(savedCurrency = "Yen")

        assertEquals("¥", PreferencesHelper.getDefaultCurrencySymbol(context, "German"))
        assertEquals("Yen", PreferencesHelper.getDefaultCurrencyName(context, "German"))
    }

    @Test
    fun testDefaultCurrencyFallsBackToLanguageCurrencyForUnknownSavedCurrency() {
        val context = mockCurrencyPreferences(savedCurrency = "Unknown")

        assertEquals("€", PreferencesHelper.getDefaultCurrencySymbol(context, "German"))
        assertEquals("Euro", PreferencesHelper.getDefaultCurrencyName(context, "German"))
        assertEquals("$", PreferencesHelper.getDefaultCurrencySymbol(context, "English"))
    }

    @Test
    fun testCurrencyOptionsIncludeKronaAndReal() {
        assertEquals("kr", PreferencesHelper.CURRENCY_SYMBOLS["Krona"])
        assertEquals("R$", PreferencesHelper.CURRENCY_SYMBOLS["Real"])
    }

    @Test
    fun testEveryLanguageDefaultCurrencyIsAnOption() {
        ScribeLanguage.entries.forEach { language ->
            val currency = PreferencesHelper.getLanguageDefaultCurrencyName(language.displayName)
            assertTrue(PreferencesHelper.CURRENCY_SYMBOLS.containsKey(currency), "$currency is not an option")
        }
    }

    @Test
    fun testResetHintsClearsAllAppHintFlags() {
        val context = mockk<Context>()
        val sharedPreferences = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>()
        val written = mutableMapOf<String, Boolean>()

        every { context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE) } returns sharedPreferences
        every { sharedPreferences.edit() } returns editor
        every { editor.putBoolean(any(), any()) } answers {
            written[firstArg()] = secondArg()
            editor
        }
        every { editor.apply() } returns Unit

        PreferencesHelper.resetHints(context)

        assertEquals(
            mapOf(
                "hint_shown_main" to false,
                "hint_shown_conjugate" to false,
                "hint_shown_settings" to false,
                "hint_shown_about" to false,
            ),
            written,
        )
        verify(exactly = 1) { editor.apply() }
    }

    private fun mockCurrencyPreferences(savedCurrency: String?): Context {
        val context = mockk<Context>()
        val sharedPreferences = mockk<SharedPreferences>()
        every { context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE) } returns sharedPreferences
        every { sharedPreferences.getString(any(), any()) } answers { savedCurrency ?: secondArg() }
        return context
    }
}
