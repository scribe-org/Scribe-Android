// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import android.text.InputType
import android.view.inputmethod.EditorInfo.IME_ACTION_NONE
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.InputConnection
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
        ime = Robolectric.buildService(TestGeneralKeyboardIME::class.java).create().get()
        ime.testInputConnection = mockIc
        ime.onCreateInputView()
    }

    @Test
    fun `space in symbol mode does not crash when getExtractedText returns null`() {
        every { mockIc.getExtractedText(any(), any()) } returns null

        ime.handleElseCondition(
            code = KeyboardBase.KEYCODE_SPACE,
            keyboardMode = ime.keyboardSymbols,
            commandBarState = false,
        )

        verify { mockIc.commitText(" ", 1) }
        assertFalse(ime.switchToLetters)
    }

    @Test
    fun `space in symbol mode sets switchToLetters when extracted text changes`() {
        val before = ExtractedText().apply { text = "1" }
        val after = ExtractedText().apply { text = "1 " }
        every { mockIc.getExtractedText(any(), any()) } returnsMany listOf(before, after)

        ime.handleElseCondition(
            code = KeyboardBase.KEYCODE_SPACE,
            keyboardMode = ime.keyboardSymbols,
            commandBarState = false,
        )

        verify { mockIc.commitText(" ", 1) }
        assertTrue(ime.switchToLetters)
    }
}
