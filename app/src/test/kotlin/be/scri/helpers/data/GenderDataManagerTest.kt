// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers.data

import DataContract
import Genders
import Nouns
import NumberPair
import Translations
import Verbs
import WordType
import WordTypeEntry
import android.database.sqlite.SQLiteDatabase
import be.scri.helpers.DatabaseFileManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GenderDataManagerTest {
    private lateinit var fileManager: DatabaseFileManager
    private lateinit var manager: GenderDataManager

    private fun contract(
        genders: Genders,
        numbers: Map<Int, NumberPair> = mapOf(1 to NumberPair("noun", "plural")),
    ): DataContract {
        val entry = WordTypeEntry("", "")
        return DataContract(
            nouns = Nouns(genders, numbers),
            verbs = Verbs(emptyMap()),
            translations =
                Translations(
                    WordType("", entry, entry, entry, entry, entry, entry, entry, entry, entry, entry),
                ),
        )
    }

    private fun canonicalContract(genderColumn: String = "gender") = contract(Genders(listOf(genderColumn), emptyList(), emptyList(), emptyList(), emptyList()))

    private fun masculineFeminineContract() = contract(Genders(emptyList(), listOf("feminineNoun"), listOf("masculineNoun"), emptyList(), emptyList()))

    private fun createCanonicalDatabase(): SQLiteDatabase {
        val db = SQLiteDatabase.create(null)
        db.execSQL("CREATE TABLE nouns (noun TEXT, plural TEXT, gender TEXT)")
        db.execSQL("INSERT INTO nouns (noun, plural, gender) VALUES ('Buch', 'Bücher', 'neuter')")
        db.execSQL("INSERT INTO nouns (noun, plural, gender) VALUES ('Schild', 'Schilder', 'masculine | neuter')")
        db.execSQL("INSERT INTO nouns (noun, plural, gender) VALUES ('Leute', 'Leute', NULL)")
        db.execSQL("INSERT INTO nouns (noun, plural, gender) VALUES ('', '', 'feminine')")
        return db
    }

    private fun createMasculineFeminineDatabase(): SQLiteDatabase {
        val db = SQLiteDatabase.create(null)
        db.execSQL("CREATE TABLE nouns (masculineNoun TEXT, feminineNoun TEXT)")
        db.execSQL("INSERT INTO nouns (masculineNoun, feminineNoun) VALUES ('Garçon', 'Fille')")
        db.execSQL("INSERT INTO nouns (masculineNoun, feminineNoun) VALUES ('élève', 'élève')")
        db.execSQL("INSERT INTO nouns (masculineNoun, feminineNoun) VALUES (NULL, 'table')")
        return db
    }

    @Before
    fun setup() {
        fileManager = mockk(relaxed = true)
        manager = GenderDataManager(fileManager)
    }

    @Test
    fun findGenderOfWordReadsCanonicalGenderColumn() {
        every { fileManager.getLanguageDatabase(any()) } answers { createCanonicalDatabase() }

        val result = manager.findGenderOfWord("DE", canonicalContract())

        assertEquals(
            mapOf(
                "buch" to listOf("neuter"),
                "schild" to listOf("masculine", "neuter"),
            ),
            result,
        )
    }

    @Test
    fun findGenderOfWordCombinesMasculineAndFeminineColumns() {
        every { fileManager.getLanguageDatabase(any()) } answers { createMasculineFeminineDatabase() }

        val result = manager.findGenderOfWord("FR", masculineFeminineContract())

        assertEquals(
            mapOf(
                "garçon" to listOf("masculine"),
                "fille" to listOf("feminine"),
                "élève" to listOf("masculine", "feminine"),
                "table" to listOf("feminine"),
            ),
            result,
        )
    }

    @Test
    fun findGenderOfWordReturnsEmptyWhenContractColumnIsMissing() {
        every { fileManager.getLanguageDatabase(any()) } answers { createCanonicalDatabase() }

        val result = manager.findGenderOfWord("DE", canonicalContract(genderColumn = "missingGender"))

        assertTrue(result.isEmpty())
    }

    @Test
    fun findGenderOfWordReturnsEmptyWithoutGenderColumns() {
        every { fileManager.getLanguageDatabase(any()) } answers { createCanonicalDatabase() }
        val noGenders = contract(Genders(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))

        assertTrue(manager.findGenderOfWord("EN", noGenders).isEmpty())
    }

    @Test
    fun findGenderOfWordReturnsEmptyWithoutContract() {
        assertTrue(manager.findGenderOfWord("DE", null).isEmpty())
    }
}
