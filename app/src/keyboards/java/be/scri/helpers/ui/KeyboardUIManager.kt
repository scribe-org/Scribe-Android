// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.ui

import DeclensionNode
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.InputType
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AlignmentSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.children
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.GridLayoutManager
import be.scri.R
import be.scri.R.color.white
import be.scri.databinding.InputMethodViewBinding
import be.scri.helpers.AutoGridLayoutManager
import be.scri.helpers.EMOJI_SPEC_FILE_PATH
import be.scri.helpers.EmojiAdapter
import be.scri.helpers.EmojiData
import be.scri.helpers.EmojiSearchHelper
import be.scri.helpers.KeyboardBase
import be.scri.helpers.KeyboardLanguageMappingConstants.conjugatePlaceholder
import be.scri.helpers.KeyboardLanguageMappingConstants.emojiCategoryHeaders
import be.scri.helpers.KeyboardLanguageMappingConstants.pluralPlaceholder
import be.scri.helpers.KeyboardLanguageMappingConstants.translatePlaceholder
import be.scri.helpers.LanguageMappingConstants.getLanguageAlias
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.PreferencesHelper.getIsDarkModeOrNot
import be.scri.helpers.SHIFT_ON_PERMANENT
import be.scri.helpers.english.ENInterfaceVariables.ALREADY_PLURAL_MSG
import be.scri.helpers.getCategoryIconRes
import be.scri.helpers.getRecentEmojis
import be.scri.helpers.parseRawEmojiSpecsFile
import be.scri.models.ScribeState
import be.scri.services.GeneralKeyboardIME
import be.scri.ui.theme.scribeColorInt
import be.scri.views.KeyboardView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.FitCenter
import com.bumptech.glide.load.resource.bitmap.RoundedCorners

private const val SUB_SELECTION_LABEL_TEXT_SIZE_RATIO = 0.8f
private const val MAX_FORM_COUNT_2X1 = 2
private const val FORM_COUNT_3X1 = 3
private const val MAX_FORM_COUNT_2X2 = 4
private const val NORMAL_KEYBOARD_ROW_COUNT = 4
private const val CONJUGATE_BTN_PAD_HORIZONTAL_DP = 12
private const val CONJUGATE_BTN_PAD_VERTICAL_DP = 4
private const val CONJUGATE_BTN_LINE_SPACING_DP = 2f

/**
 * Manages the UI elements and state transitions for the GeneralKeyboardIME.
 * This class handles View interactions, visibility toggling, and layout updates.
 */
@Suppress("TooManyFunctions", "LargeClass")
class KeyboardUIManager(
    val binding: InputMethodViewBinding,
    private val context: Context,
    private val listener: KeyboardUIListener,
) {
    interface KeyboardUIListener {
        fun onScribeKeyOptionsClicked()

        fun onScribeKeyToolbarClicked()

        fun onTranslateClicked()

        fun onConjugateClicked()

        fun onPluralClicked()

        fun onCloseClicked()

        fun onFloatClicked()

        fun isFloatingModeActive(): Boolean

        fun onEmojiSelected(
            emoji: String,
            replaceKeyword: Boolean,
        )

        fun onEmojiSearchOpened() {}

        fun onEmojiSearchClosed() {}

        fun onEmojiSearchQueryChanged(query: String) {}

        fun onSuggestionClicked(suggestion: String)

        fun getKeyboardLayoutXML(): Int

        fun getCurrentKeyboardLayoutXML(): Int

        fun getCurrentEnterKeyType(): Int

        fun commitText(text: String)

        fun onKeyboardActionListener(): KeyboardView.OnKeyboardActionListener

        fun processLinguisticSuggestions(word: String)

        fun onConjugationSubCategorySelected(category: String)

        fun onConjugationSubCategoryDismissed()

        fun isNumericKeyboardActive(): Boolean

        fun getKeyboardWidth(): Int

        fun onKeyboardInitialized(keyboard: KeyboardBase)

        fun onClipboardSuggestionClicked()

        fun onClipboardImageSuggestionDismissed()

        fun onDeclensionNodeClicked(node: DeclensionNode)

        fun onGridPageChanged()

        val currentDeclensionSubNodeTitle: String?

        val declensions: Map<String, List<DeclensionNode>>?
    }

    var keyboardView: KeyboardView = binding.keyboardView
    val keyboard: KeyboardBase?
        get() = keyboardView.mKeyboard

    // UI Elements
    var pluralBtn: Button? = binding.pluralBtn
    var floatBtn: Button? = null
    var separatorFloat: View? = null
    var supportedEmojiSet: Set<String> = emptySet()
        private set

    private var cachedEmojiSearchData: Map<String, EmojiData> = emptyMap()

    private var emojiSearchAdapter: EmojiAdapter? = null

    private var currentEmojiSearchResults: List<String> = emptyList()

    var emojiBtnPhone1: Button? = binding.emojiBtnPhone1
    var emojiSpacePhone: View? = binding.emojiSpacePhone
    var emojiBtnPhone2: Button? = binding.emojiBtnPhone2
    var emojiBtnTablet1: Button? = binding.emojiBtnTablet1
    var emojiSpaceTablet1: View? = binding.emojiSpaceTablet1
    var emojiBtnTablet2: Button? = binding.emojiBtnTablet2
    var emojiSpaceTablet2: View? = binding.emojiSpaceTablet2
    var emojiBtnTablet3: Button? = binding.emojiBtnTablet3
    var genderSuggestionLeft: Button? = binding.translateBtnLeft
    var genderSuggestionRight: Button? = binding.translateBtnRight

    // State variables specific to UI rendering.
    var currentCommandBarHint: String = ""
    var commandBarHintColor: Int = Color.GRAY
    var commandBarTextColor: Int = Color.BLACK
    private var earlierValue: Int? = keyboardView.setEnterKeyIcon(ScribeState.IDLE)

    private var currentPage = 0
    private val totalPages = 3
    private var currentInvalidTexts: Array<String> = HintUtils.getInvalidTextsWikidata("English")
    private var lastKeyboardXmlId: Int? = null
    private var lastEnterKeyType: Int? = null
    private var lastKeyboardWidth: Int? = null
    private var isWithinInputSession: Boolean = false
    private var clipboardImageHiddenViews: List<View> = emptyList()
    private var clipboardImageBarVisibility: Int = View.GONE

    init {
        setupClickListeners()
        binding.commandBar.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    }

    private fun setupClickListeners() {
        binding.scribeKeyOptions.setOnClickListener {
            hideClipboardSuggestionChip()
            listener.onScribeKeyOptionsClicked()
        }
        binding.scribeKeyToolbar.setOnClickListener {
            hideClipboardSuggestionChip()
            listener.onScribeKeyToolbarClicked()
        }

        binding.translateBtn.setOnClickListener { listener.onTranslateClicked() }
        binding.conjugateBtn.setOnClickListener { listener.onConjugateClicked() }
        binding.pluralBtn.setOnClickListener { listener.onPluralClicked() }

        binding.scribeKeyClose.setOnClickListener { listener.onCloseClicked() }

        binding.clipboardSuggestionChip.setOnClickListener { listener.onClipboardSuggestionClicked() }
        binding.clipboardImageSuggestion.setOnClickListener { listener.onClipboardSuggestionClicked() }

        // Info button listener for INVALID state.
        binding.ivInfo.setOnClickListener { showInvalidInfo() }
    }

    /**
     * Updates the color of the Enter key based on the current Scribe state and theme (dark/light mode).
     *
     * @param isDarkMode The current dark mode status. If null, it will be determined from context.
     * @param currentState The current state of the keyboard.
     */
    fun updateEnterKeyColor(
        isDarkMode: Boolean?,
        currentState: ScribeState,
    ) {
        val resolvedIsDarkMode = isDarkMode ?: getIsDarkModeOrNot(context)
        when (currentState) {
            ScribeState.IDLE, ScribeState.SELECT_COMMAND -> {
                keyboardView.setEnterKeyIcon(ScribeState.IDLE, earlierValue)
                keyboardView.setEnterKeyColor(null, isDarkMode = resolvedIsDarkMode)
            }

            else -> {
                keyboardView.setEnterKeyColor(context.getColor(R.color.color_primary))
                keyboardView.setEnterKeyIcon(ScribeState.PLURAL, earlierValue)
            }
        }
        val scribeKeyTint = if (resolvedIsDarkMode) R.color.light_key_color else R.color.light_key_text_color
        binding.scribeKeyOptions.foregroundTintList = ContextCompat.getColorStateList(context, scribeKeyTint)
        binding.scribeKeyToolbar.foregroundTintList = ContextCompat.getColorStateList(context, scribeKeyTint)
    }

    /**
     * The main dispatcher for updating the entire keyboard UI. It calls the appropriate setup function
     * based on the current [ScribeState].
     */
    fun updateUI(
        currentState: ScribeState,
        language: String,
        emojiAutoSuggestionEnabled: Boolean,
        autoSuggestEmojis: MutableList<String>?,
        conjugateOutput: Map<String, Map<String, List<Pair<String, String>>>>?,
        conjugateLabels: Set<String>?,
        selectedConjugationSubCategory: String?,
        currentVerbForConjugation: String?,
        invalidCommandSource: ScribeState = ScribeState.IDLE,
        declensionOutput: Map<String, List<DeclensionNode>>? = null,
        currentDeclensionSubNodes: List<DeclensionNode>? = null,
    ) {
        val isUserDarkMode = getIsDarkModeOrNot(context)

        // Restore the bar before updating its visibility for the current state.
        hideClipboardImageSuggestion()

        when (currentState) {
            ScribeState.IDLE -> {
                setupIdleView(
                    language,
                    emojiAutoSuggestionEnabled,
                    autoSuggestEmojis,
                )
            }

            ScribeState.SELECT_COMMAND -> {
                setupSelectCommandView(language)
            }

            ScribeState.INVALID -> {
                setupInvalidView(language, invalidCommandSource)
            }

            ScribeState.TRANSLATE -> {
                setupToolbarView(
                    currentState,
                    language,
                    conjugateOutput,
                    conjugateLabels,
                    selectedConjugationSubCategory,
                    currentVerbForConjugation,
                    declensionOutput,
                    currentDeclensionSubNodes,
                )
                binding.translateBtn.text = translatePlaceholder[getLanguageAlias(language)] ?: "Translate"
                binding.translateBtn.visibility = View.VISIBLE
            }

            ScribeState.CONJUGATE, ScribeState.SELECT_VERB_CONJUNCTION, ScribeState.PLURAL -> {
                setupToolbarView(
                    currentState,
                    language,
                    conjugateOutput,
                    conjugateLabels,
                    selectedConjugationSubCategory,
                    currentVerbForConjugation,
                    declensionOutput,
                    currentDeclensionSubNodes,
                )
            }

            ScribeState.ALREADY_PLURAL -> {
                setupAlreadyPluralView()
            }

            ScribeState.SELECT_DECLENSION -> {
                setupToolbarView(
                    currentState,
                    language,
                    conjugateOutput,
                    conjugateLabels,
                    selectedConjugationSubCategory,
                    currentVerbForConjugation,
                    declensionOutput,
                    currentDeclensionSubNodes,
                )
            }

            ScribeState.EMOJI_SEARCH -> {
                binding.emojiPaletteHolder.visibility = View.GONE
                binding.emojiSearchContainer.visibility = View.VISIBLE
                binding.keyboardView.visibility = View.VISIBLE
                binding.commandOptionsBar.visibility = View.GONE
                binding.toolbarBar.visibility = View.GONE
                binding.invalidInfoBar.visibility = View.GONE
                binding.conjugateGridContainer.visibility = View.GONE
            }
        }

        updateEnterKeyColor(isUserDarkMode, currentState)
    }

    /**
     * Configures the UI for the `IDLE` state, showing default suggestions or emoji suggestions.
     */
    private fun setupIdleView(
        language: String,
        emojiAutoSuggestionEnabled: Boolean,
        autoSuggestEmojis: MutableList<String>?,
    ) {
        binding.commandOptionsBar.visibility = if (listener.isNumericKeyboardActive()) View.GONE else View.VISIBLE
        binding.toolbarBar.visibility = View.GONE

        val isUserDarkMode = getIsDarkModeOrNot(context)

        binding.commandOptionsBar.setBackgroundColor(
            ContextCompat.getColor(
                context,
                if (isUserDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
            ),
        )

        // Same color as the characters on the keys.
        val textColor = context.scribeColorInt(R.color.scribe_text, dark = isUserDarkMode)

        listOf(binding.translateBtn, binding.conjugateBtn, binding.pluralBtn).forEachIndexed { index, button ->
            button.visibility = View.VISIBLE
            button.background = null
            button.foreground = null
            button.setTextColor(textColor)
            button.text = HintUtils.getBaseAutoSuggestions(language).getOrNull(index)
            button.isAllCaps = false
            button.textSize = GeneralKeyboardIME.SUGGESTION_SIZE
            button.setOnClickListener(null)
        }

        listOf(binding.separator2, binding.separator3).forEach { separator ->
            separator.setBackgroundColor(ContextCompat.getColor(context, R.color.special_key_light))
            val params = separator.layoutParams
            // Convert 0.5dp to pixels. coerceAtLeast(1) ensures it's never zero.
            params.width = (0.5f * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
            separator.layoutParams = params
            separator.visibility = View.VISIBLE
        }

        binding.separator1.visibility = View.GONE
        binding.ivInfo.visibility = View.GONE
        binding.conjugateGridContainer.visibility = View.GONE
        binding.keyboardView.visibility = View.VISIBLE
        binding.invalidInfoBar.visibility = View.GONE
        currentPage = 0

        binding.scribeKeyOptions.foreground = AppCompatResources.getDrawable(context, R.drawable.ic_scribe_icon_vector)

        val keyboardXml = listener.getCurrentKeyboardLayoutXML()
        initializeKeyboard(keyboardXml)
        if (keyboardXml == R.xml.keys_symbols) {
            setupCurrencySymbol(language)
        }

        updateButtonVisibility(ScribeState.IDLE, emojiAutoSuggestionEnabled, autoSuggestEmojis)
        updateEmojiSuggestion(ScribeState.IDLE, emojiAutoSuggestionEnabled, autoSuggestEmojis)
        binding.commandBar.setText("")
        disableAutoSuggest(language)
    }

    /**
     * Configures the UI for the `SELECT_COMMAND` state, showing the main command buttons
     * (Translate, Conjugate, Plural).
     */
    private fun setupSelectCommandView(language: String) {
        binding.commandOptionsBar.visibility = if (listener.isNumericKeyboardActive()) View.GONE else View.VISIBLE
        binding.toolbarBar.visibility = View.GONE

        val isUserDarkMode = getIsDarkModeOrNot(context)
        binding.commandOptionsBar.setBackgroundColor(
            ContextCompat.getColor(
                context,
                if (isUserDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
            ),
        )

        val langAlias = getLanguageAlias(language)

        updateButtonVisibility(ScribeState.SELECT_COMMAND, false, null)

        binding.translateBtn.setOnClickListener { listener.onTranslateClicked() }
        binding.conjugateBtn.setOnClickListener { listener.onConjugateClicked() }
        binding.pluralBtn.setOnClickListener { listener.onPluralClicked() }

        val buttonTextColor = if (isUserDarkMode) Color.WHITE else Color.BLACK

        listOf(binding.translateBtn, binding.conjugateBtn, binding.pluralBtn).forEach { button ->
            button.visibility = View.VISIBLE
            button.background = ContextCompat.getDrawable(context, R.drawable.button_background_rounded)
            button.backgroundTintList = ContextCompat.getColorStateList(context, R.color.theme_scribe_blue)
            button.setTextColor(buttonTextColor)
            button.textSize = GeneralKeyboardIME.SUGGESTION_SIZE
            button.isAllCaps = false
        }

        val isFloating = listener.isFloatingModeActive()
        if (isFloating) {
            binding.translateBtn.text = ""
            binding.conjugateBtn.text = ""
            binding.pluralBtn.text = ""

            binding.translateBtn.foreground = ContextCompat.getDrawable(context, R.drawable.ic_translate_command)
            binding.conjugateBtn.foreground = ContextCompat.getDrawable(context, R.drawable.ic_conjugate_command)
            binding.pluralBtn.foreground = ContextCompat.getDrawable(context, R.drawable.ic_plural_command)

            binding.translateBtn.foregroundGravity = android.view.Gravity.CENTER
            binding.conjugateBtn.foregroundGravity = android.view.Gravity.CENTER
            binding.pluralBtn.foregroundGravity = android.view.Gravity.CENTER
        } else {
            binding.translateBtn.text = translatePlaceholder[langAlias] ?: "Translate"
            binding.conjugateBtn.text = conjugatePlaceholder[langAlias] ?: "Conjugate"
            binding.pluralBtn.text = pluralPlaceholder[langAlias] ?: "Plural"

            binding.translateBtn.foreground = null
            binding.conjugateBtn.foreground = null
            binding.pluralBtn.foreground = null
        }

        val spaceInDp = 4
        val spaceInPx = (spaceInDp * context.resources.displayMetrics.density).toInt()
        listOf(binding.separator2, binding.separator3).forEach { separator ->
            separator.setBackgroundColor(Color.TRANSPARENT)
            val params = separator.layoutParams
            params.width = spaceInPx
            separator.layoutParams = params
        }

        binding.separator1.visibility = View.GONE
        binding.separator2.visibility = View.VISIBLE
        binding.separator3.visibility = View.VISIBLE
        binding.separator4.visibility = View.GONE
        binding.separator5.visibility = View.GONE
        binding.separator6.visibility = View.GONE
        binding.ivInfo.visibility = View.GONE
        binding.scribeKeyOptions.foreground = AppCompatResources.getDrawable(context, R.drawable.close)
    }

    // setupToolbarView defined below

    private fun extractConjugateForms(
        title: String?,
        conjugateOutput: Map<String, Map<String, List<Pair<String, String>>>>?,
        selectedConjugationSubCategory: String?,
        isDarkMode: Boolean,
    ): List<GridItem> {
        val gridItems = mutableListOf<GridItem>()
        val groupData = conjugateOutput?.get(title) ?: return emptyList()
        val labelColor = conjugationLabelColor(isDarkMode)

        if (selectedConjugationSubCategory != null) {
            val pairs = groupData[selectedConjugationSubCategory]
            pairs?.forEach { (label, form) ->
                val hasLabel = label.isNotEmpty() && label != "all"
                val text = formatButtonText(label, form, labelColor)
                gridItems.add(GridItem(label = text, rawForm = form, commitValue = "$form ", hasLabel = hasLabel))
            }
        } else if (groupData.containsKey(title) && groupData.size == 1) {
            val pairs = groupData[title]
            pairs?.forEach { (label, form) ->
                val hasLabel = label.isNotEmpty() && label != "all"
                val text = formatButtonText(label, form, labelColor)
                gridItems.add(GridItem(label = text, rawForm = form, commitValue = "$form ", hasLabel = hasLabel))
            }
        } else {
            groupData.forEach { (categoryTitle, pairs) ->
                if (pairs.size == 1) {
                    val (label, form) = pairs.first()
                    val hasLabel = label.isNotEmpty() && label != "all"
                    val text = formatButtonText(label, form, labelColor)
                    gridItems.add(GridItem(label = text, rawForm = form, commitValue = "$form ", hasLabel = hasLabel))
                } else {
                    val formsPreview = pairs.map { it.second.trim() }.filter { it.isNotBlank() }.joinToString(" / ")
                    val hasLabel = categoryTitle.isNotEmpty()
                    val text = formatButtonText(categoryTitle, formsPreview, labelColor)
                    gridItems.add(GridItem(label = text, categoryToOpen = categoryTitle, hasLabel = hasLabel))
                }
            }
        }

        return gridItems
    }

    private fun extractDeclensionForms(
        title: String?,
        declensionOutput: Map<String, List<DeclensionNode>>?,
        subNodes: List<DeclensionNode>?,
        isDarkMode: Boolean,
    ): List<GridItem> {
        val gridItems = mutableListOf<GridItem>()

        val nodes = subNodes ?: declensionOutput?.get(title) ?: return emptyList()
        val labelColor = conjugationLabelColor(isDarkMode)

        nodes.forEach { node ->
            val hasSubNodes = !node.declensionForms?.values.isNullOrEmpty()
            val textToCommit = node.value ?: node.label

            val label = node.label ?: ""
            val form = node.value ?: node.displayValue ?: ""
            val hasLabel = label.isNotEmpty() && label != "all"
            val formattedText = formatButtonText(label, form, labelColor)

            gridItems.add(
                GridItem(
                    label = formattedText,
                    rawForm = node.value ?: "",
                    commitValue = if (!hasSubNodes && textToCommit != null) "$textToCommit " else null,
                    nodeToOpen = if (hasSubNodes) node else null,
                    hasLabel = hasLabel,
                ),
            )
        }

        return gridItems
    }

    private fun renderGrid(
        title: String?,
        items: List<GridItem>,
        isDarkMode: Boolean,
        selectedConjugationSubCategory: String?,
        prefIndexName: String,
        isSubSelection: Boolean = selectedConjugationSubCategory != null,
    ): String? {
        if (items.isEmpty()) {
            binding.conjugateGridContainer.visibility = View.GONE
            binding.keyboardView.visibility = View.VISIBLE
            return null
        }

        syncConjugateGridHeight()
        binding.conjugateGridContainer.visibility = View.VISIBLE
        binding.keyboardView.visibility = View.GONE

        binding.conjugateGridContainer.setBackgroundColor(
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
            ),
        )

        val grid = binding.conjugateGrid
        grid.removeAllViews()

        val count = items.size

        val layoutResId =
            when {
                count <= MAX_FORM_COUNT_2X1 -> R.layout.conjugate_grid_2x1
                count == FORM_COUNT_3X1 -> R.layout.conjugate_grid_3x1
                count <= MAX_FORM_COUNT_2X2 -> R.layout.conjugate_grid_2x2
                else -> R.layout.conjugate_grid_3x2
            }

        val layoutInflater = LayoutInflater.from(context)
        val gridContent = layoutInflater.inflate(layoutResId, grid, false) as LinearLayout
        grid.addView(gridContent)

        val buttonIds =
            listOf(
                R.id.conjugate_btn_1,
                R.id.conjugate_btn_2,
                R.id.conjugate_btn_3,
                R.id.conjugate_btn_4,
                R.id.conjugate_btn_5,
                R.id.conjugate_btn_6,
            )

        buttonIds.forEachIndexed { i, btnId ->
            val item = items.getOrNull(i)
            val btn = gridContent.findViewById<Button?>(btnId)
            if (btn != null && item != null) {
                btn.visibility = View.VISIBLE
                applyButtonLayout(btn, item.hasLabel)
                btn.text = item.label
                btn.backgroundTintList =
                    ContextCompat.getColorStateList(
                        context,
                        if (isDarkMode) R.color.dark_key_color else R.color.light_key_color,
                    )
                btn.setTextColor(if (isDarkMode) Color.WHITE else Color.BLACK)
                btn.setOnClickListener {
                    when {
                        item.commitValue != null -> {
                            listener.commitText(item.commitValue)
                            val formToSuggest = item.rawForm ?: item.label.toString().trim()
                            listener.processLinguisticSuggestions(formToSuggest)
                        }

                        item.categoryToOpen != null -> {
                            listener.onConjugationSubCategorySelected(item.categoryToOpen)
                        }

                        item.nodeToOpen != null -> {
                            listener.onDeclensionNodeClicked(item.nodeToOpen)
                        }
                    }
                }
            } else {
                btn?.visibility = View.INVISIBLE
                btn?.setOnClickListener(null)
            }
        }

        setupArrows(gridContent, context, isSubSelection, prefIndexName)

        val subNodeTitle = listener.currentDeclensionSubNodeTitle
        val promptText =
            when {
                selectedConjugationSubCategory != null -> selectedConjugationSubCategory
                prefIndexName == "declension_index" && subNodeTitle != null -> subNodeTitle
                else -> title ?: "___"
            }
        return promptText
    }

    /**
     * Configures the UI for command modes (`TRANSLATE`, `CONJUGATE`, etc.), showing the command bar and toolbar.
     */
    @SuppressLint("InflateParams")
    private fun setupToolbarView(
        currentState: ScribeState,
        language: String,
        conjugateOutput: Map<String, Map<String, List<Pair<String, String>>>>?,
        conjugateLabels: Set<String>?,
        selectedConjugationSubCategory: String?,
        currentVerbForConjugation: String?,
        declensionOutput: Map<String, List<DeclensionNode>>? = null,
        currentDeclensionSubNodes: List<DeclensionNode>? = null,
    ) {
        binding.commandOptionsBar.visibility = View.GONE
        binding.toolbarBar.visibility = View.VISIBLE
        val isDarkMode = getIsDarkModeOrNot(context)
        binding.toolbarBar.setBackgroundColor(
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
            ),
        )
        binding.ivInfo.visibility = View.GONE

        binding.scribeKeyToolbar.foreground = AppCompatResources.getDrawable(context, R.drawable.close)

        var hintWord: String? = null
        var promptText: String? = null

        var declensionSectionTitle: String? = null

        when (currentState) {
            ScribeState.SELECT_VERB_CONJUNCTION -> {
                val prefIndexName = "conjugate_index"
                val index = getValidatedIndex(prefIndexName, conjugateOutput?.size ?: 0)
                val title = conjugateOutput?.keys?.elementAtOrNull(index)
                val items = extractConjugateForms(title, conjugateOutput, selectedConjugationSubCategory, isDarkMode)
                promptText = renderGrid(title, items, isDarkMode, selectedConjugationSubCategory, prefIndexName)
                hintWord = conjugateLabels?.lastOrNull()
            }

            ScribeState.SELECT_DECLENSION -> {
                val prefIndexName = "declension_index"
                val output = declensionOutput ?: listener.declensions
                val index = getValidatedIndex(prefIndexName, output?.size ?: 0)
                declensionSectionTitle = output?.keys?.elementAtOrNull(index)
                val items = extractDeclensionForms(declensionSectionTitle, output, currentDeclensionSubNodes, isDarkMode)
                promptText = renderGrid(declensionSectionTitle, items, isDarkMode, null, prefIndexName, isSubSelection = currentDeclensionSubNodes != null)
            }

            else -> {
                binding.conjugateGridContainer.visibility = View.GONE
                binding.keyboardView.visibility = View.VISIBLE
            }
        }

        updateCommandBarHintAndPrompt(currentState, language, promptText, isDarkMode, hintWord, currentVerbForConjugation, declensionSectionTitle)
    }

    /**
     * Color of the small label above a conjugation form, resolved once per grid.
     */
    @ColorInt
    private fun conjugationLabelColor(isDarkMode: Boolean): Int = context.scribeColorInt(R.color.scribe_caption, dark = isDarkMode)

    private fun formatButtonText(
        label: String,
        form: String,
        @ColorInt labelColor: Int,
    ): CharSequence {
        if (label.isEmpty() || label == "all") return form
        val spannable = SpannableStringBuilder()
        spannable.append(label)
        spannable.setSpan(
            RelativeSizeSpan(SUB_SELECTION_LABEL_TEXT_SIZE_RATIO),
            0,
            label.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        spannable.setSpan(
            ForegroundColorSpan(labelColor),
            0,
            label.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        spannable.setSpan(
            AlignmentSpan.Standard(Layout.Alignment.ALIGN_NORMAL),
            0,
            label.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        if (form.isNotEmpty()) {
            spannable.append("\n")
            val formStart = spannable.length
            spannable.append(form)
            spannable.setSpan(
                StyleSpan(Typeface.BOLD),
                formStart,
                spannable.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            spannable.setSpan(
                AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER),
                formStart,
                spannable.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return spannable
    }

    private fun syncConjugateGridHeight() {
        val targetHeight =
            keyboardView.height.takeIf { it > 0 }
                ?: keyboardView.measuredHeight.takeIf { it > 0 }
                ?: defaultKeyboardHeightPx()
        binding.conjugateGridContainer.updateLayoutParams {
            if (height != targetHeight) {
                height = targetHeight
            }
        }
    }

    private fun defaultKeyboardHeightPx(): Int {
        val resources = context.resources
        val keyHeightRes =
            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                R.dimen.key_height_landscape
            } else {
                R.dimen.key_height
            }
        return resources.getDimensionPixelSize(keyHeightRes) * NORMAL_KEYBOARD_ROW_COUNT +
            resources.getDimensionPixelSize(R.dimen.keyboard_bottom_padding)
    }

    private fun applyButtonLayout(
        btn: Button,
        hasLabel: Boolean,
    ) {
        btn.gravity = if (hasLabel) (Gravity.TOP or Gravity.START) else Gravity.CENTER
        if (hasLabel) {
            val density = context.resources.displayMetrics.density
            val padHorizontal = (CONJUGATE_BTN_PAD_HORIZONTAL_DP * density).toInt()
            val padVertical = (CONJUGATE_BTN_PAD_VERTICAL_DP * density).toInt()
            btn.setPadding(padHorizontal, padVertical, padHorizontal, padVertical)
            val lineSpacingExtra = CONJUGATE_BTN_LINE_SPACING_DP * density
            btn.setLineSpacing(lineSpacingExtra, 1.0f)
        } else {
            btn.setPadding(0, 0, 0, 0)
            btn.setLineSpacing(0f, 1.0f)
        }
    }

    /**
     * Sets up the navigation arrow buttons for the grid view.
     */
    private fun setupArrows(
        gridContent: View,
        context: Context,
        isSubSelection: Boolean,
        prefIndexName: String,
    ) {
        val isDarkMode = getIsDarkModeOrNot(context)
        val arrowButtonIds =
            listOf(
                "conjugate_arrow_left_1",
                "conjugate_arrow_right_1",
                "conjugate_arrow_left_2",
                "conjugate_arrow_right_2",
                "conjugate_arrow_left_3",
                "conjugate_arrow_right_3",
                "conjugate_arrow_left",
                "conjugate_arrow_right",
            )

        arrowButtonIds.forEach { arrowBtnName ->
            val arrowBtnId = context.resources.getIdentifier(arrowBtnName, "id", context.packageName)
            if (arrowBtnId != 0) {
                val arrowBtn = gridContent.findViewById<Button?>(arrowBtnId)
                if (arrowBtn != null) {
                    arrowBtn.background = ContextCompat.getDrawable(context, R.drawable.button_background_rounded)
                    arrowBtn.backgroundTintList =
                        ContextCompat.getColorStateList(
                            context,
                            if (isDarkMode) R.color.dark_key_color else R.color.light_key_color,
                        )
                    val iconTint = if (isDarkMode) R.color.white else R.color.light_key_text_color
                    arrowBtn.compoundDrawableTintList = ContextCompat.getColorStateList(context, iconTint)
                    arrowBtn.setTextColor(
                        ColorStateList.valueOf(
                            context.scribeColorInt(R.color.scribe_text, dark = isDarkMode),
                        ),
                    )
                    arrowBtn.setOnClickListener {
                        if (isSubSelection) {
                            listener.onConjugationSubCategoryDismissed()
                        } else {
                            val isLeft = arrowBtnName.contains("left")
                            val delta = if (isLeft) -1 else 1
                            PreferencesHelper.updateKeyboardIndex(context, prefIndexName, delta)

                            if (prefIndexName == "declension_index") {
                                listener.onGridPageChanged()
                            } else {
                                listener.onConjugateClicked()
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Configures the UI for the `INVALID` state, which is shown when a command (e.g., translation) fails.
     * Shows Wikidata info for conjugate/plural commands, and Wiktionary info for the translate command.
     */
    @SuppressLint("SetTextI18n")
    private fun setupInvalidView(
        language: String,
        invalidCommandSource: ScribeState,
    ) {
        binding.commandOptionsBar.visibility = View.GONE
        binding.toolbarBar.visibility = View.VISIBLE
        // Original logic: Invalid state actually uses the toolbarBar layout initially.
        binding.invalidInfoBar.visibility = View.GONE

        val isDarkMode = getIsDarkModeOrNot(context)

        // Restore original logic: Set background on toolbarBar, not invalidInfoBar.
        binding.toolbarBar.setBackgroundColor(commandInfoBarColor(isDarkMode))

        val isWikidata = invalidCommandSource != ScribeState.TRANSLATE
        val invalidMsg =
            if (isWikidata) {
                HintUtils.getInvalidHintWikidata(language)
            } else {
                HintUtils.getInvalidHintWiktionary(language)
            }
        currentInvalidTexts =
            if (isWikidata) {
                HintUtils.getInvalidTextsWikidata(language)
            } else {
                HintUtils.getInvalidTextsWiktionary(language)
            }

        binding.ivInfo.visibility = View.VISIBLE
        updateInfoIconTint(isDarkMode)
        binding.promptText.text = "$invalidMsg: "
        binding.commandBar.hint = ""
        binding.scribeKeyToolbar.foreground = AppCompatResources.getDrawable(context, R.drawable.ic_scribe_icon_vector)
    }

    /**
     * Background of the command bar while it shows the invalid or already-plural message.
     */
    private fun commandInfoBarColor(isDarkMode: Boolean): Int = context.scribeColorInt(R.color.scribe_keyboard_background, dark = isDarkMode)

    private fun updateInfoIconTint(isDarkMode: Boolean) {
        val tintColor =
            if (isDarkMode) {
                ContextCompat.getColor(context, R.color.dark_scribe_blue)
            } else {
                context.scribeColorInt(R.color.you_primary_color, dark = false)
            }
        binding.ivInfo.imageTintList = ColorStateList.valueOf(tintColor)
    }

    /**
     * Configures the UI for the `ALREADY_PLURAL` state, which is shown when the user
     * attempts to pluralize a word that is already plural.
     */
    @SuppressLint("SetTextI18n")
    private fun setupAlreadyPluralView() {
        binding.commandOptionsBar.visibility = View.GONE
        binding.toolbarBar.visibility = View.VISIBLE
        val isDarkMode = getIsDarkModeOrNot(context)
        binding.toolbarBar.setBackgroundColor(commandInfoBarColor(isDarkMode))
        binding.ivInfo.visibility = View.VISIBLE
        updateInfoIconTint(isDarkMode)
        binding.promptText.text = "$ALREADY_PLURAL_MSG: "
        binding.commandBar.hint = ""
        binding.scribeKeyToolbar.foreground = AppCompatResources.getDrawable(context, R.drawable.ic_scribe_icon_vector)
    }

    /**
     * Updates the hint and prompt text displayed in the command bar area based on the current state.
     *
     * @param currentState The current keyboard state.
     * @param language The current language.
     * @param text Specific text for the prompt (optional).
     * @param isUserDarkMode The current dark mode status.
     * @param word A word to include in the hint (optional).
     */
    @SuppressLint("SetTextI18n")
    fun updateCommandBarHintAndPrompt(
        currentState: ScribeState,
        language: String,
        text: String? = null,
        isUserDarkMode: Boolean? = null,
        word: String? = null,
        currentVerbForConjugation: String? = null,
        currentDeclensionSectionTitle: String? = null,
    ) {
        val resolvedIsDarkMode = isUserDarkMode ?: getIsDarkModeOrNot(context)
        val commandBarEditText = binding.commandBar
        val promptTextView = binding.promptText

        commandBarHintColor = if (resolvedIsDarkMode) context.getColor(R.color.hint_white) else context.getColor(R.color.hint_black)
        commandBarTextColor = if (resolvedIsDarkMode) context.getColor(white) else Color.BLACK
        val backgroundColor = if (resolvedIsDarkMode) R.color.command_bar_color_dark else white
        binding.commandBarLayout.backgroundTintList = ContextCompat.getColorStateList(context, backgroundColor)

        val promptTextStr = HintUtils.getPromptText(currentState, language, context, text)
        promptTextView.text = promptTextStr
        promptTextView.setTextColor(commandBarTextColor)
        promptTextView.setBackgroundColor(context.getColor(backgroundColor))

        with(commandBarEditText) {
            when (currentState) {
                ScribeState.SELECT_VERB_CONJUNCTION -> {
                    setText(": ${currentVerbForConjugation.orEmpty()}")
                    setTextColor(commandBarTextColor)
                    isFocusable = false
                    isFocusableInTouchMode = false
                }

                ScribeState.SELECT_DECLENSION -> {
                    setText(HintUtils.getCommandBarHint(currentState, language, word, currentDeclensionSectionTitle))
                    setTextColor(commandBarHintColor)
                    isFocusable = false
                    isFocusableInTouchMode = false
                }

                else -> {
                    currentCommandBarHint = HintUtils.getCommandBarHint(currentState, language, word, currentDeclensionSectionTitle)
                    isFocusable = true
                    isFocusableInTouchMode = true
                    setTextColor(commandBarHintColor)
                    setCommandBarTextWithCursor(currentCommandBarHint, cursorAtStart = true)
                    requestFocus()
                }
            }
        }
    }

    /**
     * Initializes or re-initializes the keyboard with a new layout.
     *
     * @param xmlId The resource ID of the keyboard layout XML.
     */
    fun resetKeyboardSession() {
        isWithinInputSession = false
        lastKeyboardXmlId = null
        lastEnterKeyType = null
        lastKeyboardWidth = null
    }

    fun initializeKeyboard(xmlId: Int) {
        val enterKeyType = listener.getCurrentEnterKeyType()
        val width = listener.getKeyboardWidth()
        val previousShiftState = keyboardView.mKeyboard?.mShiftState
        val shouldPreserveCapsLock =
            isWithinInputSession &&
                previousShiftState == SHIFT_ON_PERMANENT &&
                lastKeyboardXmlId == xmlId &&
                lastEnterKeyType == enterKeyType &&
                lastKeyboardWidth == width

        val newKeyboard = KeyboardBase(context, xmlId, enterKeyType, width)
        if (shouldPreserveCapsLock) {
            newKeyboard.setShifted(SHIFT_ON_PERMANENT)
        }

        isWithinInputSession = true
        lastKeyboardXmlId = xmlId
        lastEnterKeyType = enterKeyType
        lastKeyboardWidth = width

        keyboardView.setKeyboard(newKeyboard)
        listener.onKeyboardInitialized(newKeyboard)
        keyboardView.mOnKeyboardActionListener = listener.onKeyboardActionListener()
        keyboardView.requestLayout()
    }

    /**
     * Sets up the currency symbol on the keyboard based on user preferences.
     *
     * @param language The current language.
     */
    fun setupCurrencySymbol(language: String) {
        val currencySymbol = PreferencesHelper.getDefaultCurrencySymbol(context, language)
        keyboardView.setKeyLabel(currencySymbol, "", KeyboardBase.CODE_CURRENCY)
        keyboard?.mKeys?.firstOrNull { it?.code == KeyboardBase.CODE_CURRENCY }?.popupCharacters =
            getCurrencyPopupSymbols(currencySymbol)
    }

    /**
     * Retrieves and validates the stored index for the current view.
     * Ensures the index is within the bounds of available types.
     */
    internal fun getValidatedIndex(
        prefKey: String,
        size: Int,
    ): Int {
        val prefs = context.getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)
        var index = prefs.getInt(prefKey, 0)
        val maxIndex = size.minus(1)
        index = if (maxIndex >= 0) index.coerceIn(0, maxIndex) else 0
        prefs.edit { putInt(prefKey, index) }
        return index
    }

    // MARK: Suggestion and Visibility

    /**
     * Updates the visibility of the suggestion buttons based on device type (phone/tablet)
     * and whether auto-suggestions are currently active.
     */
    fun updateButtonVisibility(
        currentState: ScribeState,
        isAutoSuggestEnabled: Boolean,
        autoSuggestEmojis: MutableList<String>?,
    ) {
        hideClipboardImageSuggestion()
        if (currentState != ScribeState.IDLE) {
            setupDefaultButtonVisibility()
            return
        }

        val isTablet =
            (context.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) >=
                Configuration.SCREENLAYOUT_SIZE_LARGE ||
                context.resources.configuration.smallestScreenWidthDp >= GeneralKeyboardIME.SMALLEST_SCREEN_WIDTH_TABLET

        val emojiCount = if (isAutoSuggestEnabled) autoSuggestEmojis?.size ?: 0 else 0

        if (isTablet) updateTabletButtonVisibility(emojiCount) else updatePhoneButtonVisibility(emojiCount)
    }

    /**
     * Sets the default visibility for buttons when not in the `IDLE` state.
     * Hides all suggestion-related buttons.
     */
    private fun setupDefaultButtonVisibility() {
        pluralBtn?.visibility = View.VISIBLE
        emojiBtnPhone1?.visibility = View.GONE
        emojiBtnPhone2?.visibility = View.GONE
        emojiBtnTablet1?.visibility = View.GONE
        emojiBtnTablet2?.visibility = View.GONE
        emojiBtnTablet3?.visibility = View.GONE
        binding.separator4.visibility = View.GONE
        binding.separator5.visibility = View.GONE
        binding.separator6.visibility = View.GONE

        binding.translateBtn.foreground = null
        binding.conjugateBtn.foreground = null
        pluralBtn?.foreground = null
    }

    /**
     * Handles the logic for showing/hiding suggestion buttons specifically on tablet layouts.
     *
     * @param emojiCount The number of available emoji suggestions.
     */
    private fun updateTabletButtonVisibility(emojiCount: Int) {
        pluralBtn?.visibility = if (emojiCount > 0) View.INVISIBLE else View.VISIBLE

        when (emojiCount) {
            0 -> {
                emojiBtnTablet1?.visibility = View.GONE
                emojiSpaceTablet1?.visibility = View.GONE
                emojiBtnTablet2?.visibility = View.GONE
                emojiSpaceTablet2?.visibility = View.GONE
                emojiBtnTablet3?.visibility = View.GONE
            }

            1 -> {
                emojiBtnTablet1?.visibility = View.VISIBLE
                emojiSpaceTablet1?.visibility = View.GONE
                emojiBtnTablet2?.visibility = View.GONE
                emojiSpaceTablet2?.visibility = View.GONE
                emojiBtnTablet3?.visibility = View.GONE
            }

            2 -> {
                emojiBtnTablet1?.visibility = View.VISIBLE
                emojiSpaceTablet1?.visibility = View.VISIBLE
                emojiBtnTablet2?.visibility = View.VISIBLE
                emojiSpaceTablet2?.visibility = View.GONE
                emojiBtnTablet3?.visibility = View.GONE
            }

            else -> {
                emojiBtnTablet1?.visibility = View.VISIBLE
                emojiSpaceTablet1?.visibility = View.VISIBLE
                emojiBtnTablet2?.visibility = View.VISIBLE
                emojiSpaceTablet2?.visibility = View.VISIBLE
                emojiBtnTablet3?.visibility = View.VISIBLE
            }
        }

        binding.separator5.visibility = View.GONE
        binding.separator6.visibility = View.GONE
        emojiBtnPhone1?.visibility = View.GONE
        emojiSpacePhone?.visibility = View.GONE
        emojiBtnPhone2?.visibility = View.GONE
        binding.separator4.visibility = View.GONE
    }

    /**
     * Handles the logic for showing/hiding suggestion buttons specifically on phone layouts.
     *
     * @param emojiCount The number of available emoji suggestions.
     */
    private fun updatePhoneButtonVisibility(emojiCount: Int) {
        pluralBtn?.visibility = if (emojiCount > 0) View.INVISIBLE else View.VISIBLE

        when {
            emojiCount == 1 -> {
                emojiBtnPhone1?.visibility = View.VISIBLE
                emojiSpacePhone?.visibility = View.GONE
                emojiBtnPhone2?.visibility = View.GONE
            }

            emojiCount >= 2 -> {
                emojiBtnPhone1?.visibility = View.VISIBLE
                emojiSpacePhone?.visibility = View.VISIBLE
                emojiBtnPhone2?.visibility = View.VISIBLE
            }

            else -> {
                emojiBtnPhone1?.visibility = View.GONE
                emojiSpacePhone?.visibility = View.GONE
                emojiBtnPhone2?.visibility = View.GONE
            }
        }

        binding.separator4.visibility = if (emojiCount > 1) View.VISIBLE else View.GONE

        emojiBtnTablet1?.visibility = View.GONE
        emojiSpaceTablet1?.visibility = View.GONE
        emojiBtnTablet2?.visibility = View.GONE
        emojiSpaceTablet2?.visibility = View.GONE
        emojiBtnTablet3?.visibility = View.GONE
        binding.separator5.visibility = View.GONE
        binding.separator6.visibility = View.GONE
    }

    /**
     * Displays the emoji palette and hides the keyboard view.
     * Loads emojis from the emoji spec file on a background thread and populates the grid.
     */
    fun showEmojiPalette(language: String) {
        hideClipboardImageSuggestion()
        binding.keyboardView.post {
            val keyboardHeight = binding.keyboardView.measuredHeight
            val toolbarHeight =
                binding.commandOptionsBar.measuredHeight.takeIf { it > 0 }
                    ?: context.resources.getDimensionPixelSize(R.dimen.toolbar_height)

            binding.emojiPaletteHolder.updateLayoutParams {
                height = keyboardHeight + toolbarHeight
            }
            binding.emojiPaletteHolder.requestLayout()
        }

        binding.emojiPaletteHolder.visibility = View.VISIBLE

        binding.keyboardView.visibility = View.GONE
        binding.commandOptionsBar.visibility = View.GONE
        binding.toolbarBar.visibility = View.GONE
        binding.invalidInfoBar.visibility = View.GONE
        binding.conjugateGridContainer.visibility = View.GONE

        val isDarkMode = getIsDarkModeOrNot(context)

        binding.emojiPaletteClose.setOnClickListener {
            hideEmojiPalette()
        }
        binding.emojiPaletteClose.setColorFilter(if (isDarkMode) Color.WHITE else Color.BLACK)

        val searchBarBg =
            if (isDarkMode) R.drawable.emoji_search_bar_bg_dark else R.drawable.emoji_search_bar_bg_light
        val searchHintColor = ContextCompat.getColor(context, R.color.nav_item_grey)
        binding.emojiPaletteSearchBar.setBackgroundResource(searchBarBg)
        binding.emojiPaletteSearchIcon.setColorFilter(searchHintColor)
        binding.emojiPaletteLabel.setTextColor(searchHintColor)
        binding.emojiPaletteSearchBar.setOnClickListener {
            showEmojiSearch()
        }

        binding.emojiPaletteModeChange.setOnClickListener {
            hideEmojiPalette()
        }
        binding.emojiPaletteModeChange.text = "ABC"
        binding.emojiPaletteModeChange.setTextColor(if (isDarkMode) Color.WHITE else Color.BLACK)

        binding.emojiPaletteBackspace.setOnClickListener {
            listener.onKeyboardActionListener().onKey(KeyboardBase.KEYCODE_DELETE)
        }
        binding.emojiPaletteBackspace.setColorFilter(if (isDarkMode) Color.WHITE else Color.BLACK)
        val keySelector = if (isDarkMode) R.drawable.keyboard_key_selector_dark else R.drawable.keyboard_key_selector
        binding.emojiPaletteModeChange.setBackgroundResource(keySelector)
        binding.emojiPaletteBackspace.setBackgroundResource(keySelector)

        Thread {
            val fullEmojiList = parseRawEmojiSpecsFile(context, EMOJI_SPEC_FILE_PATH)
            val systemFontPaint =
                android.graphics.Paint().apply {
                    typeface = android.graphics.Typeface.DEFAULT
                }
            val emojis =
                fullEmojiList.filter { emoji ->
                    systemFontPaint.hasGlyph(emoji.emoji)
                }

            android.os.Handler(android.os.Looper.getMainLooper()).post {
                cachedEmojiSearchData = emojis.associateBy { it.emoji }
                supportedEmojiSet = cachedEmojiSearchData.keys
                setupEmojiAdapter(emojis, language)
                if (binding.emojiSearchContainer.visibility == View.VISIBLE) {
                    listener.onEmojiSearchQueryChanged(binding.emojiSearchQuery.text.toString())
                }
            }
        }.start()
    }

    /**
     * Sets up the emoji RecyclerView adapter and category strip.
     *
     * @param emojis The filtered list of emojis the device can render.
     */
    private fun setupEmojiAdapter(
        emojis: List<EmojiData>,
        language: String,
    ) {
        val recentEmojiChars = getRecentEmojis(context)
        val recentEmojiData = recentEmojiChars.mapNotNull { char -> emojis.find { it.emoji == char } }

        val emojiCategories = prepareEmojiCategories(emojis)
        val categoriesWithRecents =
            if (recentEmojiData.isNotEmpty()) {
                linkedMapOf("recently_used" to recentEmojiData) + emojiCategories
            } else {
                emojiCategories
            }
        val emojiItems = prepareEmojiItems(categoriesWithRecents)
        val categoryHeaders =
            (emojiCategoryHeaders["EN"] ?: emptyMap()) + (emojiCategoryHeaders[getLanguageAlias(language)] ?: emptyMap())

        val emojiItemSize = context.resources.getDimensionPixelSize(R.dimen.emoji_item_size)
        val emojiLayoutManager = AutoGridLayoutManager(context, emojiItemSize)

        emojiLayoutManager.spanSizeLookup =
            object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int =
                    if (emojiItems[position] is EmojiAdapter.Item.Category) {
                        emojiLayoutManager.spanCount
                    } else {
                        1
                    }
            }

        binding.emojisList.layoutManager = emojiLayoutManager
        binding.emojisList.adapter =
            EmojiAdapter(context, emojiItems, categoryHeaders) { emojiData ->
                listener.onEmojiSelected(emojiData.emoji, replaceKeyword = false)
            }

        setupEmojiCategoryStrip(categoriesWithRecents, emojiItems, emojiLayoutManager)
    }

    /**
     * Groups emojis by category.
     *
     * @param emojis The full list of emojis.
     * @return A map of category name to list of emojis in corresponding category.
     */
    private fun prepareEmojiCategories(emojis: List<EmojiData>): Map<String, List<EmojiData>> = emojis.groupBy { it.category }

    /**
     * Builds a list of category headers and emoji items for the RecyclerView.
     *
     * @param categories The map of categories to their emojis.
     * @return A flat list of [EmojiAdapter.Item] objects.
     */
    private fun prepareEmojiItems(categories: Map<String, List<EmojiData>>): List<EmojiAdapter.Item> {
        val emojiItems = mutableListOf<EmojiAdapter.Item>()
        categories.entries.forEach { (category, emojis) ->
            emojiItems.add(EmojiAdapter.Item.Category(category))
            emojis.forEach { emojiItems.add(EmojiAdapter.Item.Emoji(it)) }
        }
        return emojiItems
    }

    /**
     * Populates the emoji category strip at the bottom of the palette.
     * Tapping a category icon scrolls the emoji list to that category.
     *
     * @param categories The map of category names to their emojis.
     * @param emojiItems The full flat list used to find category positions.
     * @param layoutManager The AutoGridLayoutManager used to scroll to positions.
     */
    private fun setupEmojiCategoryStrip(
        categories: Map<String, List<EmojiData>>,
        emojiItems: List<EmojiAdapter.Item>,
        layoutManager: AutoGridLayoutManager,
    ) {
        binding.emojiCategoriesStrip.removeAllViews()
        val isDarkMode = getIsDarkModeOrNot(context)
        val activeColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.nav_bar_selected_color_dark else R.color.nav_bar_selected_color_light,
            )
        val inactiveColor = ContextCompat.getColor(context, R.color.nav_item_grey)

        var activeButton: android.widget.ImageButton? = null

        categories.keys.forEachIndexed { index, category ->
            val button =
                android.widget.ImageButton(context).apply {
                    setImageResource(getCategoryIconRes(category))
                    background = null
                    imageTintList =
                        ColorStateList.valueOf(if (index == 0) activeColor else inactiveColor)
                    layoutParams =
                        android.widget.LinearLayout.LayoutParams(
                            0,
                            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                            1f,
                        )
                    setOnClickListener {
                        activeButton?.imageTintList = ColorStateList.valueOf(inactiveColor)
                        imageTintList = ColorStateList.valueOf(activeColor)
                        activeButton = this

                        val position =
                            emojiItems.indexOfFirst {
                                it is EmojiAdapter.Item.Category && it.value == category
                            }
                        if (position != -1) {
                            (layoutManager as androidx.recyclerview.widget.LinearLayoutManager)
                                .scrollToPositionWithOffset(position, 0)
                        }
                    }
                }

            if (index == 0) activeButton = button
            binding.emojiCategoriesStrip.addView(button)
        }
    }

    fun showEmojiSearch() {
        val isDarkMode = getIsDarkModeOrNot(context)
        val textColor = if (isDarkMode) Color.WHITE else Color.BLACK
        val hintColor = ContextCompat.getColor(context, R.color.nav_item_grey)
        val searchBarBg =
            if (isDarkMode) R.drawable.emoji_search_bar_bg_dark else R.drawable.emoji_search_bar_bg_light

        binding.emojiPaletteHolder.visibility = View.GONE
        binding.emojiSearchContainer.visibility = View.VISIBLE
        binding.keyboardView.visibility = View.VISIBLE
        binding.commandOptionsBar.visibility = View.GONE
        binding.toolbarBar.visibility = View.GONE
        binding.invalidInfoBar.visibility = View.GONE
        binding.conjugateGridContainer.visibility = View.GONE

        binding.emojiSearchBack.setColorFilter(textColor)
        binding.emojiSearchBack.setOnClickListener {
            listener.onEmojiSearchClosed()
        }
        binding.emojiSearchTitle.setTextColor(textColor)
        binding.emojiSearchEmptyText.setTextColor(hintColor)
        binding.emojiSearchInputBar.setBackgroundResource(searchBarBg)
        binding.emojiSearchInputIcon.setColorFilter(hintColor)
        binding.emojiSearchQuery.setTextColor(textColor)
        binding.emojiSearchQuery.setHintTextColor(hintColor)
        binding.emojiSearchClear.setColorFilter(hintColor)
        binding.emojiSearchClear.setOnClickListener {
            listener.onEmojiSearchQueryChanged("")
        }

        if (binding.emojiSearchResultsList.layoutManager == null) {
            binding.emojiSearchResultsList.layoutManager =
                androidx.recyclerview.widget.LinearLayoutManager(
                    context,
                    androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL,
                    false,
                )
        }
        if (emojiSearchAdapter == null) {
            emojiSearchAdapter =
                EmojiAdapter(context, emptyList()) { emojiData ->
                    listener.onEmojiSelected(emojiData.emoji, replaceKeyword = false)
                }
            binding.emojiSearchResultsList.adapter = emojiSearchAdapter
        }

        listener.onEmojiSearchOpened()
    }

    fun updateEmojiSearchResults(
        query: String,
        emojiKeywords: Map<String, List<String>>?,
    ) {
        binding.emojiSearchQuery.text = query
        binding.emojiSearchClear.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE

        val recentEmojis = getRecentEmojis(context)
        val matched =
            EmojiSearchHelper.searchEmojis(
                query = query,
                emojiKeywords = emojiKeywords,
                supportedEmojis = supportedEmojiSet,
                recentEmojis = recentEmojis,
            )
        currentEmojiSearchResults = matched

        val items =
            matched.map { emojiChar ->
                val data =
                    cachedEmojiSearchData[emojiChar]
                        ?: EmojiData(category = "search", emoji = emojiChar, variants = emptyList())
                EmojiAdapter.Item.Emoji(data)
            }
        emojiSearchAdapter?.updateItems(items)

        val showEmpty = items.isEmpty() && query.isNotBlank()
        binding.emojiSearchEmptyText.visibility = if (showEmpty) View.VISIBLE else View.GONE
        binding.emojiSearchResultsList.visibility = if (showEmpty) View.GONE else View.VISIBLE
        if (items.isNotEmpty()) {
            binding.emojiSearchResultsList.scrollToPosition(0)
        }
    }

    fun getFirstEmojiSearchResult(): String? = currentEmojiSearchResults.firstOrNull()

    fun hideEmojiSearch() {
        binding.emojiSearchContainer.visibility = View.GONE
        binding.emojiSearchQuery.text = ""
        binding.emojiSearchClear.visibility = View.GONE
        binding.emojiSearchEmptyText.visibility = View.GONE
        currentEmojiSearchResults = emptyList()
    }

    /**
     * Hides the emoji palette and restores the normal keyboard view and command options bar.
     * Called when the user taps the close button, the ABC button, or finishes emoji selection.
     */
    fun hideEmojiPalette() {
        binding.emojiPaletteHolder.visibility = View.GONE
        binding.emojiSearchContainer.visibility = View.GONE
        binding.keyboardView.visibility = View.VISIBLE
        binding.commandOptionsBar.visibility = View.VISIBLE
        binding.toolbarBar.visibility = View.GONE
        binding.invalidInfoBar.visibility = View.GONE
        binding.conjugateGridContainer.visibility = View.GONE
        binding.emojisList.scrollToPosition(0)
        binding.emojiCategoriesStrip.removeAllViews()
    }

    /**
     * Updates the text of the suggestion buttons, primarily for displaying emoji suggestions.
     *
     * @param currentState The current state of the keyboard.
     * @param isAutoSuggestEnabled true if suggestions are active.
     * @param autoSuggestEmojis The list of emojis to display.
     */
    fun updateEmojiSuggestion(
        currentState: ScribeState,
        isAutoSuggestEnabled: Boolean,
        autoSuggestEmojis: MutableList<String>?,
    ) {
        if (currentState != ScribeState.IDLE) return

        val tabletButtons = listOf(binding.emojiBtnTablet1, binding.emojiBtnTablet2, binding.emojiBtnTablet3)
        val phoneButtons = listOf(binding.emojiBtnPhone1, binding.emojiBtnPhone2)

        if (isAutoSuggestEnabled && autoSuggestEmojis != null) {
            val emojiListener = { emoji: String ->
                View.OnClickListener { listener.onEmojiSelected(emoji, replaceKeyword = true) }
            }

            tabletButtons.forEachIndexed { index, button ->
                val emoji = autoSuggestEmojis.getOrNull(index) ?: ""
                button.text = emoji
                button.setOnClickListener(if (emoji.isNotEmpty()) emojiListener(emoji) else null)
            }

            phoneButtons.forEachIndexed { index, button ->
                val emoji = autoSuggestEmojis.getOrNull(index) ?: ""
                button.text = emoji
                button.setOnClickListener(if (emoji.isNotEmpty()) emojiListener(emoji) else null)
            }
        } else {
            (tabletButtons + phoneButtons).forEach { button ->
                button.text = ""
                button.setOnClickListener(null)
            }
        }
    }

    /**
     * Disables all auto-suggestions and resets the suggestion buttons to their default, inactive state.
     */
    fun disableAutoSuggest(language: String) {
        hideClipboardImageSuggestion()
        val isNumericKeyboard = listener.getCurrentKeyboardLayoutXML() == R.xml.keys_numeric

        binding.translateBtnRight.visibility = View.INVISIBLE
        binding.translateBtnLeft.visibility = View.INVISIBLE
        binding.translateBtn.visibility = View.VISIBLE

        val createSuggestionClickListener = { suggestion: String ->
            View.OnClickListener { listener.onSuggestionClicked(suggestion) }
        }

        val suggestions = HintUtils.getBaseAutoSuggestions(language)

        val suggestion1 = suggestions.getOrNull(0) ?: ""
        binding.translateBtn.text = suggestion1
        binding.translateBtn.background = null
        binding.translateBtn.setOnClickListener(createSuggestionClickListener(suggestion1))

        if (isNumericKeyboard) {
            binding.conjugateBtn.text = ""
            binding.conjugateBtn.setOnClickListener(null)
            binding.conjugateBtn.visibility = View.GONE
            binding.separator2.visibility = View.GONE
            binding.separator3.visibility = View.GONE
        } else {
            val suggestion2 = suggestions.getOrNull(1) ?: ""
            binding.conjugateBtn.visibility = View.VISIBLE
            binding.conjugateBtn.text = suggestion2
            binding.conjugateBtn.setOnClickListener(createSuggestionClickListener(suggestion2))
            binding.separator2.visibility = View.VISIBLE
            binding.separator3.visibility = View.VISIBLE
        }

        val suggestion3 = suggestions.getOrNull(2) ?: ""
        binding.pluralBtn.text = suggestion3
        binding.pluralBtn.setOnClickListener(createSuggestionClickListener(suggestion3))

        handleTextSizeForSuggestion(binding.translateBtn)
    }

    /**
     * Sets the text size and color for a default, non-active suggestion button.
     *
     * @param button The button to style.
     */
    private fun handleTextSizeForSuggestion(button: Button) {
        button.textSize = GeneralKeyboardIME.SUGGESTION_SIZE
        val isUserDarkMode = getIsDarkModeOrNot(context)
        val colorRes = if (isUserDarkMode) R.color.white else android.R.color.black
        button.setTextColor(ContextCompat.getColor(context, colorRes))
    }

    /**
     * Sets the command bar text and ensures it ends with the custom cursor.
     *
     * @param text The text to set (without cursor).
     * @param cursorAtStart The flag to check if the text in the EditText is empty to determine the position of the cursor.
     */
    internal fun setCommandBarTextWithCursor(
        text: String,
        cursorAtStart: Boolean = false,
    ) {
        if (cursorAtStart) {
            val hintWithCursor = GeneralKeyboardIME.CUSTOM_CURSOR + text
            val spannable = SpannableString(hintWithCursor)
            spannable.setSpan(
                ForegroundColorSpan(commandBarTextColor),
                0,
                1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            binding.commandBar.setText(spannable, TextView.BufferType.SPANNABLE)
        } else {
            val textWithCursor = text + GeneralKeyboardIME.CUSTOM_CURSOR
            binding.commandBar.setText(textWithCursor)
        }
        binding.commandBar.setSelection(binding.commandBar.text.length)
    }

    /** Returns user input for Enter; a hint is displayed with the cursor before it. */
    internal fun getCommandInputForSubmission(): String {
        val renderedHint = GeneralKeyboardIME.CUSTOM_CURSOR + currentCommandBarHint
        return if (binding.commandBar.text.toString() == renderedHint) "" else getCommandBarTextWithoutCursor()
    }

    /**
     * Appends [text] to the command bar, replacing the placeholder hint if it is currently displayed.
     */
    internal fun appendCommandBarText(text: String) {
        val currentTextWithoutCursor = getCommandBarTextWithoutCursor()
        if (currentTextWithoutCursor == currentCommandBarHint) {
            binding.commandBar.setTextColor(commandBarTextColor)
            setCommandBarTextWithCursor(text)
        } else {
            setCommandBarTextWithCursor(currentTextWithoutCursor + text)
        }
    }

    /**
     * Gets the current text in the command bar without the cursor.
     *
     * @return The text content without the trailing cursor character.
     */
    internal fun getCommandBarTextWithoutCursor(): String {
        val currentText = binding.commandBar.text.toString()
        return when {
            currentText.startsWith(GeneralKeyboardIME.CUSTOM_CURSOR) -> currentText.drop(1)
            currentText.endsWith(GeneralKeyboardIME.CUSTOM_CURSOR) -> currentText.dropLast(1)
            else -> currentText
        }
    }

    /**
     * Show information about Wikidata when the user clicks the information icon.
     */
    internal fun showInvalidInfo() {
        binding.ivInfo.isClickable = true
        binding.ivInfo.isFocusable = true
        keyboardView.visibility = View.GONE
        binding.toolbarBar.visibility = View.GONE
        binding.invalidInfoBar.visibility = View.VISIBLE
        val invalidText =
            binding.promptText.text
                .toString()
                .removeSuffix(": ")
                .trim()
        if (invalidText.isNotEmpty()) {
            binding.invalidText.text = invalidText
        }
        val isDarkMode = getIsDarkModeOrNot(context)
        val backgroundColor = if (isDarkMode) R.color.command_bar_color_dark else white
        binding.invalidText.backgroundTintList = ContextCompat.getColorStateList(context, backgroundColor)
        binding.invalidText.setTextColor(if (isDarkMode) Color.WHITE else Color.BLACK)
        val panelBgColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
            )
        binding.invalidInfoBar.setBackgroundColor(panelBgColor)
        binding.infoWiki.setBackgroundColor(panelBgColor)

        val cardBgColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_key_color else R.color.white,
            )
        val textColor = if (isDarkMode) Color.WHITE else ContextCompat.getColor(context, R.color.key_text_color)
        binding.middleTextviewContainer.backgroundTintList = ColorStateList.valueOf(cardBgColor)
        binding.middleTextview.setTextColor(textColor)

        binding.buttonLeft.backgroundTintList = ColorStateList.valueOf(cardBgColor)
        binding.buttonRight.backgroundTintList = ColorStateList.valueOf(cardBgColor)
        val arrowColor = if (isDarkMode) Color.WHITE else Color.BLACK
        binding.buttonLeft.foreground?.setTint(arrowColor)
        binding.buttonRight.foreground?.setTint(arrowColor)

        setupWikidataButtons()
        updateWikidataPage()
    }

    private fun setupWikidataButtons() {
        binding.buttonLeft.setOnClickListener {
            if (currentPage > 0) {
                currentPage--
                updateWikidataPage()
            }
        }
        binding.buttonRight.setOnClickListener {
            if (currentPage < totalPages - 1) {
                currentPage++
                updateWikidataPage()
            }
        }
    }

    /**
     * Update invalid info text based on current navigation state.
     */
    private fun updateWikidataPage() {
        binding.middleTextview.text = currentInvalidTexts[currentPage]
        updateDotIndicators()
    }

    /**
     * Update page indicators to show which Wikidata explanation the user is currently viewing.
     */
    private fun updateDotIndicators() {
        val pageIndicators = binding.pageIndicators
        val isDarkMode = getIsDarkModeOrNot(context)
        val activeColor = context.scribeColorInt(R.color.scribe_text, dark = isDarkMode)
        val inactiveColor = context.scribeColorInt(R.color.scribe_caption, dark = isDarkMode)
        for (i in 0 until pageIndicators.childCount) {
            val color = if (i == currentPage) activeColor else inactiveColor
            pageIndicators.getChildAt(i).backgroundTintList = ColorStateList.valueOf(color)
        }
    }

    fun showClipboardSuggestionChip(clipText: String) {
        if (!PreferencesHelper.getIsClipboardEnabled(context)) return
        val truncatedText =
            if (clipText.length > 25) {
                clipText.take(22) + "..."
            } else {
                clipText
            }
        binding.clipboardSuggestionChip.text = truncatedText
        binding.clipboardSuggestionChip.visibility = View.VISIBLE

        binding.translateBtn.visibility = View.GONE
        binding.conjugateBtn.visibility = View.GONE
        binding.pluralBtn.visibility = View.GONE
        binding.separator2.visibility = View.GONE
        binding.separator3.visibility = View.GONE

        binding.emojiBtnPhone1.visibility = View.GONE
        binding.emojiBtnPhone2.visibility = View.GONE
        binding.emojiBtnTablet1.visibility = View.GONE
        binding.emojiBtnTablet2.visibility = View.GONE
        binding.emojiBtnTablet3.visibility = View.GONE
        binding.separator4.visibility = View.GONE
        binding.separator5.visibility = View.GONE
        binding.separator6.visibility = View.GONE
    }

    /** Displays a temporary thumbnail for the image on the clipboard. */
    fun showClipboardImageSuggestion(uri: Uri) {
        if (!PreferencesHelper.getIsClipboardEnabled(context)) return

        // Replace the suggestions beside the Scribe key for as long as the image is offered.
        if (binding.clipboardImageSuggestion.visibility != View.VISIBLE) {
            clipboardImageBarVisibility = binding.commandOptionsBar.visibility
            clipboardImageHiddenViews =
                binding.commandOptionsBar.children
                    .filter {
                        it != binding.clipboardImageSuggestion &&
                            (it != binding.scribeKeyOptions || clipboardImageBarVisibility != View.VISIBLE) &&
                            it.visibility == View.VISIBLE
                    }.toList()
            clipboardImageHiddenViews.forEach {
                it.visibility = if (it == binding.scribeKeyOptions) View.GONE else View.INVISIBLE
            }
            // Clipboard images can still be pasted before downloading language data.
            binding.commandOptionsBar.visibility = View.VISIBLE
        }

        val isDarkMode = getIsDarkModeOrNot(context)
        val textColor = context.scribeColorInt(R.color.scribe_text, dark = isDarkMode)
        binding.clipboardImageSuggestion.background =
            GradientDrawable().apply {
                cornerRadius = context.resources.getDimension(R.dimen.shape_corner_small)
                setColor(context.scribeColorInt(R.color.scribe_key, dark = isDarkMode))
                setStroke(
                    context.resources.getDimensionPixelSize(R.dimen.shape_border_width),
                    context.scribeColorInt(R.color.scribe_keyboard_border, dark = isDarkMode),
                )
            }
        binding.clipboardImageLabel.setTextColor(textColor)
        binding.clipboardImageAction.imageTintList = ColorStateList.valueOf(textColor)
        binding.clipboardImageSuggestion.visibility = View.VISIBLE

        val placeholder = ContextCompat.getDrawable(context, R.drawable.ic_clipboard_vector)?.mutate()
        placeholder?.setTint(textColor)

        // Load the thumbnail asynchronously without retaining it in Glide's cache.
        Glide
            .with(binding.clipboardImagePreview)
            .load(uri)
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .skipMemoryCache(true)
            .transform(FitCenter(), RoundedCorners(context.resources.getDimensionPixelSize(R.dimen.shape_corner_extra_small)))
            .placeholder(placeholder)
            .error(placeholder)
            .into(binding.clipboardImagePreview)
    }

    /** Clears the thumbnail when its suggestion is dismissed. */
    internal fun hideClipboardImageSuggestion() {
        if (binding.clipboardImageSuggestion.visibility == View.VISIBLE) {
            binding.clipboardImageSuggestion.visibility = View.GONE
            Glide.with(binding.clipboardImagePreview).clear(binding.clipboardImagePreview)
            clipboardImageHiddenViews.forEach { it.visibility = View.VISIBLE }
            clipboardImageHiddenViews = emptyList()
            binding.commandOptionsBar.visibility = clipboardImageBarVisibility
            listener.onClipboardImageSuggestionDismissed()
        }
    }

    fun hideClipboardSuggestionChip() {
        hideClipboardImageSuggestion()
        if (binding.clipboardSuggestionChip.visibility == View.VISIBLE) {
            binding.clipboardSuggestionChip.visibility = View.GONE
            binding.translateBtn.visibility = View.VISIBLE
            binding.conjugateBtn.visibility = View.VISIBLE
            binding.pluralBtn.visibility = View.VISIBLE
            binding.separator2.visibility = View.VISIBLE
            binding.separator3.visibility = View.VISIBLE
        }
    }

    fun showClipboardPanel() {
        hideClipboardImageSuggestion()
        binding.clipboardPanelHolder.visibility = View.VISIBLE
        keyboardView.visibility = View.INVISIBLE
        binding.commandOptionsBar.visibility = View.INVISIBLE
        binding.toolbarBar.visibility = View.GONE
        binding.invalidInfoBar.visibility = View.GONE
        binding.conjugateGridContainer.visibility = View.GONE
        applyClipboardPanelTheme()
    }

    fun applyClipboardPanelTheme() {
        val isDarkMode = getIsDarkModeOrNot(context)
        val bgColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
            )
        val textColor = if (isDarkMode) Color.WHITE else Color.BLACK

        binding.clipboardPanelTopBar.setBackgroundColor(bgColor)
        binding.clipboardContentHolder.setBackgroundColor(bgColor)
        binding.clipboardPanelClose.setColorFilter(textColor)
        binding.clipboardPanelLabel.setTextColor(textColor)
        binding.clipboardEmptyText.setTextColor(textColor)
        binding.clipboardClearAll.imageTintList =
            ColorStateList.valueOf(context.scribeColorInt(R.color.scribe_delete, dark = isDarkMode))
        binding.clipboardOffTitle.setTextColor(textColor)
        binding.clipboardOffBody.setTextColor(
            if (isDarkMode) ContextCompat.getColor(context, R.color.hint_white) else ContextCompat.getColor(context, R.color.hint_black),
        )
        binding.clipboardOffIcon.setColorFilter(textColor)
        binding.clipboardTurnOnButton.background = ContextCompat.getDrawable(context, R.drawable.cmd_key_background_rounded)
        binding.clipboardTurnOnButton.backgroundTintList = ContextCompat.getColorStateList(context, R.color.theme_scribe_blue)
        binding.clipboardTurnOnButton.setTextColor(Color.WHITE)
    }

    fun hideClipboardPanel() {
        binding.clipboardPanelHolder.visibility = View.GONE
        keyboardView.visibility = View.VISIBLE
        binding.commandOptionsBar.visibility = View.VISIBLE
        binding.toolbarBar.visibility = View.GONE
        binding.invalidInfoBar.visibility = View.GONE
        binding.conjugateGridContainer.visibility = View.GONE
    }

    data class GridItem(
        val label: CharSequence,
        val rawForm: String? = null,
        val commitValue: String? = null,
        val categoryToOpen: String? = null,
        val nodeToOpen: DeclensionNode? = null,
        val hasLabel: Boolean = false,
    )

    companion object {
        /** The symbols offered when long-pressing the currency key. */
        private const val CURRENCY_POPUP_SYMBOLS = "$€£₹¥₩₽¢"

        /**
         * Returns the long-press symbols for the currency key, leaving out the symbol already on the key.
         *
         * @param currentSymbol The symbol shown on the currency key.
         */
        internal fun getCurrencyPopupSymbols(currentSymbol: String): String = CURRENCY_POPUP_SYMBOLS.filterNot { it.toString() == currentSymbol }
    }
}
