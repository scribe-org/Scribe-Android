// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.ui

import DeclensionNode
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.databinding.InputMethodViewBinding
import be.scri.extensions.getProperBackgroundColor
import be.scri.extensions.getStrokeColor
import be.scri.extensions.lightenColor
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.ui.KeyboardUIManager.KeyboardUIListener
import be.scri.models.ScribeState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyboardUIManagerTest {
    private lateinit var context: Context
    private lateinit var binding: InputMethodViewBinding
    private lateinit var listener: KeyboardUIListener
    private lateinit var uiManager: KeyboardUIManager

    // Convenience references resolved from the inflated binding.
    private val keyboardView get() = binding.keyboardView
    private val commandOptionsBar get() = binding.commandOptionsBar
    private val toolbarBar get() = binding.toolbarBar
    private val invalidInfoBar get() = binding.invalidInfoBar
    private val ivInfo get() = binding.ivInfo
    private val scribeKeyClose get() = binding.scribeKeyClose
    private val translateBtn get() = binding.translateBtn
    private val translateBtnLeft get() = binding.translateBtnLeft
    private val conjugateGridContainer get() = binding.conjugateGridContainer
    private val commandBarEditText get() = binding.commandBar
    private val emojiBtnPhone1 get() = binding.emojiBtnPhone1
    private val emojiBtnPhone2 get() = binding.emojiBtnPhone2
    private val emojiBtnTablet1 get() = binding.emojiBtnTablet1
    private val emojiBtnTablet2 get() = binding.emojiBtnTablet2
    private val emojiBtnTablet3 get() = binding.emojiBtnTablet3
    private val clipboardPanelHolder get() = binding.clipboardPanelHolder
    private val emojiPaletteHolder get() = binding.emojiPaletteHolder

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()

        // Inflate the real layout — Robolectric handles Android view inflation natively.
        // This avoids MockK's inability to stub generated ViewBinding field accessors
        // in Robolectric's sandboxed classloader.
        binding = InputMethodViewBinding.inflate(LayoutInflater.from(context))

        // Mock Listener
        listener = mockk(relaxed = true)
        every { listener.getKeyboardLayoutXML() } returns be.scri.R.xml.keys_letters_english
        every { listener.getCurrentKeyboardLayoutXML() } returns be.scri.R.xml.keys_letters_english
        every { listener.onKeyboardActionListener() } returns mockk()

        // Init Manager
        uiManager = KeyboardUIManager(binding, context, listener)
    }

    @Test
    fun `command submission ignores the displayed hint and accepts identical typed text`() {
        uiManager.updateCommandBarHintAndPrompt(ScribeState.TRANSLATE, "English")
        val hint = uiManager.currentCommandBarHint
        assertTrue(hint.isNotBlank())
        assertEquals("", uiManager.getCommandInputForSubmission())

        uiManager.setCommandBarTextWithCursor(hint)
        assertEquals(hint, uiManager.getCommandInputForSubmission())

        uiManager.setCommandBarTextWithCursor(hint, cursorAtStart = true)
        assertEquals("", uiManager.getCommandInputForSubmission())
    }

    @Test
    fun `updateUI IDLE state shows options bar and hides toolbar`() {
        uiManager.updateUI(
            currentState = ScribeState.IDLE,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        assertEquals(View.VISIBLE, commandOptionsBar.visibility)
        assertEquals(View.GONE, toolbarBar.visibility)
        assertEquals(View.VISIBLE, keyboardView.visibility)
    }

    @Test
    fun `updateUI SELECT_VERB_CONJUNCTION shows grid and hides keyboard`() {
        val mockConjugateOutput =
            mapOf(
                "Present" to
                    mapOf(
                        "1ps" to listOf("1ps" to "I am"),
                        "2ps" to listOf("2ps" to "You are"),
                    ),
            )

        val sharedPrefs = context.getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)
        sharedPrefs.edit().putInt("conjugate_index", 0).commit()

        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("1ps", "2ps"),
            selectedConjugationSubCategory = "1ps",
            currentVerbForConjugation = "be",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        assertEquals("Toolbar should be visible", View.VISIBLE, toolbarBar.visibility)
        assertEquals("Grid container should be visible", View.VISIBLE, conjugateGridContainer.visibility)
        assertEquals("Keyboard view should be GONE", View.GONE, keyboardView.visibility)

        val grid = binding.conjugateGrid
        assertTrue("Grid should have children", grid.childCount > 0)
        val container1 = grid.findViewById<View>(be.scri.R.id.conjugate_btn_1)
        val formTv1 = container1.findViewById<TextView>(be.scri.R.id.btn_form_1)
        assertTrue(formTv1.text.toString().contains("I am"))

        container1.performClick()
        verify { listener.commitText("I am ") }

        assertTrue(commandBarEditText.text.toString().contains("be"))
    }

    @Test
    fun commandBar_HasNoSuggestionsInputTypeFlag() {
        val inputType = binding.commandBar.inputType
        assertTrue(
            "commandBar should have TYPE_TEXT_FLAG_NO_SUGGESTIONS to prevent spell check underlines",
            (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0,
        )
    }

    @Test
    fun `updateUI SELECT_VERB_CONJUNCTION with subcategory shows sub-forms`() {
        val mockConjugateOutput =
            mapOf(
                "Indicative" to
                    mapOf(
                        "Present" to listOf("" to "am", "" to "are", "" to "is"),
                        "Past" to listOf("" to "was", "" to "were"),
                    ),
            )

        val sharedPrefs = context.getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)
        sharedPrefs.edit().putInt("conjugate_index", 0).commit()

        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("1ps", "2ps", "3ps"),
            selectedConjugationSubCategory = "Past",
            currentVerbForConjugation = "be",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        val container1 = binding.conjugateGrid.findViewById<View>(be.scri.R.id.conjugate_btn_1)
        val formTv1 = container1.findViewById<TextView>(be.scri.R.id.btn_form_1)
        assertEquals("was", formTv1.text.toString())
    }

    @Test
    fun `updateUI INVALID state shows info icon`() {
        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        assertEquals(View.VISIBLE, toolbarBar.visibility)
        assertEquals(View.VISIBLE, ivInfo.visibility)

        ivInfo.performClick()
        assertEquals(View.VISIBLE, invalidInfoBar.visibility)
        assertEquals(View.GONE, keyboardView.visibility)
    }

    @Test
    @Config(qualifiers = "normal") // Force Phone layout
    fun `updateEmojiSuggestion updates phone layout buttons correctly`() {
        val emojis = mutableListOf("😀", "😂")

        uiManager.updateEmojiSuggestion(ScribeState.IDLE, true, emojis)
        uiManager.updateButtonVisibility(ScribeState.IDLE, true, emojis)

        assertEquals("Phone Btn 1 Visible", View.VISIBLE, emojiBtnPhone1.visibility)
        assertEquals("Phone Btn 2 Visible", View.VISIBLE, emojiBtnPhone2.visibility)
        assertEquals("Tablet Btn 1 Gone", View.GONE, emojiBtnTablet1.visibility)

        assertEquals("😀", emojiBtnPhone1.text)
        assertEquals("😂", emojiBtnPhone2.text)

        emojiBtnPhone1.performClick()
        verify { listener.onEmojiSelected("😀", replaceKeyword = true) }
    }

    @Test
    @Config(qualifiers = "large") // force tablet layout
    fun `updateEmojiSuggestion updates tablet layout buttons correctly`() {
        val emojis = mutableListOf("😀", "😂", "🚀")

        uiManager.updateEmojiSuggestion(ScribeState.IDLE, true, emojis)
        uiManager.updateButtonVisibility(ScribeState.IDLE, true, emojis)

        assertEquals("Tablet Btn 1 Visible", View.VISIBLE, emojiBtnTablet1.visibility)
        assertEquals("Tablet Btn 3 Visible", View.VISIBLE, emojiBtnTablet3.visibility)
        assertEquals("Phone Btn 1 Gone", View.GONE, emojiBtnPhone1.visibility)

        assertEquals("🚀", emojiBtnTablet3.text)
    }

    @Test
    fun `invalidInfoBar is hidden and keyboard restored when returning to IDLE after info panel shown from INVALID state`() {
        // Transition to INVALID state.
        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )
        assertEquals("Toolbar bar should be visible in INVALID state", View.VISIBLE, toolbarBar.visibility)
        assertEquals("Info icon should be visible in INVALID state", View.VISIBLE, ivInfo.visibility)

        // User taps ⓘ to open the info panel.
        ivInfo.performClick()
        assertEquals("invalidInfoBar should be visible after tapping info icon", View.VISIBLE, invalidInfoBar.visibility)
        assertEquals("keyboardView should be GONE while info panel is open", View.GONE, keyboardView.visibility)

        // User taps X (scribeKeyClose) to simulate IME returning to IDLE.
        scribeKeyClose.performClick()
        verify { listener.onCloseClicked() }

        // Simulate what the IME does after onCloseClicked(): Transition UI to IDLE.
        uiManager.updateUI(
            currentState = ScribeState.IDLE,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert no orphaned UI elements remain.
        assertEquals("invalidInfoBar must be GONE after returning to IDLE", View.GONE, invalidInfoBar.visibility)
        assertEquals("keyboardView must be VISIBLE after returning to IDLE", View.VISIBLE, keyboardView.visibility)
        assertEquals("commandOptionsBar must be VISIBLE in IDLE state", View.VISIBLE, commandOptionsBar.visibility)
    }

    @Test
    fun `invalidInfoBar is hidden and keyboard restored when returning to IDLE after info panel shown from ALREADY_PLURAL state`() {
        // Transition to ALREADY_PLURAL state.
        uiManager.updateUI(
            currentState = ScribeState.ALREADY_PLURAL,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )
        assertEquals("Info icon should be visible in ALREADY_PLURAL state", View.VISIBLE, ivInfo.visibility)

        // User taps ⓘ to open the info panel.
        ivInfo.performClick()
        assertEquals("invalidInfoBar should be visible after tapping info icon", View.VISIBLE, invalidInfoBar.visibility)
        assertEquals("keyboardView should be GONE while info panel is open", View.GONE, keyboardView.visibility)

        // User taps X (scribeKeyClose) to simulate IME returning to IDLE.
        uiManager.updateUI(
            currentState = ScribeState.IDLE,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert that no orphaned UI elements remain.
        assertEquals("invalidInfoBar must be GONE after returning to IDLE from ALREADY_PLURAL", View.GONE, invalidInfoBar.visibility)
        assertEquals("keyboardView must be VISIBLE after returning to IDLE from ALREADY_PLURAL", View.VISIBLE, keyboardView.visibility)
    }

    @Test
    fun `disableAutoSuggest resets buttons to commands`() {
        uiManager.updateUI(
            ScribeState.IDLE,
            "English",
            false,
            null,
            null,
            null,
            null,
            null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        uiManager.disableAutoSuggest("English")

        translateBtn.performClick()

        verify { listener.onSuggestionClicked(any()) }
        assertEquals(View.VISIBLE, translateBtn.visibility)
        assertEquals(View.INVISIBLE, translateBtnLeft.visibility)
    }

    @Test
    fun updateUI_EnglishWithSmallForms_Inflates2x2Grid() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Present" to
                    mapOf(
                        "Present" to listOf("1ps" to "am", "2ps" to "are", "3ps" to "is", "1pp" to "are"),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Present"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "be",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert
        assertNotNull("Button 1 should be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_1))
        assertNotNull("Button 4 should be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_4))
        assertNull("Button 5 should not be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_5))
        assertNull("Button 6 should not be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_6))
    }

    @Test
    fun updateUI_RussianWithSmallForms_Inflates2x2Grid() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Прошедшее" to
                    mapOf(
                        "Прошедшее" to listOf("m" to "читал", "f" to "читала", "n" to "читало", "pl" to "читали"),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "Russian",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Прошедшее"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "читать",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert
        assertNotNull("Button 1 should be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_1))
        assertNotNull("Button 4 should be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_4))
        assertNull("Button 5 should not be present in 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_5))
    }

    @Test
    fun updateUI_ThreeForms_Inflates3x1Grid() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Presens" to
                    mapOf(
                        "Presens" to listOf("1ps" to "är", "2ps" to "var", "3ps" to "varit"),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "Swedish",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Presens"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "vara",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert
        assertNotNull("Button 1 should be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_1))
        assertNotNull("Button 2 should be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_2))
        assertNotNull("Button 3 should be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_3))
        assertNull("Button 4 should not be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_4))
    }

    @Test
    fun updateUI_GermanWithLargeForms_Inflates3x2Grid() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Präsens" to
                    mapOf(
                        "Präsens" to
                            listOf(
                                "ich" to "habe",
                                "du" to "hast",
                                "er/sie/es" to "hat",
                                "wir" to "haben",
                                "ihr" to "habt",
                                "sie/Sie" to "haben",
                            ),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "German",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Präsens"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "haben",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert
        val btn1 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_1)
        val btn2 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_2)
        val btn3 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_3)
        val btn4 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_4)
        val btn5 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_5)
        val btn6 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_6)
        assertNotNull(btn1)
        assertNotNull(btn2)
        assertNotNull(btn3)
        assertNotNull(btn4)
        assertNotNull(btn5)
        assertNotNull(btn6)
        assertTrue(
            btn1
                .findViewById<TextView>(R.id.btn_label_1)
                .text
                .toString()
                .contains("ich") &&
                btn1
                    .findViewById<TextView>(R.id.btn_form_1)
                    .text
                    .toString()
                    .contains("habe"),
        )
        assertTrue(
            btn2
                .findViewById<TextView>(R.id.btn_label_2)
                .text
                .toString()
                .contains("du") &&
                btn2
                    .findViewById<TextView>(R.id.btn_form_2)
                    .text
                    .toString()
                    .contains("hast"),
        )
        assertTrue(
            btn3
                .findViewById<TextView>(R.id.btn_label_3)
                .text
                .toString()
                .contains("er/sie/es") &&
                btn3
                    .findViewById<TextView>(R.id.btn_form_3)
                    .text
                    .toString()
                    .contains("hat"),
        )
        assertTrue(
            btn4
                .findViewById<TextView>(R.id.btn_label_4)
                .text
                .toString()
                .contains("wir") &&
                btn4
                    .findViewById<TextView>(R.id.btn_form_4)
                    .text
                    .toString()
                    .contains("haben"),
        )
        assertTrue(
            btn5
                .findViewById<TextView>(R.id.btn_label_5)
                .text
                .toString()
                .contains("ihr") &&
                btn5
                    .findViewById<TextView>(R.id.btn_form_5)
                    .text
                    .toString()
                    .contains("habt"),
        )
        assertTrue(
            btn6
                .findViewById<TextView>(R.id.btn_label_6)
                .text
                .toString()
                .contains("sie/Sie") &&
                btn6
                    .findViewById<TextView>(R.id.btn_form_6)
                    .text
                    .toString()
                    .contains("haben"),
        )
    }

    @Test
    fun updateUI_SubSelectionActive_Prioritizes2x1Grid() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Present" to
                    mapOf(
                        "Singular" to listOf("1ps" to "I am", "2ps" to "You are"),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Present"),
            selectedConjugationSubCategory = "Singular",
            currentVerbForConjugation = "be",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert
        assertNotNull("Button 1 should be present in 2x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_1))
        assertNotNull("Button 2 should be present in 2x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_2))
        assertNull("Button 3 should not be present in 2x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_3))
        assertNull("Button 4 should not be present in 2x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_4))
        assertNull("Button 5 should not be present in 2x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_5))
    }

    @Test
    fun updateUI_UnknownLanguageString_FallsBackSafelyWithoutCrashing() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Present" to
                    mapOf(
                        "Present" to listOf("1ps" to "form1", "2ps" to "form2"),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "UnknownLanguageXYZ",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Present"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "verb",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        // Assert
        assertEquals("Toolbar bar should be visible", View.VISIBLE, toolbarBar.visibility)
        assertEquals("Conjugate grid container should be visible", View.VISIBLE, conjugateGridContainer.visibility)
        assertNotNull("Button 1 should be present in fallback grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_1))
        assertNull("Button 5 should not be present in fallback 2x2 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_5))
    }

    @Test
    fun updateUI_CategoryWithMultipleForms_ClickingOpensSubCategoryWithoutCommittingText() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Past" to
                    mapOf(
                        "Past Continuous" to
                            listOf(
                                "I/he/she/it" to "was being",
                                "you/plural" to "were being",
                            ),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Past"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "be",
        )

        val container = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_1)
        val formTv = container.findViewById<TextView>(R.id.btn_form_1)
        assertNotNull(formTv)
        assertEquals("was being / were being", formTv.text.toString())

        container.performClick()

        verify(exactly = 1) { listener.onConjugationSubCategorySelected("Past Continuous") }
        verify(exactly = 0) { listener.commitText(any()) }
    }

    @Test
    fun updateUI_SubSelectionActive_DisplaysLabelsAndClickingCommitsOnlyForm() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Past" to
                    mapOf(
                        "Past Continuous" to
                            listOf(
                                "I/he/she/it" to "was being",
                                "you/plural" to "were being",
                            ),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Past"),
            selectedConjugationSubCategory = "Past Continuous",
            currentVerbForConjugation = "be",
        )

        val container1 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_1)
        val labelTv1 = container1.findViewById<TextView>(R.id.btn_label_1)
        val formTv1 = container1.findViewById<TextView>(R.id.btn_form_1)
        assertNotNull(container1)
        assertTrue(labelTv1.text.toString().contains("I/he/she/it"))
        assertTrue(formTv1.text.toString().contains("was being"))

        container1.performClick()

        verify(exactly = 1) { listener.commitText("was being ") }
        verify(exactly = 1) { listener.processLinguisticSuggestions("was being") }
    }

    @Test
    fun updateUI_SubSelectionActive_ArrowClickDismissesSubCategory() {
        // Arrange
        val mockConjugateOutput =
            mapOf(
                "Past" to
                    mapOf(
                        "Past Continuous" to
                            listOf(
                                "I/he/she/it" to "was being",
                                "you/plural" to "were being",
                            ),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Past"),
            selectedConjugationSubCategory = "Past Continuous",
            currentVerbForConjugation = "be",
        )

        val leftArrow = binding.conjugateGrid.findViewById<Button>(R.id.conjugate_arrow_left)
        assertNotNull(leftArrow)
        leftArrow.performClick()

        verify(exactly = 1) { listener.onConjugationSubCategoryDismissed() }
        verify(exactly = 0) { listener.onConjugateClicked() }
    }

    @Test
    fun updateUI_DirectButtons_DisplaysLabelsAndClickingCommitsOnlyForm() {
        // Arrange (Spanish direct buttons as shown in issue #750)
        val mockConjugateOutput =
            mapOf(
                "Presente" to
                    mapOf(
                        "Presente" to
                            listOf(
                                "1ps" to "estoy",
                                "2ps" to "estás",
                                "3ps" to "está",
                                "1pp" to "estamos",
                                "2pp" to "estáis",
                                "3pp" to "están",
                            ),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "Spanish",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Presente"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "estar",
        )

        val container1 = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_1)
        val labelTv1 = container1.findViewById<TextView>(R.id.btn_label_1)
        val formTv1 = container1.findViewById<TextView>(R.id.btn_form_1)
        assertNotNull(container1)
        assertTrue(labelTv1.text.toString().contains("1ps"))
        assertTrue(formTv1.text.toString().contains("estoy"))

        container1.performClick()

        verify(exactly = 1) { listener.commitText("estoy ") }
        verify(exactly = 1) { listener.processLinguisticSuggestions("estoy") }
    }

    @Test
    fun updateUI_ThreeCategories_Inflates3x1Grid() {
        // Arrange: 3 categories for English (e.g. Past without simplePast for "be")
        val mockConjugateOutput =
            mapOf(
                "Past" to
                    mapOf(
                        "Past Perfect" to listOf("all" to "had been"),
                        "Past Continuous" to listOf("1" to "was being", "2" to "were being"),
                        "Past Perf. Continuous" to listOf("all" to "had been being"),
                    ),
            )

        // Act
        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("Past"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "be",
        )

        assertNotNull("Button 1 should be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_1))
        assertNotNull("Button 2 should be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_2))
        assertNotNull("Button 3 should be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_3))
        assertNull("Button 4 should not be present in 3x1 grid", binding.conjugateGrid.findViewById(R.id.conjugate_btn_4))
    }

    @Test
    fun `showClipboardPanel hides toolbarBar and shows clipboardPanelHolder`() {
        uiManager.updateUI(
            currentState = ScribeState.TRANSLATE,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
        )
        assertEquals(View.VISIBLE, toolbarBar.visibility)

        uiManager.showClipboardPanel()

        assertEquals(View.VISIBLE, clipboardPanelHolder.visibility)
        assertEquals(View.INVISIBLE, keyboardView.visibility)
        assertEquals(View.INVISIBLE, commandOptionsBar.visibility)
        assertEquals(View.GONE, toolbarBar.visibility)
        assertEquals(View.GONE, invalidInfoBar.visibility)
        val clipboardParams = clipboardPanelHolder.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        assertEquals(androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID, clipboardParams.topToTop)

        val widthSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY)
        binding.root.measure(widthSpec, heightSpec)
        binding.root.layout(0, 0, 1080, 600)

        assertTrue(clipboardPanelHolder.top <= commandOptionsBar.top)
        assertTrue(clipboardPanelHolder.bottom >= commandOptionsBar.bottom)
        assertTrue(clipboardPanelHolder.height > 0)
        assertEquals(binding.keyboardCard.height, clipboardPanelHolder.height)
    }

    @Test
    fun `hideClipboardPanel restores keyboardView and commandOptionsBar while hiding toolbarBar`() {
        uiManager.showClipboardPanel()
        uiManager.hideClipboardPanel()

        assertEquals(View.GONE, clipboardPanelHolder.visibility)
        assertEquals(View.VISIBLE, keyboardView.visibility)
        assertEquals(View.VISIBLE, commandOptionsBar.visibility)
        assertEquals(View.GONE, toolbarBar.visibility)
        assertEquals(View.GONE, invalidInfoBar.visibility)
    }

    @Test
    fun `showInvalidInfo hides toolbarBar and keyboardView and shows invalidInfoBar`() {
        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            invalidCommandSource = ScribeState.CONJUGATE,
        )
        assertEquals(View.VISIBLE, toolbarBar.visibility)
        assertEquals(View.GONE, invalidInfoBar.visibility)

        ivInfo.performClick()

        assertEquals(View.GONE, toolbarBar.visibility)
        assertEquals(View.GONE, keyboardView.visibility)
        assertEquals(View.VISIBLE, invalidInfoBar.visibility)
        assertEquals("Not in Wikidata", binding.invalidText.text.toString())
        assertNotNull(binding.invalidText.backgroundTintList)
    }

    @Test
    fun `showEmojiPalette and hideEmojiPalette keep toolbarBar hidden`() {
        uiManager.showEmojiPalette("English")

        assertEquals(View.VISIBLE, emojiPaletteHolder.visibility)
        assertEquals(View.GONE, toolbarBar.visibility)
        assertEquals(View.GONE, keyboardView.visibility)
        assertEquals(View.GONE, commandOptionsBar.visibility)

        uiManager.hideEmojiPalette()

        assertEquals(View.GONE, emojiPaletteHolder.visibility)
        assertEquals(View.VISIBLE, keyboardView.visibility)
        assertEquals(View.VISIBLE, commandOptionsBar.visibility)
        assertEquals(View.GONE, toolbarBar.visibility)
    }

    @Test
    fun `showClipboardPanel applies dark mode styling when dark mode is enabled`() {
        val sharedPrefs = context.getSharedPreferences(be.scri.helpers.PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPrefs
            .edit()
            .putBoolean("dark_mode", true)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        uiManager.showClipboardPanel()

        val expectedBg = ContextCompat.getColor(context, R.color.dark_keyboard_bg_color)
        assertEquals(expectedBg, (binding.clipboardPanelTopBar.background as ColorDrawable).color)
        assertEquals(expectedBg, (binding.clipboardContentHolder.background as ColorDrawable).color)
        assertEquals(Color.WHITE, binding.clipboardPanelLabel.currentTextColor)
        assertEquals(Color.WHITE, binding.clipboardEmptyText.currentTextColor)
        assertEquals(Color.WHITE, binding.clipboardOffTitle.currentTextColor)
    }

    @Test
    fun `showClipboardPanel applies light mode styling when dark mode is disabled`() {
        val sharedPrefs = context.getSharedPreferences(be.scri.helpers.PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPrefs
            .edit()
            .putBoolean("dark_mode", false)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        uiManager.showClipboardPanel()

        val expectedBg = ContextCompat.getColor(context, R.color.light_keyboard_bg_color)
        assertEquals(expectedBg, (binding.clipboardPanelTopBar.background as ColorDrawable).color)
        assertEquals(expectedBg, (binding.clipboardContentHolder.background as ColorDrawable).color)
        assertEquals(Color.BLACK, binding.clipboardPanelLabel.currentTextColor)
        assertEquals(Color.BLACK, binding.clipboardEmptyText.currentTextColor)
        assertEquals(Color.BLACK, binding.clipboardOffTitle.currentTextColor)
    }

    @Test
    fun `showClipboardSuggestionChip shows chip when clipboard is enabled`() {
        PreferencesHelper.setClipboardEnabled(context, true)
        uiManager.showClipboardSuggestionChip("hello world")
        assertEquals(View.VISIBLE, binding.clipboardSuggestionChip.visibility)
        assertEquals("hello world", binding.clipboardSuggestionChip.text.toString())
    }

    @Test
    fun `showClipboardSuggestionChip does not show chip when clipboard is disabled`() {
        PreferencesHelper.setClipboardEnabled(context, false)
        uiManager.showClipboardSuggestionChip("hello world")
        assertEquals(View.GONE, binding.clipboardSuggestionChip.visibility)
    }

    @Test
    fun `showInvalidInfo applies dark mode styling to wikidata explanation card`() {
        val sharedPrefs = context.getSharedPreferences(be.scri.helpers.PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPrefs
            .edit()
            .putBoolean("dark_mode", true)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            invalidCommandSource = ScribeState.CONJUGATE,
        )

        ivInfo.performClick()

        val expectedBg = ContextCompat.getColor(context, R.color.dark_keyboard_bg_color)
        val expectedCardBg = ContextCompat.getColor(context, R.color.dark_key_color)
        assertEquals(expectedBg, (binding.invalidInfoBar.background as ColorDrawable).color)
        assertEquals(expectedBg, (binding.infoWiki.background as ColorDrawable).color)
        assertEquals(Color.WHITE, binding.middleTextview.currentTextColor)
        assertEquals(expectedCardBg, binding.middleTextviewContainer.backgroundTintList?.defaultColor)
        assertEquals(expectedCardBg, binding.buttonLeft.backgroundTintList?.defaultColor)
        assertEquals(expectedCardBg, binding.buttonRight.backgroundTintList?.defaultColor)
    }

    @Test
    fun `showInvalidInfo applies light mode styling to wikidata explanation card`() {
        val sharedPrefs = context.getSharedPreferences(be.scri.helpers.PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPrefs
            .edit()
            .putBoolean("dark_mode", false)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            invalidCommandSource = ScribeState.CONJUGATE,
        )

        ivInfo.performClick()

        val expectedBg = ContextCompat.getColor(context, R.color.light_keyboard_bg_color)
        val expectedCardBg = ContextCompat.getColor(context, R.color.white)
        assertEquals(expectedBg, (binding.invalidInfoBar.background as ColorDrawable).color)
        assertEquals(expectedBg, (binding.infoWiki.background as ColorDrawable).color)
        assertEquals(ContextCompat.getColor(context, R.color.key_text_color), binding.middleTextview.currentTextColor)
        assertEquals(expectedCardBg, binding.middleTextviewContainer.backgroundTintList?.defaultColor)
        assertEquals(expectedCardBg, binding.buttonLeft.backgroundTintList?.defaultColor)
        assertEquals(expectedCardBg, binding.buttonRight.backgroundTintList?.defaultColor)
    }

    @Test
    fun `updateUI SELECT_DECLENSION shows declension grid and prompt`() {
        val mockDeclensionOutput =
            mapOf(
                "Nominative" to
                    listOf(
                        DeclensionNode(label = "Nom", value = "N1"),
                    ),
            )
        uiManager.updateUI(
            currentState = ScribeState.SELECT_DECLENSION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = mockDeclensionOutput,
            currentDeclensionSubNodes = null,
        )
        assertEquals(View.VISIBLE, toolbarBar.visibility)
        assertEquals(View.VISIBLE, conjugateGridContainer.visibility)
        assertEquals("Decline: ", binding.promptText.text.toString())
    }

    @Test
    fun `updateUI SELECT_VERB_CONJUNCTION top level view shows prompt title and arrow clicks update index`() {
        val mockConjugateOutput =
            mapOf(
                "Present" to mapOf("all" to listOf("all" to "runs")),
                "Past" to mapOf("all" to listOf("all" to "ran")),
            )
        val sharedPrefs = context.getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)
        sharedPrefs.edit().putInt("conjugate_index", 0).commit()

        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("all"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "run",
            declensionOutput = null,
            currentDeclensionSubNodes = null,
        )

        assertEquals(View.VISIBLE, toolbarBar.visibility)
        assertEquals(View.VISIBLE, conjugateGridContainer.visibility)
        assertEquals("Present", binding.promptText.text.toString())

        val grid = binding.conjugateGrid
        val rightArrowBtn = grid.findViewById<Button>(be.scri.R.id.conjugate_arrow_right)
        assertNotNull(rightArrowBtn)
        rightArrowBtn.performClick()

        verify { listener.onConjugateClicked() }
        assertEquals(1, sharedPrefs.getInt("conjugate_index", 0))
    }

    @Test
    fun getCurrencyPopupSymbols_leavesOutTheSymbolOnTheKey() {
        assertEquals("$£₹¥₩₽¢", KeyboardUIManager.getCurrencyPopupSymbols("€"))
        assertEquals("€£₹¥₩₽¢", KeyboardUIManager.getCurrencyPopupSymbols("$"))
        assertEquals("$€£₹¥₩¢", KeyboardUIManager.getCurrencyPopupSymbols("₽"))
    }

    @Test
    fun getCurrencyPopupSymbols_multiCharacterSymbol_keepsAllSymbols() {
        assertEquals("$€£₹¥₩₽¢", KeyboardUIManager.getCurrencyPopupSymbols("kr"))
        assertEquals("$€£₹¥₩₽¢", KeyboardUIManager.getCurrencyPopupSymbols("R$"))
    }

    @Test
    fun `INVALID state tints ivInfo with dark_scribe_blue in dark mode and you_primary_color in light mode`() {
        val sharedPrefs = context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPrefs
            .edit()
            .putBoolean("dark_mode", true)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
            invalidCommandSource = ScribeState.CONJUGATE,
        )
        assertEquals(ContextCompat.getColor(context, R.color.dark_scribe_blue), ivInfo.imageTintList?.defaultColor)

        sharedPrefs
            .edit()
            .putBoolean("dark_mode", false)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        uiManager.updateUI(
            currentState = ScribeState.INVALID,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = null,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = null,
            declensionOutput = null,
            currentDeclensionSubNodes = null,
            invalidCommandSource = ScribeState.CONJUGATE,
        )
        assertEquals(ContextCompat.getColor(context, R.color.you_primary_color), ivInfo.imageTintList?.defaultColor)
    }

    @Test
    fun `getStrokeColor returns grey_stroke_dark in dark mode and lightened background in light mode`() {
        val sharedPrefs = context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        sharedPrefs
            .edit()
            .putBoolean("dark_mode", true)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        assertEquals(ContextCompat.getColor(context, R.color.grey_stroke_dark), context.getStrokeColor())

        sharedPrefs
            .edit()
            .putBoolean("dark_mode", false)
            .putBoolean("last_system_dark_mode", false)
            .commit()

        assertEquals(context.getProperBackgroundColor().lightenColor(), context.getStrokeColor())
    }

    @Test
    fun `conjugate view height matches normal keyboard fallback height and options stay clickable`() {
        val expectedHeight =
            context.resources.getDimensionPixelSize(R.dimen.key_height) * 4 +
                context.resources.getDimensionPixelSize(R.dimen.keyboard_bottom_padding)
        val conjugateOutput =
            mapOf(
                "Present" to
                    mapOf(
                        "1st" to listOf("1st" to "am"),
                        "2nd" to listOf("2nd" to "are"),
                        "3rd" to listOf("3rd" to "is"),
                        "1st pl" to listOf("1st pl" to "are"),
                        "2nd pl" to listOf("2nd pl" to "are"),
                        "3rd pl" to listOf("3rd pl" to "are"),
                    ),
            )

        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = conjugateOutput,
            conjugateLabels = setOf("Present"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "be",
        )

        assertEquals(View.VISIBLE, conjugateGridContainer.visibility)
        assertEquals(View.GONE, binding.keyboardView.visibility)
        assertEquals(expectedHeight, conjugateGridContainer.layoutParams.height)

        val firstBtn = binding.conjugateGrid.findViewById<View>(R.id.conjugate_btn_1)
        firstBtn.performClick()
        verify { listener.commitText("am ") }
    }

    @Test
    fun `conjugate view height matches measured keyboardView height when available`() {
        val measuredHeight = 636
        binding.keyboardView.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(measuredHeight, View.MeasureSpec.EXACTLY),
        )
        binding.keyboardView.layout(0, 0, 1080, measuredHeight)
        val expectedHeight = binding.keyboardView.height
        val conjugateOutput = mapOf("Present" to mapOf("all" to listOf("all" to "runs")))

        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = conjugateOutput,
            conjugateLabels = null,
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "run",
        )

        assertEquals(expectedHeight, conjugateGridContainer.layoutParams.height)
    }

    @Test
    fun `German and Russian declension views match normal keyboard height and restore idle`() {
        val expectedHeight =
            context.resources.getDimensionPixelSize(R.dimen.key_height) * 4 +
                context.resources.getDimensionPixelSize(R.dimen.keyboard_bottom_padding)

        for (lang in listOf("German", "Russian")) {
            val declensionOutput =
                mapOf(
                    "Accusative" to listOf(DeclensionNode(label = "Nom", value = "Form1")),
                )

            uiManager.updateUI(
                currentState = ScribeState.SELECT_DECLENSION,
                language = lang,
                emojiAutoSuggestionEnabled = false,
                autoSuggestEmojis = null,
                conjugateOutput = null,
                conjugateLabels = null,
                selectedConjugationSubCategory = null,
                currentVerbForConjugation = null,
                declensionOutput = declensionOutput,
                currentDeclensionSubNodes = null,
            )

            assertEquals("Height mismatch for $lang", expectedHeight, conjugateGridContainer.layoutParams.height)
            assertEquals(View.VISIBLE, conjugateGridContainer.visibility)
            assertEquals(View.GONE, binding.keyboardView.visibility)

            uiManager.updateUI(
                currentState = ScribeState.IDLE,
                language = lang,
                emojiAutoSuggestionEnabled = false,
                autoSuggestEmojis = null,
                conjugateOutput = null,
                conjugateLabels = null,
                selectedConjugationSubCategory = null,
                currentVerbForConjugation = null,
            )

            assertEquals(View.GONE, conjugateGridContainer.visibility)
            assertEquals(View.VISIBLE, binding.keyboardView.visibility)
        }
    }

    @Test
    fun `conjugateGridContainer matches keyboardView height when rendered`() {
        keyboardView.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
        )
        keyboardView.layout(0, 0, 1080, 500)

        val mockConjugateOutput =
            mapOf(
                "Present" to mapOf("all" to listOf("all" to "runs")),
            )
=======
    fun `conjugateGridContainer matches keyboardView height when rendered`() {
        keyboardView.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY)
        )
        keyboardView.layout(0, 0, 1080, 500)

        val mockConjugateOutput = mapOf(
            "Present" to mapOf("all" to listOf("all" to "runs"))
        )
>>>>>>> 7371471f (CW - Fixing the height of the conjugate/declension keyboard to match the regular keyboard and emoji keyboard.)

        uiManager.updateUI(
            currentState = ScribeState.SELECT_VERB_CONJUNCTION,
            language = "English",
            emojiAutoSuggestionEnabled = false,
            autoSuggestEmojis = null,
            conjugateOutput = mockConjugateOutput,
            conjugateLabels = setOf("all"),
            selectedConjugationSubCategory = null,
            currentVerbForConjugation = "run",
        )

        ShadowLooper.idleMainLooper()

        assertEquals(View.VISIBLE, conjugateGridContainer.visibility)
        assertEquals(500, conjugateGridContainer.layoutParams.height)
    }
}
