// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers.data

import android.database.sqlite.SQLiteDatabase
import be.scri.helpers.DatabaseFileManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoSuggestionDataManagerTest {
    private val fileManager = mockk<DatabaseFileManager>(relaxed = true)
    private val db = mockk<SQLiteDatabase>(relaxed = true)
    private val manager = AutoSuggestionDataManager(fileManager)

    @Test
    fun getSuggestions_closesDatabase() {
        every { fileManager.getLanguageDatabase("EN") } returns db

        manager.getSuggestions("EN")

        verify { db.close() }
    }

    @Test
    fun getSuggestions_noDatabase_returnsEmptyMap() {
        every { fileManager.getLanguageDatabase("EN") } returns null

        assertTrue(manager.getSuggestions("EN").isEmpty())
    }
}
