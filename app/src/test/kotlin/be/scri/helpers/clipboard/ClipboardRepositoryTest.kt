// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.Context
import androidx.room.Room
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
            coEvery { failingDao.getByText(any()) } returns null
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
}
