// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import be.scri.helpers.KeyboardIMEContext.Companion.COMMIT_TEXT_CURSOR_POSITION
import be.scri.helpers.KeyboardIMEContext.Companion.MAX_TEXT_LENGTH
import be.scri.models.ScribeState

/**
 * Handles key events for keyboard services implementing [KeyboardIMEContext].
 * This class processes raw key codes, determines the appropriate action based on the
 * current keyboard state and the key pressed, and delegates to specific handlers
 * or directly interacts with the [KeyboardIMEContext] instance.
 *
 * @property ime The [KeyboardIMEContext] instance this handler is associated with.
 */
@Suppress("TooManyFunctions")
class KeyHandler(
    private val ime: KeyboardIMEContext,
) {
    private val suggestionHandler = ime.suggestionHandler
    private val spaceKeyProcessor = SpaceKeyProcessor(ime, suggestionHandler)
    private val autocompletionHandler = ime.autocompletionHandler

    /** Tracks if the last key pressed was a space, used for "period on double space" logic. */
    private var wasLastKeySpace: Boolean = false

    /**
     * Handles a key press event. This is the main entry point for processing key codes from the keyboard.
     * It routes the key code to the appropriate handler method based on the code and the current IME state.
     *
     * @param code The integer code of the key that was pressed (e.g., from [KeyboardBase]).
     * @param language The current keyboard language.
     */
    fun handleKey(
        code: Int,
        language: String,
    ) {
        val inputConnection = ime.getInputConnection()
        if (inputConnection == null || ime.keyboard == null) {
            wasLastKeySpace = false
            return
        }

        resetShiftIfNeeded(code)

        if (code != KeyboardBase.KEYCODE_SHIFT && code != KeyboardBase.KEYCODE_MODE_CHANGE) {
            ime.hideClipboardSuggestionChip()
        }

        val previousWasLastKeySpace = wasLastKeySpace
        if (code != KeyboardBase.KEYCODE_SPACE && code != KeyboardBase.KEYCODE_ENTER) {
            suggestionHandler.clearLinguisticSuggestions()
        }

        val resetWLSAtEnd = processKeyCode(code, language, inputConnection, previousWasLastKeySpace)

        if (resetWLSAtEnd) {
            wasLastKeySpace = false
        }
    }

    /**
     * Processes the key code and returns whether to reset wasLastKeySpace at the end.
     *
     * @param code The key code to process.
     * @param language The current keyboard language.
     * @param inputConnection The current input connection.
     * @param previousWasLastKeySpace The previous state of wasLastKeySpace.
     *
     * @return true to reset wasLastKeySpace, false to preserve it.
     */
    private fun processKeyCode(
        code: Int,
        language: String,
        inputConnection: InputConnection,
        previousWasLastKeySpace: Boolean,
    ): Boolean =
        when (code) {
            KeyboardBase.KEYCODE_TAB -> {
                commitTab(inputConnection)
                true
            }

            KeyboardBase.KEYCODE_CAPS_LOCK -> {
                handleCapsLock()
                true
            }

            KeyboardBase.KEYCODE_DELETE -> {
                handleDeleteKey()
                true
            }

            KeyboardBase.KEYCODE_SHIFT -> {
                handleShiftKeyPress(previousWasLastKeySpace)
            }

            KeyboardBase.KEYCODE_ENTER -> {
                handleEnterKey()
                true
            }

            KeyboardBase.KEYCODE_MODE_CHANGE -> {
                handleModeChangeKey()
                true
            }

            KeyboardBase.KEYCODE_FLOAT_TOGGLE -> {
                ime.toggleFloatingMode()
                true
            }

            KeyboardBase.KEYCODE_SPACE -> {
                handleSpaceKeyPress(previousWasLastKeySpace)
            }

            in KeyboardBase.NAVIGATION_KEYS -> {
                handleNavigationKey(code)
                true
            }

            in KeyboardBase.SCRIBE_VIEW_KEYS -> {
                handleScribeViewKey(code, language)
                true
            }

            KeyboardBase.CODE_CURRENCY -> {
                handleCurrencyKey(language)
                true
            }

            KeyboardBase.KEYCODE_EMOJI -> {
                ime.openEmojiKeyboard()
                true
            }

            KeyboardBase.KEYCODE_CLIPBOARD -> {
                ime.openClipboardPanel()
                true
            }

            else -> {
                handleDefaultKey(code, language)
                true
            }
        }

    /**
     * Handles the shift key press and returns whether to reset wasLastKeySpace at the end.
     *
     * @param previousWasLastKeySpace The previous state of wasLastKeySpace.
     *
     * @return False to preserve wasLastKeySpace state, true to reset it.
     */
    private fun handleShiftKeyPress(previousWasLastKeySpace: Boolean): Boolean {
        handleShiftKey()
        wasLastKeySpace = previousWasLastKeySpace
        return false
    }

    /**
     * Handles the space key press and returns whether to reset wasLastKeySpace at the end.
     *
     * @param previousWasLastKeySpace The previous state of wasLastKeySpace.
     *
     * @return False to preserve wasLastKeySpace state, true to reset it.
     */
    private fun handleSpaceKeyPress(previousWasLastKeySpace: Boolean): Boolean {
        wasLastKeySpace = spaceKeyProcessor.processKeycodeSpace(previousWasLastKeySpace)
        return false
    }

    /**
     * Resets the shift key's double-tap timestamp if the pressed key is not the shift key itself.
     * This is used to manage the "shift lock on double-tap" feature.
     *
     * @param code The integer code of the key that was pressed.
     */
    private fun resetShiftIfNeeded(code: Int) {
        if (code != KeyboardBase.KEYCODE_SHIFT) {
            ime.lastShiftPressTS = 0
        }
    }

    /**
     * Commits a tab character to the current input connection.
     *
     * @param inputConnection The active input connection.
     */
    private fun commitTab(inputConnection: InputConnection) {
        inputConnection.commitText("\t", COMMIT_TEXT_CURSOR_POSITION)
    }

    /**
     * Toggles the state of the caps lock on the keyboard.
     * If the shift state is off, it changes to locked; otherwise, it turns it off.
     */
    private fun handleCapsLock() {
        ime.keyboard?.let { kb ->
            val newState =
                if (kb.mShiftState == KeyboardBase.SHIFT_OFF) {
                    KeyboardBase.SHIFT_LOCKED
                } else {
                    KeyboardBase.SHIFT_OFF
                }
            if (kb.setShifted(newState)) {
                ime.keyboardView?.invalidateAllKeys()
            }
        }
    }

    /**
     * Handles the delete/backspace key press. It delegates the deletion logic to the IME
     * and then triggers a re-evaluation of word suggestions based on the new text.
     */

    private fun handleDeleteKey() {
        ime.handleDelete(ime.isDeleteRepeating()) // pass the actual repeating status

        if (ime.currentState == ScribeState.IDLE) {
            val currentWord = ime.getLastWordBeforeCursor()
            autocompletionHandler.processAutocomplete(currentWord)
            suggestionHandler.processEmojiSuggestions(currentWord)
        }
    }

    /**
     * Handles the currency symbol key press. It inserts the user's selected currency symbol for the
     * active layout language (translation source language while translating, otherwise target language)
     * into the active command bar, or into the host input field when idle.
     */
    private fun handleCurrencyKey(language: String) {
        val currencyLanguage =
            if (ime.currentState == ScribeState.TRANSLATE) {
                PreferencesHelper.getTranslationSourceLanguage(ime.imeContext, language)
            } else {
                language
            }
        val currencySymbol = PreferencesHelper.getDefaultCurrencySymbol(ime.imeContext, currencyLanguage)
        if (isCommandBarActive()) {
            ime.uiManager.appendCommandBarText(currencySymbol)
            suggestionHandler.clearAllSuggestionsAndHideButtonUI()
            autocompletionHandler.clearAutocomplete()
        } else {
            ime.getInputConnection()?.commitText(currencySymbol, 1)

            // Process emoji suggestions if in idle state.
            if (ime.currentState == ScribeState.IDLE) {
                suggestionHandler.processEmojiSuggestions(ime.getLastWordBeforeCursor())
            }
        }
    }

    /**
     * Handles the shift key press. It delegates the logic for changing the shift state to the IME
     * and then invalidates the keyboard view to reflect the change.
     */
    private fun handleShiftKey() {
        ime.handleKeyboardLetters(ime.keyboardMode, ime.keyboardView)
        ime.keyboardView?.invalidateAllKeys()
    }

    /**
     * Handles the enter key press by delegating the complex logic (e.g., command execution,
     * editor action) to the main IME class.
     */
    private fun handleEnterKey() {
        ime.handleKeycodeEnter()
    }

    /**
     * Handles the mode change key press (e.g., switching to the symbol keyboard).
     * It delegates the logic to the IME and clears any active suggestions.
     */
    private fun handleModeChangeKey() {
        ime.handleModeChange(ime.keyboardMode, ime.keyboardView, ime.imeContext)
        suggestionHandler.clearAllSuggestionsAndHideButtonUI()
    }

    /**
     * Handles navigation keys (left/right arrows).
     *
     * @param code The key code, used to determine direction.
     */
    private fun handleNavigationKey(code: Int) {
        val isRight = code == KeyboardBase.KEYCODE_RIGHT_ARROW
        ime.getInputConnection()?.let { ic ->
            val extracted = ic.getExtractedText(ExtractedTextRequest(), 0) ?: return@let
            if (extracted.selectionStart < 0) return@let
            val currentPos = extracted.startOffset + extracted.selectionStart
            val newPos =
                if (isRight) {
                    val textAfter = ic.getTextAfterCursor(MAX_TEXT_LENGTH, 0)?.toString() ?: ""
                    (currentPos + 1).coerceAtMost(currentPos + textAfter.length)
                } else {
                    (currentPos - 1).coerceAtLeast(0)
                }
            ic.setSelection(newPos, newPos)
            suggestionHandler.processEmojiSuggestions(ime.getLastWordBeforeCursor())
        }
    }

    /**
     * Handles all special keys related to the Scribe command views (conjugation, etc.).
     *
     * @param code The key code of the pressed key.
     * @param language The current keyboard language.
     */
    private fun handleScribeViewKey(
        code: Int,
        language: String,
    ) {
        when (code) {
            KeyboardBase.DISPLAY_LEFT, KeyboardBase.DISPLAY_RIGHT -> {
                handleConjugateCycleKeys(code, ime.imeContext)
            }

            else -> {
                handleConjugateSelectionKey(code, language)
            }
        }
    }

    /**
     * Handles the cycle keys (< >) in the conjugation view, which move between different
     * tenses or moods (e.g., Present, Past, Future). It updates a shared preference to
     * track the current index and refreshes the UI.
     *
     * @param code The key code, used to determine direction (left or right).
     * @param context The application context to access SharedPreferences.
     */
    private fun handleConjugateCycleKeys(
        code: Int,
        context: Context,
    ) {
        val preferenceKey = if (ime.currentState == ScribeState.SELECT_DECLENSION) "declension_index" else "conjugate_index"
        val delta = if (code == KeyboardBase.DISPLAY_LEFT) 1 else -1
        val currentValue = PreferencesHelper.updateKeyboardIndex(context, preferenceKey, delta)

        ime.updateUI()
    }

    /**
     * Handles a key press on a specific conjugation key (e.g., "1st Person Singular").
     * If the conjugation has multiple forms, it triggers a sub-view; otherwise, it commits
     * the selected form to the input field and returns to the idle state.
     *
     * @param code The key code of the selected conjugation.
     * @param language The current keyboard language.
     */
    private fun handleConjugateSelectionKey(
        code: Int,
        language: String,
    ) {
        if (!ime.returnIsSubsequentRequired()) {
            ime.handleConjugateKeys(code, false)
            ime.moveToIdleState()
            ime.saveConjugateModeType(language, isSubsequentArea = false)
        } else {
            val word = ime.handleConjugateKeys(code, true)
            ime.setupConjugateSubView(ime.returnSubsequentData(), word)
        }
    }

    /**
     * Handles default key presses (regular characters, numbers, symbols).
     * Commits the character to the input connection and processes suggestions.
     *
     * @param code The key code representing the character to input.
     */

    private fun handleDefaultKey(
        code: Int,
        language: String,
    ) {
        val isCommandBarActive = isCommandBarActive()

        val charCode = code.toChar()
        val isPunctuation = charCode in punctuationToCheck
        val isAutoSpaceEnabled =
            !isCommandBarActive &&
                isPunctuation &&
                !SensitiveInputHelper.isPasswordInput(ime.getEditorInfo()?.inputType ?: 0) &&
                PreferencesHelper.getAutoSpaceAfterPunctuationPreference(ime.imeContext, language)

        if (isAutoSpaceEnabled) {
            val ic = ime.getInputConnection()
            val textBefore = ic?.getTextBeforeCursor(2, 0)?.toString()
            if (textBefore != null && textBefore.length == 2 && textBefore.endsWith(" ")) {
                val charBeforeSpace = textBefore[0]
                if (charBeforeSpace in punctuationToCheck) {
                    ic.deleteSurroundingText(1, 0)
                }
            }
        }

        ime.handleElseCondition(code, ime.keyboardMode, isCommandBarActive)

        if (isAutoSpaceEnabled) {
            val ic = ime.getInputConnection()
            val textBefore = ic?.getTextBeforeCursor(2, 0)?.toString()
            if (textBefore != null && textBefore.length == 2) {
                val prevChar = textBefore[0]
                val typedPunct = textBefore[1]
                if (typedPunct in punctuationToCheck && !prevChar.isWhitespace() && prevChar !in punctuationToCheck) {
                    ic.commitText(" ", 1)
                    if (typedPunct in punctuationFollowedByCapitalization) {
                        ime.keyboardView?.setShifted(SHIFT_ON_ONE_CHAR)
                    }
                }
            }
        }

        if (ime.currentState == ScribeState.IDLE) {
            val currentWord = ime.getLastWordBeforeCursor()
            autocompletionHandler.processAutocomplete(currentWord)
            suggestionHandler.processEmojiSuggestions(currentWord)
        } else if (isCommandBarActive) {
            suggestionHandler.clearAllSuggestionsAndHideButtonUI()
            autocompletionHandler.clearAutocomplete()
        }
    }

    private fun isCommandBarActive(): Boolean =
        when (ime.currentState) {
            ScribeState.TRANSLATE,
            ScribeState.CONJUGATE,
            ScribeState.PLURAL,
            -> true

            // use command bar for actual commands
            else -> false // use main input field for IDLE and SELECT_COMMAND
        }
}
