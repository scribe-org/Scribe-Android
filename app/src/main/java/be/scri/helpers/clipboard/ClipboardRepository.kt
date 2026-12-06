package be.scri.helpers.clipboard

import android.content.Context
import be.scri.R
import be.scri.helpers.PreferencesHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ClipboardRepository internal constructor(
    private val appContext: Context,
    private val clipboardDao: ClipboardDao,
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext ?: context,
        clipboardDao = ClipboardDatabase.getDatabase(context).clipboardDao(),
    )

    companion object {
        private const val MAX_ITEMS = 25
        private val seedMutex = Mutex()

        /**
         * Returns the localized onboarding tip strings used for initial clipboard seeding.
         */
        fun defaultTipTexts(context: Context): List<String> =
            listOf(
                context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied),
                context.getString(R.string.i18n_app_keyboard_clipboard_tip_tap),
                context.getString(R.string.i18n_app_keyboard_clipboard_tip_long_press),
                context.getString(R.string.i18n_app_keyboard_clipboard_tip_expiry),
            )

        suspend fun clearHistoryOnDisable(context: Context) {
            ClipboardRepository(context).clearAll()
        }
    }

    private suspend fun pruneExpiredItems() {
        val oneHourAgo = System.currentTimeMillis() - 3600000L
        clipboardDao.deleteExpired(oneHourAgo)
    }

    suspend fun getAllItems(): List<ClipboardItem> =
        withContext(Dispatchers.IO) {
            pruneExpiredItems()
            clipboardDao.getAll()
        }

    /**
     * Seeds the default onboarding clipboard tips once on first use when the clipboard is enabled.
     */
    suspend fun seedDefaultClipsIfNeeded() {
        if (PreferencesHelper.getIsClipboardDefaultsSeeded(appContext)) return
        if (!PreferencesHelper.getIsClipboardEnabled(appContext)) return
        seedDefaultClipsIfNeeded(defaultClips = defaultTipTexts(appContext))
    }

    /**
     * Seeds the given [defaultClips] as pinned items once when the clipboard is enabled.
     *
     * Marks seeding complete in [PreferencesHelper] only after all inserts succeed.
     */
    suspend fun seedDefaultClipsIfNeeded(defaultClips: List<String>) =
        withContext(Dispatchers.IO) {
            seedMutex.withLock {
                if (PreferencesHelper.getIsClipboardDefaultsSeeded(appContext)) {
                    return@withContext
                }
                if (!PreferencesHelper.getIsClipboardEnabled(appContext)) {
                    return@withContext
                }

                val nonBlankClips = defaultClips.filter { it.isNotBlank() }
                if (nonBlankClips.isEmpty()) {
                    return@withContext
                }

                val baseTime = System.currentTimeMillis()
                var allItemsCount = clipboardDao.getAll().size
                nonBlankClips.forEachIndexed { index, clipText ->
                    val existing = clipboardDao.getByText(clipText)
                    if (existing == null) {
                        if (allItemsCount >= MAX_ITEMS) {
                            val oldestUnpinned = clipboardDao.getOldestUnpinned()
                            if (oldestUnpinned != null) {
                                clipboardDao.deleteById(oldestUnpinned.id)
                                allItemsCount--
                            }
                        }
                        clipboardDao.insert(
                            ClipboardItem(
                                text = clipText,
                                timestamp = baseTime - index,
                                isPinned = true,
                            ),
                        )
                        allItemsCount++
                    }
                }

                PreferencesHelper.setClipboardDefaultsSeeded(appContext, true)
            }
        }

    suspend fun insertItem(text: String): Long =
        withContext(Dispatchers.IO) {
            pruneExpiredItems()
            if (text.isBlank()) return@withContext -1L

            val existing = clipboardDao.getByText(text)
            if (existing != null) {
                clipboardDao.updateTimestamp(existing.id, System.currentTimeMillis())
                return@withContext existing.id
            }

            val allItems = clipboardDao.getAll()
            if (allItems.size >= MAX_ITEMS) {
                val oldestUnpinned = clipboardDao.getOldestUnpinned()
                if (oldestUnpinned != null) {
                    clipboardDao.deleteById(oldestUnpinned.id)
                }
            }

            val newItem = ClipboardItem(text = text)
            clipboardDao.insert(newItem)
        }

    suspend fun deleteItem(id: Long) =
        withContext(Dispatchers.IO) {
            clipboardDao.deleteById(id)
        }

    suspend fun togglePin(
        id: Long,
        isPinned: Boolean,
    ) = withContext(Dispatchers.IO) {
        clipboardDao.updatePinned(id, !isPinned)
    }

    suspend fun clearAll() =
        withContext(Dispatchers.IO) {
            clipboardDao.deleteAll()
        }
}
