// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.EditorInfo.IME_ACTION_NONE
import android.view.inputmethod.InputConnection
import be.scri.R
import be.scri.helpers.KeyboardBase
import be.scri.helpers.SHIFT_OFF
import be.scri.helpers.SHIFT_ON_ONE_CHAR
import be.scri.helpers.SHIFT_ON_PERMANENT
import be.scri.models.ScribeLanguage
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SingleKeyboardInstanceTest {
    private lateinit var mockIc: InputConnection
    private lateinit var ime: TestEnglishKeyboardIME

    class TestEnglishKeyboardIME : GeneralKeyboardIME(ScribeLanguage.ENGLISH) {
        var testInputConnection: InputConnection? = null

        override fun getCurrentInputConnection(): InputConnection? = testInputConnection

        override fun getKeyboardLayoutXML(): Int = R.xml.keys_letters_english

        override val keyboardLetters: Int = 0
        override val keyboardSymbols: Int = 1
        override val keyboardSymbolShift: Int = 2
        override var lastShiftPressTS: Long = 0L
        override var keyboardMode: Int = keyboardLetters
        override var inputTypeClass: Int = InputType.TYPE_CLASS_TEXT
        override var enterKeyType: Int = IME_ACTION_NONE
        override var switchToLetters: Boolean = false
    }

    @Before
    fun setUp() {
        mockIc = mockk(relaxed = true)
        every { mockIc.getTextBeforeCursor(any(), any()) } returns ""
        every { mockIc.getSelectedText(any()) } returns null

        ime = Robolectric.buildService(TestEnglishKeyboardIME::class.java).create().get()
        ime.testInputConnection = mockIc
        ime.onCreateInputView()
    }

    private fun assertSingleKeyboardInstance() {
        assertNotNull(ime.keyboard)
        assertNotNull(ime.keyboardView?.mKeyboard)
        assertSame(ime.keyboard, ime.keyboardView?.mKeyboard)
        assertSame(ime.keyboard, ime.uiManager.keyboard)
    }

    @Test
    fun `ime keyboard and keyboardView mKeyboard remain the same instance across lifecycle and actions`() {
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }

        ime.onStartInput(editorInfo, false)
        assertSingleKeyboardInstance()

        ime.onStartInputView(editorInfo, false)
        assertSingleKeyboardInstance()

        ime.moveToIdleState()
        assertSingleKeyboardInstance()

        ime.onSuggestionClicked("hello")
        assertSingleKeyboardInstance()

        ime.onTranslateClicked()
        ime.moveToIdleState()
        assertSingleKeyboardInstance()

        ime.onPluralClicked()
        ime.moveToIdleState()
        assertSingleKeyboardInstance()

        // Letters -> Symbols -> Letters
        ime.handleModeChange(ime.keyboardMode, ime.keyboardView, ime)
        assertSingleKeyboardInstance()
        ime.handleModeChange(ime.keyboardMode, ime.keyboardView, ime)
        assertSingleKeyboardInstance()

        ime.recreateKeyboard()
        assertSingleKeyboardInstance()
    }

    @Test
    fun `toggling Caps Lock via KeyHandler updates visible keyboard`() {
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(editorInfo, false)
        ime.onStartInputView(editorInfo, false)

        // Start from SHIFT_OFF so handleCapsLock toggles to SHIFT_LOCKED.
        ime.keyboardView?.setShifted(SHIFT_OFF)
        ime.onKey(KeyboardBase.KEYCODE_CAPS_LOCK)

        assertSingleKeyboardInstance()
        assertEquals(KeyboardBase.SHIFT_LOCKED, ime.keyboardView?.mKeyboard?.mShiftState)
    }

    @Test
    fun `backspacing to empty field applies shift state to visible keyboard`() {
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(editorInfo, false)
        ime.onStartInputView(editorInfo, false)

        // Turn shift off, then backspace when text before cursor is empty.
        ime.keyboardView?.setShifted(SHIFT_OFF)
        every { mockIc.getTextBeforeCursor(any(), any()) } returns ""

        ime.onKey(KeyboardBase.KEYCODE_DELETE)

        assertSingleKeyboardInstance()
        assertEquals(SHIFT_ON_ONE_CHAR, ime.keyboardView?.mKeyboard?.mShiftState)
    }

    @Test
    fun `caps lock survives moveToIdleState and suggestion chip tap within same session`() {
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(editorInfo, false)
        ime.onStartInputView(editorInfo, false)

        ime.keyboardView?.setShifted(SHIFT_OFF)
        ime.onKey(KeyboardBase.KEYCODE_CAPS_LOCK)
        assertEquals(SHIFT_ON_PERMANENT, ime.keyboardView?.mKeyboard?.mShiftState)

        ime.moveToIdleState()
        assertSingleKeyboardInstance()
        assertEquals(SHIFT_ON_PERMANENT, ime.keyboardView?.mKeyboard?.mShiftState)

        ime.onSuggestionClicked("hello")
        assertSingleKeyboardInstance()
        assertEquals(SHIFT_ON_PERMANENT, ime.keyboardView?.mKeyboard?.mShiftState)
    }

    @Test
    fun `caps lock is cleared when starting input on a new field`() {
        val firstField = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(firstField, false)
        ime.onStartInputView(firstField, false)

        ime.keyboardView?.setShifted(SHIFT_OFF)
        ime.onKey(KeyboardBase.KEYCODE_CAPS_LOCK)
        assertEquals(SHIFT_ON_PERMANENT, ime.keyboardView?.mKeyboard?.mShiftState)

        // Focus a new non-empty field so onStartInputView does not auto-enable one-shot shift.
        every { mockIc.getTextBeforeCursor(any(), any()) } returns "abc"
        val secondField = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(secondField, false)
        assertEquals(SHIFT_OFF, ime.keyboard?.mShiftState)

        ime.onStartInputView(secondField, false)
        assertSingleKeyboardInstance()
        assertEquals(SHIFT_OFF, ime.keyboardView?.mKeyboard?.mShiftState)
    }

    @Test
    fun `caps lock is cleared when switching to symbols and back`() {
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(editorInfo, false)
        ime.onStartInputView(editorInfo, false)

        ime.keyboardView?.setShifted(SHIFT_OFF)
        ime.onKey(KeyboardBase.KEYCODE_CAPS_LOCK)
        assertEquals(SHIFT_ON_PERMANENT, ime.keyboardView?.mKeyboard?.mShiftState)

        ime.handleModeChange(ime.keyboardMode, ime.keyboardView, ime)
        ime.handleModeChange(ime.keyboardMode, ime.keyboardView, ime)

        assertSingleKeyboardInstance()
        assertEquals(SHIFT_OFF, ime.keyboardView?.mKeyboard?.mShiftState)
    }

    @Test
    fun `one shot shift is not restored across moveToIdleState`() {
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        ime.onStartInput(editorInfo, false)
        ime.onStartInputView(editorInfo, false)

        ime.keyboardView?.setShifted(SHIFT_ON_ONE_CHAR)
        assertEquals(SHIFT_ON_ONE_CHAR, ime.keyboardView?.mKeyboard?.mShiftState)

        ime.moveToIdleState()
        assertSingleKeyboardInstance()
        assertEquals(SHIFT_OFF, ime.keyboardView?.mKeyboard?.mShiftState)
    }
}
