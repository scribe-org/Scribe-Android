// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import be.scri.views.KeyboardView
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

class BackspaceHandlerTest {
    private val ime = mockk<KeyboardIMEContext>(relaxed = true)
    private val keyboard = mockk<KeyboardBase>(relaxed = true)
    private val keyboardView = mockk<KeyboardView>(relaxed = true)
    private val inputConnection = mockk<InputConnection>(relaxed = true)
    private lateinit var backspaceHandler: BackspaceHandler

    @Before
    fun setUp() {
        mockkObject(PreferencesHelper)
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns false
        every { ime.keyboard } returns keyboard
        every { ime.keyboardView } returns keyboardView
        every { ime.getInputConnection() } returns inputConnection
        every { ime.language } returns "English"
        backspaceHandler = BackspaceHandler(ime)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun handleBackspace_whenInputConnectionNull_doesNotCrash() {
        every { ime.getInputConnection() } returns null

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = false)

        verify(exactly = 0) { inputConnection.deleteSurroundingText(any(), any()) }
    }

    @Test
    fun handleBackspace_singleCharacter_deletesOneCharacter() {
        every { inputConnection.getSelectedText(any()) } returns null

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = false)

        verify { inputConnection.deleteSurroundingText(1, 0) }
    }

    @Test
    fun handleBackspace_longPress_wordByWordEnabled_deletesWord() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns true
        every { inputConnection.getTextBeforeCursor(any(), any()) } returns "hello world"

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = true)

        verify { inputConnection.deleteSurroundingText(5, 0) }
    }

    @Test
    fun handleBackspace_longPress_wordByWordEnabled_withTrailingSpace_deletesWordAndSpace() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns true
        every { inputConnection.getTextBeforeCursor(any(), any()) } returns "hello world "

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = true)

        verify { inputConnection.deleteSurroundingText(6, 0) }
    }

    @Test
    fun handleBackspace_longPress_wordByWordDisabled_deletesSingleCharacter() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns false
        every { inputConnection.getTextBeforeCursor(any(), any()) } returns "hello world"

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = true)

        verify { inputConnection.deleteSurroundingText(1, 0) }
    }

    @Test
    fun handleBackspace_whenShiftOnOneChar_resetsShiftStateOnKeyboardView() {
        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = false)

        verify { keyboardView.setShifted(SHIFT_OFF) }
    }

    @Test
    fun handleBackspace_lastCharacterInTextField_turnsShiftOn() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { inputConnection.getTextBeforeCursor(1, 0) } returns ""
        every { ime.getEditorInfo() } returns EditorInfo().apply { inputType = TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_CAP_SENTENCES }

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = false)

        verify { keyboard.mShiftState = SHIFT_ON_ONE_CHAR }
    }

    @Test
    fun handleBackspace_lastCharacterInEmailField_leavesShiftOff() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { inputConnection.getTextBeforeCursor(1, 0) } returns ""
        every { ime.getEditorInfo() } returns EditorInfo().apply { inputType = TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_EMAIL_ADDRESS }

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = false)

        verify(exactly = 0) { keyboard.mShiftState = SHIFT_ON_ONE_CHAR }
    }

    @Test
    fun handleBackspace_longPress_wordWithCurlyApostrophe_deletesEntireWord() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns true
        every { inputConnection.getTextBeforeCursor(any(), any()) } returns "hello don’t"

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = true)

        verify { inputConnection.deleteSurroundingText(5, 0) }
    }

    @Test
    fun handleBackspace_longPress_wordByWordEnabled_emojiAtCursor_deletesFullEmoji() {
        every { inputConnection.getSelectedText(any()) } returns null
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns true
        every { inputConnection.getTextBeforeCursor(any(), any()) } returns "hello \uD83D\uDCD6"

        backspaceHandler.handleBackspace(isCommandBar = false, isLongPress = true)

        verify { inputConnection.deleteSurroundingText(2, 0) }
    }

    @Test
    fun getRepeatInterval_wordByWordEnabled_returnsWordDeletionInterval() {
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns true

        val interval = backspaceHandler.getRepeatInterval()

        assert(interval == KeyboardView.WORD_DELETION_REPEAT_INTERVAL)
    }

    @Test
    fun getRepeatInterval_wordByWordDisabled_returnsDefaultInterval() {
        every { PreferencesHelper.getIsWordByWordDeletionEnabled(any(), any()) } returns false

        val interval = backspaceHandler.getRepeatInterval()

        assert(interval == KeyboardView.DEFAULT_REPEAT_INTERVAL)
    }
}
