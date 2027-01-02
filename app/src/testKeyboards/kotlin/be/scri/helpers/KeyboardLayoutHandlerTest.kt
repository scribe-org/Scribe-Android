// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.res.Configuration
import android.content.res.Resources
import android.text.InputType.TYPE_CLASS_NUMBER
import android.text.InputType.TYPE_CLASS_TEXT
import be.scri.R
import be.scri.models.ScribeState
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class KeyboardLayoutHandlerTest {
    private lateinit var mockIme: KeyboardIMEContext
    private lateinit var layoutHandler: KeyboardLayoutHandler

    @Before
    fun setUp() {
        mockIme = mockk(relaxed = true)
        layoutHandler = KeyboardLayoutHandler(mockIme)
    }

    @Test
    fun testGetPrimarySymbolKeyboardLayoutXML_numericActive() {
        every { mockIme.isNumericKeyboardActive() } returns true
        val xmlResId = layoutHandler.getPrimarySymbolKeyboardLayoutXML()
        assertEquals(R.xml.keys_numeric, xmlResId)
    }

    @Test
    fun testGetPrimarySymbolKeyboardLayoutXML_symbolsActive() {
        every { mockIme.isNumericKeyboardActive() } returns false
        val xmlResId = layoutHandler.getPrimarySymbolKeyboardLayoutXML()
        assertEquals(R.xml.keys_symbols, xmlResId)
    }

    @Test
    fun testGetCurrentKeyboardLayoutXML_letterMode() {
        // keyboardMode does not match keyboardSymbols or keyboardSymbolShift,
        // so the else branch delegates to getKeyboardLayoutXML().
        // Stub with a real letter layout to verify the correct branch is taken.
        every { mockIme.keyboardMode } returns 0
        every { mockIme.keyboardSymbols } returns 1
        every { mockIme.keyboardSymbolShift } returns 2
        every { mockIme.getKeyboardLayoutXML() } returns R.xml.keys_letters_english

        val xmlResId = layoutHandler.getCurrentKeyboardLayoutXML()
        assertEquals(R.xml.keys_letters_english, xmlResId)
    }

    @Test
    fun testGetCurrentKeyboardLayoutXML_symbolMode() {
        // keyboardMode matches keyboardSymbols, so symbols layout is returned.
        every { mockIme.keyboardMode } returns 1
        every { mockIme.keyboardSymbols } returns 1
        every { mockIme.keyboardSymbolShift } returns 2
        every { mockIme.isNumericKeyboardActive() } returns false

        val xmlResId = layoutHandler.getCurrentKeyboardLayoutXML()
        assertEquals(R.xml.keys_symbols, xmlResId)
    }

    @Test
    fun testGetCurrentKeyboardLayoutXML_symbolShiftMode() {
        every { mockIme.keyboardMode } returns 2
        every { mockIme.keyboardSymbols } returns 1
        every { mockIme.keyboardSymbolShift } returns 2

        val xmlResId = layoutHandler.getCurrentKeyboardLayoutXML()
        assertEquals(R.xml.keys_symbols_shift, xmlResId)
    }

    @Test
    fun testGetKeyboardLayoutForState_verbConjunction_dataSize2() {
        every { mockIme.saveConjugateModeType(any()) } returns Unit
        val xmlResId = layoutHandler.getKeyboardLayoutForState(ScribeState.SELECT_VERB_CONJUNCTION, isSubsequentArea = true, dataSize = 2)
        assertEquals(R.xml.conjugate_view_2x1, xmlResId)
    }

    @Test
    fun testGetKeyboardLayoutForState_defaultState() {
        every { mockIme.getKeyboardLayoutXML() } returns R.xml.keys_letters_english
        val xmlResId = layoutHandler.getKeyboardLayoutForState(ScribeState.IDLE)
        assertEquals(R.xml.keys_letters_english, xmlResId)
    }

    @Test
    fun testShouldUseNumericKeyboard() {
        assertTrue(KeyboardLayoutHandler.shouldUseNumericKeyboard(TYPE_CLASS_NUMBER))
        assertFalse(KeyboardLayoutHandler.shouldUseNumericKeyboard(TYPE_CLASS_TEXT))
    }

    @Test
    fun testGetKeyboardLayoutXMLForInputType() {
        assertEquals(
            R.xml.keys_numeric,
            KeyboardLayoutHandler.getKeyboardLayoutXMLForInputType(TYPE_CLASS_NUMBER, R.xml.keys_letters_english),
        )
        assertEquals(
            R.xml.keys_letters_english,
            KeyboardLayoutHandler.getKeyboardLayoutXMLForInputType(TYPE_CLASS_TEXT, R.xml.keys_letters_english),
        )
    }

    @Test
    fun testGetCurrentKeyboardLayoutXML_translateMode_usesSourceLanguageLayout() {
        mockkObject(PreferencesHelper)
        try {
            val resources = mockk<Resources>()
            val config = Configuration().apply { smallestScreenWidthDp = 400 }
            every { resources.configuration } returns config
            every { mockIme.getImeResources() } returns resources
            every { mockIme.currentState } returns ScribeState.TRANSLATE
            every { mockIme.language } returns "German"
            every { mockIme.keyboardMode } returns 0
            every { mockIme.keyboardSymbols } returns 1
            every { mockIme.keyboardSymbolShift } returns 2
            every { mockIme.getKeyboardLayoutXML() } returns R.xml.keys_letters_german
            every { PreferencesHelper.getTranslationSourceLanguage(any(), "German") } returns "English"
            every { PreferencesHelper.getEnablePeriodAndCommaABC(any(), "English") } returns true
            every { PreferencesHelper.getIsAccentCharacterDisabled(any(), "English") } returns false

            assertEquals(R.xml.keys_letters_english, layoutHandler.getCurrentKeyboardLayoutXML())
        } finally {
            unmockkObject(PreferencesHelper)
        }
    }

    @Test
    fun testGetCurrentKeyboardLayoutXML_translateMode_sameLanguageFallsBackToCurrentLayout() {
        mockkObject(PreferencesHelper)
        try {
            every { mockIme.currentState } returns ScribeState.TRANSLATE
            every { mockIme.language } returns "English"
            every { mockIme.keyboardMode } returns 0
            every { mockIme.keyboardSymbols } returns 1
            every { mockIme.keyboardSymbolShift } returns 2
            every { mockIme.getKeyboardLayoutXML() } returns R.xml.keys_letters_english
            every { PreferencesHelper.getTranslationSourceLanguage(any(), "English") } returns "English"

            assertEquals(R.xml.keys_letters_english, layoutHandler.getCurrentKeyboardLayoutXML())
        } finally {
            unmockkObject(PreferencesHelper)
        }
    }

    @Test
    fun testResolveLetterLayoutXML_variants() {
        assertEquals(
            R.xml.keys_letters_russian_without_period_and_comma,
            KeyboardLayoutHandler.resolveLetterLayoutXML("Russian", false, false, false),
        )
        assertEquals(
            R.xml.keys_letters_german_tablet,
            KeyboardLayoutHandler.resolveLetterLayoutXML("German", true, false, true),
        )
        assertEquals(
            R.xml.keys_letter_spanish_without_accent_character,
            KeyboardLayoutHandler.resolveLetterLayoutXML("Spanish", false, true, true),
        )
        assertEquals(
            R.xml.keys_letter_french_without_period_and_comma,
            KeyboardLayoutHandler.resolveLetterLayoutXML("French", false, false, false),
        )
        assertNull(
            KeyboardLayoutHandler.resolveLetterLayoutXML("Unknown", false, true, false),
        )
    }
}
