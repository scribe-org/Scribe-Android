// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import DataContract
import DeclensionNode
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Rect
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.text.InputType.TYPE_MASK_CLASS
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.EditorInfo.IME_ACTION_NONE
import android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION
import android.view.inputmethod.EditorInfo.IME_MASK_ACTION
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.TextView
import be.scri.BuildConfig
import be.scri.R
import be.scri.activities.MainActivity
import be.scri.databinding.InputMethodViewBinding
import be.scri.helpers.AnnotationTextUtils
import be.scri.helpers.AutocompletionHandler
import be.scri.helpers.AutocorrectPolicy
import be.scri.helpers.AutocorrectUndoTracker
import be.scri.helpers.BackspaceHandler
import be.scri.helpers.CommandHandler
import be.scri.helpers.ConjugationHandler
import be.scri.helpers.DatabaseManagers
import be.scri.helpers.EmojiUtils.insertEmoji
import be.scri.helpers.FloatingKeyboardHandler
import be.scri.helpers.KeyHandler
import be.scri.helpers.KeyboardBase
import be.scri.helpers.KeyboardDataHandler
import be.scri.helpers.KeyboardIMEContext
import be.scri.helpers.KeyboardLanguageMappingConstants
import be.scri.helpers.KeyboardLayoutHandler
import be.scri.helpers.KeyboardStateManager
import be.scri.helpers.LanguageMappingConstants.getLanguageAlias
import be.scri.helpers.NativeSuggestionEngine
import be.scri.helpers.NgramContextExtractor
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.PreferencesHelper.getHoldKeyStyle
import be.scri.helpers.PreferencesHelper.getIsEmojiSuggestionsEnabled
import be.scri.helpers.PreferencesHelper.getIsSoundEnabled
import be.scri.helpers.PreferencesHelper.getIsVibrateEnabled
import be.scri.helpers.PreferencesHelper.isShowPopupOnKeypressEnabled
import be.scri.helpers.SHIFT_OFF
import be.scri.helpers.SHIFT_ON_ONE_CHAR
import be.scri.helpers.SHIFT_ON_PERMANENT
import be.scri.helpers.SearchBarHelper
import be.scri.helpers.SensitiveInputHelper
import be.scri.helpers.ShiftHandler
import be.scri.helpers.StripDecision
import be.scri.helpers.SuggestionHandler
import be.scri.helpers.TouchPointTracker
import be.scri.helpers.clipboard.ClipboardHandler
import be.scri.helpers.data.AutocompletionDataManager
import be.scri.helpers.recordRecentEmoji
import be.scri.helpers.ui.KeyboardThemeManager
import be.scri.helpers.ui.KeyboardUIManager
import be.scri.helpers.ui.SuggestionUIHandler
import be.scri.latin.utils.Log
import be.scri.models.ScribeLanguage
import be.scri.models.ScribeState
import be.scri.views.KeyboardView
import java.util.Locale

@Suppress("TooManyFunctions", "LargeClass")
abstract class GeneralKeyboardIME(
    override val scribeLanguage: ScribeLanguage,
) : InputMethodService(),
    KeyboardView.OnKeyboardActionListener,
    KeyboardUIManager.KeyboardUIListener,
    KeyboardBase.KeyboardContextProvider,
    KeyboardIMEContext {
    constructor(languageName: String) : this(ScribeLanguage.fromDisplayName(languageName))

    override val imeContext: Context
        get() = applicationContext

    override fun getInputConnection(): InputConnection? = getCurrentInputConnection()

    override fun getEditorInfo(): EditorInfo? = currentInputEditorInfo

    override fun getImeResources(): Resources = resources

    override fun getImeWindow(): Dialog? = getWindow()

    override val language: String
        get() = scribeLanguage.displayName

    override val profanity: Set<String>
        get() = dataHandler.profanity

    // Abstract members required by subclasses (like EnglishKeyboardIME).
    abstract override fun getKeyboardLayoutXML(): Int

    abstract override val keyboardLetters: Int
    abstract override val keyboardSymbols: Int
    abstract override val keyboardSymbolShift: Int

    /**
     * The active keyboard instance.
     * Invariant: `ime.keyboard` and `keyboardView.mKeyboard` must always be the same instance.
     */
    override var keyboard: KeyboardBase? = null
    override var keyboardView: KeyboardView? = null

    // UI Manager instance.
    override lateinit var uiManager: KeyboardUIManager

    abstract override var lastShiftPressTS: Long
    abstract override var keyboardMode: Int
    abstract var inputTypeClass: Int
    abstract override var enterKeyType: Int
    abstract var switchToLetters: Boolean

    // True in password and no-suggestions fields, where typed text must not be shown or looked up.
    final override var isSensitiveInput: Boolean = false
        private set

    // Language-specific layout and behavior configurations (decoupled from base class).
    open override val defaultConjugateModeType: String = "2x2"
    override val defaultConjugateLayoutXML: Int = R.xml.conjugate_view_3x2
    open val isPluralCapitalized: Boolean = false

    /**
     * Whether the editor holds text before the cursor that does not end a sentence.
     */
    val hasTextBeforeCursor: Boolean
        get() {
            val ic = currentInputConnection ?: return false
            val text = ic.getTextBeforeCursor(Int.MAX_VALUE, 0)?.trim() ?: ""
            return text.isNotEmpty() && text.lastOrNull() != '.'
        }

    // Delegate backspace handling to a separate class.
    private val backspaceHandler = BackspaceHandler(this)

    // Bridge for BackspaceHandler to access binding through UI Manager.
    override val binding: InputMethodViewBinding
        get() = uiManager.binding

    internal val clipboardHandler by lazy { ClipboardHandler(this) }
    internal var hasNewClip: Boolean
        get() = clipboardHandler.hasNewClip
        set(value) {
            clipboardHandler.hasNewClip = value
        }
    internal var latestClipText: String?
        get() = clipboardHandler.latestClipText
        set(value) {
            clipboardHandler.latestClipText = value
        }

    // MARK: State Variables

    override var isSingularAndPlural: Boolean = false
    internal val conjugationHandler by lazy { ConjugationHandler(this) }

    internal val dataHandler = KeyboardDataHandler()

    internal val dbManagers: DatabaseManagers
        get() = dataHandler.dbManagers

    internal val autocompletionManager: AutocompletionDataManager
        get() = dataHandler.autocompletionManager

    private lateinit var nativeSuggestionEngine: NativeSuggestionEngine
    private val touchPointTracker = TouchPointTracker()
    private val autocorrectUndoTracker = AutocorrectUndoTracker()
    override lateinit var suggestionHandler: SuggestionHandler
    override lateinit var autocompletionHandler: AutocompletionHandler
    internal lateinit var keyHandler: KeyHandler
    internal val floatingKeyboardHandler by lazy { FloatingKeyboardHandler(this) }
    internal val layoutHandler by lazy { KeyboardLayoutHandler(this) }
    internal val commandHandler by lazy { CommandHandler(this) }
    internal val shiftHandler by lazy { ShiftHandler(this) }
    internal val suggestionUIHandler by lazy { SuggestionUIHandler(this) }

    internal var dataContract: DataContract?
        get() = dataHandler.dataContract
        set(value) {
            dataHandler.dataContract = value
        }

    override val isUiManagerInitialized: Boolean get() = this::uiManager.isInitialized

    override var emojiKeywords: HashMap<String, MutableList<String>>?
        get() = dataHandler.emojiKeywords
        set(value) {
            dataHandler.emojiKeywords = value
        }

    override var conjugateOutput: Map<String, Map<String, List<Pair<String, String>>>>?
        get() = dataHandler.conjugateOutput
        set(value) {
            dataHandler.conjugateOutput = value
        }

    var declensionOutput: Map<String, List<DeclensionNode>>? = null
    var currentDeclensionSubNodes: List<DeclensionNode>? = null
    override var currentDeclensionSubNodeTitle: String? = null
    private val declensionStack = mutableListOf<List<DeclensionNode>>()
    private val declensionTitleStack = mutableListOf<String?>()

    internal var conjugateLabels: Set<String>
        get() = dataHandler.conjugateLabels
        set(value) {
            dataHandler.conjugateLabels = value
        }

    private var emojiMaxKeywordLength: Int
        get() = dataHandler.emojiMaxKeywordLength
        set(value) {
            dataHandler.emojiMaxKeywordLength = value
        }

    override var nounKeywords: HashMap<String, List<String>>
        get() = dataHandler.nounKeywords
        set(value) {
            dataHandler.nounKeywords = value
        }

    override var suggestionWords: HashMap<String, List<String>>
        get() = dataHandler.suggestionWords
        set(value) {
            dataHandler.suggestionWords = value
        }

    override var pluralWords: Set<String>?
        get() = dataHandler.pluralWords
        set(value) {
            dataHandler.pluralWords = value
        }

    override var caseAnnotation: HashMap<String, MutableList<String>>
        get() = dataHandler.caseAnnotation
        set(value) {
            dataHandler.caseAnnotation = value
        }

    override var emojiAutoSuggestionEnabled: Boolean = false
    override var lastWord: String? = null
    override var autoSuggestEmojis: MutableList<String>? = null
    override var caseAnnotationSuggestion: MutableList<String>? = null
    override var nounTypeSuggestion: List<String>? = null
    override var wordSuggestions: List<String>? = null
    override var checkIfPluralWord: Boolean = false
    private var currentEnterKeyType: Int? = null
    internal var isNumericKeyboardActive: Boolean = false
    private var skipNextSelectionSuggestionSync: Boolean = false

    internal val stateManager = KeyboardStateManager()
    override val themeManager = KeyboardThemeManager()

    override var currentState: ScribeState
        get() = stateManager.currentState
        set(value) {
            stateManager.currentState = value
        }

    internal var invalidCommandSource: ScribeState
        get() = stateManager.invalidCommandSource
        set(value) {
            stateManager.invalidCommandSource = value
        }

    // Properties used by BackspaceHandler, delegated to UI Manager.
    override var currentCommandBarHint: String
        get() = uiManager.currentCommandBarHint
        set(value) {
            uiManager.currentCommandBarHint = value
        }

    override var commandBarHintColor: Int
        get() = uiManager.commandBarHintColor
        set(value) {
            uiManager.commandBarHintColor = value
        }

    // MARK: Conjugation State

    internal var currentVerbForConjugation: String? = null
    private var selectedConjugationSubCategory: String? = null

    protected open fun isTablet(): Boolean = resources.configuration.smallestScreenWidthDp >= SMALLEST_SCREEN_WIDTH_TABLET

    internal companion object {
        const val SMALLEST_SCREEN_WIDTH_TABLET = 600
        const val TEXT_LENGTH = 20
        const val SUGGESTION_SIZE = 15f
        internal const val MAX_TEXT_LENGTH = 1000
        const val COMMIT_TEXT_CURSOR_POSITION = 1
        internal const val CUSTOM_CURSOR = "│" // special tall cursor character
        const val TAG = "GeneralKeyboardIME"
        private val COMMITTING_PUNCTUATION = setOf('.', ',', '!', '?', ';', ':')
    }

    // MARK: Lifecycle Methods

    /**
     * Called when the service is first created. Initializes database and suggestion handlers.
     */
    override fun onCreate() {
        super.onCreate()
        dataHandler.initialize(this)
        nativeSuggestionEngine = NativeSuggestionEngine(this)
        nativeSuggestionEngine.preloadDictionary(language)
        suggestionHandler = SuggestionHandler(this)
        autocompletionHandler = AutocompletionHandler(this)
        keyHandler = KeyHandler(this)
        clipboardHandler.initClipboardMonitor()
    }

    override fun onDestroy() {
        if (this::autocompletionHandler.isInitialized) {
            autocompletionHandler.close()
        }
        if (this::nativeSuggestionEngine.isInitialized) {
            nativeSuggestionEngine.close()
        }
        clipboardHandler.release()
        super.onDestroy()
    }

    /**
     * Creates the main view for the input method, inflating it from XML and setting up the keyboard.
     *
     * @return The root View of the input method.
     */
    override fun onCreateInputView(): View {
        // Initialize UI manager.
        val viewBinding = InputMethodViewBinding.inflate(layoutInflater)
        uiManager = KeyboardUIManager(viewBinding, this, this)
        keyboardView = uiManager.keyboardView
        keyboardView?.onKeyboardLayoutChanged = { keyboard ->
            if (this::nativeSuggestionEngine.isInitialized) {
                nativeSuggestionEngine.updateKeyboardLayout(keyboard)
            }
        }

        // Initial keyboard setup.
        keyboard = KeyboardBase(this, getKeyboardLayoutXML(), enterKeyType, getKeyboardWidth())

        keyboardView?.apply {
            setVibrate = getIsVibrateEnabled(applicationContext, language)
            setSound = getIsSoundEnabled(applicationContext, language)
            setHoldForAltCharacters = getHoldKeyStyle(applicationContext, language)
            this@GeneralKeyboardIME.keyboard?.let { setKeyboard(it) }
            assertKeyboardInstanceInvariant()
            mOnKeyboardActionListener = this@GeneralKeyboardIME
        }

        currentState = ScribeState.IDLE
        saveConjugateModeType("none")

        viewBinding.root.post {
            disableParentClipping(viewBinding.root)
        }
        initFloatingMode()
        setupFloatingDragListener()

        refreshUI()

        return viewBinding.root
    }

    /**
     * Always show the input view. Required for API 36 onwards as edge-to-edge
     * enforcement can cause the keyboard to not display if this returns false.
     */
    override fun onEvaluateInputViewShown(): Boolean {
        super.onEvaluateInputViewShown()
        return true
    }

    /**
     * Disable fullscreen mode to ensure the keyboard displays correctly on API 36 onwards.
     * Fullscreen mode can interfere with edge-to-edge layouts.
     */
    override fun onEvaluateFullscreenMode(): Boolean = false

    /**
     * Compute the insets for the keyboard view. This is essential for API 36+
     * where the system needs to know the exact size of the keyboard to properly
     * handle edge-to-edge display and window insets.
     */
    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (this::uiManager.isInitialized) {
            val inputView = uiManager.binding.root
            if (inputView.visibility == View.VISIBLE && inputView.height > 0) {
                val location = IntArray(2)
                inputView.getLocationInWindow(location)

                if (isFloatingMode) {
                    // In floating mode, report zero insets so Android doesn't
                    // push app content up or render IME chrome (∨ / 🌐 buttons)
                    // below the card. The touchable region is restricted to the
                    // card bounds so taps outside reach the underlying app.
                    outInsets.visibleTopInsets = inputView.height
                    outInsets.contentTopInsets = inputView.height
                    outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION

                    val card = binding.keyboardCard
                    val density = resources.displayMetrics.density
                    if (card.width > 0 && card.height > 0) {
                        val centerX = card.left + card.width / 2f + card.translationX
                        val centerY = card.top + card.height / 2f + card.translationY
                        val visualW = card.width * card.scaleX
                        val visualH = card.height * card.scaleY
                        val left = (centerX - visualW / 2f).toInt()
                        val top = (centerY - visualH / 2f).toInt()
                        val right = (centerX + visualW / 2f).toInt()
                        val bottom = (centerY + visualH / 2f).toInt()

                        val rect = Rect(left, top, right, bottom)
                        // Expand touchable region slightly to allow resizing handles to be clickable
                        val margin = (25 * density).toInt()
                        rect.inset(-margin, -margin)
                        outInsets.touchableRegion.set(rect)
                    } else {
                        outInsets.touchableRegion.setEmpty()
                    }
                } else {
                    val card = binding.keyboardCard
                    val topInset =
                        if (card.height > 0) {
                            val cardLocation = IntArray(2)
                            card.getLocationInWindow(cardLocation)
                            maxOf(location[1], cardLocation[1])
                        } else {
                            location[1]
                        }
                    outInsets.visibleTopInsets = topInset
                    outInsets.contentTopInsets = topInset
                    outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
                }
            }
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        applyFloatingModeState()
        applyNavBarColor()
        keyboardView?.setPreview = isShowPopupOnKeypressEnabled(applicationContext, language)
        keyboardView?.setVibrate = getIsVibrateEnabled(applicationContext, language)
        keyboardView?.setSound = getIsSoundEnabled(applicationContext, language)
        keyboardView?.setHoldForAltCharacters = getHoldKeyStyle(applicationContext, language)
    }

    /**
     * Called when the IME is starting to interact with a new input field.
     * It initializes the keyboard based on the input type and loads all language-specific data.
     *
     * @param attribute The editor information for the new input field.
     * @param restarting true if we are restarting the input with the same editor.
     */
    override fun onStartInput(
        attribute: EditorInfo?,
        restarting: Boolean,
    ) {
        super.onStartInput(attribute, restarting)
        val editorInfo = attribute ?: EditorInfo()
        inputTypeClass = editorInfo.inputType and TYPE_MASK_CLASS
        isSensitiveInput = SensitiveInputHelper.isSensitiveInput(editorInfo.inputType)

        if (isSensitiveInput and this::uiManager.isInitialized) {
            autocompletionHandler.clearAutocomplete()
            suggestionHandler.clearAllSuggestionsAndHideButtonUI()
        }

        enterKeyType = editorInfo.imeOptions and (IME_MASK_ACTION or IME_FLAG_NO_ENTER_ACTION)
        currentEnterKeyType = enterKeyType

        isNumericKeyboardActive = KeyboardLayoutHandler.shouldUseNumericKeyboard(editorInfo.inputType)
        keyboardMode = if (isNumericKeyboardActive) keyboardSymbols else keyboardLetters
        val keyboardXml = KeyboardLayoutHandler.getKeyboardLayoutXMLForInputType(editorInfo.inputType, getKeyboardLayoutXML())

        loadLanguageData()

        if (!restarting && this::uiManager.isInitialized) {
            uiManager.resetKeyboardSession()
        }

        keyboard =
            KeyboardBase(this, keyboardXml, enterKeyType, getKeyboardWidth())
                .also {
                    if (!restarting) {
                        it.setShifted(SHIFT_OFF)
                    }
                    keyboardView?.setKeyboard(it)
                }
        assertKeyboardInstanceInvariant()

        if (this::uiManager.isInitialized && keyboardXml == R.xml.keys_symbols) {
            uiManager.setupCurrencySymbol(language)
        }
    }

    /**
     * Called when the input view is starting. It sets up the UI theme, emoji settings,
     * and initial keyboard state.
     *
     * @param editorInfo The editor information for the input field.
     * @param restarting true if we are restarting the input with the same editor.
     */
    override fun onStartInputView(
        editorInfo: EditorInfo?,
        restarting: Boolean,
    ) {
        super.onStartInputView(editorInfo, restarting)
        // Refresh only if the language or data files changed while the keyboard was hidden.
        loadLanguageData()
        emojiAutoSuggestionEnabled = getIsEmojiSuggestionsEnabled(applicationContext, language)
        autoSuggestEmojis = null
        suggestionHandler.clearAllSuggestionsAndHideButtonUI()
        // Cancel autocomplete lookups queued in the previous field.
        autocompletionHandler.clearAutocomplete()
        touchPointTracker.clear()
        autocorrectUndoTracker.resetField()
        if (this::nativeSuggestionEngine.isInitialized) {
            nativeSuggestionEngine.updateKeyboardLayout(keyboardView?.mKeyboard)
        }

        moveToIdleState()

        val languageAlias = getLanguageAlias(language)
        val hasData = dataHandler.hasLanguageData
        val bannerContainer = binding.root.findViewById<View>(R.id.empty_state_banner_container)
        val banner = binding.root.findViewById<TextView>(R.id.empty_state_banner)
        val downloadDataText =
            KeyboardLanguageMappingConstants.downloadDataPlaceholder[languageAlias]
                ?: "Please download language data"
        banner.text = downloadDataText
        bannerContainer.visibility =
            if (hasData) View.GONE else View.VISIBLE
        binding.commandOptionsBar.visibility =
            if (hasData && !isNumericKeyboardActive) View.VISIBLE else View.GONE
        themeManager.applyBannerTheme(
            context = applicationContext,
            banner = banner,
            bannerContainer = bannerContainer,
        )

        bannerContainer.setOnClickListener {
            val intent =
                Intent(applicationContext, MainActivity::class.java)
                    .apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        putExtra("navigate_to", "download_data")
                    }

            startActivity(intent)
        }

        if (binding.clipboardPanelHolder.visibility == View.VISIBLE) {
            clipboardHandler.refreshTheme()
        }

        applyNavBarColor()

        // Set initial shift state for empty text fields, except fields such as email addresses.
        if (keyboardMode == keyboardLetters) {
            val textBefore = currentInputConnection?.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            val inputType = editorInfo?.inputType ?: InputType.TYPE_NULL
            if (textBefore.isEmpty() && ShiftHandler.shouldCapitalizeEmptyField(inputType)) {
                keyboardView?.mKeyboard?.mShiftState = SHIFT_ON_ONE_CHAR
            }
            keyboardView?.invalidateAllKeys()
        }

        // The editor and keyboard UI are ready for clipboard suggestions.
        clipboardHandler.startMonitoring()
    }

    /**
     * Called when the input view is finished. Resets the keyboard state to idle.
     *
     * @param finishingInput true if we are finishing for good,
     * `false` if just switching to another app.
     */
    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        clipboardHandler.stopMonitoring()
        moveToIdleState()
    }

    /**
     * Syncs auto-capitalization and suggestion/autocompletion state when the cursor or selection
     * changes in the target editor.
     */
    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd,
        )
        val isFromOwnKeyEdit = skipNextSelectionSuggestionSync
        skipNextSelectionSuggestionSync = false
        if (!isFromOwnKeyEdit) {
            touchPointTracker.clear()
            autocorrectUndoTracker.clearPendingUndo()
        }
        if (currentState != ScribeState.IDLE || !this::uiManager.isInitialized) return

        val editorInfo = currentInputEditorInfo
        val inputConnection = currentInputConnection
        val textBefore = inputConnection?.getTextBeforeCursor(TEXT_LENGTH, 0)?.toString()
        val textAfter = inputConnection?.getTextAfterCursor(1, 0)?.toString()
        val inputType = editorInfo?.inputType ?: InputType.TYPE_NULL
        val cursorCapsMode =
            if (inputType != InputType.TYPE_NULL && inputConnection != null) {
                inputConnection.getCursorCapsMode(inputType)
            } else {
                0
            }

        shiftHandler.syncAutoCapitalization(textBefore, cursorCapsMode, inputType)
        syncSuggestionsForSelection(
            selStart = newSelStart,
            selEnd = newSelEnd,
            textBefore = textBefore,
            inputType = inputType,
            textAfter = textAfter,
            isCursorMove = !isFromOwnKeyEdit,
        )
    }

    /**
     * Refreshes or clears autocompletions and emoji/linguistic suggestions for the current
     * selection state.
     */
    internal fun syncSuggestionsForSelection(
        selStart: Int,
        selEnd: Int,
        textBefore: String?,
        inputType: Int,
        textAfter: String? = null,
        isCursorMove: Boolean = true,
    ) {
        if (!this::autocompletionHandler.isInitialized || !this::suggestionHandler.isInitialized) return

        if (SensitiveInputHelper.isSensitiveInput(inputType) ||
            selStart != selEnd ||
            textBefore.isNullOrEmpty()
        ) {
            autocompletionHandler.clearAutocomplete()
            suggestionHandler.clearAllSuggestionsAndHideButtonUI()
            return
        }

        if (textBefore.last().isWhitespace()) {
            val trimmedBefore = textBefore.trim()
            if (trimmedBefore.isEmpty()) {
                autocompletionHandler.clearAutocomplete()
                suggestionHandler.clearAllSuggestionsAndHideButtonUI()
            } else {
                autocompletionHandler.clearAutocompleteIfActive()
                if (isCursorMove) {
                    val previousWord = trimmedBefore.split("\\s+".toRegex()).lastOrNull().orEmpty()
                    if (previousWord.lastOrNull()?.isLetterOrDigit() == true) {
                        suggestionHandler.processLinguisticSuggestions(previousWord)
                        suggestionHandler.processWordSuggestions(previousWord)
                        suggestionHandler.processEmojiSuggestions(previousWord)
                    } else {
                        suggestionHandler.clearAllSuggestionsAndHideButtonUI()
                    }
                }
            }
            return
        }

        val currentWord = textBefore.trim().split("\\s+".toRegex()).lastOrNull()
        val isCursorInsideWord = textAfter?.firstOrNull()?.isLetter() == true
        if (currentWord.isNullOrEmpty() || !currentWord.last().isLetterOrDigit()) {
            autocompletionHandler.clearAutocomplete()
            suggestionHandler.clearAllSuggestionsAndHideButtonUI()
        } else {
            if (isCursorInsideWord) {
                autocompletionHandler.clearAutocomplete()
            } else if (isCursorMove) {
                autocompletionHandler.processAutocomplete(currentWord)
            }
            if (isCursorMove) {
                suggestionHandler.processEmojiSuggestions(currentWord)
            }
        }
    }

    // MARK: OnKeyboardActionListener

    /**
     * Interface method called by KeyboardView.
     * Delegates to the property 'hasTextBeforeCursor'.
     */
    override fun hasTextBeforeCursor(): Boolean = hasTextBeforeCursor

    override fun commitPeriodAfterSpace() {
        if (currentState == ScribeState.IDLE || currentState == ScribeState.SELECT_COMMAND) {
            currentInputConnection?.apply {
                deleteSurroundingText(1, 0)
                commitText(". ", 1)
            }
        }
        if ((keyboardView?.mKeyboard?.mShiftState ?: SHIFT_OFF) == SHIFT_OFF) {
            keyboardView?.setShifted(SHIFT_ON_ONE_CHAR)
        }
    }

    /**
     * Called when a key is pressed down. Triggers haptic feedback if enabled.
     *
     * @param primaryCode The integer code of the key that was pressed.
     */
    override fun onPress(primaryCode: Int) {
        if (primaryCode != 0) keyboardView?.vibrateIfNeeded()
        if (primaryCode != 0) keyboardView?.soundIfNeeded()
    }

    /**
     * Called when a key is released. Handles the logic
     * to switch back to the letter keyboard
     * after typing a character from the symbol keyboard.
     */
    override fun onActionUp() {
        if (switchToLetters) {
            keyboardMode = keyboardLetters
            keyboard = KeyboardBase(this, getKeyboardLayoutXML(), enterKeyType, getKeyboardWidth())
            val editorInfo = currentInputEditorInfo
            val inputConnection = currentInputConnection
            if (editorInfo != null && editorInfo.inputType != InputType.TYPE_NULL && keyboard?.mShiftState != SHIFT_ON_PERMANENT) {
                if (inputConnection != null && inputConnection.getCursorCapsMode(editorInfo.inputType) != 0) {
                    keyboard?.setShifted(SHIFT_ON_ONE_CHAR)
                }
            }
            keyboard?.let {
                keyboardView?.setKeyboard(it)
            }
            assertKeyboardInstanceInvariant()
            switchToLetters = false
        }
    }

    override fun moveCursorLeft() = moveCursor(false)

    override fun moveCursorRight() = moveCursor(true)

    override fun onText(text: String) {
        currentInputConnection?.commitText(text, 0)
    }

    /**
     * Handles key input from the keyboard. Delegates to specific handlers based on the key code.
     */
    override fun onKey(code: Int) {
        val isTextEditKey =
            (code > 0 || code == KeyboardBase.KEYCODE_DELETE) &&
                code !in KeyboardBase.SCRIBE_VIEW_KEYS
        if (currentState == ScribeState.IDLE && isTextEditKey) {
            skipNextSelectionSuggestionSync = true
            when {
                code == KeyboardBase.KEYCODE_DELETE -> {
                    if (tryUndoLastAutoReplace()) {
                        return
                    }
                    touchPointTracker.backspace()
                }

                code == KeyboardBase.KEYCODE_SPACE -> {
                    autocorrectUndoTracker.clearPendingUndo()
                    touchPointTracker.clear()
                }

                code == KeyboardBase.KEYCODE_ENTER -> {
                    autocorrectUndoTracker.clearPendingUndo()
                    touchPointTracker.clear()
                }

                code > 0 && code.toChar() in COMMITTING_PUNCTUATION -> {
                    autocorrectUndoTracker.clearPendingUndo()
                    touchPointTracker.clear()
                    val trailing = code.toChar().toString()
                    if (this::uiManager.isInitialized && suggestionUIHandler.tryApplyHighlightedForTrailing(trailing)) {
                        return
                    }
                }

                code > 0 && (code.toChar().isLetterOrDigit() || code.toChar() == '\'') -> {
                    autocorrectUndoTracker.clearPendingUndo()
                    touchPointTracker.record(
                        keyboardView?.lastTouchX ?: -1,
                        keyboardView?.lastTouchY ?: -1,
                    )
                }

                code > 0 -> {
                    autocorrectUndoTracker.clearPendingUndo()
                    touchPointTracker.clear()
                }
            }
        }
        keyHandler.handleKey(code, language)
    }

    // MARK: Helper Methods

    override fun openEmojiKeyboard() {
        moveToIdleState()
        uiManager.showEmojiPalette(language)
    }

    protected fun isPeriodAndCommaEnabled(): Boolean {
        val isPreferenceEnabled = PreferencesHelper.getEnablePeriodAndCommaABC(this, language)
        val isInSearchBar = isSearchBar()
        return isPreferenceEnabled || isInSearchBar
    }

    /**
     * Detects search bars in various apps, including browser address bars like Chrome and Firefox,
     * not just fields with IME_ACTION_SEARCH. See [SearchBarHelper.isSearchBar] for the signals used.
     *
     * @return true if the current input field is likely a search or address bar, false otherwise.
     */
    override fun isSearchBar(): Boolean {
        val editorInfo = currentInputEditorInfo
        return SearchBarHelper.isSearchBar(
            inputType = editorInfo?.inputType ?: InputType.TYPE_NULL,
            imeOptions = enterKeyType,
            hintText = editorInfo?.hintText,
        )
    }

    private fun loadLanguageData() {
        dataHandler.loadLanguageData(language)
    }

    override fun applyNavBarColor() {
        themeManager.applyNavBarColor(
            service = this,
            window = window?.window,
            isFloatingMode = isFloatingMode,
            uiManager = if (this::uiManager.isInitialized) uiManager else null,
        )
    }

    /**
     * Saves the type of conjugation layout being used (e.g., "2x2", "3x2") to shared preferences.
     *
     * @param language The current keyboard language.
     * @param isSubsequentArea true if this is for a secondary view.
     */
    override fun saveConjugateModeType(
        language: String,
        isSubsequentArea: Boolean,
    ) = conjugationHandler.saveConjugateModeType(language, isSubsequentArea)

    // MARK: UI Update Delegation

    /**
     * The main dispatcher for updating the entire keyboard UI. It calls the appropriate setup function
     * based on the current [ScribeState].
     */
    override fun updateUI() = refreshUI()

    internal fun refreshUI() {
        if (!this::uiManager.isInitialized) return

        uiManager.updateUI(
            currentState = currentState,
            language = language,
            emojiAutoSuggestionEnabled = emojiAutoSuggestionEnabled,
            autoSuggestEmojis = autoSuggestEmojis,
            conjugateOutput = conjugateOutput,
            declensionOutput = declensionOutput,
            currentDeclensionSubNodes = currentDeclensionSubNodes,
            conjugateLabels = conjugateLabels,
            selectedConjugationSubCategory = selectedConjugationSubCategory,
            currentVerbForConjugation = currentVerbForConjugation,
            invalidCommandSource = invalidCommandSource,
        )
    }

    /**
     * Transitions the keyboard to the `IDLE` state and updates the UI.
     */
    override fun moveToIdleState() {
        clearSuggestionData()
        stateManager.moveToIdle()
        saveConjugateModeType("none")
        currentVerbForConjugation = null
        selectedConjugationSubCategory = null
        declensionOutput = null
        currentDeclensionSubNodes = null
        declensionStack.clear()
        if (this::uiManager.isInitialized) refreshUI()
    }

    /**
     * Clears all cached suggestion data.
     */
    private fun clearSuggestionData() {
        autoSuggestEmojis = null
        nounTypeSuggestion = null
        caseAnnotationSuggestion = null
        isSingularAndPlural = false
    }

    // MARK: KeyboardUIListener

    override fun onScribeKeyOptionsClicked() {
        if (stateManager.isIdle) {
            clearSuggestionData()
            stateManager.moveToState(ScribeState.SELECT_COMMAND)
            saveConjugateModeType("none")
            currentVerbForConjugation = null
        } else {
            moveToIdleState()
        }
        refreshUI()
    }

    override fun onScribeKeyToolbarClicked() {
        moveToIdleState()
    }

    override fun onTranslateClicked() {
        stateManager.moveToState(ScribeState.TRANSLATE)
        saveConjugateModeType("none")
        refreshUI()
    }

    override fun onConjugateClicked() {
        if (stateManager.currentState != ScribeState.SELECT_VERB_CONJUNCTION) {
            stateManager.moveToState(ScribeState.CONJUGATE)
        }
        refreshUI()
    }

    override fun onPluralClicked() {
        stateManager.moveToState(ScribeState.PLURAL)
        saveConjugateModeType("none")
        if (isPluralCapitalized) keyboard?.mShiftState = SHIFT_ON_ONE_CHAR
        refreshUI()
    }

    override fun onCloseClicked() {
        moveToIdleState()
    }

    override fun onFloatClicked() {
        toggleFloatingMode()
    }

    override fun isFloatingModeActive(): Boolean = isFloatingMode

    override fun onEmojiSelected(
        emoji: String,
        replaceKeyword: Boolean,
    ) {
        if (emoji.isNotEmpty()) {
            recordRecentEmoji(this, emoji)
            currentInputConnection?.let { ic ->
                if (replaceKeyword) {
                    insertEmoji(emoji, ic, emojiKeywords, emojiMaxKeywordLength)
                } else {
                    ic.commitText(emoji, 1)
                }
            }
        }
    }

    override fun onSuggestionClicked(suggestion: String) {
        currentInputConnection?.commitText("$suggestion ", 1)
        moveToIdleState()
    }

    override fun getCurrentEnterKeyType(): Int = enterKeyType

    override fun isNumericKeyboardActive(): Boolean = isNumericKeyboardActive

    /**
     * Resolves the XML resource ID for the active keyboard layout.
     * Delegated to [KeyboardLayoutHandler].
     */
    override fun getCurrentKeyboardLayoutXML(): Int = layoutHandler.getCurrentKeyboardLayoutXML()

    /**
     * Resolves the primary symbol or numeric layout XML resource ID.
     * Delegated to [KeyboardLayoutHandler].
     */
    internal fun getPrimarySymbolKeyboardLayoutXML(): Int = layoutHandler.getPrimarySymbolKeyboardLayoutXML()

    override fun onKeyboardActionListener(): KeyboardView.OnKeyboardActionListener = this

    override fun processLinguisticSuggestions(word: String) {
        suggestionHandler.processLinguisticSuggestions(word)
    }

    override fun onConjugationSubCategorySelected(category: String) {
        selectedConjugationSubCategory = category
        refreshUI()
    }

    override fun onConjugationSubCategoryDismissed() {
        selectedConjugationSubCategory = null
        if (declensionStack.isNotEmpty()) {
            currentDeclensionSubNodes = declensionStack.removeAt(declensionStack.lastIndex)
            currentDeclensionSubNodeTitle = declensionTitleStack.removeAt(declensionTitleStack.lastIndex)
        } else {
            currentDeclensionSubNodes = null
            currentDeclensionSubNodeTitle = null
        }
        refreshUI()
    }

    override fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
        suggestionHandler.processLinguisticSuggestions(text.trim())

        if (currentState == ScribeState.SELECT_VERB_CONJUNCTION || currentState == ScribeState.SELECT_DECLENSION) {
            selectedConjugationSubCategory = null
            currentDeclensionSubNodes = null
            declensionStack.clear()
            declensionOutput = null
            moveToIdleState()
        }
    }

    // MARK: Input Logic

    /**
     * Handles the logic for the Enter key press.
     * Delegated to [CommandHandler].
     */
    override fun handleKeycodeEnter() = commandHandler.handleKeycodeEnter()

    /**
     * Commits the output of a Scribe command (like translation or pluralization) to the input field.
     * Delegated to [CommandHandler].
     */
    fun applyCommandOutput(
        commandModeOutput: String,
        inputConnection: InputConnection,
    ) = commandHandler.applyCommandOutput(commandModeOutput, inputConnection)

    /**
     * Handles the input of any non-special character key (e.g., letters, numbers, punctuation).
     * It commits the character to the main input field or the command bar.
     *
     * @param code The character code of the key.
     * @param keyboardMode The current keyboard mode.
     * @param commandBarState true if input should go to the command bar.
     */
    override fun handleElseCondition(
        code: Int,
        keyboardMode: Int,
        commandBarState: Boolean,
    ) {
        val currentShiftState = keyboardView?.mKeyboard?.mShiftState ?: SHIFT_OFF
        if (commandBarState) {
            val codeChar =
                if (Character.isLetter(code.toChar()) && currentShiftState > SHIFT_OFF) {
                    Character.toUpperCase(code.toChar())
                } else {
                    code.toChar()
                }
            uiManager.appendCommandBarText(codeChar.toString())
        } else {
            val inputConnection = currentInputConnection ?: return
            var codeChar = code.toChar()
            if (Character.isLetter(codeChar) && currentShiftState > SHIFT_OFF) {
                codeChar = Character.toUpperCase(codeChar)
            }

            if (keyboardMode != keyboardLetters && code == KeyboardBase.KEYCODE_SPACE) {
                val originalText = inputConnection.getExtractedText(ExtractedTextRequest(), 0)?.text
                inputConnection.commitText(codeChar.toString(), 1)
                val newText = inputConnection.getExtractedText(ExtractedTextRequest(), 0)?.text
                switchToLetters = originalText != null && newText != null && originalText != newText
            } else {
                inputConnection.commitText(codeChar.toString(), 1)
            }
        }

        if (currentShiftState == SHIFT_ON_ONE_CHAR && keyboardMode == keyboardLetters) {
            keyboardView?.mKeyboard?.mShiftState = SHIFT_OFF
            keyboardView?.invalidateAllKeys()
        }
    }

    // MARK: Deletion Logic

    /**
     * Handles the logic for the Delete key. It deletes characters from either
     * the main input field or the command bar, depending on the context.
     * Delegated to BackspaceHandler.
     *
     * @param isCommandBar true` if the deletion should happen in the command bar.
     * @param isLongPress true` if this is a long press/repeat action, false for single tap.
     */
    override fun handleDelete(isLongPress: Boolean) {
        val effectiveIsCommandBar =
            currentState != ScribeState.IDLE &&
                currentState != ScribeState.SELECT_COMMAND

        backspaceHandler.handleBackspace(effectiveIsCommandBar, isLongPress)
    }

    /**
     * Returns whether the delete key is currently repeating (long press).
     * Delegated to BackspaceHandler.
     */
    override fun isDeleteRepeating() = backspaceHandler.isDeleteRepeating

    /**
     * Sets the flag to indicate that the delete key is currently repeating (long press).
     * Delegated to BackspaceHandler.
     */
    override fun setDeleteRepeating(repeating: Boolean) {
        backspaceHandler.isDeleteRepeating = repeating
    }

    /**
     * Returns the repeat interval for the given key code.
     * For the delete key, returns word-by-word repeat interval when enabled,
     * or the default repeat interval otherwise.
     */
    override fun getRepeatInterval(keyCode: Int): Long {
        if (keyCode == KeyboardBase.KEYCODE_DELETE) {
            val effectiveIsCommandBar =
                currentState != ScribeState.IDLE &&
                    currentState != ScribeState.SELECT_COMMAND
            if (!effectiveIsCommandBar) {
                return backspaceHandler.getRepeatInterval()
            }
        }
        return KeyboardView.DEFAULT_REPEAT_INTERVAL
    }

    // MARK: State & Logic Helpers

    /**
     * Safely fetches autocomplete suggestions for the given prefix.
     * Returns an empty list if a database or state error occurs.
     */
    override fun getAutocompletions(
        word: String,
        previousWord: String?,
        limit: Int,
    ): List<String> {
        // The native engine is preferred, but its suggestions can drift on longer words, so only
        // those that start with the typed word are kept. The lexicon is the fallback.
        if (this::nativeSuggestionEngine.isInitialized) {
            val touchCoords = touchPointTracker.snapshotForWord(word) { cp -> nativeSuggestionEngine.getKeyCenter(cp) }
            val nativeCompletions =
                nativeSuggestionEngine
                    .getAutocompletions(language, word, previousWord, limit, dataHandler.profanity, touchCoords)
                    .map { it.substringBefore("-") }
                    .filter { it.startsWith(word, ignoreCase = true) }
                    .distinctBy { it.lowercase(Locale.ROOT) }
            if (nativeCompletions.isNotEmpty()) return nativeCompletions
        }
        return dataHandler.getAutocompletions(word, limit)
    }

    override fun decideAutocompleteStrip(word: String): StripDecision? {
        if (!this::nativeSuggestionEngine.isInitialized || word.isBlank()) return null
        val editorInfo = currentInputEditorInfo
        val inputType = editorInfo?.inputType ?: InputType.TYPE_NULL
        val imeOptions = editorInfo?.imeOptions ?: 0
        val isSensitiveOrNoLearning =
            isSensitiveInput ||
                SensitiveInputHelper.isNoLearning(imeOptions) ||
                SensitiveInputHelper.isNonProseInput(inputType)
        if (isSensitiveOrNoLearning) return null

        val ngramContext = NgramContextExtractor.extract(getText(), includeCurrentTokenAsPrevious = false)
        val touchCoords = touchPointTracker.snapshotForWord(word) { cp -> nativeSuggestionEngine.getKeyCenter(cp) }
        val candidates =
            nativeSuggestionEngine.getRankedCandidates(
                language = language,
                prefix = word,
                ngramContext = ngramContext,
                touchCoordinates = touchCoords,
                limit = 8,
                profanity = dataHandler.profanity,
            )
        val isValid = nativeSuggestionEngine.isValidWord(language, word)
        val enabled = PreferencesHelper.getEnableAutocorrect(applicationContext, language)

        return AutocorrectPolicy.decideStrip(
            language = language,
            typedWord = word,
            candidates = candidates,
            isTypedValidWord = isValid,
            isAutocorrectEnabled = enabled,
            isSensitiveOrNoLearning = false,
            restoredWords = autocorrectUndoTracker.suppressedWords(),
        )
    }

    override fun recordAutoReplace(
        originalWord: String,
        replacement: String,
        trailingText: String,
    ) {
        autocorrectUndoTracker.recordAutoReplace(originalWord, replacement, trailingText)
    }

    override fun suppressAutocorrectWord(word: String) {
        autocorrectUndoTracker.suppressWord(word)
    }

    private fun tryUndoLastAutoReplace(): Boolean {
        val entry = autocorrectUndoTracker.consumeUndoAndSuppress() ?: return false
        val expected = entry.committedReplacement + entry.trailingText
        val ic = currentInputConnection ?: return false
        if (ic.getTextBeforeCursor(expected.length, 0)?.toString() != expected) return false
        ic.deleteSurroundingText(expected.length, 0)
        ic.commitText(entry.originalWord + entry.trailingText, 1)
        return true
    }

    override fun isValidWord(word: String): Boolean {
        if (!this::nativeSuggestionEngine.isInitialized) return false
        return nativeSuggestionEngine.isValidWord(language, word)
    }

    /**
     * Gets the current text in the command bar without the cursor.
     *
     * @return The text content without the trailing cursor character.
     */
    override fun getCommandBarTextWithoutCursor() = uiManager.getCommandBarTextWithoutCursor()

    /**
     * Sets the command bar text and ensures it ends with the custom cursor.
     *
     * @param text The text to set (without cursor).
     * @param cursorAtStart The flag to check if the text in the EditText is empty to determine the position of the cursor
     */
    override fun setCommandBarTextWithCursor(
        text: String,
        cursorAtStart: Boolean,
    ) = uiManager.setCommandBarTextWithCursor(text, cursorAtStart)

    /**
     * Extracts the last word from the text immediately preceding the cursor.
     *
     * @return The last word as a [String], or null if no word is found.
     */
    override fun getLastWordBeforeCursor(): String? = getText()?.trim()?.split("\\s+".toRegex())?.lastOrNull()

    /**
     * Extracts the word immediately before the one currently being composed, i.e. the last
     * completed word preceding the in-progress word at the cursor. Used to give the autocomplete
     * engine sentence context so it can bias completions instead of scoring the prefix in isolation.
     *
     * @return The previous completed word as a [String], or null if there isn't one.
     */
    override fun getPreviousWordBeforeCursor(): String? {
        val words = getText()?.trim()?.split("\\s+".toRegex()) ?: return null
        return words.getOrNull(words.size - 2)
    }

    /**
     * Retrieves the text immediately preceding the cursor.
     *
     * @return The text before the cursor, up to a defined maximum length.
     */
    fun getText(): String? = currentInputConnection?.getTextBeforeCursor(TEXT_LENGTH, 0)?.toString()

    // MARK: Misc Private Helpers

    /**
     * Gets the IME action ID (e.g., Go, Search, Done) from the current editor info.
     *
     * @return The IME action ID, or `IME_ACTION_NONE`.
     */
    internal fun getImeOptionsActionId(): Int =

        if (currentInputEditorInfo.imeOptions and IME_FLAG_NO_ENTER_ACTION != 0) {
            IME_ACTION_NONE
        } else {
            currentInputEditorInfo.imeOptions and IME_MASK_ACTION
        }

    /**
     * Retrieves the plural form of a word from the database.
     *
     * @param word The singular word to find the plural for.
     *
     * @return The plural form as a string, or null if not found.
     */
    internal fun getPluralRepresentation(word: String?): String? = dataHandler.getPluralRepresentation(language, word)

    /**
     * Retrieves the translation of a word or phrase from the database.
     *
     * @param language The target language code.
     * @param commandBarInput The input text to translate.
     *
     * @return The translated text.
     */
    internal fun getTranslation(
        language: String,
        commandBarInput: String,
    ): String = dataHandler.getTranslation(language, commandBarInput)

    /**
     * Handles the logic for the Shift key.
     * Delegated to [ShiftHandler].
     */
    override fun handleKeyboardLetters(
        keyboardMode: Int,
        keyboardView: KeyboardView?,
    ) = shiftHandler.handleKeyboardLetters(keyboardMode, keyboardView)

    /**
     * Handles switching between the letter and symbol keyboards.
     * Delegated to [ShiftHandler].
     */
    override fun handleModeChange(
        keyboardMode: Int,
        keyboardView: KeyboardView?,
        context: Context,
    ) = shiftHandler.handleModeChange(keyboardMode, keyboardView, context)

    /**
     * Moves the cursor in the input field.
     *
     * @param moveRight true to move right, false to move left.
     */
    private fun moveCursor(moveRight: Boolean) {
        val extractedText = currentInputConnection?.getExtractedText(ExtractedTextRequest(), 0) ?: return
        val newPos = extractedText.selectionStart + if (moveRight) 1 else -1
        currentInputConnection?.setSelection(newPos, newPos)
    }

    /**
     * Finds associated emojis for the last typed word.
     *
     * @param emojiKeywords The map of keywords to emojis.
     * @param lastWord The word to look up.
     *
     * @return A mutable list of emoji suggestions, or null if none are found.
     */
    override fun findEmojisForLastWord(
        emojiKeywords: HashMap<String, MutableList<String>>?,
        lastWord: String?,
    ) = lastWord?.let { emojiKeywords?.get(it.lowercase()) }

    /**
     * Finds the grammatical gender(s) for the last typed word.
     *
     * @param nounKeywords The map of nouns to their genders.
     * @param lastWord The word to look up.
     *
     * @return A list of gender strings (e.g., "masculine", "neuter"), or null if not a known noun.
     */
    override fun findGenderForLastWord(
        nounKeywords: HashMap<String, List<String>>,
        lastWord: String?,
    ): List<String>? {
        lastWord?.let {
            val gender = nounKeywords[it.lowercase()]
            if (gender != null) {
                isSingularAndPlural = pluralWords?.contains(it.lowercase()) == true
                return gender
            }
        }
        return null
    }

    /**
     * Checks if the last word is a known plural form.
     *
     * @param pluralWords The set of all known plural words.
     * @param lastWord The word to check.
     *
     * @return true if the word is in the plural set, false otherwise.
     */
    override fun findWhetherWordIsPlural(
        pluralWords: Set<String>?,
        lastWord: String?,
    ): Boolean = pluralWords?.contains(lastWord?.lowercase()) == true

    /**
     * Finds the next suggestions for the last typed word.
     *
     * @param wordSuggestions The map of words to their suggestions.
     * @param lastWord The word to look up.
     *
     * @return A list of gender strings (e.g., "masculine", "neuter"), or null if not a known noun.
     */
    override fun getNextWordSuggestions(
        wordSuggestions: HashMap<String, List<String>>,
        lastWord: String?,
    ): List<String>? {
        if (lastWord == null) return null
        if (this::nativeSuggestionEngine.isInitialized) {
            val nativeSuggestions = nativeSuggestionEngine.getNextWordSuggestions(language, lastWord, profanity = dataHandler.profanity)
            if (nativeSuggestions.isNotEmpty()) {
                return nativeSuggestions
                    .map { it.substringBefore("-") }
                    .distinctBy { it.lowercase(Locale.ROOT) }
            }
        }
        return wordSuggestions[lastWord.lowercase()]?.map { it.substringBefore("-") }
    }

    /**
     * Finds the required grammatical case(s) for a preposition.
     *
     * @param caseAnnotation The map of prepositions to their required cases.
     * @param lastWord The word to look up (which should be a preposition).
     *
     * @return A mutable list of case suggestions (e.g., "accusative case"), or null if not found.
     */
    override fun getCaseAnnotationForPreposition(
        caseAnnotation: HashMap<String, MutableList<String>>,
        lastWord: String?,
    ) = lastWord?.let { caseAnnotation[it.lowercase()] }

    // MARK: Suggestion UI Logic

    override fun onDeclensionNodeClicked(node: DeclensionNode) {
        val children = node.declensionForms?.values?.toList()
        if (!children.isNullOrEmpty()) {
            currentDeclensionSubNodes?.let { declensionStack.add(it) }
            declensionTitleStack.add(currentDeclensionSubNodeTitle)
            currentDeclensionSubNodes = children
            currentDeclensionSubNodeTitle = node.title
            refreshUI()
        }
    }

    override val declensions: Map<String, List<DeclensionNode>>?
        get() = dataHandler.declensions

    override fun onGridPageChanged() {
        refreshUI()
    }

    override fun onPrepositionClicked(suggestionText: String) {
        val localizedKeyword = AnnotationTextUtils.getLocalizedKeyword(language, suggestionText)
        if (localizedKeyword.isEmpty()) return

        val filtered =
            dataHandler.declensions?.filterKeys { title ->
                title.startsWith(localizedKeyword, ignoreCase = true)
            }
        if (filtered.isNullOrEmpty()) {
            Log.d(TAG, "No declension data found for keyword: $localizedKeyword with language: $language and suggestionText: $suggestionText")
            return
        }

        declensionOutput = filtered
        stateManager.moveToState(ScribeState.SELECT_DECLENSION)
        refreshUI()
    }

    /**
     * Displays word prediction suggestions on the command buttons.
     *
     * @param wordSuggestions The list of predicted words to display.
     */
    override fun updateAutoSuggestText(
        nounTypeSuggestion: List<String>?,
        isPlural: Boolean,
        caseAnnotationSuggestion: MutableList<String>?,
        wordSuggestions: List<String>?,
    ) {
        if (this::autocompletionHandler.isInitialized) {
            autocompletionHandler.markAutocompleteInactive()
        }
        suggestionUIHandler.updateAutoSuggestText(nounTypeSuggestion, isPlural, caseAnnotationSuggestion, wordSuggestions)
    }

    override fun updateTypedWordSuggestion(word: String?) = suggestionUIHandler.updateTypedWordSuggestion(word)

    override fun updateAutocompleteCompletions(
        completions: List<String>,
        highlightedSuggestion: String?,
    ) = suggestionUIHandler.updateAutocompleteCompletions(completions, highlightedSuggestion)

    override fun tryInsertHighlightedAutocompleteSuggestion(): Boolean = suggestionUIHandler.tryInsertHighlightedAutocompleteSuggestion()

    /**
     * Clears autocomplete suggestions by resetting the suggestion strip
     * to the default command buttons via the UI Manager.
     * Delegated to [SuggestionUIHandler].
     */
    override fun clearAutocomplete() = suggestionUIHandler.clearAutocomplete()

    /**
     * Returns whether the current conjugation state requires a subsequent selection view.
     * Delegated to [ConjugationHandler].
     */
    override fun returnIsSubsequentRequired(): Boolean = conjugationHandler.subsequentAreaRequired

    /**
     * Handles a key press on one of the special conjugation keys.
     * Delegated to [ConjugationHandler].
     */
    override fun handleConjugateKeys(
        code: Int,
        isSubsequentRequired: Boolean,
    ): String? = conjugationHandler.handleConjugateKeys(code, isSubsequentRequired)

    /**
     * Sets up a secondary "sub-view" for conjugation when a single key has multiple options.
     * Delegated to [ConjugationHandler].
     */
    override fun setupConjugateSubView(
        data: List<List<String>>,
        word: String?,
    ) = conjugationHandler.setupConjugateSubView(data, word)

    /**
     * Returns the subsequent dataset for conjugation sub-views.
     * Delegated to [ConjugationHandler].
     */
    internal fun getKeyboardLayoutForState(
        state: ScribeState,
        isSubsequentArea: Boolean = false,
        dataSize: Int = 0,
    ): Int = layoutHandler.getKeyboardLayoutForState(state, isSubsequentArea, dataSize)

    override fun returnSubsequentData(): List<List<String>> = conjugationHandler.subsequentData

    /**
     * Updates the visibility of the suggestion buttons based on device type (phone/tablet)
     * and whether auto-suggestions are currently active.
     *
     * @param enabled true if suggestions are available.
     */
    override fun updateButtonVisibility(enabled: Boolean) = uiManager.updateButtonVisibility(currentState, enabled, autoSuggestEmojis)

    override fun updateEmojiSuggestion(
        enabled: Boolean,
        emojis: MutableList<String>?,
    ) = uiManager.updateEmojiSuggestion(currentState, enabled, emojis)

    override fun disableAutoSuggest() {
        if (this::autocompletionHandler.isInitialized) {
            autocompletionHandler.markAutocompleteInactive()
        }
        uiManager.disableAutoSuggest(language)
    }

    // MARK: Floating Keyboard Integration

    override fun getKeyboardWidth(): Int = layoutHandler.getKeyboardWidth()

    override fun onKeyboardInitialized(keyboard: KeyboardBase) {
        this.keyboard = keyboard
        assertKeyboardInstanceInvariant()
    }

    private fun assertKeyboardInstanceInvariant() {
        if (BuildConfig.DEBUG && keyboardView?.mKeyboard != null) {
            check(keyboard === keyboardView?.mKeyboard) {
                "Invariant violated: ime.keyboard ($keyboard) !== keyboardView.mKeyboard (${keyboardView?.mKeyboard})"
            }
        }
    }

    override fun recreateKeyboard() = layoutHandler.recreateKeyboard()

    override val isFloatingMode: Boolean
        get() = floatingKeyboardHandler.isFloatingMode

    fun initFloatingMode() {
        floatingKeyboardHandler.initFloatingMode()
    }

    override fun toggleFloatingMode() {
        floatingKeyboardHandler.toggleFloatingMode()
    }

    fun disableFloatingMode() {
        floatingKeyboardHandler.disableFloatingMode()
    }

    fun applyFloatingModeState() {
        floatingKeyboardHandler.applyFloatingModeState()
    }

    fun setupFloatingDragListener() {
        floatingKeyboardHandler.setupFloatingDragListener()
    }

    fun disableParentClipping(view: View) {
        floatingKeyboardHandler.disableParentClipping(view)
    }

    override fun onClipboardSuggestionClicked() {
        clipboardHandler.onClipboardSuggestionClicked()
    }

    override fun onClipboardImageSuggestionDismissed() {
        clipboardHandler.onClipboardImageSuggestionDismissed()
    }

    override fun hideClipboardSuggestionChip() {
        clipboardHandler.hideClipboardSuggestionChip()
    }

    override fun openClipboardPanel() {
        moveToIdleState()
        clipboardHandler.openClipboardPanel()
    }

    fun closeClipboardPanel() {
        clipboardHandler.closeClipboardPanel()
    }
}
