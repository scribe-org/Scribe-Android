// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import android.text.InputType
import android.view.inputmethod.EditorInfo.IME_ACTION_NONE
import android.view.inputmethod.InputConnection
import android.view.inputmethod.SurroundingText
import be.scri.R
import be.scri.helpers.KeyboardBase
import be.scri.models.ScribeLanguage
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SymbolSpaceExtractedTextTest {
    private lateinit var mockIc: InputConnection
    private lateinit var ime: TestGeneralKeyboardIME

    class TestGeneralKeyboardIME : GeneralKeyboardIME(ScribeLanguage.ENGLISH) {
        var testInputConnection: InputConnection? = null

        override fun getCurrentInputConnection(): InputConnection? = testInputConnection

        override fun getKeyboardLayoutXML(): Int = R.xml.keys_letters_english

        override val keyboardLetters: Int = 0
        override val keyboardSymbols: Int = 1
        override val keyboardSymbolShift: Int = 2
        override var lastShiftPressTS: Long = 0L
        override var keyboardMode: Int = keyboardSymbols
        override var inputTypeClass: Int = InputType.TYPE_CLASS_TEXT
        override var enterKeyType: Int = IME_ACTION_NONE
        override var switchToLetters: Boolean = false
    }

    @Before
    fun setUp() {
        mockIc = mockk(relaxed = true)
        every { mockIc.commitText(" ", 1) } returns true
        ime = Robolectric.buildService(TestGeneralKeyboardIME::class.java).create().get()
        ime.testInputConnection = mockIc
        ime.onCreateInputView()
    }

    private fun pressSpace() {
        ime.handleElseCondition(
            code = KeyboardBase.KEYCODE_SPACE,
            keyboardMode = ime.keyboardSymbols,
            commandBarState = false,
        )
        verify(exactly = 1) { mockIc.commitText(" ", 1) }
        verify(exactly = 0) { mockIc.getExtractedText(any(), any()) }
    }

    @Test
    fun `unavailable context still commits space and stays on symbols`() {
        every { mockIc.getSurroundingText(any(), any(), any()) } returns null
        pressSpace()
        assertFalse(ime.switchToLetters)
    }

    @Test
    fun `negative selection end still commits space and stays on symbols`() {
        every { mockIc.getSurroundingText(20, 0, 0) } returns SurroundingText("1", 1, -1, 0)
        pressSpace()
        assertFalse(ime.switchToLetters)
    }

    @Test
    fun `selection beyond the returned text uses the available prefix`() {
        val before = SurroundingText("1", 5, 5, 0)
        val after = SurroundingText("1 ", 5, 5, 0)
        every { mockIc.getSurroundingText(20, 0, 0) } returnsMany listOf(before, after)
        pressSpace()
        assertTrue(ime.switchToLetters)
    }

    @Test
    fun `accepted space switches to letters using bounded context`() {
        val before = SurroundingText("1", 1, 1, 0)
        val after = SurroundingText("1 ", 2, 2, 0)
        every { mockIc.getSurroundingText(20, 0, 0) } returnsMany listOf(before, after)
        pressSpace()
        assertTrue(ime.switchToLetters)
    }

    @Test
    fun `length filter rejects space despite successful commit call`() {
        every { mockIc.getSurroundingText(20, 0, 0) } returns SurroundingText("1", 1, 1, 0)
        pressSpace()
        assertFalse(ime.switchToLetters)
    }

    @Test
    fun `cursor movement distinguishes identical whitespace windows`() {
        val spaces = " ".repeat(20)
        val before = SurroundingText(spaces, 20, 20, 10)
        val after = SurroundingText(spaces, 20, 20, 11)
        every { mockIc.getSurroundingText(20, 0, 0) } returnsMany listOf(before, after)
        pressSpace()
        assertTrue(ime.switchToLetters)
    }

    @Test
    fun `failed commit skips the second editor read`() {
        every { mockIc.getSurroundingText(20, 0, 0) } returns SurroundingText("1", 1, 1, 0)
        every { mockIc.commitText(" ", 1) } returns false
        pressSpace()
        verify(exactly = 1) { mockIc.getSurroundingText(20, 0, 0) }
        assertFalse(ime.switchToLetters)
    }

    @Test
    @Config(sdk = [30])
    fun `older editors use bounded prefix reads`() {
        every { mockIc.getTextBeforeCursor(20, 0) } returnsMany listOf("1", "1 ")
        pressSpace()
        assertTrue(ime.switchToLetters)
    }

    @Test
    @Config(sdk = [30])
    fun `older editors stay on symbols when repeated spaces leave the prefix unchanged`() {
        val spaces = " ".repeat(20)
        every { mockIc.getTextBeforeCursor(20, 0) } returns spaces

        pressSpace()

        verify(exactly = 2) { mockIc.getTextBeforeCursor(20, 0) }
        assertFalse(ime.switchToLetters)
    }
}
