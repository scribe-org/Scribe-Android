// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.views

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Paint.Align
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.widget.PopupWindow
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.VisibleForTesting
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import be.scri.R
import be.scri.databinding.KeyboardViewKeyboardBinding
import be.scri.extensions.adjustAlpha
import be.scri.extensions.applyColorFilter
import be.scri.extensions.beGoneIf
import be.scri.extensions.config
import be.scri.extensions.darkenColor
import be.scri.extensions.getContrastColor
import be.scri.extensions.getProperBackgroundColor
import be.scri.extensions.getProperKeyColor
import be.scri.extensions.getProperPrimaryColor
import be.scri.extensions.getProperTextColor
import be.scri.extensions.getStrokeColor
import be.scri.extensions.performHapticFeedback
import be.scri.extensions.performSoundFeedback
import be.scri.helpers.KeyboardBase
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_CAPS_LOCK
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_DELETE
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_ENTER
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_LEFT_ARROW
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_MODE_CHANGE
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_RIGHT_ARROW
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_SHIFT
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_SPACE
import be.scri.helpers.KeyboardBase.Companion.KEYCODE_TAB
import be.scri.helpers.KeyboardBase.Companion.SHIFT_LOCKED
import be.scri.helpers.KeyboardBase.MyCustomActions
import be.scri.helpers.MAX_KEYS_PER_MINI_ROW
import be.scri.helpers.SHIFT_OFF
import be.scri.helpers.SHIFT_ON_ONE_CHAR
import be.scri.helpers.SHIFT_ON_PERMANENT
import be.scri.models.ScribeState
import be.scri.ui.theme.scribeColorInt
import java.util.Arrays
import java.util.Locale
import kotlin.ranges.coerceIn

/**
 * The base keyboard view for Scribe language keyboards application.
 */
@SuppressLint("UseCompatLoadingForDrawables")
@Suppress("LargeClass", "LongMethod", "TooManyFunctions", "NestedBlockDepth", "CyclomaticComplexMethod")
class KeyboardView
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet?,
        defStyleRes: Int = 0,
    ) : View(context, attrs, defStyleRes) {
        /**
         * Listener interface for keyboard actions such as key press, text input, or movement.
         */
        interface OnKeyboardActionListener {
            /**
             * Called when the user presses a key. This is sent before the [.onKey] is called.
             * For keys that repeat, this is only called once.
             *
             * @param primaryCode The unicode of the key being pressed.
             * If the touch is not on a valid key, the value will be zero.
             */
            fun onPress(primaryCode: Int)

            /**
             * Send a key press to the listener.
             *
             * @param code The key that was pressed
             */
            fun onKey(code: Int)

            /**
             * Called when the finger has been lifted after pressing a key
             */
            fun onActionUp()

            /**
             * Called when the user long presses Space and moves to the left
             */
            fun moveCursorLeft()

            /**
             * Called when the user long presses Space and moves to the right
             */
            fun moveCursorRight()

            /**
             * Sends a sequence of characters to the listener.
             *
             * @param text The string to be displayed.
             */
            fun onText(text: String)

            /**
             * Checks if there is text before the current cursor position.
             *
             * @return true if there is text before the cursor and false otherwise.
             */
            fun hasTextBeforeCursor(): Boolean

            /**
             * Enters a period after a space character, used in double-tap space bar scenarios.
             */
            fun commitPeriodAfterSpace()

            /**
             * Sets the delete repeating state. Default no-op for implementations
             * that don't need delete repeat tracking.
             */
            fun setDeleteRepeating(isRepeating: Boolean) {}

            /**
             * Returns the repeat interval in milliseconds for the given key code.
             * Defaults to [DEFAULT_REPEAT_INTERVAL] (50ms).
             */
            fun getRepeatInterval(keyCode: Int): Long = DEFAULT_REPEAT_INTERVAL
        }

        var mKeyboard: KeyboardBase? = null
        private var mCurrentKeyIndex: Int = NOT_A_KEY

        private var mLabelTextSize = 0
        private var mKeyTextSize = 0

        private var mTextColor = 0
        private var mBackgroundColor = 0
        private var mPrimaryColor = 0
        private var mKeyColor = 0

        private var mPreviewText: TextView? = null
        private val mPreviewPopup: PopupWindow
        private var mPreviewTextSizeLarge = 0
        private var mPreviewHeight = 0

        private val mCoordinates = IntArray(2)
        private val mPopupKeyboard: PopupWindow
        private var mMiniKeyboardContainer: View? = null
        private var mMiniKeyboard: KeyboardView? = null
        private var mMiniKeyboardOnScreen = false
        private var mPopupParent: View
        private var mMiniKeyboardOffsetX = 0
        private var mMiniKeyboardOffsetY = 0
        private val mMiniKeyboardCache: MutableMap<KeyboardBase.Key, View?>
        private var mKeys = ArrayList<KeyboardBase.Key>()
        private var mMiniKeyboardSelectedKeyIndex = -1

        private var mPopupTouchStartRawX = 0f

        private var mPopupSlid = false

        private val mTouchSlop = ViewConfiguration.get(context).scaledTouchSlop

        var mOnKeyboardActionListener: OnKeyboardActionListener? = null
        private var mVerticalCorrection = 0
        private var mProximityThreshold = 0
        private var mPopupPreviewX = 0
        private var mPopupPreviewY = 0
        private var mLastX = 0
        private var mLastY = 0

        private var hoverHandler: Handler? = Handler(Looper.getMainLooper())
        private var hoverRunnable: Runnable? = null
        private val hoverDelay = 400L

        private val mPaint: Paint
        private var mDownTime = 0L
        private var mLastMoveTime = 0L
        private var mLastKey = 0
        private var mLastCodeX = 0
        private var mLastCodeY = 0
        private var mCurrentKey: Int = NOT_A_KEY
        private var mLastKeyTime = 0L
        private var mCurrentKeyTime = 0L
        private val mKeyIndices = IntArray(NUMBER_OF_KEYS)
        private var mPopupX = 0
        private var mPopupY = 0
        private var mRepeatKeyIndex = NOT_A_KEY
        private var mPopupLayout = 0
        private var mAbortKey = false
        private var mIsLongPressingSpace = false
        private var mLastSpaceMoveX = 0
        private var mPopupMaxMoveDistance = 0f
        private var mTopSmallNumberSize = 0f
        private var mTopSmallNumberMarginWidth = 0f
        private var mTopSmallNumberMarginHeight = 0f
        private var mKeyboardBottomPadding = 0
        private val mSpaceMoveThreshold: Int
        private var ignoreTouches = false

        var mKeyLabel: String = "He"

        var mKeyLabelFPS: String = "FPS"
        var mKeyLabelFPP: String = "FPP"
        var mKeyLabelSPS: String = "SPS"
        var mKeyLabelSPP: String = "SPP"
        var mKeyLabelTPS: String = "TPS"
        var mKeyLabelTPP: String = "TPP"

        var mKeyLabelTL: String = "TL"
        var mKeyLabelTR: String = "TR"
        var mKeyLabelBL: String = "BL"
        var mKeyLabelBR: String = "BR"

        var mKeyLabel1X3TOP: String = "TOP"
        var mKeyLabel1X3BOTTOM: String = "BOTTOM"
        var mKeyLabel1X3LEFT: String = "LEFT"

        var topSmallLabelFPS: String = ""
        var topSmallLabelFPP: String = ""
        var topSmallLabelSPS: String = ""
        var topSmallLabelSPP: String = ""
        var topSmallLabelTPS: String = ""
        var topSmallLabelTPP: String = ""

        var topSmallLabelTL: String = ""
        var topSmallLabelTR: String = ""
        var topSmallLabelBL: String = ""
        var topSmallLabelBR: String = ""

        var mKeyLabel2X1TOP: String = "LEFT"
        var mKeyLabel2X1BOTTOM: String = "RIGHT"

        var mCurrencySymbol: String = "$"

        private var mEnterKeyColor: Int = 0

        /** Current Enter key background, for tests. */
        @get:VisibleForTesting
        internal val enterKeyColor: Int get() = mEnterKeyColor

        private var mKeyBackground: Drawable? = null

        private var mToolbarHolder: View? = null

        // For multi-tap.
        private var mLastTapTime = 0L

        /** Whether the keyboard bitmap needs to be redrawn before it's blitted.  */
        private var mDrawPending = false

        /** The dirty region in the keyboard bitmap  */
        private val mDirtyRect = Rect()

        /** The keyboard bitmap for faster updates  */
        private var mBuffer: Bitmap? = null

        /** Notes if the keyboard just changed, so that we could possibly reallocate the mBuffer.  */
        private var mKeyboardChanged = false

        /** The canvas for the above mutable keyboard bitmap  */
        private var mCanvas: Canvas? = null

        /** The accessibility manager for accessibility support  */
        private val mAccessibilityManager: AccessibilityManager

        private var mHandler: Handler? = null

        private var lastSpaceBarTapTime = 0L

        private var mKeyboardBackgroundColor = 0

        /**
         * Shared `scribe_*` colors for the keys in one mode. [special] paints Enter, delete, shift and the mode key.
         */
        internal data class KeyColors(
            @ColorInt val key: Int,
            @ColorInt val label: Int,
            @ColorInt val special: Int,
        )

        private var cachedKeyColors: Pair<Boolean, KeyColors>? = null

        /**
         * Key colors for the Scribe dark mode setting, read once per mode instead of on every draw.
         */
        @VisibleForTesting
        internal fun keyColorsFor(dark: Boolean): KeyColors =
            cachedKeyColors?.takeIf { it.first == dark }?.second
                ?: KeyColors(
                    key = context.scribeColorInt(R.color.scribe_key, dark = dark),
                    label = context.scribeColorInt(R.color.scribe_text, dark = dark),
                    special = context.scribeColorInt(R.color.scribe_key_special, dark = dark),
                ).also { cachedKeyColors = dark to it }

        /**
         * Contains constants and configuration values used across KeyboardView.
         */
        companion object {
            private val LONGPRESS_TIMEOUT = ViewConfiguration.getLongPressTimeout()
            private val LONG_PRESSABLE_STATE_SET = intArrayOf(R.attr.state_long_pressable)
            private const val NOT_A_KEY = -1
            private const val MSG_REMOVE_PREVIEW = 1
            private const val MSG_REPEAT = 2
            private const val MSG_LONGPRESS = 3
            private const val DELAY_AFTER_PREVIEW = 100
            private const val DEBOUNCE_TIME = 70
            const val DEFAULT_REPEAT_INTERVAL = 50L // ~20 keys per second
            const val REPEAT_START_DELAY = 400
            const val WORD_DELETION_REPEAT_INTERVAL = 500L // 1 word every half second
            private const val DOUBLE_TAP_DELAY = 300L
            private const val NUMBER_OF_KEYS = 12
            private const val FULL_ALPHA = 255
            private const val DEFAULT_KEY_TEXT_SIZE = 18
            private const val MARGIN_ADJUSTMENT = 10
            private const val PROXIMITY_SCALING_FACTOR = 1.4f
            private const val KEY_MARGIN = 8
            private const val V_KEY_MARGIN = 16
            private const val SHADOW_OFFSET = 3
            private const val ALPHA_ADJUSTMENT_FACTOR = 0.8f
            private const val SHADOW_ALPHA = 100
            private const val KEY_PADDING = 5
            private const val RECT_RADIUS = 20f
            private const val SHADOW_OFFSET_Y = 9f
            private const val POPUP_OFFSET_MULTIPLIER = 2.5
            private const val EXTRA_DELAY = 200L
            private const val DISPLAY_LEFT = 2002
            private const val DISPLAY_RIGHT = 2001
            private const val EXTRA_PADDING = 5000
            private const val KEY_HEIGHT = 100
            private var leftShiftForLabel = 0
            private const val LEFT_RIGHT_CONJUGATE_KEY_EXTRA_HEIGHT = 340
        }

        var setPreview: Boolean = true
        var setVibrate: Boolean = true

        var setSound: Boolean = false
        var setHoldForAltCharacters: Boolean = false

        /**
         * Sets the color of the Enter key based on a specific color or theme mode.
         *
         * @param color The optional color to apply.
         * @param isDarkMode Whether the dark mode is enabled (optional).
         */
        fun setEnterKeyColor(
            color: Int? = null,
            isDarkMode: Boolean? = null,
        ) {
            if (color != null) {
                mEnterKeyColor = color
                invalidateAllKeys()
            } else {
                when (isDarkMode) {
                    true -> {
                        mEnterKeyColor = keyColorsFor(dark = true).special
                        invalidateAllKeys()
                    }

                    else -> {
                        mEnterKeyColor = keyColorsFor(dark = false).special
                        invalidateAllKeys()
                    }
                }
            }
        }

        /**
         * Sets the icon of the Enter key based on current state.
         *
         * @param state The current keyboard state.
         * @param earlierValue Previously assigned Enter key value (optional).
         *
         * @return The updated Enter key value.
         */
        fun setEnterKeyIcon(
            state: ScribeState,
            earlierValue: Int? = null,
        ): Int? {
            if ((state == ScribeState.IDLE || state == ScribeState.SELECT_COMMAND) && earlierValue == null) {
                return mKeyboard?.mEnterKeyType
            } else if (earlierValue != null && (state == ScribeState.IDLE || state == ScribeState.SELECT_COMMAND)) {
                mKeyboard?.mEnterKeyType = earlierValue
            } else {
                mKeyboard?.mEnterKeyType = MyCustomActions.IME_ACTION_COMMAND
                mEnterKeyColor = resources.getColor(R.color.theme_scribe_blue, context.theme)
            }
            return earlierValue
        }

        /**
         * Sets the label and small text label for a specific key based on its code.
         *
         * @param label The main label to be displayed on the key.
         * @param smallTextLabel The smaller text label to be displayed (often above or below the main label).
         * @param code The unique integer code identifying the key (e.g., `KeyboardBase.CODE_FPS`).
         *             This code determines which internal label variables are updated.
         */
        fun setKeyLabel(
            label: String,
            smallTextLabel: String,
            code: Int,
        ) {
            when (code) {
                KeyboardBase.CODE_FPS -> {
                    mKeyLabelFPS = label
                    topSmallLabelFPS = smallTextLabel
                }

                KeyboardBase.CODE_FPP -> {
                    mKeyLabelFPP = label
                    topSmallLabelFPP = smallTextLabel
                }

                KeyboardBase.CODE_SPS -> {
                    mKeyLabelSPS = label
                    topSmallLabelSPS = smallTextLabel
                }

                KeyboardBase.CODE_SPP -> {
                    mKeyLabelSPP = label
                    topSmallLabelSPP = smallTextLabel
                }

                KeyboardBase.CODE_TPS -> {
                    mKeyLabelTPS = label
                    topSmallLabelTPS = smallTextLabel
                }

                KeyboardBase.CODE_TPP -> {
                    mKeyLabelTPP = label
                    topSmallLabelTPP = smallTextLabel
                }

                KeyboardBase.CODE_TR -> {
                    mKeyLabelTR = label
                    topSmallLabelTR = smallTextLabel
                }

                KeyboardBase.CODE_TL -> {
                    mKeyLabelTL = label
                    topSmallLabelTL = smallTextLabel
                }

                KeyboardBase.CODE_BR -> {
                    mKeyLabelBR = label
                    topSmallLabelBR = smallTextLabel
                }

                KeyboardBase.CODE_1X3_CENTER -> {
                    mKeyLabel1X3TOP = label
                }

                KeyboardBase.CODE_1X3_LEFT -> {
                    mKeyLabel1X3LEFT = label
                }

                KeyboardBase.CODE_1X3_RIGHT -> {
                    mKeyLabel1X3BOTTOM = label
                }

                KeyboardBase.CODE_BL -> {
                    mKeyLabelBL = label
                    topSmallLabelBL = smallTextLabel
                }

                KeyboardBase.CODE_2X1_BOTTOM -> {
                    mKeyLabel2X1BOTTOM = label
                }

                KeyboardBase.CODE_2X1_TOP -> {
                    mKeyLabel2X1TOP = label
                }

                KeyboardBase.CODE_CURRENCY -> {
                    mCurrencySymbol = label
                }
            }
        }

        /**
         * Returns the label for a key with the given code.
         *
         * @param code The code of the key.
         *
         * @return The label for the key, or null if the key code is not recognized.
         */
        fun getKeyLabel(code: Int): String? =
            when (code) {
                KeyboardBase.CODE_FPS -> mKeyLabelFPS
                KeyboardBase.CODE_FPP -> mKeyLabelFPP
                KeyboardBase.CODE_SPS -> mKeyLabelSPS
                KeyboardBase.CODE_SPP -> mKeyLabelSPP
                KeyboardBase.CODE_TPS -> mKeyLabelTPS
                KeyboardBase.CODE_TPP -> mKeyLabelTPP
                KeyboardBase.CODE_TR -> mKeyLabelTR
                KeyboardBase.CODE_TL -> mKeyLabelTL
                KeyboardBase.CODE_BR -> mKeyLabelBR
                KeyboardBase.CODE_BL -> mKeyLabelBL
                KeyboardBase.CODE_2X1_BOTTOM -> mKeyLabel2X1BOTTOM
                KeyboardBase.CODE_2X1_TOP -> mKeyLabel2X1TOP
                KeyboardBase.CODE_1X3_CENTER -> mKeyLabel1X3TOP
                KeyboardBase.CODE_1X3_LEFT -> mKeyLabel1X3LEFT
                KeyboardBase.CODE_1X3_RIGHT -> mKeyLabel1X3BOTTOM
                KeyboardBase.CODE_CURRENCY -> mCurrencySymbol
                else -> null
            }

        private var keyboardBindingInternal: KeyboardViewKeyboardBinding? = null
        val keyboardBinding: KeyboardViewKeyboardBinding
            get() {
                val existing = keyboardBindingInternal
                if (existing != null) {
                    return existing
                }

                val binding = KeyboardViewKeyboardBinding.inflate(LayoutInflater.from(context))
                keyboardBindingInternal = binding
                return binding
            }

        init {
            val attributes = context.obtainStyledAttributes(attrs, R.styleable.KeyboardView, 0, defStyleRes)
            val inflater = context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
            val keyTextSize = 0
            val indexCnt = attributes.indexCount

            try {
                for (i in 0 until indexCnt) {
                    when (val attr = attributes.getIndex(i)) {
                        R.styleable.KeyboardView_keyTextSize -> {
                            mKeyTextSize = attributes.getDimensionPixelSize(attr, DEFAULT_KEY_TEXT_SIZE)
                        }
                    }
                }
            } finally {
                attributes.recycle()
            }

            mPopupLayout = R.layout.keyboard_popup_keyboard
            mKeyBackground = resources.getDrawable(R.drawable.keyboard_key_selector, context.theme)
            mVerticalCorrection = resources.getDimension(R.dimen.vertical_correction).toInt()
            mLabelTextSize = resources.getDimension(R.dimen.label_text_size).toInt()
            mPreviewHeight = resources.getDimension(R.dimen.key_height).toInt()
            mSpaceMoveThreshold = resources.getDimension(R.dimen.medium_margin).toInt()
            mTextColor = context.getProperTextColor()
            mBackgroundColor = context.getProperBackgroundColor()
            mPrimaryColor = context.getProperPrimaryColor()
            mKeyColor = context.getProperKeyColor()

            mPreviewPopup = PopupWindow(context)
            mPreviewText = inflater.inflate(resources.getLayout(R.layout.keyboard_key_preview), null) as TextView
            mPreviewTextSizeLarge = context.resources.getDimension(R.dimen.preview_text_size).toInt()
            mPreviewPopup.contentView = mPreviewText
            mPreviewPopup.setBackgroundDrawable(null)

            mPreviewPopup.isTouchable = false
            mPopupKeyboard = PopupWindow(context)
            mPopupKeyboard.setBackgroundDrawable(null)
            mPopupParent = this
            mPaint = Paint()
            mPaint.isAntiAlias = true
            mPaint.textSize = keyTextSize.toFloat()
            mPaint.textAlign = Align.CENTER
            mPaint.alpha = FULL_ALPHA
            mMiniKeyboardCache = HashMap()
            mAccessibilityManager = (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager)
            mPopupMaxMoveDistance = resources.getDimension(R.dimen.popup_max_move_distance)
            mTopSmallNumberSize = resources.getDimension(R.dimen.small_text_size)
            mTopSmallNumberMarginWidth = resources.getDimension(R.dimen.top_small_number_margin_width)
            mTopSmallNumberMarginHeight = resources.getDimension(R.dimen.top_small_number_margin_height)
            mKeyboardBottomPadding = resources.getDimensionPixelSize(R.dimen.keyboard_bottom_padding)
        }

        @SuppressLint("HandlerLeak")
        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (mHandler == null) {
                mHandler =
                    object : Handler() {
                        override fun handleMessage(msg: Message) {
                            when (msg.what) {
                                MSG_REMOVE_PREVIEW -> {
                                    val previewText = mPreviewText
                                    previewText?.visibility = INVISIBLE
                                }

                                MSG_REPEAT -> {
                                    if (repeatKey(false)) {
                                        val repeat = Message.obtain(this, MSG_REPEAT)
                                        val repeatInterval =
                                            if (mRepeatKeyIndex != NOT_A_KEY && mRepeatKeyIndex < mKeys.size) {
                                                mOnKeyboardActionListener?.getRepeatInterval(mKeys[mRepeatKeyIndex].code)
                                                    ?: DEFAULT_REPEAT_INTERVAL
                                            } else {
                                                DEFAULT_REPEAT_INTERVAL
                                            }
                                        sendMessageDelayed(repeat, repeatInterval)
                                    }
                                }

                                MSG_LONGPRESS -> {
                                    openPopupIfRequired(msg.obj as MotionEvent)
                                }
                            }
                        }
                    }
            }
        }

        override fun onVisibilityChanged(
            changedView: View,
            visibility: Int,
        ) {
            super.onVisibilityChanged(changedView, visibility)

            if (visibility == VISIBLE) {
                mTextColor = context.getProperTextColor()
                mBackgroundColor = context.resources.getColor(R.color.annotateBlue)
                mPrimaryColor = context.getProperPrimaryColor()
                val strokeColor = context.getStrokeColor()

                val toolbarColor =
                    if (context.config.isUsingSystemTheme) {
                        resources.getColor(R.color.you_keyboard_toolbar_color, context.theme)
                    } else {
                        resources.getColor(R.color.you_keyboard_toolbar_color, context.theme)
                    }

                val darkerColor =
                    if (context.config.isUsingSystemTheme) {
                        resources.getColor(R.color.you_keyboard_background_color, context.theme)
                    } else {
                        mBackgroundColor
                    }

                val isUserDarkMode =
                    be.scri.helpers.PreferencesHelper
                        .getIsDarkModeOrNot(context)

                val miniKeyboardBackgroundColor =
                    resources.getColor(
                        if (isUserDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
                        context.theme,
                    )

                if (changedView.id == R.id.mini_keyboard_view) {
                    val previewBackground = background as LayerDrawable

                    previewBackground
                        .findDrawableByLayerId(R.id.button_background_shape)
                        .applyColorFilter(miniKeyboardBackgroundColor)

                    previewBackground
                        .findDrawableByLayerId(R.id.button_background_stroke)
                        .applyColorFilter(miniKeyboardBackgroundColor)

                    background = previewBackground
                } else {
                    background.applyColorFilter(darkerColor)
                }

                val wasDarkened = mBackgroundColor != mBackgroundColor.darkenColor()
                mToolbarHolder?.apply {
                    keyboardBinding.apply {
                        topKeyboardDivider.beGoneIf(wasDarkened)
                        topKeyboardDivider.background = ColorDrawable(strokeColor)

                        background = ColorDrawable(toolbarColor)
                    }
                }
            } else {
                closing()
            }
        }

        /**
         * Attaches a keyboard to this view.
         * The keyboard can be switched at any time and the view will re-layout itself to accommodate the keyboard.
         *
         * @param keyboard the keyboard to display in this view.
         */
        fun setKeyboard(keyboard: KeyboardBase) {
            if (mKeyboard != null) {
                showPreview(NOT_A_KEY)
            }

            removeMessages()
            mKeyboard = keyboard
            mKeys =
                keyboard
                    .mKeys
                    .orEmpty()
                    .filterNotNull()
                    .toCollection(ArrayList())
            requestLayout()
            mKeyboardChanged = true
            invalidateAllKeys()
            computeProximityThreshold(keyboard)
            mMiniKeyboardCache.clear()
            // Not really necessary to do every time, but will free up views.
            // Switching to a different keyboard should abort any pending keys so that the key up
            // doesn't get delivered to the old or new keyboard.
            mAbortKey = true // until the next ACTION_DOWN
        }

        /** Sets the top row above the keyboard containing Scribe command buttons **/
        fun setKeyboardHolder() {
            mToolbarHolder = keyboardBinding.commandField

            mToolbarHolder?.let { toolbarHolder ->
                keyboardBinding.let { binding ->
                }
            }
        }

        /**
         * Triggers haptic feedback if vibration is enabled in settings.
         */
        fun vibrateIfNeeded() {
            if (setVibrate) {
                performHapticFeedback()
            }
        }

        fun soundIfNeeded() {
            if (setSound) {
                performSoundFeedback()
            }
        }

        /**
         * Sets the state of the shift key of the keyboard, if any.
         *
         * @param shifted Whether or not to enable the state of the shift key
         *
         * @return true if the shift key state changed, false if there was no change.
         */
        fun setShifted(shiftState: Int) {
            if (mKeyboard?.setShifted(shiftState) == true) {
                invalidateAllKeys()
            }
        }

        /**
         * Returns the state of the shift key of the keyboard, if any.
         * @return true if the shift is in a pressed state, false otherwise.
         */
        private fun isShifted(): Boolean = mKeyboard?.mShiftState ?: SHIFT_OFF > SHIFT_OFF

        private fun setPopupOffset(
            x: Int,
            y: Int,
        ) {
            mMiniKeyboardOffsetX = x
            mMiniKeyboardOffsetY = y
            if (mPreviewPopup.isShowing) {
                mPreviewPopup.dismiss()
            }
        }

        private fun adjustCase(label: CharSequence?): CharSequence? {
            if (label == null) return null
            return when {
                label.toString() in listOf("tab", "caps lock") -> label

                mKeyboard?.mShiftState == SHIFT_ON_ONE_CHAR ||
                    mKeyboard?.mShiftState == SHIFT_ON_PERMANENT
                -> label.toString().uppercase(Locale.getDefault())

                else -> label
            }
        }

        public override fun onMeasure(
            widthMeasureSpec: Int,
            heightMeasureSpec: Int,
        ) {
            if (mKeyboard == null) {
                setMeasuredDimension(0, 0)
            } else {
                var width = mKeyboard?.mMinWidth ?: 0
                if (MeasureSpec.getSize(widthMeasureSpec) < width + MARGIN_ADJUSTMENT) {
                    width = MeasureSpec.getSize(widthMeasureSpec)
                }

                val height = mKeyboard?.mHeight ?: 0
                setMeasuredDimension(width, height + mKeyboardBottomPadding)
            }
        }

        override fun onSizeChanged(
            w: Int,
            h: Int,
            oldw: Int,
            oldh: Int,
        ) {
            super.onSizeChanged(w, h, oldw, oldh)
            mKeyboardChanged = true
            invalidateAllKeys()
        }

        /**
         * Compute the average distance between adjacent keys (horizontally and vertically)
         * and square it to get the proximity threshold.
         * We use a square here and in computing the touch distance from a key's center to avoid taking a square root.
         *
         * @param keyboard The base class for the keyboard UI.
         */
        private fun computeProximityThreshold(keyboard: KeyboardBase?) {
            if (keyboard == null) {
                return
            }

            val keys = mKeys
            val length = keys.size
            var dimensionSum = 0
            for (i in 0 until length) {
                val key = keys[i]
                dimensionSum += Math.min(key.width, key.height) + key.gap
            }

            if (dimensionSum < 0 || length == 0) {
                return
            }

            mProximityThreshold = (dimensionSum * PROXIMITY_SCALING_FACTOR / length).toInt()
            mProximityThreshold *= mProximityThreshold // square it
        }

        public override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (mDrawPending || mBuffer == null || mKeyboardChanged) {
                onBufferDraw()
            }
            mBuffer?.let {
                canvas.drawBitmap(it, 0f, 0f, null)
            }
        }

        @SuppressLint("UseCompatLoadingForDrawables")
        private fun onBufferDraw() {
            val keyMargin = KEY_MARGIN
            val vKeyMargin = if (id == R.id.mini_keyboard_view) KEY_MARGIN else V_KEY_MARGIN
            val shadowOffset = SHADOW_OFFSET
            if (mBuffer == null || mKeyboardChanged) {
                if (mBuffer?.let { buffer -> buffer.width != width || buffer.height != height } != false) {
                    // Make sure our bitmap is at least 1x1.
                    val width = 1.coerceAtLeast(width)
                    val height = 1.coerceAtLeast(height)
                    mBuffer = createBitmap(width, height).also { mCanvas = Canvas(it) }
                }
                invalidateAllKeys()
                mKeyboardChanged = false
            }

            if (mKeyboard == null) {
                return
            }

            val canvas = mCanvas ?: return

            canvas.withSave {
                clipRect(mDirtyRect)
                val paint = mPaint
                val keys = mKeys
                val isUserDarkMode =
                    be.scri.helpers.PreferencesHelper
                        .getIsDarkModeOrNot(context)
                val keyColors = keyColorsFor(isUserDarkMode)
                val keyBackgroundColor = keyColors.key
                mBackgroundColor = keyColors.key
                mTextColor = keyColors.label
                val pressedColorResId =
                    if (isUserDarkMode) {
                        R.color.dark_key_press_color
                    } else {
                        R.color.light_key_press_color
                    }
                val pressedColor = resources.getColor(pressedColorResId, context.theme)
                val specialKeyColorValue = keyColors.special
                val focusedColorResId =
                    if (isUserDarkMode) {
                        R.color.theme_scribe_blue
                    } else {
                        R.color.light_scribe_color
                    }
                val focusedColor = resources.getColor(focusedColorResId, context.theme)

                paint.color = mTextColor
                val keyBackgroundPaint =
                    Paint().apply {
                        color = keyBackgroundColor
                        style = Paint.Style.FILL
                    }
                val smallLetterPaint =
                    Paint().apply {
                        set(paint)
                        color = mTextColor.adjustAlpha(ALPHA_ADJUSTMENT_FACTOR)
                        textSize = mTopSmallNumberSize
                        typeface = Typeface.DEFAULT
                    }
                val shadowPaint =
                    Paint().apply {
                        color = Color.BLACK
                        alpha = SHADOW_ALPHA
                        style = Paint.Style.FILL
                    }
                mKeyboardBackgroundColor =
                    resources.getColor(
                        if (isUserDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
                        context.theme,
                    )
                drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                if (id != R.id.mini_keyboard_view) {
                    drawColor(mKeyboardBackgroundColor)
                }

                val keyCount = keys.size
                for (i in 0 until keyCount) {
                    val key = keys[i]
                    leftShiftForLabel = 0

                    // If a key has no width, it's effectively invisible. Don't draw it or its shadow.
                    if (key.width == 0) {
                        continue
                    }

                    val code = key.code

                    val padding = KEY_PADDING
                    val rectRadius = RECT_RADIUS
                    val shadowOffsetY = SHADOW_OFFSET_Y

                    if ((code == DISPLAY_LEFT) || (code == DISPLAY_RIGHT)) {
                        val density = context.resources.displayMetrics.density
                        key.height = (KEY_HEIGHT * density).toInt() + LEFT_RIGHT_CONJUGATE_KEY_EXTRA_HEIGHT
                    }
                    if (code == EXTRA_PADDING) {
                        val density = context.resources.displayMetrics.density
                        key.height = 0
                        key.width = 0
                    }

                    val shadowRect =
                        RectF(
                            (key.x + keyMargin + padding).toFloat(),
                            (key.y + keyMargin + padding + shadowOffsetY).toFloat(),
                            (key.x + key.width - keyMargin - padding).toFloat(),
                            (key.y + key.height - vKeyMargin - padding + shadowOffsetY).toFloat(),
                        )

                    val keyRect =
                        RectF(
                            (key.x + keyMargin - shadowOffset + padding).toFloat(),
                            (key.y + keyMargin - shadowOffset + padding).toFloat(),
                            (key.x + key.width - keyMargin + shadowOffset - padding).toFloat(),
                            (key.y + key.height - vKeyMargin + shadowOffset - padding).toFloat(),
                        )
                    if (code != EXTRA_PADDING && (mPopupParent.id != R.id.mini_keyboard_view)) {
                        drawRoundRect(shadowRect, rectRadius, rectRadius, shadowPaint)
                    }

                    val backgroundColor =
                        when {
                            key.focused -> focusedColor
                            key.pressed -> pressedColor
                            code == KEYCODE_SHIFT && mKeyboard?.mShiftState == SHIFT_LOCKED -> pressedColor
                            code in listOf(KEYCODE_DELETE, KEYCODE_SHIFT, KEYCODE_MODE_CHANGE) -> specialKeyColorValue
                            code == KEYCODE_ENTER -> mEnterKeyColor
                            else -> keyBackgroundColor
                        }
                    keyBackgroundPaint.color = backgroundColor
                    if (code != EXTRA_PADDING) {
                        drawRoundRect(keyRect, rectRadius, rectRadius, keyBackgroundPaint)
                    }
                    var label = adjustCase(key.label)?.toString()
                    // Switch the character to uppercase if shift is pressed.
                    when (code) {
                        KeyboardBase.CODE_FPS -> {
                            label = mKeyLabelFPS
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelFPS
                        }

                        KeyboardBase.CODE_FPP -> {
                            label = mKeyLabelFPP
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelFPP
                        }

                        KeyboardBase.CODE_SPS -> {
                            label = mKeyLabelSPS
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelSPS
                        }

                        KeyboardBase.CODE_SPP -> {
                            label = mKeyLabelSPP
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelSPP
                        }

                        KeyboardBase.CODE_TPS -> {
                            label = mKeyLabelTPS
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelTPS
                        }

                        KeyboardBase.CODE_TPP -> {
                            label = mKeyLabelTPP
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelTPP
                        }

                        KeyboardBase.CODE_TL -> {
                            label = mKeyLabelTL
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelTL
                        }

                        KeyboardBase.CODE_TR -> {
                            label = mKeyLabelTR
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelTR
                        }

                        KeyboardBase.CODE_BL -> {
                            label = mKeyLabelBL
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelBL
                        }

                        KeyboardBase.CODE_BR -> {
                            label = mKeyLabelBR
                            leftShiftForLabel = 30
                            key.topSmallNumber = topSmallLabelBR
                        }

                        KeyboardBase.CODE_2X1_TOP -> {
                            label = mKeyLabel2X1TOP
                            leftShiftForLabel = 30
                        }

                        KeyboardBase.CODE_2X1_BOTTOM -> {
                            label = mKeyLabel2X1BOTTOM
                            leftShiftForLabel = 30
                        }

                        KeyboardBase.CODE_1X3_CENTER -> {
                            label = mKeyLabel1X3LEFT
                            leftShiftForLabel = 30
                        }

                        KeyboardBase.CODE_1X3_LEFT -> {
                            label = mKeyLabel1X3TOP
                            leftShiftForLabel = 30
                        }

                        KeyboardBase.CODE_1X3_RIGHT -> {
                            label = mKeyLabel1X3BOTTOM
                            leftShiftForLabel = 30
                        }

                        KeyboardBase.CODE_CURRENCY -> {
                            label = mCurrencySymbol
                            leftShiftForLabel = 30
                        }
                    }

                    translate(key.x.toFloat(), key.y.toFloat())
                    if (label?.isNotEmpty() == true) {
                        // For characters, use large font. For labels like "Done", use small font.
                        if (label.length > 1) {
                            paint.textSize = mLabelTextSize.toFloat()
                            paint.typeface = Typeface.DEFAULT_BOLD
                        } else {
                            paint.textSize = mKeyTextSize.toFloat()
                            paint.typeface = Typeface.DEFAULT
                        }

                        // Set key text color based on state.
                        paint.color =
                            when {
                                key.focused -> Color.WHITE
                                key.pressed -> mPrimaryColor.getContrastColor()
                                else -> mTextColor
                            }

                        drawText(
                            label,
                            (key.width / 2).toFloat(),
                            key.height / 2 + (paint.textSize - paint.descent()) / 2,
                            paint,
                        )

                        if (key.topSmallNumber.isNotEmpty()) {
                            drawText(
                                key.topSmallNumber,
                                key.width - mTopSmallNumberMarginWidth - leftShiftForLabel,
                                mTopSmallNumberMarginHeight,
                                smallLetterPaint,
                            )
                        }

                        // Turn off drop shadow.
                        paint.setShadowLayer(0f, 0f, 0f, 0)
                    } else if (key.icon != null && mKeyboard != null) {
                        if (code == KEYCODE_SHIFT) {
                            val drawableId =
                                when (mKeyboard?.mShiftState) {
                                    SHIFT_OFF -> R.drawable.ic_caps_outline_vector
                                    SHIFT_ON_ONE_CHAR -> R.drawable.ic_caps_vector
                                    SHIFT_LOCKED -> R.drawable.ic_caps_underlined_vector
                                    else -> R.drawable.ic_caps_outline_vector
                                }
                            key.icon = resources.getDrawable(drawableId, context.theme)
                        } else if (code == KEYCODE_CAPS_LOCK) {
                            val drawableId =
                                when (mKeyboard?.mShiftState) {
                                    SHIFT_LOCKED -> R.drawable.ic_caps_lock_on
                                    else -> R.drawable.ic_caps_lock_off
                                }
                            key.icon =
                                resources
                                    .getDrawable(drawableId, context.theme)
                                    .also {
                                        it.applyColorFilter(mTextColor)
                                    }
                        }

                        if (code == KEYCODE_LEFT_ARROW || code == KEYCODE_RIGHT_ARROW) {
                            val drawableId =
                                when (code) {
                                    KEYCODE_LEFT_ARROW -> R.drawable.ic_left_arrow
                                    KEYCODE_RIGHT_ARROW -> R.drawable.ic_right_arrow
                                    else -> null
                                }
                            drawableId?.let {
                                key.icon =
                                    resources
                                        .getDrawable(it, context.theme)
                                        .also { icon ->
                                            icon.applyColorFilter(mTextColor)
                                        }
                            }
                        }

                        if (code == KEYCODE_ENTER) {
                            val drawableId =
                                when (mKeyboard?.mEnterKeyType) {
                                    EditorInfo.IME_ACTION_SEARCH -> {
                                        R.drawable.ic_search_vector
                                    }

                                    EditorInfo.IME_ACTION_NEXT,
                                    EditorInfo.IME_ACTION_GO,
                                    -> {
                                        R.drawable.ic_arrow_right_vector
                                    }

                                    EditorInfo.IME_ACTION_SEND -> {
                                        R.drawable.ic_send_vector
                                    }

                                    MyCustomActions.IME_ACTION_COMMAND -> {
                                        R.drawable.play_button
                                    }

                                    else -> {
                                        R.drawable.ic_enter_vector
                                    }
                                }
                            key.icon =
                                resources
                                    .getDrawable(drawableId)
                                    .also {
                                        it.applyColorFilter(mTextColor)
                                    }
                        } else {
                            if (code == KeyboardBase.KEYCODE_FLOAT_TOGGLE) {
                                val isFloating =
                                    (context as? KeyboardBase.KeyboardContextProvider)?.isFloatingModeActive() == true ||
                                        (mPopupParent.context as? KeyboardBase.KeyboardContextProvider)?.isFloatingModeActive() == true
                                val floatIconRes =
                                    if (isFloating) {
                                        R.drawable.ic_keyboard_dismiss
                                    } else {
                                        R.drawable.ic_float_keyboard
                                    }
                                key.icon = resources.getDrawable(floatIconRes, context.theme)
                            }
                            val isIconOnlyKey =
                                code == KEYCODE_DELETE ||
                                    code == KEYCODE_SHIFT ||
                                    code == KEYCODE_TAB ||
                                    code == KeyboardBase.KEYCODE_CLIPBOARD ||
                                    code == KeyboardBase.KEYCODE_FLOAT_TOGGLE ||
                                    code == KeyboardBase.KEYCODE_EMOJI
                            if (isIconOnlyKey) {
                                key.icon?.applyColorFilter(mTextColor)
                            }
                        }

                        // Controls where icons are located on their keys.
                        key.icon?.let { icon ->
                            var iconWidth = icon.intrinsicWidth
                            var iconHeight = icon.intrinsicHeight
                            val isEmojiOrClipboard =
                                code == KeyboardBase.KEYCODE_EMOJI ||
                                    code == KeyboardBase.KEYCODE_CLIPBOARD ||
                                    code == KeyboardBase.KEYCODE_FLOAT_TOGGLE
                            val scaleFactor = if (isEmojiOrClipboard) 0.5f else 0.6f
                            val maxIconWidth = (key.width * scaleFactor).toInt()
                            val maxIconHeight = (key.height * scaleFactor).toInt()
                            if (iconWidth > maxIconWidth || iconHeight > maxIconHeight) {
                                val ratio = iconWidth.toFloat() / iconHeight.toFloat()
                                if (ratio > 1) {
                                    iconWidth = maxIconWidth
                                    iconHeight = (maxIconWidth / ratio).toInt()
                                } else {
                                    iconHeight = maxIconHeight
                                    iconWidth = (maxIconHeight * ratio).toInt()
                                }
                            }
                            val drawableX = (key.width - iconWidth) / 2
                            val drawableY = (key.height - iconHeight) / 2
                            translate(drawableX.toFloat(), drawableY.toFloat())
                            icon.setBounds(0, 0, iconWidth, iconHeight)
                            icon.draw(this)
                            translate(-drawableX.toFloat(), -drawableY.toFloat())

                            if (code == KeyboardBase.KEYCODE_EMOJI && id != R.id.mini_keyboard_view) {
                                val settingsIcon = resources.getDrawable(R.drawable.ic_settings_cog_vector, context.theme)
                                settingsIcon.applyColorFilter(mTextColor)
                                val density = context.resources.displayMetrics.density
                                val cogSize = (12 * density).toInt()
                                val rightPadding = keyMargin - shadowOffset + padding + (2 * density).toInt()
                                val topPadding = keyMargin - shadowOffset + padding + (2 * density).toInt()
                                val cogX = key.width - cogSize - rightPadding
                                val cogY = topPadding
                                settingsIcon.setBounds(cogX, cogY, cogX + cogSize, cogY + cogSize)
                                settingsIcon.draw(this)
                            }
                        }
                    }
                    translate(-key.x.toFloat(), -key.y.toFloat())
                }
            }
            mDrawPending = false
            mDirtyRect.setEmpty()
        }

        private fun getPressedKeyIndex(
            x: Int,
            y: Int,
        ): Int =
            mKeys.indexOfFirst {
                it.isInside(x, y)
            }

        private fun detectAndSendKey(
            index: Int,
            x: Int,
            y: Int,
            eventTime: Long,
        ) {
            if (index != NOT_A_KEY && index < mKeys.size) {
                val key = mKeys[index]
                getPressedKeyIndex(x, y)
                mOnKeyboardActionListener?.onKey(key.code)
                mLastTapTime = eventTime
            }
        }

        private fun showPreview(keyIndex: Int) {
            if (!setPreview) {
                return
            }

            val oldKeyIndex = mCurrentKeyIndex
            val previewPopup = mPreviewPopup
            mCurrentKeyIndex = keyIndex
            // Release the old key and press the new key.
            val keys = mKeys
            if (oldKeyIndex != mCurrentKeyIndex) {
                if (oldKeyIndex != NOT_A_KEY && keys.size > oldKeyIndex) {
                    val oldKey = keys[oldKeyIndex]
                    oldKey.pressed = false
                    invalidateKey(oldKeyIndex)
                    val keyCode = oldKey.code
                    sendAccessibilityEventForUnicodeCharacter(
                        AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED,
                        keyCode,
                    )
                }

                if (mCurrentKeyIndex != NOT_A_KEY && keys.size > mCurrentKeyIndex) {
                    val newKey = keys[mCurrentKeyIndex]
                    val code = newKey.code

                    newKey.pressed = true

                    invalidateKey(mCurrentKeyIndex)
                    sendAccessibilityEventForUnicodeCharacter(AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED, code)
                }
            }

            // If key changed and preview is on.
            if (oldKeyIndex != mCurrentKeyIndex) {
                if (previewPopup.isShowing) {
                    if (keyIndex == NOT_A_KEY) {
                        mHandler?.let {
                            it.sendMessageDelayed(
                                it.obtainMessage(MSG_REMOVE_PREVIEW),
                                DELAY_AFTER_PREVIEW.toLong(),
                            )
                        }
                    }
                }

                if (keyIndex != NOT_A_KEY) {
                    showKey(keyIndex)
                }
            }
        }

        private fun showKey(keyIndex: Int) {
            val previewPopup = mPreviewPopup
            val previewText = mPreviewText ?: return
            val keys = mKeys
            if (keyIndex < 0 || keyIndex >= mKeys.size) {
                return
            }

            val key = keys[keyIndex]
            if (key.icon != null) {
                previewText.setCompoundDrawables(null, null, null, key.icon)
            } else {
                if (key.label.length > 1) {
                    previewText.setTextSize(TypedValue.COMPLEX_UNIT_PX, mKeyTextSize.toFloat())
                    previewText.typeface = Typeface.DEFAULT_BOLD
                } else {
                    previewText.setTextSize(TypedValue.COMPLEX_UNIT_PX, mPreviewTextSizeLarge.toFloat())
                    previewText.typeface = Typeface.DEFAULT
                }

                previewText.setCompoundDrawables(null, null, null, null)
                try {
                    previewText.text = adjustCase(key.label)
                } catch (_: Exception) {
                }
            }

            val previewBackgroundColor =
                if (context.config.isUsingSystemTheme) {
                    resources.getColor(R.color.you_keyboard_toolbar_color, context.theme)
                } else {
                    mBackgroundColor
                }

            val previewBackground = previewText.background as LayerDrawable
            previewBackground
                .findDrawableByLayerId(R.id.button_background_shape)
                .applyColorFilter(previewBackgroundColor)

            previewBackground
                .findDrawableByLayerId(R.id.button_background_stroke)
                .applyColorFilter(context.getStrokeColor())

            previewText.background = previewBackground

            previewText.setTextColor(mTextColor)
            previewText.measure(
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            val popupWidth = Math.max(previewText.measuredWidth, key.width)
            val popupHeight = mPreviewHeight
            val lp = previewText.layoutParams
            lp?.width = popupWidth
            lp?.height = popupHeight

            mPopupPreviewX = key.x
            mPopupPreviewY = key.y - popupHeight

            mHandler?.removeMessages(MSG_REMOVE_PREVIEW)
            getLocationInWindow(mCoordinates)
            mCoordinates[0] += mMiniKeyboardOffsetX // offset may be zero
            mCoordinates[1] += mMiniKeyboardOffsetY // offset may be zero

            // Set the preview background state.
            previewText.background.state =
                if (key.popupResId != 0) {
                    LONG_PRESSABLE_STATE_SET
                } else {
                    EMPTY_STATE_SET
                }

            mPopupPreviewX += mCoordinates[0]
            mPopupPreviewY += mCoordinates[1]

            // If the popup cannot be shown above the key, put it on the side.
            getLocationOnScreen(mCoordinates)
            if (mPopupPreviewY + mCoordinates[1] < 0) {
                // If the key you're pressing is on the left side of the keyboard, show the popup on
                // the right, offset by enough to see at least one key to the left/right.
                if (key.x + key.width <= width / 2) {
                    mPopupPreviewX += (key.width * POPUP_OFFSET_MULTIPLIER).toInt()
                } else {
                    mPopupPreviewX -= (key.width * POPUP_OFFSET_MULTIPLIER).toInt()
                }
                mPopupPreviewY += popupHeight
            }

            previewPopup.dismiss()

            if (key.label.isNotEmpty() && key.code != KEYCODE_MODE_CHANGE && key.code != KEYCODE_SHIFT) {
                previewPopup.width = popupWidth
                previewPopup.height = popupHeight
                previewPopup.showAtLocation(mPopupParent, Gravity.NO_GRAVITY, mPopupPreviewX, mPopupPreviewY)
                previewText.visibility = VISIBLE
            }
        }

        private fun sendAccessibilityEventForUnicodeCharacter(
            eventType: Int,
            code: Int,
        ) {
            if (mAccessibilityManager.isEnabled) {
                val event = AccessibilityEvent.obtain(eventType)
                onInitializeAccessibilityEvent(event)
                val text: String =
                    when (code) {
                        KEYCODE_DELETE -> context.getString(R.string.i18n_app__global_delete)
                        KEYCODE_ENTER -> context.getString(R.string.i18n_app_keyboard_enter)
                        KEYCODE_MODE_CHANGE -> context.getString(R.string.i18n_app_keyboard_change_keyboard_type)
                        KEYCODE_SHIFT -> context.getString(R.string.i18n_app_keyboard_shift)
                        else -> code.toChar().toString()
                    }
                event.text.add(text)
                mAccessibilityManager.sendAccessibilityEvent(event)
            }
        }

        /**
         * Requests a redraw of the entire keyboard.
         * Calling [.invalidate] is not sufficient because the keyboard renders the keys to an off-screen buffer and
         * an invalidate() only draws the cached buffer.
         */
        fun invalidateAllKeys() {
            mDirtyRect.union(0, 0, width, height)
            mDrawPending = true
            invalidate()
        }

        /**
         * Invalidates a key so that it will be redrawn on the next repaint.
         * Use this method if only one key is changing it's content. Any changes that
         * affect the position or size of the key may not be honored.
         *
         * @param keyIndex The index of the key in the attached [KeyboardBase].
         */
        private fun invalidateKey(keyIndex: Int) {
            if (keyIndex < 0 || keyIndex >= mKeys.size) {
                return
            }

            val key = mKeys[keyIndex]
            mDirtyRect.union(
                key.x,
                key.y,
                key.x + key.width,
                key.y + key.height,
            )
            onBufferDraw()
            invalidate(
                key.x,
                key.y,
                key.x + key.width,
                key.y + key.height,
            )
        }

        private fun openPopupIfRequired(me: MotionEvent): Boolean {
            val currentKey = if (mCurrentKey in mKeys.indices) mKeys[mCurrentKey] else null
            if (currentKey?.code == KeyboardBase.KEYCODE_EMOJI) {
                val result = onLongPress(currentKey, me)
                if (result) {
                    mAbortKey = true
                    showPreview(NOT_A_KEY)
                }
                return result
            }

            if (mPopupLayout == 0 || mCurrentKey !in mKeys.indices) {
                return false
            }

            val popupKey = mKeys[mCurrentKey]
            val result = onLongPress(popupKey, me)
            if (result) {
                mAbortKey = true
                showPreview(NOT_A_KEY)
            }

            return result
        }

        private fun onLongPress(
            popupKey: KeyboardBase.Key,
            me: MotionEvent,
        ): Boolean {
            if (popupKey.code == KeyboardBase.KEYCODE_EMOJI) {
                popupKey.popupResId = R.xml.keys_emoji_popup
            }

            val popupKeyboardId = popupKey.popupResId
            if (popupKeyboardId != 0) {
                mMiniKeyboardContainer = mMiniKeyboardCache[popupKey]
                if (mMiniKeyboardContainer == null) {
                    val inflater = context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
                    mMiniKeyboardContainer = inflater.inflate(mPopupLayout, null)
                    mMiniKeyboard =
                        (
                            mMiniKeyboardContainer?.findViewById<View>(R.id.mini_keyboard_view)
                                as? KeyboardView
                        ).also {
                            it?.mOnKeyboardActionListener =
                                object : OnKeyboardActionListener {
                                    override fun onKey(code: Int) {
                                        mOnKeyboardActionListener?.onKey(code)
                                        dismissPopupKeyboard()
                                    }

                                    override fun onPress(primaryCode: Int) {
                                        mOnKeyboardActionListener?.onPress(primaryCode)
                                    }

                                    override fun onActionUp() {
                                        mOnKeyboardActionListener?.onActionUp()
                                    }

                                    override fun moveCursorLeft() {
                                        mOnKeyboardActionListener?.moveCursorLeft()
                                    }

                                    override fun moveCursorRight() {
                                        mOnKeyboardActionListener?.moveCursorRight()
                                    }

                                    override fun onText(text: String) {
                                        mOnKeyboardActionListener?.onText(text)
                                    }

                                    override fun hasTextBeforeCursor(): Boolean = mOnKeyboardActionListener?.hasTextBeforeCursor() ?: false

                                    override fun commitPeriodAfterSpace() {
                                        mOnKeyboardActionListener?.commitPeriodAfterSpace()
                                    }

                                    override fun getRepeatInterval(keyCode: Int): Long =
                                        mOnKeyboardActionListener?.getRepeatInterval(keyCode) ?: DEFAULT_REPEAT_INTERVAL
                                }
                        }

                    val popupCharacters = popupKey.popupCharacters
                    val keyboard =
                        if (popupCharacters != null) {
                            KeyboardBase(context, popupKeyboardId, popupCharacters, popupKey.width)
                        } else {
                            KeyboardBase(context, popupKeyboardId, 0)
                        }

                    mMiniKeyboard?.setKeyboard(keyboard)
                    mPopupParent = this
                    mMiniKeyboardContainer?.measure(
                        MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST),
                    )
                    mMiniKeyboardCache[popupKey] = mMiniKeyboardContainer
                } else {
                    mMiniKeyboard =
                        mMiniKeyboardContainer?.findViewById<View>(R.id.mini_keyboard_view) as? KeyboardView
                }

                val miniKeyboardContainer = mMiniKeyboardContainer ?: return false
                val miniKeyboard = mMiniKeyboard ?: return false

                val isUserDarkMode =
                    be.scri.helpers.PreferencesHelper
                        .getIsDarkModeOrNot(context)

                val miniKeyboardBackgroundColor =
                    resources.getColor(
                        if (isUserDarkMode) R.color.dark_keyboard_bg_color else R.color.light_keyboard_bg_color,
                        context.theme,
                    )

                miniKeyboard.background?.let { bg ->
                    if (bg is LayerDrawable) {
                        bg
                            .findDrawableByLayerId(R.id.button_background_shape)
                            ?.applyColorFilter(miniKeyboardBackgroundColor)
                        bg
                            .findDrawableByLayerId(R.id.button_background_stroke)
                            ?.applyColorFilter(miniKeyboardBackgroundColor)
                    }
                }

                getLocationInWindow(mCoordinates)
                mPopupX = popupKey.x
                mPopupY = popupKey.y

                var leftX = popupKey.x + (popupKey.width - miniKeyboardContainer.measuredWidth) / 2
                leftX = leftX.coerceIn(0, (width - miniKeyboardContainer.measuredWidth).coerceAtLeast(0))
                mPopupX = leftX
                mPopupY -= miniKeyboardContainer.measuredHeight
                val x = mPopupX + mCoordinates[0]
                val y = mPopupY + mCoordinates[1]
                val xOffset = Math.max(0, x)
                miniKeyboard.setPopupOffset(xOffset, y)

                // Make sure we highlight the proper key right after long pressing it,
                // before any ACTION_MOVE event occurs.
                val miniKeyboardX =
                    if (xOffset + miniKeyboard.measuredWidth <= measuredWidth) {
                        xOffset
                    } else {
                        measuredWidth - miniKeyboard.measuredWidth
                    }

                val keysCnt = miniKeyboard.mKeys.size
                var selectedKeyIndex = Math.floor((me.rawX - miniKeyboardX) / popupKey.width.toDouble()).toInt()
                if (keysCnt > MAX_KEYS_PER_MINI_ROW) {
                    selectedKeyIndex += MAX_KEYS_PER_MINI_ROW
                }
                selectedKeyIndex = Math.max(0, Math.min(selectedKeyIndex, keysCnt - 1))

                val isEmojiPopup =
                    miniKeyboard.mKeys.any {
                        it.code == KeyboardBase.KEYCODE_EMOJI ||
                            it.code == KeyboardBase.KEYCODE_CLIPBOARD ||
                            it.code == KeyboardBase.KEYCODE_FLOAT_TOGGLE
                    }
                // Release-to-select popup: the digit (or the first key) is preselected, the user can
                // slide to another key, and lifting the finger types the highlighted key.
                val isReleaseSelectPopup = !isEmojiPopup && !setHoldForAltCharacters
                mPopupTouchStartRawX = me.rawX
                mPopupSlid = false

                if (isReleaseSelectPopup) {
                    val defaultIndex =
                        miniKeyboard.mKeys
                            .indexOfFirst { it.label.length == 1 && it.label[0].isDigit() }
                            .takeIf { it >= 0 } ?: 0
                    for (i in 0 until keysCnt) {
                        miniKeyboard.mKeys[i].focused = i == defaultIndex
                    }
                    mMiniKeyboardSelectedKeyIndex = defaultIndex
                } else if (isEmojiPopup) {
                    // Emoji popup: start with no pre-selection; user slides to choose and lifts to confirm.
                    for (i in 0 until keysCnt) {
                        miniKeyboard.mKeys[i].focused = false
                    }
                    mMiniKeyboardSelectedKeyIndex = -1
                } else if (setHoldForAltCharacters) {
                    for (i in 0 until keysCnt) {
                        miniKeyboard.mKeys[i].focused = i == selectedKeyIndex
                    }
                    mMiniKeyboardSelectedKeyIndex = selectedKeyIndex
                } else {
                    for (i in 0 until keysCnt) {
                        miniKeyboard.mKeys[i].focused = false
                    }
                    mMiniKeyboardSelectedKeyIndex = -1
                }

                miniKeyboard.invalidateAllKeys()
                val miniShiftStatus = if (isShifted()) SHIFT_ON_PERMANENT else SHIFT_OFF
                miniKeyboard.setShifted(miniShiftStatus)
                mPopupKeyboard.contentView = miniKeyboardContainer
                mPopupKeyboard.width = miniKeyboardContainer.measuredWidth
                mPopupKeyboard.height = miniKeyboardContainer.measuredHeight
                mPopupKeyboard.showAtLocation(this, Gravity.NO_GRAVITY, x, y)
                mMiniKeyboardOnScreen = true
                invalidateAllKeys()
                return true
            }
            return false
        }

        override fun onTouchEvent(me: MotionEvent): Boolean {
            val action = me.action

            if (ignoreTouches) {
                if (action == MotionEvent.ACTION_UP) {
                    ignoreTouches = false

                    // Fix a glitch with long pressing backspace, then clicking some letter.
                    if (mRepeatKeyIndex != NOT_A_KEY) {
                        val key = mKeys[mRepeatKeyIndex]
                        if (key.code == KEYCODE_DELETE) {
                            mHandler?.removeMessages(MSG_REPEAT)
                            mOnKeyboardActionListener?.setDeleteRepeating(false)
                            mRepeatKeyIndex = NOT_A_KEY
                        }
                    }
                }
                return true
            }

            if (mPopupKeyboard.isShowing) {
                val isEmojiPopup =
                    mMiniKeyboard?.mKeys?.any {
                        it.code == KeyboardBase.KEYCODE_EMOJI ||
                            it.code == KeyboardBase.KEYCODE_CLIPBOARD ||
                            it.code == KeyboardBase.KEYCODE_FLOAT_TOGGLE
                    } == true
                val isReleaseSelectPopup = !isEmojiPopup && !setHoldForAltCharacters
                when (action) {
                    MotionEvent.ACTION_MOVE -> {
                        if (isReleaseSelectPopup) {
                            val popupKeyboard = mMiniKeyboard
                            val count = popupKeyboard?.mKeys?.size ?: 0
                            // Ignore small jitter; only a real slide changes the highlight
                            val movedEnough = mPopupSlid || Math.abs(me.rawX - mPopupTouchStartRawX) >= mTouchSlop
                            if (popupKeyboard != null && count > 1 && movedEnough) {
                                mPopupSlid = true
                                // Finger position in the popup's own coordinates (both are screen-based).
                                val location = IntArray(2)
                                popupKeyboard.getLocationOnScreen(location)
                                val localX = me.rawX - location[0]
                                val localY = me.rawY - location[1]
                                var index = mMiniKeyboardSelectedKeyIndex
                                var bestDistance = Float.MAX_VALUE
                                for (i in 0 until count) {
                                    val candidate = popupKeyboard.mKeys[i]
                                    if (candidate.width == 0) continue
                                    val dx = localX - (candidate.x + candidate.width / 2f)
                                    val dy = localY - (candidate.y + candidate.height / 2f)
                                    val distance = dx * dx + dy * dy
                                    if (distance < bestDistance) {
                                        bestDistance = distance
                                        index = i
                                    }
                                }
                                if (index != mMiniKeyboardSelectedKeyIndex) {
                                    for (i in 0 until count) {
                                        popupKeyboard.mKeys[i].focused = i == index
                                    }
                                    popupKeyboard.invalidateAllKeys()
                                    mMiniKeyboardSelectedKeyIndex = index
                                }
                            }
                            return true
                        }
                        val miniKeyboard = mMiniKeyboard
                        val keysCnt = miniKeyboard?.mKeys?.size ?: 0

                        if (miniKeyboard != null && keysCnt > 0) {
                            val popupRect = Rect()
                            miniKeyboard.getGlobalVisibleRect(popupRect)
                            val widthPerKey = miniKeyboard.width / keysCnt.toFloat()

                            var selectedKeyIndex = ((me.rawX - popupRect.left) / widthPerKey).toInt()
                            selectedKeyIndex = selectedKeyIndex.coerceIn(0, keysCnt - 1)

                            if (selectedKeyIndex != mMiniKeyboardSelectedKeyIndex) {
                                if (setHoldForAltCharacters || isEmojiPopup) {
                                    for (i in 0 until keysCnt) {
                                        miniKeyboard.mKeys[i].focused = i == selectedKeyIndex
                                    }
                                } else {
                                    for (i in 0 until keysCnt) {
                                        miniKeyboard.mKeys[i].focused = false
                                    }
                                }
                                miniKeyboard.invalidateAllKeys()

                                // Cancel pending hover if switching keys.
                                hoverRunnable?.let {
                                    hoverHandler?.removeCallbacks(it)
                                    hoverRunnable = null
                                }

                                mMiniKeyboardSelectedKeyIndex = selectedKeyIndex

                                if (!isEmojiPopup) {
                                    // Non-emoji popup: auto-fire after hover delay.
                                    if (setHoldForAltCharacters) {
                                        hoverRunnable =
                                            Runnable {
                                                val key = miniKeyboard.mKeys[mMiniKeyboardSelectedKeyIndex]
                                                key.focused = false
                                                miniKeyboard.invalidateAllKeys()

                                                mOnKeyboardActionListener?.onKey(key.code)
                                                mMiniKeyboardSelectedKeyIndex = -1
                                                hoverRunnable = null
                                                dismissPopupKeyboard()
                                            }.also {
                                                hoverHandler?.postDelayed(it, hoverDelay)
                                            }
                                    } else {
                                        hoverRunnable =
                                            Runnable {
                                                val key = miniKeyboard.mKeys[mMiniKeyboardSelectedKeyIndex]
                                                key.focused = false
                                                miniKeyboard.invalidateAllKeys()

                                                mOnKeyboardActionListener?.onKey(key.code)
                                                mMiniKeyboardSelectedKeyIndex = -1
                                                hoverRunnable = null
                                                dismissPopupKeyboard()
                                            }.also {
                                                hoverHandler?.postDelayed(it, 220L)
                                            }
                                    }
                                }
                                // Emoji popup: no auto-fire on hover; wait for finger lift (ACTION_UP).
                            }
                        }
                    }

                    MotionEvent.ACTION_UP -> {
                        if (isReleaseSelectPopup) {
                            // Type the highlighted key: the digit by default, or the one slid to.
                            val key = mMiniKeyboard?.mKeys?.getOrNull(mMiniKeyboardSelectedKeyIndex)
                            if (key != null) {
                                key.focused = false
                                mMiniKeyboard?.invalidateAllKeys()
                                mOnKeyboardActionListener?.onKey(key.code)
                                mOnKeyboardActionListener?.onActionUp()
                            }
                            mMiniKeyboardSelectedKeyIndex = -1
                            dismissPopupKeyboard()
                            return true
                        }
                        if (isEmojiPopup) {
                            // Fire whichever key is currently highlighted when the finger lifts.
                            val idx = mMiniKeyboardSelectedKeyIndex
                            if (idx >= 0 && idx < (mMiniKeyboard?.mKeys?.size ?: 0)) {
                                val key = mMiniKeyboard?.mKeys[idx]
                                if (key != null) {
                                    key.focused = false
                                    mMiniKeyboard?.invalidateAllKeys()
                                    mOnKeyboardActionListener?.onKey(key.code)
                                }
                            }
                            mMiniKeyboardSelectedKeyIndex = -1
                            dismissPopupKeyboard()
                            return true
                        }
                    }

                    MotionEvent.ACTION_DOWN -> {
                        val popupRect = Rect()
                        mMiniKeyboard?.getGlobalVisibleRect(popupRect)
                        if (!popupRect.contains(me.rawX.toInt(), me.rawY.toInt())) {
                            dismissPopupKeyboard()
                            return onModifiedTouchEvent(me)
                        }

                        if (!isEmojiPopup && setHoldForAltCharacters) {
                            if (mMiniKeyboardSelectedKeyIndex >= 0) {
                                val key = mMiniKeyboard?.mKeys[mMiniKeyboardSelectedKeyIndex]
                                if (key != null) {
                                    mOnKeyboardActionListener?.onKey(key.code)
                                    mMiniKeyboardSelectedKeyIndex = -1
                                }
                            }
                            mMiniKeyboardSelectedKeyIndex = -1
                            dismissPopupKeyboard()
                            return true
                        }
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        mMiniKeyboardSelectedKeyIndex = -1
                        dismissPopupKeyboard()
                        return true
                    }
                }
                return true
            }

            return onModifiedTouchEvent(me)
        }

        private fun onModifiedTouchEvent(me: MotionEvent): Boolean {
            var touchX = me.x.toInt()
            var touchY = me.y.toInt()
            if (touchY >= -mVerticalCorrection) {
                touchY += mVerticalCorrection
            }

            var handled = false
            val action = me.actionMasked
            val eventTime = me.eventTime
            val keyIndex = getPressedKeyIndex(touchX, touchY)

            // Ignore all motion events until a DOWN.
            if (mAbortKey && action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_CANCEL) {
                handled = true
            }

            // Needs to be called after the gesture detector gets a turn, as it may have displayed the mini keyboard.
            if (mMiniKeyboardOnScreen && action != MotionEvent.ACTION_CANCEL) {
                return true
            }

            if (!handled) {
                when (action) {
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        // If the user presses a key while still holding down the previous,
                        // type in both chars and ignore the later gestures.
                        // Can happen at fast typing, easier to reproduce by increasing LONGPRESS_TIMEOUT.
                        ignoreTouches = true
                        mHandler?.removeMessages(MSG_LONGPRESS)
                        dismissPopupKeyboard()
                        detectAndSendKey(keyIndex, touchX, touchY, eventTime)

                        val newPointerX = me.getX(1).toInt()
                        val newPointerY = me.getY(1).toInt()
                        val secondKeyIndex = getPressedKeyIndex(newPointerX, newPointerY)
                        showPreview(secondKeyIndex)
                        detectAndSendKey(secondKeyIndex, newPointerX, newPointerY, eventTime)

                        val secondKeyCode = mKeys.getOrNull(secondKeyIndex)?.code
                        secondKeyCode?.let { mOnKeyboardActionListener?.onPress(it) }

                        showPreview(NOT_A_KEY)
                        invalidateKey(mCurrentKey)
                        handled = true
                    }

                    MotionEvent.ACTION_DOWN -> {
                        mAbortKey = false
                        mLastCodeX = touchX
                        mLastCodeY = touchY
                        mLastKeyTime = 0
                        mCurrentKeyTime = 0
                        mLastKey = NOT_A_KEY
                        mCurrentKey = keyIndex
                        mDownTime = eventTime
                        mLastMoveTime = eventTime

                        val onPressKey = if (keyIndex != NOT_A_KEY) mKeys[keyIndex].code else 0
                        mOnKeyboardActionListener?.onPress(onPressKey)

                        if (mCurrentKey >= 0 && mKeys[mCurrentKey].repeatable) {
                            mRepeatKeyIndex = mCurrentKey
                            val handler = mHandler
                            if (handler != null) {
                                val msg = handler.obtainMessage(MSG_REPEAT)
                                handler.sendMessageDelayed(msg, REPEAT_START_DELAY.toLong())
                            }
                            // If the user long presses Space, move the cursor after swipine left/right.
                            if (mKeys[mCurrentKey].code == KEYCODE_SPACE) {
                                mLastSpaceMoveX = -1
                            } else {
                                // For delete key, send the initial key press but don't set repeating flag yet.
                                // The repeating flag will be set when the actual repeat starts.
                                detectAndSendKey(mCurrentKey, mKeys[mCurrentKey].x, mKeys[mCurrentKey].y, eventTime)
                            }

                            // Delivering the key could have caused an abort.
                            if (mAbortKey) {
                                // Reset delete repeating flag when key is aborted.
                                if (mRepeatKeyIndex != NOT_A_KEY && mKeys[mRepeatKeyIndex].code == KEYCODE_DELETE) {
                                    mOnKeyboardActionListener?.setDeleteRepeating(false)
                                }
                                mRepeatKeyIndex = NOT_A_KEY
                                handled = true
                            }
                        }

                        if (!handled && mCurrentKey != NOT_A_KEY) {
                            val handler = mHandler
                            if (handler != null) {
                                val msg = handler.obtainMessage(MSG_LONGPRESS, me)
                                handler.sendMessageDelayed(msg, LONGPRESS_TIMEOUT.toLong())
                            }
                        }

                        if (mPopupParent.id != R.id.mini_keyboard_view) {
                            showPreview(keyIndex)
                        }
                    }

                    MotionEvent.ACTION_MOVE -> {
                        var continueLongPress = false
                        if (keyIndex != NOT_A_KEY) {
                            if (mCurrentKey == NOT_A_KEY) {
                                mCurrentKey = keyIndex
                                mCurrentKeyTime = eventTime - mDownTime
                            } else {
                                if (keyIndex == mCurrentKey) {
                                    mCurrentKeyTime += eventTime - mLastMoveTime
                                    continueLongPress = true
                                } else if (mRepeatKeyIndex == NOT_A_KEY) {
                                    mLastKey = mCurrentKey
                                    mLastCodeX = mLastX
                                    mLastCodeY = mLastY
                                    mLastKeyTime = mCurrentKeyTime + eventTime - mLastMoveTime
                                    mCurrentKey = keyIndex
                                    mCurrentKeyTime = 0
                                }
                            }
                        }

                        if (mIsLongPressingSpace) {
                            if (mLastSpaceMoveX == -1) {
                                mLastSpaceMoveX = mLastX
                            }

                            val diff = mLastX - mLastSpaceMoveX
                            if (diff < -mSpaceMoveThreshold) {
                                for (i in diff / mSpaceMoveThreshold until 0) {
                                    mOnKeyboardActionListener?.moveCursorLeft()
                                }
                                mLastSpaceMoveX = mLastX
                            } else if (diff > mSpaceMoveThreshold) {
                                for (i in 0 until diff / mSpaceMoveThreshold) {
                                    mOnKeyboardActionListener?.moveCursorRight()
                                }
                                mLastSpaceMoveX = mLastX
                            }
                        } else if (!continueLongPress) {
                            // Cancel old longpress.
                            val handler = mHandler
                            if (handler != null) {
                                handler.removeMessages(MSG_LONGPRESS)
                                // Start new longpress if key has changed.
                                if (keyIndex != NOT_A_KEY) {
                                    val msg = handler.obtainMessage(MSG_LONGPRESS, me)
                                    handler.sendMessageDelayed(msg, LONGPRESS_TIMEOUT.toLong())
                                }
                            }
                            if (mPopupParent.id != R.id.mini_keyboard_view) {
                                showPreview(mCurrentKey)
                            }
                            mLastMoveTime = eventTime
                        }
                    }

                    MotionEvent.ACTION_UP -> {
                        mLastSpaceMoveX = 0
                        removeMessages()
                        if (keyIndex == mCurrentKey) {
                            mCurrentKeyTime += eventTime - mLastMoveTime
                        } else {
                            mLastKey = mCurrentKey
                            mLastKeyTime = mCurrentKeyTime + eventTime - mLastMoveTime
                            mCurrentKey = keyIndex
                            mCurrentKeyTime = 0
                        }

                        if (mCurrentKeyTime < mLastKeyTime &&
                            mCurrentKeyTime <
                            DEBOUNCE_TIME &&
                            mLastKey != NOT_A_KEY
                        ) {
                            mCurrentKey = mLastKey
                            touchX = mLastCodeX
                            touchY = mLastCodeY
                        }

                        showPreview(NOT_A_KEY)
                        Arrays.fill(mKeyIndices, NOT_A_KEY)
                        // If we're not on a repeating key (which sends on a DOWN event).
                        if (mRepeatKeyIndex == NOT_A_KEY && !mMiniKeyboardOnScreen && !mAbortKey) {
                            detectAndSendKey(mCurrentKey, touchX, touchY, eventTime)
                        }

                        if (mKeys.getOrNull(mCurrentKey)?.code == KEYCODE_SPACE && !mIsLongPressingSpace) {
                            val currentTime = System.currentTimeMillis()
                            if (currentTime - lastSpaceBarTapTime < DOUBLE_TAP_DELAY + EXTRA_DELAY &&
                                mOnKeyboardActionListener?.hasTextBeforeCursor() == true
                            ) {
                                mOnKeyboardActionListener?.commitPeriodAfterSpace()
                            } else {
                                detectAndSendKey(mCurrentKey, touchX, touchY, eventTime)
                            }
                            lastSpaceBarTapTime = currentTime
                        }

                        invalidateKey(keyIndex)
                        // Reset delete repeating flag when any key is released.
                        if (mRepeatKeyIndex != NOT_A_KEY && mKeys[mRepeatKeyIndex].code == KEYCODE_DELETE) {
                            mOnKeyboardActionListener?.setDeleteRepeating(false)
                        }
                        mRepeatKeyIndex = NOT_A_KEY
                        mOnKeyboardActionListener?.onActionUp()
                        mIsLongPressingSpace = false
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        mIsLongPressingSpace = false
                        mLastSpaceMoveX = 0
                        // Reset delete repeating flag when action is cancelled.
                        if (mRepeatKeyIndex != NOT_A_KEY && mKeys[mRepeatKeyIndex].code == KEYCODE_DELETE) {
                            mOnKeyboardActionListener?.setDeleteRepeating(false)
                        }
                        removeMessages()
                        dismissPopupKeyboard()
                        mAbortKey = true
                        showPreview(NOT_A_KEY)
                        invalidateKey(mCurrentKey)
                    }
                }
            }

            mLastX = touchX
            mLastY = touchY

            return handled || true
        }

        private fun repeatKey(initialCall: Boolean): Boolean {
            val key = mKeys[mRepeatKeyIndex]
            if (!initialCall && key.code == KEYCODE_SPACE) {
                if (!mIsLongPressingSpace) {
                    vibrateIfNeeded()
                }

                mIsLongPressingSpace = true
            } else {
                // Set delete repeating flag when repeat actually starts (not on initial press).
                if (!initialCall && key.code == KEYCODE_DELETE) {
                    mOnKeyboardActionListener?.setDeleteRepeating(true)
                }
                detectAndSendKey(mCurrentKey, key.x, key.y, mLastTapTime)
            }
            return true
        }

        private fun closing() {
            if (mPreviewPopup.isShowing) {
                mPreviewPopup.dismiss()
            }
            removeMessages()
            dismissPopupKeyboard()
            mBuffer = null
            mCanvas = null
            mMiniKeyboardCache.clear()
        }

        private fun removeMessages() {
            mHandler?.apply {
                removeMessages(MSG_REPEAT)
                removeMessages(MSG_LONGPRESS)
            }
        }

        public override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            closing()
        }

        private fun dismissPopupKeyboard() {
            if (mPopupKeyboard.isShowing) {
                mPopupKeyboard.dismiss()
                mMiniKeyboardOnScreen = false
                invalidateAllKeys()
            }
        }
    }
