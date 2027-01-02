// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import android.text.InputType
import be.scri.BuildConfig
import be.scri.R
import be.scri.services.GeneralKeyboardIME
import be.scri.views.KeyboardView

private const val DEFAULT_SHIFT_PERM_TOGGLE_SPEED = 500

/**
 * Encapsulates shift state machine management, caps lock double-tap timing,
 * and keyboard mode switching between letters and symbols.
 */
class ShiftHandler(
    private val ime: GeneralKeyboardIME,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val keyboardFactory: (Context, Int, Int, Int) -> KeyboardBase = { context, xml, enterKeyType, width ->
        KeyboardBase(context, xml, enterKeyType, width)
    },
) {
    var lastShiftPressTS: Long
        get() = ime.lastShiftPressTS
        set(value) {
            ime.lastShiftPressTS = value
        }

    private val shiftPermToggleSpeed: Int = DEFAULT_SHIFT_PERM_TOGGLE_SPEED

    /**
     * Handles the logic for the Shift key. It cycles through shift states (off, on-for-one-char, caps lock)
     * on the letter keyboard, and toggles between symbol pages on the symbol keyboard.
     *
     * @param keyboardMode The current keyboard mode.
     * @param keyboardView The instance of the keyboard view.
     */
    fun handleKeyboardLetters(
        keyboardMode: Int,
        keyboardView: KeyboardView?,
    ) {
        if (keyboardMode == ime.keyboardLetters) {
            val shiftState = keyboardView?.mKeyboard?.mShiftState ?: SHIFT_OFF
            val currentTime = timeProvider()
            when {
                shiftState == SHIFT_ON_PERMANENT -> keyboardView?.setShifted(SHIFT_OFF)
                currentTime - ime.lastShiftPressTS < shiftPermToggleSpeed -> keyboardView?.setShifted(SHIFT_ON_PERMANENT)
                shiftState == SHIFT_ON_ONE_CHAR -> keyboardView?.setShifted(SHIFT_OFF)
                shiftState == SHIFT_OFF -> keyboardView?.setShifted(SHIFT_ON_ONE_CHAR)
            }
            ime.lastShiftPressTS = currentTime
        } else {
            val keyboardXml =
                if (keyboardMode == ime.keyboardSymbols) {
                    ime.keyboardMode = ime.keyboardSymbolShift
                    R.xml.keys_symbols_shift
                } else {
                    ime.keyboardMode = ime.keyboardSymbols
                    ime.getPrimarySymbolKeyboardLayoutXML()
                }
            ime.keyboard =
                keyboardFactory(ime, keyboardXml, ime.enterKeyType, ime.getKeyboardWidth())
                    .also { keyboardView?.setKeyboard(it) }
            if (BuildConfig.DEBUG && keyboardView?.mKeyboard != null) {
                check(ime.keyboard === keyboardView.mKeyboard) {
                    "Invariant violated: ime.keyboard !== keyboardView.mKeyboard"
                }
            }

            // Handle switching back to the primary number and symbols layout when on secondary.
            if (keyboardXml == R.xml.keys_symbols) {
                ime.uiManager.setupCurrencySymbol(ime.getActiveLayoutLanguage())
            }
        }
    }

    /**
     * Handles switching between the letter and symbol keyboards.
     *
     * @param keyboardMode The current keyboard mode (letters or symbols).
     * @param keyboardView The instance of the keyboard view.
     * @param context The application context.
     */
    fun handleModeChange(
        keyboardMode: Int,
        keyboardView: KeyboardView?,
        context: Context = ime.applicationContext,
    ) {
        val keyboardXml =
            if (keyboardMode == ime.keyboardLetters) {
                ime.keyboardMode = ime.keyboardSymbols
                ime.getPrimarySymbolKeyboardLayoutXML()
            } else {
                ime.keyboardMode = ime.keyboardLetters
                ime.getActiveLetterKeyboardLayoutXML()
            }
        ime.keyboard =
            keyboardFactory(context, keyboardXml, ime.enterKeyType, ime.getKeyboardWidth())
                .also {
                    if (ime.keyboardMode == ime.keyboardLetters) {
                        val wasShifted = it.mShiftState == SHIFT_ON_ONE_CHAR || it.mShiftState == SHIFT_ON_PERMANENT
                        if (wasShifted) {
                            it.setShifted(it.mShiftState)
                        }
                    }
                    keyboardView?.setKeyboard(it)
                }
        if (BuildConfig.DEBUG && keyboardView?.mKeyboard != null) {
            check(ime.keyboard === keyboardView.mKeyboard) {
                "Invariant violated: ime.keyboard !== keyboardView.mKeyboard"
            }
        }
        keyboardView?.invalidateAllKeys()
        if (keyboardXml == R.xml.keys_symbols) {
            ime.uiManager.setupCurrencySymbol(ime.getActiveLayoutLanguage())
        }
    }

    /**
     * Syncs the letter keyboard shift state to match the text before the cursor when selection
     * moves, preserving [SHIFT_ON_PERMANENT] (Caps Lock) and non-letter keyboard modes.
     */
    fun syncAutoCapitalization(
        textBeforeCursor: String?,
        cursorCapsMode: Int,
        inputType: Int = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
    ) {
        if (ime.keyboardMode != ime.keyboardLetters) return
        val keyboard = ime.keyboard ?: return
        if (keyboard.mShiftState == SHIFT_ON_PERMANENT) return
        if (cursorCapsMode == 0 && (inputType and CAP_FLAGS_MASK) == 0) return

        val targetShiftState =
            if (shouldAutoCapitalize(textBeforeCursor, cursorCapsMode, inputType)) {
                SHIFT_ON_ONE_CHAR
            } else {
                SHIFT_OFF
            }
        if (keyboard.mShiftState != targetShiftState) {
            ime.keyboardView?.setShifted(targetShiftState)
        }
    }

    companion object {
        private const val CAP_FLAGS_MASK =
            InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or
                InputType.TYPE_TEXT_FLAG_CAP_WORDS or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

        /** Text fields where a capital first letter is almost always wrong. */
        private val lowercaseTextVariations =
            setOf(
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_URI,
                InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            )

        /**
         * Returns true if an empty field of [inputType] should start with Shift on.
         *
         * Email address, web address and password fields start in lowercase unless they ask for
         * capitals with a cap flag. All other fields start with Shift on.
         */
        internal fun shouldCapitalizeEmptyField(inputType: Int): Boolean {
            if ((inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return true
            if ((inputType and CAP_FLAGS_MASK) != 0) return true
            return (inputType and InputType.TYPE_MASK_VARIATION) !in lowercaseTextVariations
        }

        /**
         * Returns true if auto-capitalization should be enabled given [textBeforeCursor],
         * [cursorCapsMode], and [inputType].
         */
        internal fun shouldAutoCapitalize(
            textBeforeCursor: String?,
            cursorCapsMode: Int,
            inputType: Int = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
        ): Boolean {
            if (cursorCapsMode != 0) return true
            if ((inputType and CAP_FLAGS_MASK) == 0) return false
            if (textBeforeCursor == null) return false
            if (textBeforeCursor.isEmpty()) return true
            val trimmedRight = textBeforeCursor.trimEnd()
            if (trimmedRight.isEmpty()) return true
            return textBeforeCursor.length > trimmedRight.length &&
                trimmedRight.last() in punctuationFollowedByCapitalization
        }
    }
}
