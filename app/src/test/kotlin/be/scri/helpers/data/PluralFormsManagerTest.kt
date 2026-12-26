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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PluralFormsManagerTest {
    private lateinit var fileManager: DatabaseFileManager
    private lateinit var manager: PluralFormsManager

    private fun contractWithNumbers(vararg pairs: NumberPair): DataContract {
        val entry = WordTypeEntry("", "")
        return DataContract(
            nouns =
                Nouns(
                    genders = Genders(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
                    numbers = pairs.mapIndexed { index, pair -> index + 1 to pair }.toMap(),
                ),
            verbs = Verbs(emptyMap()),
            translations =
                Translations(
                    WordType("", entry, entry, entry, entry, entry, entry, entry, entry, entry, entry),
                ),
        )
    }

    private val sampleContract = contractWithNumbers(NumberPair("singular", "plural"))

    private fun createRealDatabase(): SQLiteDatabase {
        val db = SQLiteDatabase.create(null)
        db.execSQL("CREATE TABLE nouns (singular TEXT, plural TEXT)")
        db.execSQL("INSERT INTO nouns (singular, plural) VALUES ('dog', 'dogs')")
        db.execSQL("INSERT INTO nouns (singular, plural) VALUES ('Buch', 'Bücher')")
        db.execSQL("INSERT INTO nouns (singular, plural) VALUES ('information', '')")
        db.execSQL("INSERT INTO nouns (singular, plural) VALUES ('news', NULL)")
        return db
    }

    @Before
    fun setup() {
        fileManager = mockk(relaxed = true)
        every { fileManager.getLanguageDatabase(any()) } answers { createRealDatabase() }
        manager = PluralFormsManager(fileManager)
    }

    @Test
    fun getAllPluralFormsReturnsNonBlankPlurals() {
        val result = manager.getAllPluralForms("EN", sampleContract)

        assertEquals(listOf("dogs", "Bücher"), result)
    }

    @Test
    fun getAllPluralFormsReturnsNullWithoutContract() {
        assertNull(manager.getAllPluralForms("EN", null))
    }

    @Test
    fun getAllPluralFormsSkipsColumnsMissingFromTable() {
        val contract =
            contractWithNumbers(
                NumberPair("singular", "plural"),
                NumberPair("singular", "missingPlural"),
            )

        val result = manager.getAllPluralForms("EN", contract)

        assertEquals(listOf("dogs", "Bücher"), result)
    }

    @Test
    fun getAllPluralFormsReturnsEmptyWhenNoPluralColumnExists() {
        val contract = contractWithNumbers(NumberPair("singular", "missingPlural"))

        val result = manager.getAllPluralForms("EN", contract)

        assertEquals(emptyList<String>(), result)
    }

    @Test
    fun getPluralRepresentationFindsPluralCaseInsensitively() {
        val result = manager.getPluralRepresentation("EN", sampleContract, "DOG")

        assertEquals(mapOf("Dog" to "Dogs"), result)
    }

    @Test
    fun getPluralRepresentationKeepsStoredCasingForLowercaseInput() {
        val result = manager.getPluralRepresentation("DE", sampleContract, "buch")

        assertEquals(mapOf("Buch" to "Bücher"), result)
    }

    @Test
    fun getPluralRepresentationReturnsEmptyForUnknownNoun() {
        val result = manager.getPluralRepresentation("EN", sampleContract, "cat")

        assertTrue(result.isEmpty())
    }

    @Test
    fun getPluralRepresentationReturnsEmptyWhenContractColumnIsMissing() {
        val contract = contractWithNumbers(NumberPair("missingSingular", "plural"))

        val result = manager.getPluralRepresentation("EN", contract, "dog")

        assertTrue(result.isEmpty())
    }

    @Test
    fun getPluralRepresentationReturnsEmptyWithoutContract() {
        assertTrue(manager.getPluralRepresentation("EN", null, "dog").isEmpty())
    }
}
