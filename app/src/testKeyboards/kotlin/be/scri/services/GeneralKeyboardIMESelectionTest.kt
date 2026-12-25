// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import be.scri.helpers.AutocompletionHandler
import be.scri.helpers.KeyboardBase
import be.scri.helpers.SHIFT_ON_ONE_CHAR
import be.scri.helpers.ShiftHandler
import be.scri.helpers.SuggestionHandler
import be.scri.helpers.ui.KeyboardUIManager
import be.scri.models.ScribeState
import be.scri.views.KeyboardView
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GeneralKeyboardIMESelectionTest {
    private lateinit var ime: GeneralKeyboardIME
    private lateinit var autocompletionHandler: AutocompletionHandler
    private lateinit var suggestionHandler: SuggestionHandler

    @Before
    fun setUp() {
        ime = EnglishKeyboardIME()
        autocompletionHandler = mockk(relaxed = true)
        suggestionHandler = mockk(relaxed = true)
        ime.autocompletionHandler = autocompletionHandler
        ime.suggestionHandler = suggestionHandler
    }

    @Test
    fun syncSuggestionsForSelection_emptyText_clearsAll() {
        ime.syncSuggestionsForSelection(0, 0, "", InputType.TYPE_CLASS_TEXT)

        verify { autocompletionHandler.clearAutocomplete() }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
    }

    @Test
    fun syncSuggestionsForSelection_nonCollapsedSelection_clearsAll() {
        ime.syncSuggestionsForSelection(0, 3, "hel", InputType.TYPE_CLASS_TEXT)

        verify { autocompletionHandler.clearAutocomplete() }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
        verify(exactly = 0) { autocompletionHandler.processAutocomplete(any()) }
    }

    @Test
    fun syncSuggestionsForSelection_passwordField_clearsAll() {
        val passwordType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        ime.syncSuggestionsForSelection(6, 6, "secret", passwordType)

        verify { autocompletionHandler.clearAutocomplete() }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
        verify(exactly = 0) { autocompletionHandler.processAutocomplete(any()) }
    }

    @Test
    fun syncSuggestionsForSelection_cursorOnWord_processesAutocompleteAndEmoji() {
        ime.syncSuggestionsForSelection(8, 8, "hello wo", InputType.TYPE_CLASS_TEXT)

        verify { autocompletionHandler.processAutocomplete("wo") }
        verify { suggestionHandler.processEmojiSuggestions("wo") }
    }

    @Test
    fun syncSuggestionsForSelection_cursorAfterSpaceOnMove_refreshesHintsForPreviousWord() {
        ime.syncSuggestionsForSelection(6, 6, "hello ", InputType.TYPE_CLASS_TEXT, isCursorMove = true)

        verify { autocompletionHandler.clearAutocompleteIfActive() }
        verify { suggestionHandler.processLinguisticSuggestions("hello") }
        verify { suggestionHandler.processWordSuggestions("hello") }
        verify { suggestionHandler.processEmojiSuggestions("hello") }
    }

    @Test
    fun syncSuggestionsForSelection_cursorAfterSpaceWhileTyping_onlyClearsActiveAutocomplete() {
        ime.syncSuggestionsForSelection(6, 6, "hello ", InputType.TYPE_CLASS_TEXT, isCursorMove = false)

        verify { autocompletionHandler.clearAutocompleteIfActive() }
        verify(exactly = 0) { autocompletionHandler.clearAutocomplete() }
        verify(exactly = 0) { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
        verify(exactly = 0) { suggestionHandler.processEmojiSuggestions(any()) }
    }

    @Test
    fun syncSuggestionsForSelection_afterPunctuation_clearsAutocompleteAndEmoji() {
        ime.syncSuggestionsForSelection(6, 6, "hello!", InputType.TYPE_CLASS_TEXT)

        verify { autocompletionHandler.clearAutocomplete() }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
    }

    @Test
    fun syncSuggestionsForSelection_cursorInsideWord_skipsAutocomplete() {
        ime.syncSuggestionsForSelection(3, 3, "hel", InputType.TYPE_CLASS_TEXT, "lo")

        verify { autocompletionHandler.clearAutocomplete() }
        verify(exactly = 0) { autocompletionHandler.processAutocomplete(any()) }
        verify { suggestionHandler.processEmojiSuggestions("hel") }
    }

    @Test
    fun onUpdateSelection_withoutUiManager_returnsEarly() {
        val spyIme = spyk(EnglishKeyboardIME())
        spyIme.currentState = ScribeState.IDLE
        spyIme.autocompletionHandler = autocompletionHandler
        spyIme.suggestionHandler = suggestionHandler

        spyIme.onUpdateSelection(0, 0, 5, 5, -1, -1)

        verify(exactly = 0) { autocompletionHandler.clearAutocomplete() }
        verify(exactly = 0) { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
    }

    @Test
    fun onUpdateSelection_periodSpaceInFieldWithoutCapFlags_preservesShiftAndSkipsDuplicateEmojiLookup() {
        val spyIme = spyk(EnglishKeyboardIME())
        val keyboard = mockk<KeyboardBase>(relaxed = true)
        val keyboardView = mockk<KeyboardView>(relaxed = true)
        val inputConnection = mockk<InputConnection>(relaxed = true)
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }

        every { keyboard.mShiftState } returns SHIFT_ON_ONE_CHAR
        every { spyIme.currentInputEditorInfo } returns editorInfo
        every { spyIme.currentInputConnection } returns inputConnection
        every { inputConnection.getTextBeforeCursor(any(), 0) } returns "Hello. "
        every { inputConnection.getTextAfterCursor(1, 0) } returns ""
        every { inputConnection.getCursorCapsMode(InputType.TYPE_CLASS_TEXT) } returns 0

        spyIme.currentState = ScribeState.IDLE
        spyIme.keyboardMode = spyIme.keyboardLetters
        spyIme.keyboard = keyboard
        spyIme.keyboardView = keyboardView
        spyIme.uiManager = mockk<KeyboardUIManager>(relaxed = true)
        spyIme.autocompletionHandler = autocompletionHandler
        spyIme.suggestionHandler = suggestionHandler
        every { spyIme.shiftHandler } returns ShiftHandler(spyIme)

        spyIme.onUpdateSelection(6, 6, 7, 7, -1, -1)

        verify(exactly = 0) { keyboardView.setShifted(any()) }
        verify(exactly = 0) { suggestionHandler.processEmojiSuggestions(any()) }
        verify { autocompletionHandler.clearAutocompleteIfActive() }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
    }

    @Test
    fun onUpdateSelection_oneCharCursorMove_refreshesSuggestions() {
        val spyIme = spyk(EnglishKeyboardIME())
        val keyboard = mockk<KeyboardBase>(relaxed = true)
        val keyboardView = mockk<KeyboardView>(relaxed = true)
        val inputConnection = mockk<InputConnection>(relaxed = true)
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }

        every { spyIme.currentInputEditorInfo } returns editorInfo
        every { spyIme.currentInputConnection } returns inputConnection
        every { inputConnection.getTextBeforeCursor(any(), 0) } returns "hello "
        every { inputConnection.getTextAfterCursor(1, 0) } returns "w"
        every { inputConnection.getCursorCapsMode(InputType.TYPE_CLASS_TEXT) } returns 0

        spyIme.currentState = ScribeState.IDLE
        spyIme.keyboardMode = spyIme.keyboardLetters
        spyIme.keyboard = keyboard
        spyIme.keyboardView = keyboardView
        spyIme.uiManager = mockk<KeyboardUIManager>(relaxed = true)
        spyIme.autocompletionHandler = autocompletionHandler
        spyIme.suggestionHandler = suggestionHandler
        every { spyIme.shiftHandler } returns ShiftHandler(spyIme)

        spyIme.onUpdateSelection(7, 7, 6, 6, -1, -1)

        verify { suggestionHandler.processLinguisticSuggestions("hello") }
        verify { suggestionHandler.processWordSuggestions("hello") }
        verify { suggestionHandler.processEmojiSuggestions("hello") }
    }

    @Test
    fun syncSuggestionsForSelection_normalTyping_skipsDuplicateAutocompleteAndEmojiLookup() {
        ime.syncSuggestionsForSelection(5, 5, "hello", InputType.TYPE_CLASS_TEXT, isCursorMove = false)

        verify(exactly = 0) { autocompletionHandler.processAutocomplete(any()) }
        verify(exactly = 0) { suggestionHandler.processEmojiSuggestions(any()) }
    }

    @Test
    fun syncSuggestionsForSelection_spaceAfterSentenceEndingPunctuation_clearsSuggestions() {
        ime.syncSuggestionsForSelection(7, 7, "Hello. ", InputType.TYPE_CLASS_TEXT, isCursorMove = true)

        verify { autocompletionHandler.clearAutocompleteIfActive() }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
        verify(exactly = 0) { suggestionHandler.processLinguisticSuggestions(any()) }
        verify(exactly = 0) { suggestionHandler.processWordSuggestions(any()) }
        verify(exactly = 0) { suggestionHandler.processEmojiSuggestions(any()) }
    }
}
