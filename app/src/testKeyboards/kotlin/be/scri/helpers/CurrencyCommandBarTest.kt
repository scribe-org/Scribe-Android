// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import android.view.LayoutInflater
import android.view.inputmethod.InputConnection
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.databinding.InputMethodViewBinding
import be.scri.helpers.ui.KeyboardUIManager
import be.scri.helpers.ui.KeyboardUIManager.KeyboardUIListener
import be.scri.models.ScribeState
import be.scri.services.GeneralKeyboardIME
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurrencyCommandBarTest {
    private lateinit var context: Context
    private lateinit var binding: InputMethodViewBinding
    private lateinit var uiManager: KeyboardUIManager
    private lateinit var inputConnection: InputConnection
    private lateinit var suggestionHandler: SuggestionHandler
    private lateinit var autocompletionHandler: AutocompletionHandler
    private lateinit var ime: KeyboardIMEContext
    private lateinit var keyHandler: KeyHandler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context
            .getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        binding = InputMethodViewBinding.inflate(LayoutInflater.from(context))
        val listener = mockk<KeyboardUIListener>(relaxed = true)
        every { listener.getKeyboardLayoutXML() } returns R.xml.keys_letters_english
        every { listener.getCurrentKeyboardLayoutXML() } returns R.xml.keys_letters_english
        every { listener.onKeyboardActionListener() } returns mockk()
        uiManager = KeyboardUIManager(binding, context, listener)

        inputConnection = mockk(relaxed = true)
        suggestionHandler = mockk(relaxed = true)
        autocompletionHandler = mockk(relaxed = true)
        ime = mockk(relaxed = true)

        every { ime.imeContext } returns context
        every { ime.language } returns "English"
        every { ime.keyboard } returns mockk(relaxed = true)
        every { ime.getInputConnection() } returns inputConnection
        every { ime.uiManager } returns uiManager
        every { ime.binding } returns binding
        every { ime.suggestionHandler } returns suggestionHandler
        every { ime.autocompletionHandler } returns autocompletionHandler
        every { ime.currentState } returns ScribeState.IDLE

        keyHandler = KeyHandler(ime)
    }

    private fun activateCommand(
        state: ScribeState,
        language: String = "English",
        existingText: String? = null,
    ) {
        every { ime.currentState } returns state
        every { ime.language } returns language
        uiManager.updateCommandBarHintAndPrompt(state, language)
        if (existingText != null) {
            binding.commandBar.setTextColor(uiManager.commandBarTextColor)
            uiManager.setCommandBarTextWithCursor(existingText)
        }
    }

    @Test
    fun currencyKey_inTranslateWithExistingText_appendsToCommandBarWithoutHostCommit() {
        activateCommand(ScribeState.TRANSLATE, existingText = "hi#")

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("hi#$${GeneralKeyboardIME.CUSTOM_CURSOR}", binding.commandBar.text.toString())
        assertEquals(uiManager.commandBarTextColor, binding.commandBar.currentTextColor)
        verify(exactly = 0) { inputConnection.commitText(any(), any()) }
        verify { suggestionHandler.clearAllSuggestionsAndHideButtonUI() }
        verify { autocompletionHandler.clearAutocomplete() }
    }

    @Test
    fun currencyKey_inConjugateWithExistingText_appendsToCommandBarWithoutHostCommit() {
        activateCommand(ScribeState.CONJUGATE, existingText = "hi#")

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("hi#$${GeneralKeyboardIME.CUSTOM_CURSOR}", binding.commandBar.text.toString())
        verify(exactly = 0) { inputConnection.commitText(any(), any()) }
    }

    @Test
    fun currencyKey_inPluralWithExistingText_appendsToCommandBarWithoutHostCommit() {
        activateCommand(ScribeState.PLURAL, existingText = "hi#")

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("hi#$${GeneralKeyboardIME.CUSTOM_CURSOR}", binding.commandBar.text.toString())
        verify(exactly = 0) { inputConnection.commitText(any(), any()) }
    }

    @Test
    fun currencyKey_onEmptyCommandBarWithPlaceholder_replacesHintAndSetsTextColor() {
        activateCommand(ScribeState.TRANSLATE)

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("$${GeneralKeyboardIME.CUSTOM_CURSOR}", binding.commandBar.text.toString())
        assertEquals(uiManager.commandBarTextColor, binding.commandBar.currentTextColor)
        verify(exactly = 0) { inputConnection.commitText(any(), any()) }
    }

    @Test
    fun currencyKey_withMultiCharCurrency_insertsFullStringWithoutTruncation() {
        PreferencesHelper.setDefaultCurrencySymbol(context, "English", "Krona")
        activateCommand(ScribeState.TRANSLATE, existingText = "10 ")

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("10 kr${GeneralKeyboardIME.CUSTOM_CURSOR}", binding.commandBar.text.toString())
        verify(exactly = 0) { inputConnection.commitText(any(), any()) }

        PreferencesHelper.setDefaultCurrencySymbol(context, "English", "Real")
        activateCommand(ScribeState.CONJUGATE, existingText = "5 ")

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("5 R$${GeneralKeyboardIME.CUSTOM_CURSOR}", binding.commandBar.text.toString())
        verify(exactly = 0) { inputConnection.commitText(any(), any()) }
    }

    @Test
    fun currencyKey_inIdleState_commitsToHostInputConnection() {
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.getLastWordBeforeCursor() } returns "price"
        binding.commandBar.setText("")

        keyHandler.handleKey(KeyboardBase.CODE_CURRENCY, "English")

        assertEquals("", binding.commandBar.text.toString())
        verify { inputConnection.commitText("$", 1) }
        verify { suggestionHandler.processEmojiSuggestions("price") }
    }
}
