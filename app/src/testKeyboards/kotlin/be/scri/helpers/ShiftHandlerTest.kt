// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType
import be.scri.R
import be.scri.helpers.ui.KeyboardUIManager
import be.scri.services.GeneralKeyboardIME
import be.scri.views.KeyboardView
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShiftHandlerTest {
    private val ime = mockk<GeneralKeyboardIME>(relaxed = true)
    private val keyboardView = mockk<KeyboardView>(relaxed = true)
    private val keyboard = mockk<KeyboardBase>(relaxed = true)

    @Before
    fun setUp() {
        every { keyboardView.mKeyboard } returns keyboard
        every { ime.keyboardLetters } returns 0
        every { ime.keyboardSymbols } returns 1
        every { ime.keyboardSymbolShift } returns 2
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun lastShiftPressTS_readsAndWritesToIme() {
        every { ime.lastShiftPressTS } returns 12345L
        val handler = ShiftHandler(ime)

        assertEquals(12345L, handler.lastShiftPressTS)

        handler.lastShiftPressTS = 67890L
        verify { ime.lastShiftPressTS = 67890L }
    }

    @Test
    fun handleKeyboardLetters_singleTapFromOff_setsShiftOnOneChar() {
        val currentTime = 1000L
        every { keyboard.mShiftState } returns SHIFT_OFF
        every { ime.lastShiftPressTS } returns 0L

        val handler = ShiftHandler(ime, timeProvider = { currentTime })
        handler.handleKeyboardLetters(keyboardMode = 0, keyboardView = keyboardView)

        verify { keyboardView.setShifted(SHIFT_ON_ONE_CHAR) }
        verify { ime.lastShiftPressTS = 1000L }
    }

    @Test
    fun handleKeyboardLetters_doubleTapWithin500ms_setsShiftOnPermanent() {
        val currentTime = 1000L
        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR
        every { ime.lastShiftPressTS } returns 800L

        val handler = ShiftHandler(ime, timeProvider = { currentTime })
        handler.handleKeyboardLetters(keyboardMode = 0, keyboardView = keyboardView)

        verify { keyboardView.setShifted(SHIFT_ON_PERMANENT) }
        verify { ime.lastShiftPressTS = 1000L }
    }

    @Test
    fun handleKeyboardLetters_tapAfterReset_setsShiftOff() {
        val currentTime = 2000L
        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR
        every { ime.lastShiftPressTS } returns 0L

        val handler = ShiftHandler(ime, timeProvider = { currentTime })
        handler.handleKeyboardLetters(keyboardMode = 0, keyboardView = keyboardView)

        verify { keyboardView.setShifted(SHIFT_OFF) }
        verify { ime.lastShiftPressTS = 2000L }
    }

    @Test
    fun handleKeyboardLetters_permanentShiftState_togglesShiftOff() {
        val currentTime = 1500L
        every { keyboard.mShiftState } returns SHIFT_ON_PERMANENT
        every { ime.lastShiftPressTS } returns 1000L

        val handler = ShiftHandler(ime, timeProvider = { currentTime })
        handler.handleKeyboardLetters(keyboardMode = 0, keyboardView = keyboardView)

        verify { keyboardView.setShifted(SHIFT_OFF) }
        verify { ime.lastShiftPressTS = 1500L }
    }

    @Test
    fun handleKeyboardLetters_tapAfterSpeedLimit_setsShiftOff() {
        val currentTime = 2000L
        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR
        every { ime.lastShiftPressTS } returns 1200L

        val handler = ShiftHandler(ime, timeProvider = { currentTime })
        handler.handleKeyboardLetters(keyboardMode = 0, keyboardView = keyboardView)

        verify { keyboardView.setShifted(SHIFT_OFF) }
        verify { ime.lastShiftPressTS = 2000L }
    }

    @Test
    fun handleModeChange_toSymbols_setsUpCurrencyForActiveLayoutLanguage() {
        val uiManager = mockk<KeyboardUIManager>(relaxed = true)
        every { ime.keyboard } returns keyboard
        every { ime.uiManager } returns uiManager
        every { ime.getPrimarySymbolKeyboardLayoutXML() } returns R.xml.keys_symbols
        every { ime.getActiveLayoutLanguage() } returns "English"

        val handler = ShiftHandler(ime, keyboardFactory = { _, _, _, _ -> keyboard })
        handler.handleModeChange(keyboardMode = 0, keyboardView = keyboardView)

        verify { uiManager.setupCurrencySymbol("English") }
    }

    @Test
    fun handleKeyboardLetters_fromSymbolShiftToSymbols_setsUpCurrencyForActiveLayoutLanguage() {
        val uiManager = mockk<KeyboardUIManager>(relaxed = true)
        every { ime.keyboard } returns keyboard
        every { ime.uiManager } returns uiManager
        every { ime.getPrimarySymbolKeyboardLayoutXML() } returns R.xml.keys_symbols
        every { ime.getActiveLayoutLanguage() } returns "English"

        val handler = ShiftHandler(ime, keyboardFactory = { _, _, _, _ -> keyboard })
        handler.handleKeyboardLetters(keyboardMode = 2, keyboardView = keyboardView)

        verify { uiManager.setupCurrencySymbol("English") }
    }

    @Test
    fun shouldAutoCapitalize_emptyOrAfterSentencePunctuation_returnsTrue() {
        assertTrue(ShiftHandler.shouldAutoCapitalize("", 0))
        assertTrue(ShiftHandler.shouldAutoCapitalize("Hello. ", 0))
        assertTrue(ShiftHandler.shouldAutoCapitalize("What?  ", 0))
        assertTrue(ShiftHandler.shouldAutoCapitalize("Hello", 1))
    }

    @Test
    fun shouldAutoCapitalize_midWordOrMidSentence_returnsFalse() {
        assertFalse(ShiftHandler.shouldAutoCapitalize("hello", 0))
        assertFalse(ShiftHandler.shouldAutoCapitalize("hello ", 0))
        assertFalse(ShiftHandler.shouldAutoCapitalize("Hello.", 0))
        assertFalse(ShiftHandler.shouldAutoCapitalize(null, 0))
    }

    @Test
    fun shouldAutoCapitalize_emailOrUrlFieldWithoutCapFlags_returnsFalse() {
        val emailType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        val urlType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI

        assertFalse(ShiftHandler.shouldAutoCapitalize("", 0, emailType))
        assertFalse(ShiftHandler.shouldAutoCapitalize("user. ", 0, emailType))
        assertFalse(ShiftHandler.shouldAutoCapitalize("", 0, urlType))
        assertFalse(ShiftHandler.shouldAutoCapitalize("example. ", 0, urlType))
    }

    @Test
    fun shouldCapitalizeEmptyField_plainTextOrSentenceField_returnsTrue() {
        assertTrue(ShiftHandler.shouldCapitalizeEmptyField(InputType.TYPE_CLASS_TEXT))
        assertTrue(
            ShiftHandler.shouldCapitalizeEmptyField(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES),
        )
        assertTrue(
            ShiftHandler.shouldCapitalizeEmptyField(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME),
        )
        assertTrue(ShiftHandler.shouldCapitalizeEmptyField(InputType.TYPE_NULL))
    }

    @Test
    fun shouldCapitalizeEmptyField_emailUrlOrPasswordField_returnsFalse() {
        val lowercaseVariations =
            listOf(
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_URI,
                InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            )

        lowercaseVariations.forEach { variation ->
            assertFalse(ShiftHandler.shouldCapitalizeEmptyField(InputType.TYPE_CLASS_TEXT or variation))
        }
    }

    @Test
    fun shouldCapitalizeEmptyField_emailFieldWithCapFlag_returnsTrue() {
        val emailType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS

        assertTrue(ShiftHandler.shouldCapitalizeEmptyField(emailType or InputType.TYPE_TEXT_FLAG_CAP_WORDS))
    }

    @Test
    fun syncAutoCapitalization_afterSentenceEnd_setsShiftOnOneChar() {
        every { ime.keyboardMode } returns 0
        every { ime.keyboard } returns keyboard
        every { ime.keyboardView } returns keyboardView
        every { keyboard.mShiftState } returns SHIFT_OFF

        val handler = ShiftHandler(ime)
        handler.syncAutoCapitalization("Hello. ", 0)

        verify { keyboardView.setShifted(SHIFT_ON_ONE_CHAR) }
    }

    @Test
    fun syncAutoCapitalization_midWordWhenShifted_resetsToShiftOff() {
        every { ime.keyboardMode } returns 0
        every { ime.keyboard } returns keyboard
        every { ime.keyboardView } returns keyboardView
        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR

        val handler = ShiftHandler(ime)
        handler.syncAutoCapitalization("hello", 0)

        verify { keyboardView.setShifted(SHIFT_OFF) }
    }

    @Test
    fun syncAutoCapitalization_capsLockActive_doesNotChangeShiftState() {
        every { ime.keyboardMode } returns 0
        every { ime.keyboard } returns keyboard
        every { ime.keyboardView } returns keyboardView
        every { keyboard.mShiftState } returns SHIFT_ON_PERMANENT

        val handler = ShiftHandler(ime)
        handler.syncAutoCapitalization("hello", 0)

        verify(exactly = 0) { keyboardView.setShifted(any()) }
    }

    @Test
    fun syncAutoCapitalization_noCapFlagsAfterPeriodSpace_doesNotUndoShift() {
        every { ime.keyboardMode } returns 0
        every { ime.keyboard } returns keyboard
        every { ime.keyboardView } returns keyboardView
        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR

        val handler = ShiftHandler(ime)
        handler.syncAutoCapitalization("Hello. ", 0, InputType.TYPE_CLASS_TEXT)

        verify(exactly = 0) { keyboardView.setShifted(any()) }
    }
}
