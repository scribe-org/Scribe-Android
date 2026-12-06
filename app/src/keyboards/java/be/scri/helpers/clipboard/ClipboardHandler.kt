// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.view.View
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import be.scri.R
import be.scri.helpers.KeyboardIMEContext
import be.scri.helpers.PreferencesHelper
import be.scri.models.ScribeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Manages in-keyboard clipboard monitoring, suggestion chips, and history panel operations
 * for [KeyboardIMEContext].
 *
 * @property ime The [KeyboardIMEContext] instance this handler is associated with.
 */
class ClipboardHandler internal constructor(
    private val ime: KeyboardIMEContext,
    private val clipboardRepositoryOverride: ClipboardRepository?,
) {
    constructor(ime: KeyboardIMEContext) : this(ime, null)

    var latestClipText: String? = null
        internal set
    var hasNewClip: Boolean = false
        internal set

    private lateinit var clipboardMonitor: ClipboardMonitor
    private var clipboardAdapter: ClipboardAdapter? = null
    private val clipboardRepository by lazy {
        clipboardRepositoryOverride ?: ClipboardRepository(ime.imeContext)
    }

    fun initClipboardMonitor() {
        clipboardMonitor =
            ClipboardMonitor(ime.imeContext) { text ->
                if (!PreferencesHelper.getIsClipboardEnabled(ime.imeContext)) return@ClipboardMonitor
                latestClipText = text
                hasNewClip = true
                if (ime.currentState == ScribeState.IDLE && ime.isUiManagerInitialized) {
                    ime.uiManager.showClipboardSuggestionChip(text)
                }
            }
    }

    fun startMonitoring() {
        if (!PreferencesHelper.getIsClipboardEnabled(ime.imeContext)) {
            hideClipboardSuggestionChip()
            stopMonitoring()
            return
        }
        if (this::clipboardMonitor.isInitialized) {
            clipboardMonitor.startMonitoring()
        }
    }

    fun stopMonitoring() {
        if (this::clipboardMonitor.isInitialized) {
            clipboardMonitor.stopMonitoring()
        }
    }

    fun release() {
        if (this::clipboardMonitor.isInitialized) {
            clipboardMonitor.release()
        }
    }

    fun onClipboardSuggestionClicked() {
        latestClipText?.let { text ->
            ime.getInputConnection()?.commitText(text, 1)
        }
        hideClipboardSuggestionChip()
    }

    fun hideClipboardSuggestionChip() {
        hasNewClip = false
        latestClipText = null
        if (ime.isUiManagerInitialized) {
            ime.uiManager.hideClipboardSuggestionChip()
        }
    }

    fun openClipboardPanel() {
        if (!ime.isUiManagerInitialized) return
        ime.moveToIdleState()
        ime.uiManager.showClipboardPanel()

        val recyclerView = ime.binding.clipboardItemsList

        clipboardAdapter =
            ClipboardAdapter(
                items = emptyList(),
                onItemClick = { item ->
                    ime.getInputConnection()?.commitText(item.text, 1)
                    closeClipboardPanel()
                },
                onItemDelete = { item ->
                    CoroutineScope(Dispatchers.Main).launch {
                        clipboardRepository.deleteItem(item.id)
                        refreshClipboardContent()
                    }
                },
                onItemPinToggle = { item ->
                    CoroutineScope(Dispatchers.Main).launch {
                        clipboardRepository.togglePin(item.id, item.isPinned)
                        refreshClipboardContent()
                    }
                },
                tipTexts = ClipboardRepository.defaultTipTexts(ime.imeContext).toSet(),
                sectionTitles =
                    ClipboardSectionTitles(
                        recent = ime.imeContext.getString(R.string.i18n_app_keyboard_clipboard_section_recent),
                        pinned = ime.imeContext.getString(R.string.i18n_app_keyboard_clipboard_section_pinned),
                        tips = ime.imeContext.getString(R.string.i18n_app_keyboard_clipboard_section_tips),
                    ),
            )
        recyclerView.adapter = clipboardAdapter
        recyclerView.layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        ime.binding.clipboardPanelClose.setOnClickListener { closeClipboardPanel() }
        ime.binding.clipboardClearAll.setOnClickListener {
            CoroutineScope(Dispatchers.Main).launch {
                clipboardRepository.clearAll()
                refreshClipboardContent()
            }
        }

        ime.binding.clipboardTurnOnButton.setOnClickListener {
            ime.binding.clipboardPanelSwitch.isChecked = true
        }

        refreshClipboardPanel()
    }

    fun setClipboardFeatureEnabled(enabled: Boolean) {
        PreferencesHelper.setClipboardEnabled(ime.imeContext, enabled)
        if (!enabled) {
            clearHistoryOnDisable()
            stopMonitoring()
            hideClipboardSuggestionChip()
        } else {
            startMonitoring()
        }
        refreshClipboardPanel()
    }

    fun closeClipboardPanel() {
        if (!ime.isUiManagerInitialized) return
        ime.uiManager.hideClipboardPanel()
    }

    /** Re-applies dark/light styling to an already open clipboard panel (e.g. on keyboard resume). */
    fun refreshTheme() {
        if (!ime.isUiManagerInitialized) return
        ime.uiManager.applyClipboardPanelTheme()
        ime.binding.commandOptionsBar.visibility = View.INVISIBLE
        clipboardAdapter?.notifyDataSetChanged()
    }

    /**
     * Clears stored clipboard history when the clipboard feature is disabled.
     */
    private fun clearHistoryOnDisable() {
        CoroutineScope(Dispatchers.Main).launch {
            clipboardRepository.clearAll()
        }
    }

    fun refreshClipboardPanel() {
        val isEnabled = PreferencesHelper.getIsClipboardEnabled(ime.imeContext)
        val offState = ime.binding.clipboardOffState
        val recyclerView = ime.binding.clipboardItemsList
        val emptyText = ime.binding.clipboardEmptyText
        val clearAll = ime.binding.clipboardClearAll

        ime.binding.clipboardPanelSwitch.setOnCheckedChangeListener(null)
        ime.binding.clipboardPanelSwitch.isChecked = isEnabled
        ime.binding.clipboardPanelSwitch.setOnCheckedChangeListener { _, isChecked ->
            setClipboardFeatureEnabled(isChecked)
        }

        if (!isEnabled) {
            offState.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
            emptyText.visibility = View.GONE
            clearAll.visibility = View.GONE
        } else {
            offState.visibility = View.GONE
            clearAll.visibility = View.VISIBLE
            CoroutineScope(Dispatchers.Main).launch {
                refreshClipboardContent()
            }
        }
    }

    private suspend fun refreshClipboardContent() {
        if (!PreferencesHelper.getIsClipboardEnabled(ime.imeContext)) return
        if (!PreferencesHelper.getIsClipboardDefaultsSeeded(ime.imeContext)) {
            clipboardRepository.seedDefaultClipsIfNeeded(ClipboardRepository.defaultTipTexts(ime.imeContext))
        }
        val items = clipboardRepository.getAllItems()
        clipboardAdapter?.updateItems(items)
        ime.binding.clipboardEmptyText.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        ime.binding.clipboardItemsList.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }
}
