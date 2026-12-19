// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.helpers.PreferencesHelper
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: ClipboardDatabase
    private lateinit var repository: ClipboardRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val prefs = context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        prefs
            .edit()
            .clear()
            .commit()
        database =
            Room
                .inMemoryDatabaseBuilder(context, ClipboardDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = ClipboardRepository(context, database.clipboardDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun seedDefaultClipsIfNeeded_seedsOnceAsPinnedItemsInOrder() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, true)
            assertFalse(PreferencesHelper.getIsClipboardDefaultsSeeded(context))

            repository.seedDefaultClipsIfNeeded()
            repository.seedDefaultClipsIfNeeded()

            val items = repository.getAllItems()
            assertEquals(4, items.size)
            assertTrue(items.all { it.isPinned })
            assertEquals(ClipboardTips.orderedKeys, items.map { it.tipKey })
            assertEquals(
                listOf(
                    context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied),
                    context.getString(R.string.i18n_app_keyboard_clipboard_tip_tap),
                    context.getString(R.string.i18n_app_keyboard_clipboard_tip_long_press),
                    context.getString(R.string.i18n_app_keyboard_clipboard_tip_expiry),
                ),
                items.map { it.text },
            )
            assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        }

    @Test
    fun seedDefaultClipsIfNeeded_concurrentCalls_seedsExactlyOnce() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, true)

            listOf(
                async { repository.seedDefaultClipsIfNeeded() },
                async { repository.seedDefaultClipsIfNeeded() },
                async { repository.seedDefaultClipsIfNeeded() },
            ).awaitAll()

            val items = repository.getAllItems()
            assertEquals(4, items.size)
            assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        }

    @Test
    fun seedDefaultClipsIfNeeded_doesNotReseedAfterDeletionOrClearAll() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, true)
            repository.seedDefaultClipsIfNeeded()

            val initial = repository.getAllItems()
            assertEquals(4, initial.size)

            repository.deleteItem(initial.first().id)
            repository.seedDefaultClipsIfNeeded()
            assertEquals(3, repository.getAllItems().size)

            repository.clearAll()
            repository.seedDefaultClipsIfNeeded()
            assertTrue(repository.getAllItems().isEmpty())
            assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        }

    @Test
    fun seedDefaultClipsIfNeeded_doesNotReseedAfterDisableAndEnable() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, true)
            repository.seedDefaultClipsIfNeeded()
            assertEquals(4, repository.getAllItems().size)

            PreferencesHelper.setClipboardEnabled(context, false)
            repository.clearAll()
            assertTrue(repository.getAllItems().isEmpty())

            PreferencesHelper.setClipboardEnabled(context, true)
            repository.seedDefaultClipsIfNeeded()
            assertTrue(repository.getAllItems().isEmpty())
        }

    @Test
    fun seedDefaultClipsIfNeeded_doesNotSeedWhileDisabled_thenSeedsWhenEnabled() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, false)

            repository.seedDefaultClipsIfNeeded()
            assertTrue(repository.getAllItems().isEmpty())
            assertFalse(PreferencesHelper.getIsClipboardDefaultsSeeded(context))

            PreferencesHelper.setClipboardEnabled(context, true)
            repository.seedDefaultClipsIfNeeded()
            assertEquals(4, repository.getAllItems().size)
            assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        }

    @Test
    fun seedDefaultClipsIfNeeded_doesNotSetFlagWhenInsertFails() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, true)
            val failingDao = mockk<ClipboardDao>()
            coEvery { failingDao.getAll() } returns emptyList()
            coEvery { failingDao.getByTipKey(any()) } returns null
            coEvery { failingDao.insert(any()) } throws IllegalStateException("Insert failed")
            val failingRepo = ClipboardRepository(context, failingDao)

            runCatching { failingRepo.seedDefaultClipsIfNeeded() }

            assertFalse(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        }

    @Test
    fun seededDefaults_surviveOneHourExpiryPruning() =
        runBlocking {
            val dao = database.clipboardDao()
            val twoHoursAgo = System.currentTimeMillis() - 7_200_000L
            dao.insert(ClipboardItem(text = "Old pinned tip", timestamp = twoHoursAgo, isPinned = true))
            dao.insert(ClipboardItem(text = "Old unpinned clip", timestamp = twoHoursAgo, isPinned = false))

            val remaining = repository.getAllItems()
            assertEquals(listOf("Old pinned tip"), remaining.map { it.text })
        }

    @Test
    fun migration1To2_preservesExistingRowsWithIsTipFalse() =
        runBlocking {
            val dbName = "migration_1_2_test.db"
            context.deleteDatabase(dbName)

            val callback =
                object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `clipboard_items` " +
                                "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "`text` TEXT NOT NULL, " +
                                "`timestamp` INTEGER NOT NULL, " +
                                "`isPinned` INTEGER NOT NULL)",
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) = Unit
                }
            val config =
                SupportSQLiteOpenHelper.Configuration
                    .builder(context)
                    .name(dbName)
                    .callback(callback)
                    .build()
            val v1Helper = FrameworkSQLiteOpenHelperFactory().create(config)
            val v1Db = v1Helper.writableDatabase
            v1Db.execSQL(
                "INSERT INTO clipboard_items (text, timestamp, isPinned) VALUES ('User pinned', 2000, 1)",
            )
            v1Db.execSQL(
                "INSERT INTO clipboard_items (text, timestamp, isPinned) VALUES ('User recent', 1000, 0)",
            )
            v1Helper.close()

            val migratedDb =
                Room
                    .databaseBuilder(context, ClipboardDatabase::class.java, dbName)
                    .addMigrations(ClipboardDatabase.MIGRATION_1_2)
                    .allowMainThreadQueries()
                    .build()
            try {
                val items = migratedDb.clipboardDao().getAll()
                assertEquals(2, items.size)
                assertTrue(items.all { it.tipKey == null })
                assertEquals(listOf("User pinned", "User recent"), items.map { it.text })
                assertEquals(listOf(true, false), items.map { it.isPinned })
            } finally {
                migratedDb.close()
                context.deleteDatabase(dbName)
            }
        }

    @Test
    fun seedDefaultClipsIfNeeded_when25PinnedItemsExist_skipsTipsAndSetsSeededFlag() =
        runBlocking {
            PreferencesHelper.setClipboardEnabled(context, true)
            val dao = database.clipboardDao()
            repeat(25) { index ->
                dao.insert(
                    ClipboardItem(
                        text = "Pinned item $index",
                        timestamp = 10_000L + index,
                        isPinned = true,
                    ),
                )
            }

            repository.seedDefaultClipsIfNeeded()

            val items = repository.getAllItems()
            assertEquals(25, items.size)
            assertTrue(items.none { it.tipKey != null })
            assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        }

    @Test
    fun togglePin_unpinningOldItem_resetsTimestampAndSurvivesPruning() =
        runBlocking {
            val dao = database.clipboardDao()
            val twoHoursAgo = System.currentTimeMillis() - 7_200_000L
            val id =
                dao.insert(
                    ClipboardItem(
                        text = "Old pinned clip",
                        timestamp = twoHoursAgo,
                        isPinned = true,
                    ),
                )

            repository.togglePin(id, isPinned = true)

            val items = repository.getAllItems()
            assertEquals(1, items.size)
            assertFalse(items.first().isPinned)
            assertTrue(items.first().timestamp > twoHoursAgo)
        }

    @Test
    fun togglePin_pinningItem_preservesOriginalTimestamp() =
        runBlocking {
            val dao = database.clipboardDao()
            val originalTimestamp = System.currentTimeMillis() - 1_800_000L
            val id =
                dao.insert(
                    ClipboardItem(
                        text = "Recent clip",
                        timestamp = originalTimestamp,
                        isPinned = false,
                    ),
                )

            repository.togglePin(id, isPinned = false)

            val items = repository.getAllItems()
            assertEquals(1, items.size)
            assertTrue(items.first().isPinned)
            assertEquals(originalTimestamp, items.first().timestamp)
        }

    @Test
    fun togglePin_unpinningOldSeededTip_survivesPruningAndKeepsTipKey() =
        runBlocking {
            val dao = database.clipboardDao()
            val twoHoursAgo = System.currentTimeMillis() - 7_200_000L
            val id =
                dao.insert(
                    ClipboardItem(
                        text = "Seeded tip",
                        timestamp = twoHoursAgo,
                        isPinned = true,
                        tipKey = ClipboardTips.KEY_COPIED,
                    ),
                )

            repository.togglePin(id, isPinned = true)

            val items = repository.getAllItems()
            assertEquals(1, items.size)
            assertFalse(items.first().isPinned)
            assertEquals(ClipboardTips.KEY_COPIED, items.first().tipKey)
        }

    @Test
    fun clearUnpinned_keepsPinnedAndTipItemsAndDeletesUnpinned() =
        runBlocking {
            val dao = database.clipboardDao()
            dao.insert(ClipboardItem(text = "Pinned clip", timestamp = 3000L, isPinned = true))
            dao.insert(
                ClipboardItem(
                    text = "Pinned tip",
                    timestamp = 2000L,
                    isPinned = true,
                    tipKey = ClipboardTips.KEY_COPIED,
                ),
            )
            dao.insert(ClipboardItem(text = "Unpinned clip", timestamp = 1000L, isPinned = false))

            repository.clearUnpinned()

            val remaining = repository.getAllItems()
            assertEquals(listOf("Pinned clip", "Pinned tip"), remaining.map { it.text })
            assertTrue(remaining.all { it.isPinned })
        }
}
