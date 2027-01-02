// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import be.scri.R

/**
 * Displaying emojis and category headers in the emoji palette.
 *
 * @param context The application context.
 * @param items The list of items to display, either categories or emojis.
 * @param categoryHeaders Localized header titles keyed by category name.
 * @param isDarkMode Whether the keyboard is currently in dark mode (for the variant popup theme).
 * @param itemClick Callback invoked when the user taps an emoji or chooses a variant.
 */
class EmojiAdapter(
    val context: Context,
    var items: List<Item>,
    val categoryHeaders: Map<String, String> = emptyMap(),
    private val isDarkMode: Boolean = false,
    val itemClick: (emoji: EmojiData, selectedEmoji: String) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private val layoutInflater = LayoutInflater.from(context)
    private var activeVariantPopup: PopupWindow? = null

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): RecyclerView.ViewHolder =
        when (viewType) {
            ITEM_TYPE_EMOJI -> {
                EmojiViewHolder(
                    layoutInflater.inflate(R.layout.item_emoji, parent, false),
                )
            }

            ITEM_TYPE_CATEGORY -> {
                EmojiCategoryViewHolder(
                    layoutInflater.inflate(R.layout.item_emoji_category_title, parent, false),
                )
            }

            else -> {
                throw IllegalArgumentException("Unsupported view type: $viewType")
            }
        }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
    ) {
        when (holder) {
            is EmojiViewHolder -> holder.bindView(items[position] as Item.Emoji)
            is EmojiCategoryViewHolder -> holder.bindView(items[position] as Item.Category)
        }
    }

    override fun getItemViewType(position: Int): Int =
        when (items[position]) {
            is Item.Emoji -> ITEM_TYPE_EMOJI
            is Item.Category -> ITEM_TYPE_CATEGORY
        }

    override fun getItemCount() = items.size

    /**
     * Update the adapter's item list and refreshes the RecyclerView.
     *
     * @param emojiItems The new list of items to display.
     */
    @SuppressLint("NotifyDataSetChanged")
    fun updateItems(emojiItems: List<Item>) {
        dismissVariantPopup()
        items = emojiItems
        notifyDataSetChanged()
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        dismissVariantPopup()
        super.onDetachedFromRecyclerView(recyclerView)
    }

    fun dismissVariantPopup() {
        activeVariantPopup?.dismiss()
        activeVariantPopup = null
    }

    private fun refreshMatchingBaseEmoji(baseEmoji: String) {
        items.forEachIndexed { index, item ->
            if (item is Item.Emoji && item.emojiData.emoji == baseEmoji) {
                notifyItemChanged(index)
            }
        }
    }

    private fun showVariantPopup(
        anchor: View,
        emojiData: EmojiData,
        currentSelection: String,
    ) {
        dismissVariantPopup()

        val density = context.resources.displayMetrics.density
        val cellSizePx = context.resources.getDimensionPixelSize(R.dimen.emoji_item_size)
        val paddingPx = (POPUP_PADDING_DP * density).toInt()
        val cornerRadiusPx = POPUP_CORNER_RADIUS_DP * density
        val highlightCornerRadiusPx = VARIANT_HIGHLIGHT_CORNER_RADIUS_DP * density

        val bgColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_key_color else R.color.light_key_color,
            )
        val highlightColor =
            ColorUtils.setAlphaComponent(
                ContextCompat.getColor(context, R.color.theme_scribe_blue),
                VARIANT_HIGHLIGHT_ALPHA,
            )

        val container =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
            }

        val scrollView =
            HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = true
                clipToOutline = true
                background =
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = cornerRadiusPx
                        setColor(bgColor)
                    }
                elevation = POPUP_ELEVATION_DP * density
                addView(
                    container,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ),
                )
            }

        val allVariants = listOf(emojiData.emoji) + emojiData.variants
        val popup =
            PopupWindow(
                scrollView,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true,
            )
        popup.isOutsideTouchable = true
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.elevation = POPUP_ELEVATION_DP * density
        popup.setOnDismissListener {
            if (activeVariantPopup === popup) {
                activeVariantPopup = null
            }
        }

        allVariants.forEach { variant ->
            val variantView =
                TextView(context).apply {
                    text = variant
                    textSize = VARIANT_TEXT_SIZE_SP
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(cellSizePx, cellSizePx)
                    if (variant == currentSelection) {
                        background =
                            GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = highlightCornerRadiusPx
                                setColor(highlightColor)
                            }
                    }
                    setOnClickListener {
                        EmojiSkinToneHelper.savePreferredEmoji(context, emojiData.emoji, variant)
                        refreshMatchingBaseEmoji(emojiData.emoji)
                        itemClick.invoke(emojiData, variant)
                        popup.dismiss()
                    }
                }
            container.addView(variantView)
        }

        container.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val location = IntArray(2)
        // Use window coordinates: inside an InputMethodService, PopupWindow positions relative
        // to the IME window rather than the full screen.
        anchor.getLocationInWindow(location)
        val availableWindowWidth =
            anchor.rootView?.width?.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
        val edgeMarginPx = (POPUP_EDGE_MARGIN_DP * density).toInt()
        val maxAvailableWidth = (availableWindowWidth - 2 * edgeMarginPx).coerceAtLeast(cellSizePx + 2 * paddingPx)
        val popupWidth = container.measuredWidth.coerceAtMost(maxAvailableWidth)
        val popupHeight = container.measuredHeight
        popup.width = popupWidth

        val desiredX = location[0] + (anchor.width - popupWidth) / 2
        val clampedX =
            desiredX.coerceIn(
                edgeMarginPx,
                (availableWindowWidth - popupWidth - edgeMarginPx).coerceAtLeast(edgeMarginPx),
            )
        val desiredY = location[1] - popupHeight - (POPUP_VERTICAL_OFFSET_DP * density).toInt()

        activeVariantPopup = popup
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, clampedX, desiredY.coerceAtLeast(edgeMarginPx))
    }

    /**
     * ViewHolder for a single emoji item.
     *
     * @param view The inflated item_emoji view.
     */
    inner class EmojiViewHolder(
        view: View,
    ) : RecyclerView.ViewHolder(view) {
        private val emojiValue: TextView = view.findViewById(R.id.emoji_value)
        private val variantIndicator: ImageView = view.findViewById(R.id.emoji_variant_indicator)

        fun bindView(emoji: Item.Emoji) {
            val emojiData = emoji.emojiData
            val displayedEmoji = EmojiSkinToneHelper.getPreferredEmoji(context, emojiData)
            emojiValue.text = displayedEmoji
            variantIndicator.visibility = if (emojiData.variants.isNotEmpty()) View.VISIBLE else View.GONE
            variantIndicator.setColorFilter(
                ContextCompat.getColor(
                    context,
                    if (isDarkMode) R.color.dark_key_text_color else R.color.emoji_palette_icons,
                ),
            )

            itemView.setOnClickListener {
                itemClick.invoke(emojiData, displayedEmoji)
            }
            if (emojiData.variants.isNotEmpty()) {
                itemView.setOnLongClickListener { view ->
                    showVariantPopup(view, emojiData, displayedEmoji)
                    true
                }
            } else {
                itemView.setOnLongClickListener(null)
            }
        }
    }

    /**
     * ViewHolder for a category header.
     *
     * @param view The inflated item_emoji_category_title view.
     */
    inner class EmojiCategoryViewHolder(
        view: View,
    ) : RecyclerView.ViewHolder(view) {
        private val emojiCategoryTitle: TextView = view.findViewById(R.id.emoji_category_title)

        fun bindView(category: Item.Category) {
            emojiCategoryTitle.text = categoryHeaders[category.value] ?: category.value
        }
    }

    /**
     * Sealed interface representing items in the emoji list.
     */
    sealed interface Item {
        // A single tappable emoji.
        data class Emoji(
            val emojiData: EmojiData,
        ) : Item

        // A category header row.
        data class Category(
            val value: String,
        ) : Item
    }

    companion object {
        private const val ITEM_TYPE_EMOJI = 0
        private const val ITEM_TYPE_CATEGORY = 1
        private const val POPUP_PADDING_DP = 4f
        private const val POPUP_CORNER_RADIUS_DP = 12f
        private const val POPUP_ELEVATION_DP = 6f
        private const val POPUP_EDGE_MARGIN_DP = 8f
        private const val POPUP_VERTICAL_OFFSET_DP = 4f
        private const val VARIANT_HIGHLIGHT_CORNER_RADIUS_DP = 8f
        private const val VARIANT_HIGHLIGHT_ALPHA = 64
        private const val VARIANT_TEXT_SIZE_SP = 24f
    }
}
