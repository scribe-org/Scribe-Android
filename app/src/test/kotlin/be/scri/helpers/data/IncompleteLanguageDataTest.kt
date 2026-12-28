// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.data

import DataContract
import Genders
import Nouns
import NumberPair
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import be.scri.helpers.DatabaseFileManager
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IncompleteLanguageDataTest {
    private lateinit var context: Context
    private lateinit var fileManager: DatabaseFileManager

    private val contract = mockk<DataContract>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        fileManager = DatabaseFileManager(context)
        every { contract.nouns } returns
            Nouns(
                Genders(listOf("gender"), emptyList(), emptyList(), emptyList(), emptyList()),
                mapOf(
                    1 to NumberPair("singular", "plural"),
                    2 to NumberPair("otherSingular", "otherPlural"),
                ),
            )
    }

    @After
    fun tearDown() {
        context.deleteDatabase("ENLanguageData.sqlite")
        context.deleteDatabase("DELanguageData.sqlite")
    }

    @Test
    fun getLanguageDatabase_whenOnlyMetadataExists_returnsNull() {
        // Opening the database before the download has created its tables leaves only metadata.
        createDatabase("CREATE TABLE IF NOT EXISTS android_metadata (locale TEXT)")

        assertNull(fileManager.getLanguageDatabase("EN"))
        assertNull(PluralFormsManager(fileManager).getAllPluralForms("EN", contract))
    }

    @Test
    fun nounLookups_whenNounTableMissing_returnEmptyResults() {
        createDatabase("CREATE TABLE verbs (infinitive TEXT)")

        val pluralManager = PluralFormsManager(fileManager)
        assertEquals(emptyList<String>(), pluralManager.getAllPluralForms("EN", contract))
        assertEquals(emptyMap<String, String?>(), pluralManager.getPluralRepresentation("EN", contract, "cat"))
        assertEquals(emptyMap<String, List<String>>(), GenderDataManager(fileManager).findGenderOfWord("EN", contract))
    }

    @Test
    fun nounLookups_whenSomeContractColumnsMissing_useAvailableColumns() {
        createDatabase(
            "CREATE TABLE nouns (singular TEXT, plural TEXT)",
            "INSERT INTO nouns VALUES ('cat', 'cats')",
        )

        val pluralManager = PluralFormsManager(fileManager)
        assertEquals(listOf("cats"), pluralManager.getAllPluralForms("EN", contract))
        assertEquals(mapOf("cat" to "cats"), pluralManager.getPluralRepresentation("EN", contract, "cat"))

        val autocompleteManager = AutocompletionDataManager(fileManager)
        autocompleteManager.loadWords("EN", listOf("singular", "plural", "otherPlural"))
        assertEquals(listOf("cat", "cats"), autocompleteManager.getAutocompletions("cat"))
    }

    @Test
    fun emojiKeywords_whenWordColumnMissing_returnEmptyResults() {
        createDatabase("CREATE TABLE emojikeywords (emoji_keyword_0 TEXT)")

        val emojiManager = EmojiDataManager(fileManager)
        assertEquals(emptyMap<String, MutableList<String>>(), emojiManager.getEmojiKeywords("EN"))
        assertEquals(0, emojiManager.maxKeywordLength)
    }

    @Test
    fun emojiKeywords_whenSomeEmojiColumnsMissing_useAvailableColumns() {
        createDatabase(
            "CREATE TABLE emoji_keywords (word TEXT, emoji_keyword_1 TEXT)",
            "INSERT INTO emoji_keywords VALUES ('Rocket', '🚀')",
        )

        val emojiManager = EmojiDataManager(fileManager)
        assertEquals(mapOf("rocket" to listOf("🚀")), emojiManager.getEmojiKeywords("EN"))
        assertEquals(6, emojiManager.maxKeywordLength)
    }

    @Test
    fun emojiKeywords_whenEmojiColumnsMissing_resetKeywordLength() {
        createDatabase(
            "CREATE TABLE emojikeywords (word TEXT, emoji_keyword_0 TEXT)",
            "INSERT INTO emojikeywords VALUES ('rocket', '🚀')",
        )
        val emojiManager = EmojiDataManager(fileManager)
        emojiManager.getEmojiKeywords("EN")
        assertEquals(6, emojiManager.maxKeywordLength)

        createDatabase("CREATE TABLE emojikeywords (word TEXT)", "INSERT INTO emojikeywords VALUES ('house')", language = "DE")

        assertEquals(emptyMap<String, MutableList<String>>(), emojiManager.getEmojiKeywords("DE"))
        assertEquals(0, emojiManager.maxKeywordLength)
    }

    @Test
    fun prepositionAnnotations_whenGrammaticalCaseColumnMissing_returnEmptyResults() {
        createDatabase("CREATE TABLE prepositions (preposition TEXT)", language = "DE")

        assertEquals(emptyMap<String, MutableList<String>>(), PrepositionDataManager(fileManager).getCaseAnnotations("DE"))
    }

    @Test
    fun prepositionAnnotations_whenPrepositionColumnMissing_returnEmptyResults() {
        createDatabase("CREATE TABLE prepositions (grammaticalCase TEXT)", language = "DE")

        assertEquals(emptyMap<String, MutableList<String>>(), PrepositionDataManager(fileManager).getCaseAnnotations("DE"))
    }

    @Test
    fun prepositionAnnotations_whenRequiredColumnsExist_returnCases() {
        createDatabase(
            "CREATE TABLE prepositions (preposition TEXT, grammaticalCase TEXT)",
            "INSERT INTO prepositions VALUES ('Mit', 'dative | accusative')",
            language = "DE",
        )

        assertEquals(mapOf("mit" to listOf("dative", "accusative")), PrepositionDataManager(fileManager).getCaseAnnotations("DE"))
    }

    private fun createDatabase(
        vararg statements: String,
        language: String = "EN",
    ) {
        val file = context.getDatabasePath("${language}LanguageData.sqlite")
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            statements.forEach { db.execSQL(it) }
        }
    }
}
