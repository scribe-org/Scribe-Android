package be.scri.helpers.clipboard

import android.content.Context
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
     *
     * Marks seeding complete in [PreferencesHelper] only after all inserts succeed.
     */
    suspend fun seedDefaultClipsIfNeeded(context: Context = appContext) =
        withContext(Dispatchers.IO) {
            seedMutex.withLock {
                if (PreferencesHelper.getIsClipboardDefaultsSeeded(appContext)) {
                    return@withContext
                }
                if (!PreferencesHelper.getIsClipboardEnabled(appContext)) {
                    return@withContext
                }

                val baseTime = System.currentTimeMillis()
                var allItemsCount = clipboardDao.getAll().size
                ClipboardTips.orderedKeys.forEachIndexed { index, key ->
                    val fallbackText = ClipboardTips.textFor(context, key)
                    if (!fallbackText.isNullOrBlank() && clipboardDao.getByTipKey(key) == null) {
                        if (allItemsCount >= MAX_ITEMS) {
                            val oldestUnpinned = clipboardDao.getOldestUnpinned()
                            if (oldestUnpinned != null) {
                                clipboardDao.deleteById(oldestUnpinned.id)
                                allItemsCount--
                            } else {
                                return@forEachIndexed
                            }
                        }
                        clipboardDao.insert(
                            ClipboardItem(
                                text = fallbackText,
                                timestamp = baseTime - index,
                                isPinned = true,
                                tipKey = key,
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
        if (isPinned) {
            clipboardDao.updatePinnedAndTimestamp(id, false, System.currentTimeMillis())
        } else {
            clipboardDao.updatePinned(id, true)
        }
    }

    suspend fun clearAll() =
        withContext(Dispatchers.IO) {
            clipboardDao.deleteAll()
        }

    suspend fun clearUnpinned() =
        withContext(Dispatchers.IO) {
            clipboardDao.deleteAllUnpinned()
        }
}
