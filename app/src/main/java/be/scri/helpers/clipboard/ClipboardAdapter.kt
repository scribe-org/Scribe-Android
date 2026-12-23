package be.scri.helpers.clipboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import be.scri.R
import be.scri.helpers.PreferencesHelper.getIsDarkModeOrNot
import be.scri.ui.theme.scribeColorInt

data class ClipboardSectionTitles(
    val recent: String = "Recent",
    val pinned: String = "Pinned",
    val tips: String = "Tips",
)

class ClipboardAdapter(
    items: List<ClipboardItem>,
    private val onItemClick: (ClipboardItem) -> Unit,
    private val onItemDelete: (ClipboardItem) -> Unit,
    private val onItemPinToggle: (ClipboardItem) -> Unit,
    private val sectionTitles: ClipboardSectionTitles = ClipboardSectionTitles(),
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private sealed class ClipboardListEntry {
        data class Header(
            val title: String,
        ) : ClipboardListEntry()

        data class Clip(
            val item: ClipboardItem,
        ) : ClipboardListEntry()
    }

    class HeaderViewHolder(
        view: View,
    ) : RecyclerView.ViewHolder(view) {
        val titleText: TextView = view.findViewById(R.id.clipboard_section_title)
    }

    class ViewHolder(
        view: View,
    ) : RecyclerView.ViewHolder(view) {
        val clipText: TextView = view.findViewById(R.id.clip_text)
        val pinIcon: ImageView = view.findViewById(R.id.pin_icon)
        val pinnedBadge: ImageView = view.findViewById(R.id.pinned_badge)
    }

    companion object {
        internal const val VIEW_TYPE_HEADER = 0
        internal const val VIEW_TYPE_CLIP = 1
    }

    private var entries: List<ClipboardListEntry> = buildEntries(items)

    override fun getItemViewType(position: Int): Int =
        when (entries[position]) {
            is ClipboardListEntry.Header -> VIEW_TYPE_HEADER
            is ClipboardListEntry.Clip -> VIEW_TYPE_CLIP
        }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): RecyclerView.ViewHolder =
        if (viewType == VIEW_TYPE_HEADER) {
            val view =
                LayoutInflater
                    .from(parent.context)
                    .inflate(R.layout.clipboard_section_header, parent, false)
            HeaderViewHolder(view)
        } else {
            val view =
                LayoutInflater
                    .from(parent.context)
                    .inflate(R.layout.clipboard_item, parent, false)
            ViewHolder(view)
        }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
    ) {
        when (val entry = entries[position]) {
            is ClipboardListEntry.Header -> bindHeader(holder as HeaderViewHolder, entry)
            is ClipboardListEntry.Clip -> bindClip(holder as ViewHolder, entry.item)
        }
    }

    private fun bindHeader(
        holder: HeaderViewHolder,
        entry: ClipboardListEntry.Header,
    ) {
        val context = holder.itemView.context
        val isDarkMode = getIsDarkModeOrNot(context)
        val headerColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.hint_white else R.color.hint_black,
            )
        holder.titleText.text = entry.title
        holder.titleText.setTextColor(headerColor)
        val params = holder.itemView.layoutParams
        if (params is StaggeredGridLayoutManager.LayoutParams) {
            params.isFullSpan = true
        }
    }

    private fun bindClip(
        holder: ViewHolder,
        item: ClipboardItem,
    ) {
        val params = holder.itemView.layoutParams
        if (params is StaggeredGridLayoutManager.LayoutParams) {
            params.isFullSpan = false
        }

        val context = holder.itemView.context
        holder.clipText.text = ClipboardTips.textFor(context, item.tipKey) ?: item.text
        holder.pinIcon.visibility = View.VISIBLE

        val isDarkMode = getIsDarkModeOrNot(context)
        val cardColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_key_color else R.color.white,
            )
        val textColor = if (isDarkMode) Color.WHITE else Color.BLACK
        holder.itemView.backgroundTintList = ColorStateList.valueOf(cardColor)
        holder.clipText.setTextColor(textColor)

        if (item.isPinned) {
            holder.pinnedBadge.visibility = View.VISIBLE
            holder.itemView.foreground =
                ContextCompat.getDrawable(context, R.drawable.clipboard_item_pinned_border)
        } else {
            holder.pinnedBadge.visibility = View.GONE
            holder.itemView.foreground = null
        }

        holder.itemView.setOnClickListener {
            onItemClick(item)
        }

        holder.itemView.setOnLongClickListener { view ->
            showClipOptionsPopup(view, item)
            true
        }
    }

    private fun showClipOptionsPopup(
        anchor: View,
        item: ClipboardItem,
    ) {
        val context: Context = anchor.context
        val isDarkMode = getIsDarkModeOrNot(context)
        val popupView =
            LayoutInflater
                .from(context)
                .inflate(R.layout.clipboard_item_popup, null)

        val popupCard = popupView.findViewById<View>(R.id.clipboard_popup_card)
        val bgColor =
            ContextCompat.getColor(
                context,
                if (isDarkMode) R.color.dark_key_color else R.color.white,
            )
        val strokeColor =
            if (isDarkMode) {
                ContextCompat.getColor(context, R.color.light_grey_stroke)
            } else {
                ContextCompat.getColor(context, R.color.light_cmd_bar_border_color)
            }
        val strokeWidth = context.resources.getDimensionPixelSize(R.dimen.shape_border_width)
        val cardBg = popupCard.background?.mutate() as? GradientDrawable
        if (cardBg != null) {
            cardBg.setColor(bgColor)
            cardBg.setStroke(strokeWidth, strokeColor)
            popupCard.background = cardBg
        }

        val pinAction = popupView.findViewById<TextView>(R.id.clipboard_popup_pin)
        val deleteAction = popupView.findViewById<TextView>(R.id.clipboard_popup_delete)
        pinAction.setText(
            if (item.isPinned) {
                R.string.i18n_app_clipboard_unpin
            } else {
                R.string.i18n_app_clipboard_pin
            },
        )
        val pinColor = if (isDarkMode) Color.WHITE else Color.BLACK
        val deleteColor = context.scribeColorInt(R.color.scribe_delete, dark = isDarkMode)
        pinAction.setTextColor(pinColor)
        deleteAction.setTextColor(deleteColor)
        setStartIcon(pinAction, R.drawable.ic_pin_vector, pinColor)
        setStartIcon(deleteAction, R.drawable.trash, deleteColor)

        val popupWindow =
            PopupWindow(
                popupView,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true,
            ).apply {
                isOutsideTouchable = true
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }

        pinAction.setOnClickListener {
            popupWindow.dismiss()
            onItemPinToggle(item)
        }
        deleteAction.setOnClickListener {
            popupWindow.dismiss()
            onItemDelete(item)
        }

        popupWindow.showAsDropDown(anchor, 0, 0)
    }

    private fun setStartIcon(
        view: TextView,
        @DrawableRes iconRes: Int,
        @ColorInt color: Int,
    ) {
        val icon = ContextCompat.getDrawable(view.context, iconRes)?.mutate() ?: return
        val size = view.resources.getDimensionPixelSize(R.dimen.clipboard_popup_icon_size)
        icon.setBounds(0, 0, size, size)
        icon.setTint(color)
        view.setCompoundDrawablesRelative(icon, null, null, null)
    }

    override fun getItemCount(): Int = entries.size

    fun updateItems(newItems: List<ClipboardItem>) {
        entries = buildEntries(newItems)
        notifyDataSetChanged()
    }

    private fun buildEntries(sourceItems: List<ClipboardItem>): List<ClipboardListEntry> {
        if (sourceItems.isEmpty()) return emptyList()

        val recentClips = sourceItems.filter { !it.isPinned }
        val pinnedUserClips = sourceItems.filter { it.isPinned && it.tipKey == null }
        val tipClips = sourceItems.filter { it.tipKey != null && it.isPinned }

        val result = mutableListOf<ClipboardListEntry>()
        if (recentClips.isNotEmpty()) {
            result.add(ClipboardListEntry.Header(sectionTitles.recent))
            recentClips.forEach { result.add(ClipboardListEntry.Clip(it)) }
        }
        if (pinnedUserClips.isNotEmpty()) {
            result.add(ClipboardListEntry.Header(sectionTitles.pinned))
            pinnedUserClips.forEach { result.add(ClipboardListEntry.Clip(it)) }
        }
        if (tipClips.isNotEmpty()) {
            result.add(ClipboardListEntry.Header(sectionTitles.tips))
            tipClips.forEach { result.add(ClipboardListEntry.Clip(it)) }
        }
        return result
    }
}
