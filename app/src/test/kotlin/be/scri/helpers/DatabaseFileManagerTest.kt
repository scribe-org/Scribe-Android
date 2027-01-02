// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import android.content.res.AssetManager
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseFileManagerTest {
    private lateinit var context: Context
    private lateinit var assets: AssetManager
    private lateinit var manager: DatabaseFileManager
    private lateinit var dbFile: File

    @Before
    fun setUp() {
        val application = ApplicationProvider.getApplicationContext<Context>()
        assets = mockk()
        context = spyk(application)
        every { context.assets } returns assets
        manager = DatabaseFileManager(context)
        dbFile = application.getDatabasePath("TranslationData.sqlite")
    }

    @Test
    fun replacesExistingCopyThatHasNoRecordedAppVersion() {
        dbFile.parentFile?.mkdirs()
        dbFile.writeText("truncated")
        every { assets.open(any()) } answers { validDatabase().inputStream() }

        assertNotNull(manager.getTranslationDatabase())
        assertEquals("SQLite format 3", dbFile.readBytes().decodeToString(0, 15))
    }

    @Test
    fun interruptedCopyLeavesNoPartialDatabase() {
        every { assets.open(any()) } returns
            object : InputStream() {
                override fun read(): Int = throw IOException("interrupted")
            }

        assertNull(manager.getTranslationDatabase())
        assertFalse(dbFile.exists())
        assertFalse(File("${dbFile.path}.tmp").exists())
    }

    @Test
    fun conjugateDatabaseRejectsEmptyTablelessFileAndAcceptsPopulatedSchema() {
        val conjugateFile = context.getDatabasePath("DEConjugateData.sqlite")
        conjugateFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(conjugateFile, null).close()

        assertNull(manager.getConjugateDatabase("de"))
        assertFalse(manager.hasConjugateDatabase("de"))

        SQLiteDatabase.openOrCreateDatabase(conjugateFile, null).use {
            it.execSQL("CREATE TABLE verbs (infinitive TEXT)")
        }

        manager.getConjugateDatabase("de").use { assertNotNull(it) }
        assertTrue(manager.hasConjugateDatabase("de"))
    }

    private fun validDatabase(): ByteArray {
        val file = File.createTempFile("source", ".sqlite")
        file.delete()
        return try {
            SQLiteDatabase.openOrCreateDatabase(file, null).use { it.execSQL("CREATE TABLE english (word TEXT)") }
            file.readBytes()
        } finally {
            file.delete()
        }
    }
}
