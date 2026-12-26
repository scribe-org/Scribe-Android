// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.util.Log
import be.scri.helpers.PreferencesHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ClipboardMonitor(
    private val context: Context,
    private val onImageClip: (ClipboardImage?) -> Unit,
    private val onNewClip: (String) -> Unit,
) {
    private companion object {
        private const val TAG = "ClipboardMonitor"
    }

    private val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val repository = ClipboardRepository(context)
    private val scope = CoroutineScope(Dispatchers.Main)

    private var lastProcessedText: String? = null
    private var lastProcessedTime: Long = 0L
    private val debounceMs = 1000L
    private var isMonitoring = false
    private var imageLookupJob: Job? = null

    // Keep only the last handled clip in memory across input sessions.
    private var lastHandledImage: ClipboardImage? = null

    fun markImageHandled(image: ClipboardImage) {
        lastHandledImage = image
    }

    private val listener =
        ClipboardManager.OnPrimaryClipChangedListener {
            if (isMonitoring) resolveCurrentClip(processText = true)
        }

    fun startMonitoring() {
        isMonitoring = false
        cancelImageLookup()
        try {
            clipboardManager.removePrimaryClipChangedListener(listener)
            clipboardManager.addPrimaryClipChangedListener(listener)
            isMonitoring = true
            // Refresh images copied while the keyboard was closed without adding text to history.
            resolveCurrentClip(processText = false)
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to add primary clip changed listener", e)
        }
    }

    fun stopMonitoring() {
        isMonitoring = false
        cancelImageLookup()
        try {
            clipboardManager.removePrimaryClipChangedListener(listener)
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to remove primary clip changed listener", e)
        }
    }

    fun release() {
        stopMonitoring()
        scope.cancel()
    }

    private fun resolveCurrentClip(processText: Boolean) {
        cancelImageLookup()
        val clip = readCurrentClip()

        if (clip == null) {
            onImageClip(null)
            return
        }

        val uri = clip.getItemAt(0).uri
        if (uri?.scheme != ContentResolver.SCHEME_CONTENT) {
            onImageClip(null)
            if (processText) processTextClip(clip)
            return
        }

        // Clear the previous image while the provider resolves the new clipboard URI.
        onImageClip(null)
        val handled = lastHandledImage
        if (handled?.uri == uri && handled.timestamp == clip.description.timestamp) return

        imageLookupJob =
            scope.launch {
                // A content provider may be slow to respond. Keep this IPC off the UI thread.
                val image = withContext(Dispatchers.IO) { getClipboardImage(clip) }
                if (!isMonitoring) return@launch
                val currentClip = readCurrentClip() ?: return@launch
                if (currentClip.description.timestamp != clip.description.timestamp ||
                    currentClip.getItemAt(0).uri != uri
                ) {
                    return@launch
                }
                onImageClip(image)
                if (image == null && processText) processTextClip(clip)
            }
    }

    private fun processTextClip(clip: ClipData) {
        val text = clip.getItemAt(0).text?.toString() ?: return
        if (text.isBlank()) return

        val now = System.currentTimeMillis()
        if (text == lastProcessedText && now - lastProcessedTime < debounceMs) return
        lastProcessedText = text
        lastProcessedTime = now

        // Notify the UI before starting the asynchronous history write.
        onNewClip(text)

        scope.launch {
            repository.insertItem(text)
        }
    }

    // Reads the current content of the clipboard.
    private fun readCurrentClip(): ClipData? {
        if (!PreferencesHelper.getIsClipboardEnabled(context)) return null

        return try {
            clipboardManager.primaryClip?.takeIf { clip ->
                clip.itemCount > 0 &&
                    clip.description.extras
                        ?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) != true
            }
        } catch (e: SecurityException) {
            Log.w("ClipboardMonitor", "Clipboard access unavailable (${e.javaClass.simpleName})")
            null
        }
    }

    // Extract the image URI and concrete MIME type.
    private fun getClipboardImage(clip: ClipData): ClipboardImage? {
        val uri = clip.getItemAt(0).uri ?: return null

        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null

        val mimeType =
            try {
                context.contentResolver.getType(uri)
                    ?: (0 until clip.description.mimeTypeCount)
                        .map { clip.description.getMimeType(it) }
                        .firstOrNull { it.startsWith("image/") && '*' !in it }
            } catch (e: SecurityException) {
                Log.w("ClipboardMonitor", "Image access unavailable (${e.javaClass.simpleName})")
                return null
            } catch (e: IllegalArgumentException) {
                Log.w("ClipboardMonitor", "Invalid image URI (${e.javaClass.simpleName})")
                return null
            }

        if (mimeType == null || !mimeType.startsWith("image/") || '*' in mimeType) return null

        return ClipboardImage(uri, mimeType, clip.description.timestamp)
    }

    /** Revalidates the clipboard image when the user explicitly requests a paste. */
    fun currentImage(): ClipboardImage? = readCurrentClip()?.let(::getClipboardImage)

    fun cancelImageLookup() {
        imageLookupJob?.cancel()
        imageLookupJob = null
    }
}
