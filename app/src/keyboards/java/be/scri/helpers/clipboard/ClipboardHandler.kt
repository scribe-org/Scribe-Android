// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.ClipDescription
import android.util.Log
import android.view.View
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.widget.Toast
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

    private var latestClipImage: ClipboardImage? = null

    var hasNewClip: Boolean = false
        internal set

    private lateinit var clipboardMonitor: ClipboardMonitor
    private var clipboardAdapter: ClipboardAdapter? = null
    private val clipboardRepository by lazy {
        clipboardRepositoryOverride ?: ClipboardRepository(ime.imeContext)
    }

    fun initClipboardMonitor() {
        clipboardMonitor =
            ClipboardMonitor(
                context = ime.imeContext,
                onImageClip = ::onClipboardImageChanged,
            ) { text ->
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
        clearClipboardSuggestion()
    }

    fun release() {
        if (this::clipboardMonitor.isInitialized) {
            clipboardMonitor.release()
        }
        clearClipboardSuggestion()
    }

    fun onClipboardSuggestionClicked() {
        val image = latestClipImage
        if (image != null) {
            if (pasteImage(image)) {
                clipboardMonitor.markImageHandled(image)
            } else {
                Toast
                    .makeText(
                        ime.imeContext,
                        R.string.i18n_app_clipboard_image_paste_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        } else {
            latestClipText?.let { text ->
                if (PreferencesHelper.getIsClipboardEnabled(ime.imeContext)) {
                    ime.getInputConnection()?.commitText(text, 1)
                }
            }
        }
        if (this::clipboardMonitor.isInitialized) clipboardMonitor.cancelImageLookup()
        clearClipboardSuggestion()
    }

    fun hideClipboardSuggestionChip() {
        if (this::clipboardMonitor.isInitialized) {
            latestClipImage?.let(clipboardMonitor::markImageHandled)
            clipboardMonitor.cancelImageLookup()
        }
        clearClipboardSuggestion()
    }

    private fun clearClipboardSuggestion() {
        hasNewClip = false
        latestClipText = null
        latestClipImage = null
        if (ime.isUiManagerInitialized) {
            ime.uiManager.hideClipboardSuggestionChip()
        }
    }

    fun onClipboardImageSuggestionDismissed() {
        latestClipImage?.let(clipboardMonitor::markImageHandled)
        latestClipImage = null
        hasNewClip = latestClipText != null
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
                    val textToCommit = ClipboardTips.textFor(ime.imeContext, item.tipKey) ?: item.text
                    ime.getInputConnection()?.commitText(textToCommit, 1)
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
                clipboardRepository.clearUnpinned()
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
            clipboardRepository.seedDefaultClipsIfNeeded(ime.imeContext)
        }
        val items = clipboardRepository.getAllItems()
        clipboardAdapter?.updateItems(items)
        ime.binding.clipboardEmptyText.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        ime.binding.clipboardItemsList.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    /** Checks whether the editor accepts the copied image format. */
    private fun canPasteImage(image: ClipboardImage): Boolean {
        if (!PreferencesHelper.getIsClipboardEnabled(ime.imeContext)) return false

        val supportedMimeTypes =
            ime.getEditorInfo()?.contentMimeTypes ?: return false

        return supportedMimeTypes.any { supportedType ->
            ClipDescription.compareMimeTypes(image.mimeType, supportedType)
        }
    }

    /** Updates the image suggestion when the clipboard content changes. */
    private fun onClipboardImageChanged(image: ClipboardImage?) {
        if (image == null) {
            if (latestClipImage != null) {
                clearClipboardSuggestion()
            }
            return
        }

        // Clear any previous clipboard suggestion before displaying the image.
        clearClipboardSuggestion()

        if (
            canPasteImage(image) &&
            ime.currentState == ScribeState.IDLE &&
            ime.isUiManagerInitialized &&
            ime.binding.keyboardView.visibility == View.VISIBLE
        ) {
            latestClipImage = image
            hasNewClip = true
            ime.uiManager.showClipboardImageSuggestion(image.uri)
        }
    }

    /** Sends the current clipboard image to the focused editor. */
    private fun pasteImage(image: ClipboardImage): Boolean {
        if (!canPasteImage(image) || ime.currentState != ScribeState.IDLE) return false
        // The copied image may have changed or expired since the suggestion appeared.
        if (clipboardMonitor.currentImage() != image) return false

        val inputConnection = ime.getInputConnection() ?: return false

        val contentInfo =
            InputContentInfo(
                image.uri,
                ClipDescription(
                    "Clipboard image",
                    arrayOf(image.mimeType),
                ),
                null,
            )

        return try {
            // Finish composing text before committing rich content.
            inputConnection.finishComposingText()

            // Let the receiving application request temporary URI read permission.
            inputConnection.commitContent(
                contentInfo,
                InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                null,
            )
        } catch (e: SecurityException) {
            Log.w("ClipboardHandler", "Image paste denied (${e.javaClass.simpleName})")
            false
        } catch (e: IllegalArgumentException) {
            Log.w("ClipboardHandler", "Image paste rejected (${e.javaClass.simpleName})")
            false
        }
    }
}
