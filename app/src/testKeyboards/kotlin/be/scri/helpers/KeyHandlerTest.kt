// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
import android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import be.scri.models.ScribeState
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

class KeyHandlerTest {
    private val ime = mockk<KeyboardIMEContext>(relaxed = true)
    private val keyboard = mockk<KeyboardBase>(relaxed = true)
    private val inputConnection = mockk<InputConnection>(relaxed = true)
    private lateinit var keyHandler: KeyHandler

    @Before
    fun setUp() {
        every { ime.keyboard } returns keyboard
        every { ime.getInputConnection() } returns inputConnection
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.language } returns "English"
        every { ime.getActiveLayoutLanguage() } answers { callOriginal() }
        keyHandler = KeyHandler(ime)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun enableAutoSpacing(fieldType: Int) {
        mockkObject(PreferencesHelper)
        every { PreferencesHelper.getAutoSpaceAfterPunctuationPreference(any(), "English") } returns true
        every { ime.getEditorInfo() } returns EditorInfo().apply { inputType = fieldType }
        every { ime.isSensitiveInput } returns SensitiveInputHelper.isSensitiveInput(fieldType)
    }

    @Test
    fun handleKey_passwordInput_doesNotAddSpaceAfterPunctuation() {
        enableAutoSpacing(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD)
        every { inputConnection.getTextBeforeCursor(2, 0) } returnsMany listOf("st", "t!")

        keyHandler.handleKey('!'.code, "English")

        verify { ime.handleElseCondition('!'.code, any(), false) }
        verify(exactly = 0) { inputConnection.commitText(" ", 1) }
    }

    @Test
    fun handleKey_passwordInput_preservesExplicitSpaceBeforePunctuation() {
        enableAutoSpacing(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD)
        every { inputConnection.getTextBeforeCursor(2, 0) } returns "! "

        keyHandler.handleKey('?'.code, "English")

        verify(exactly = 0) { inputConnection.deleteSurroundingText(1, 0) }
    }

    @Test
    fun handleKey_regularInput_addsSpaceAfterPunctuation() {
        enableAutoSpacing(TYPE_CLASS_TEXT)
        every { inputConnection.getTextBeforeCursor(2, 0) } returnsMany listOf("st", "t!")

        keyHandler.handleKey('!'.code, "English")

        verify { inputConnection.commitText(" ", 1) }
    }

    @Test
    fun handleKey_noSuggestionsInput_stillAddsSpaceAfterPunctuation() {
        enableAutoSpacing(TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        every { inputConnection.getTextBeforeCursor(2, 0) } returnsMany listOf("st", "t?")

        keyHandler.handleKey('?'.code, "English")

        verify { inputConnection.commitText(" ", 1) }
    }

    @Test
    fun handleKey_repeatedPunctuation_removesSpaceBetweenMarks() {
        enableAutoSpacing(TYPE_CLASS_TEXT)
        every { inputConnection.getTextBeforeCursor(2, 0) } returnsMany listOf("! ", "!!")

        keyHandler.handleKey('!'.code, "English")

        verify { inputConnection.deleteSurroundingText(1, 0) }
        verify(exactly = 0) { inputConnection.commitText(" ", 1) }
    }

    @Test
    fun handleKey_whenInputConnectionNull_returnsEarly() {
        every { ime.getInputConnection() } returns null

        keyHandler.handleKey(KeyboardBase.KEYCODE_DELETE, "English")

        verify(exactly = 0) { ime.handleDelete(any()) }
    }

    @Test
    fun handleKey_whenKeyboardNull_returnsEarly() {
        every { ime.keyboard } returns null

        keyHandler.handleKey(KeyboardBase.KEYCODE_DELETE, "English")

        verify(exactly = 0) { ime.handleDelete(any()) }
    }

    @Test
    fun handleKey_deleteKey_invokesHandleDelete() {
        every { ime.isDeleteRepeating() } returns false

        keyHandler.handleKey(KeyboardBase.KEYCODE_DELETE, "English")

        verify { ime.handleDelete(false) }
    }

    @Test
    fun handleKey_enterKey_invokesHandleKeycodeEnter() {
        keyHandler.handleKey(KeyboardBase.KEYCODE_ENTER, "English")

        verify { ime.handleKeycodeEnter() }
    }

    @Test
    fun handleKey_currencyKeyInTranslate_appendsSourceLanguageCurrencyToCommandBar() {
        val uiManager = mockk<be.scri.helpers.ui.KeyboardUIManager>(relaxed = true)
        mockkObject(PreferencesHelper)
        every { ime.currentState } returns ScribeState.TRANSLATE
        every { ime.language } returns "German"
        every { ime.uiManager } returns uiManager
        every { PreferencesHelper.getTranslationSourceLanguage(any(), "German") } returns "English"
        every { PreferencesHelper.getDefaultCurrencySymbol(any(), "English") } returns "$"
        every { PreferencesHelper.getDefaultCurrencySymbol(any(), "German") } returns "€"

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "German")

        verify { uiManager.appendCommandBarText("$") }
        verify(exactly = 0) { uiManager.appendCommandBarText("€") }
    }
}
