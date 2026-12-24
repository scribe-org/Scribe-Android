// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers.data

import DataContract
import Nouns
import NumberPair
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import be.scri.helpers.DatabaseFileManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PluralFormsManagerTest {
    @Test
    fun testPluralCommandGeneratesCorrectOutput() {
        // Arrange
        val testWord = "cat"
        val expectedResult = mapOf("cat" to "cats")

        val mockDatabaseFileManager = mockk<DatabaseFileManager>()
        val mockDatabase = mockk<SQLiteDatabase>()
        val mockDataContract = mockk<DataContract>()
        val mockNouns = mockk<Nouns>()
        val mockCursor = mockk<Cursor>(relaxed = true)

        every { mockDatabaseFileManager.getLanguageDatabase("EN") } returns mockDatabase
        every { mockDataContract.nouns } returns mockNouns
        every { mockNouns.numbers } returns mapOf(1 to NumberPair("singular", "plural"))

        // Mock: PRAGMA table_info(nouns) lists the "singular" and "plural" columns.
        every { mockDatabase.rawQuery("PRAGMA table_info(nouns)", null) } answers {
            mockk<Cursor>(relaxed = true) {
                every { moveToFirst() } returns true
                every { getColumnIndex("name") } returns 0
                every { getString(0) } returnsMany listOf("singular", "plural")
                every { moveToNext() } returnsMany listOf(true, false)
            }
        }
        every {
            mockDatabase.rawQuery(
                "SELECT \"singular\", \"plural\" FROM nouns WHERE \"singular\" = ? COLLATE NOCASE",
                arrayOf(testWord),
            )
        } returns mockCursor

        // Mock: cursor behavior
        every { mockDatabase.close() } returns Unit
        every { mockCursor.moveToFirst() } returns true
        every { mockCursor.getColumnIndex("singular") } returns 0
        every { mockCursor.getString(0) } returns "cat"
        every { mockCursor.getColumnIndex("plural") } returns 1
        every { mockCursor.getString(1) } returns "cats"

        // Act
        val pluralManager = PluralFormsManager(mockDatabaseFileManager)
        val result = pluralManager.getPluralRepresentation("EN", mockDataContract, testWord)

        // Assert
        assertEquals(expectedResult, result)
    }
}
