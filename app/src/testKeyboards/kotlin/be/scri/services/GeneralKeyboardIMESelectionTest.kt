// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import android.text.InputType
import be.scri.helpers.AutocompletionHandler
import be.scri.helpers.SuggestionHandler
import io.mockk.mockk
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
    fun syncSuggestionsForSelection_cursorAfterSpace_clearsAutocompleteIfActiveOnly() {
        ime.syncSuggestionsForSelection(6, 6, "hello ", InputType.TYPE_CLASS_TEXT)

        verify { autocompletionHandler.clearAutocompleteIfActive() }
        verify(exactly = 0) { autocompletionHandler.clearAutocomplete() }
        verify(exactly = 0) { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
    }

    @Test
    fun syncSuggestionsForSelection_cursorInsideWord_skipsAutocomplete() {
        ime.syncSuggestionsForSelection(3, 3, "hel", InputType.TYPE_CLASS_TEXT, "lo")

        verify { autocompletionHandler.clearAutocomplete() }
        verify(exactly = 0) { autocompletionHandler.processAutocomplete(any()) }
        verify { suggestionHandler.processEmojiSuggestions("hel") }
    }
}
