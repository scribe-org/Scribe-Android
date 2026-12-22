// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers.data

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

class ContractDataLoaderTest {
    private lateinit var context: Context
    private lateinit var tempFilesDir: File
    private lateinit var loader: ContractDataLoader

    private val sampleJson =
        """
        {
          "nouns": {
            "genders": {
              "canonical": ["gender"],
              "feminines": [],
              "masculines": [],
              "commons": [],
              "neuters": []
            },
            "numbers": {
              "1": {
                "singular": "nominativeSingular",
                "plural": "nominativePlural"
              }
            }
          },
          "verbs": {
            "conjugations": {
              "1": {
                "sectionTitle": "Present",
                "tenses": {
                  "1": {
                    "tenseTitle": "Pr. Simple",
                    "tenseForms": {
                      "1": {
                        "label": "I/you/plural",
                        "value": "simplePresent"
                      }
                    }
                  }
                }
              }
            }
          },
          "translations": {
            "wordType": {
              "sectionTitle": "Word Types",
              "adjective": { "displayValue": "Adjective", "sectionTitle": "Adjectives" },
              "adverb": { "displayValue": "Adverb", "sectionTitle": "Adverbs" },
              "article": { "displayValue": "Article", "sectionTitle": "Articles" },
              "conjunction": { "displayValue": "Conjunction", "sectionTitle": "Conjunctions" },
              "noun": { "displayValue": "Noun", "sectionTitle": "Nouns" },
              "postposition": { "displayValue": "Postposition", "sectionTitle": "Postpositions" },
              "preposition": { "displayValue": "Preposition", "sectionTitle": "Prepositions" },
              "proper_noun": { "displayValue": "Proper Noun", "sectionTitle": "Proper Nouns" },
              "pronoun": { "displayValue": "Pronoun", "sectionTitle": "Pronouns" },
              "verb": { "displayValue": "Verb", "sectionTitle": "Verbs" }
            }
          }
        }
        """.trimIndent()

    private val sampleYaml =
        """
        nouns:
          genders:
            canonical: [gender]
            feminines: []
            masculines: []
            commons: []
            neuters: []
          numbers:
            1:
              singular: nominativeSingular
              plural: nominativePlural
        verbs:
          conjugations:
            1:
              sectionTitle: Present
              tenses:
                1:
                  tenseTitle: Pr. Simple
                  tenseForms:
                    1:
                      label: I/you/plural
                      value: simplePresent
        translations:
          wordType:
            sectionTitle: Word Types
            adjective:
              displayValue: Adjective
              sectionTitle: Adjectives
            adverb:
              displayValue: Adverb
              sectionTitle: Adverbs
            article:
              displayValue: Article
              sectionTitle: Articles
            conjunction:
              displayValue: Conjunction
              sectionTitle: Conjunctions
            noun:
              displayValue: Noun
              sectionTitle: Nouns
            postposition:
              displayValue: Postposition
              sectionTitle: Postpositions
            preposition:
              displayValue: Preposition
              sectionTitle: Prepositions
            proper_noun:
              displayValue: Proper Noun
              sectionTitle: Proper Nouns
            pronoun:
              displayValue: Pronoun
              sectionTitle: Pronouns
            verb:
              displayValue: Verb
              sectionTitle: Verbs
        """.trimIndent()

    @BeforeEach
    fun setup() {
        context = mockk(relaxed = true)
        tempFilesDir =
            java.nio.file.Files
                .createTempDirectory("scribe_test_contracts")
                .toFile()
        every { context.filesDir } returns tempFilesDir
        loader = ContractDataLoader(context)
    }

    @AfterEach
    fun tearDown() {
        tempFilesDir.deleteRecursively()
    }

    @Test
    fun loadContract_fromLocalStorage_parsesSuccessfully() {
        val contractsDir = File(tempFilesDir, "data-contracts")
        contractsDir.mkdirs()
        File(contractsDir, "en.yaml").writeText(sampleYaml)

        val contract = loader.loadContract("EN")

        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
        assertEquals(
            "nominativeSingular",
            contract
                ?.nouns
                ?.numbers
                ?.get(1)
                ?.singular,
        )
        assertEquals(
            "nominativePlural",
            contract
                ?.nouns
                ?.numbers
                ?.get(1)
                ?.plural,
        )
        assertEquals(
            "Present",
            contract
                ?.verbs
                ?.conjugations
                ?.get(1)
                ?.sectionTitle,
        )
        assertEquals("Word Types", contract?.translations?.wordType?.sectionTitle)
    }

    @Test
    fun saveContract_writesFileAndCanBeLoaded() {
        val saved = loader.saveContract("DE", sampleYaml)
        assertTrue(saved)

        val contract = loader.loadContract("DE")
        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
    }

    @Test
    fun loadContract_fileNotFound_returnsNull() {
        val contract = loader.loadContract("NON_EXISTENT")

        assertNull(contract)
    }

    @Test
    fun loadContract_malformedYaml_returnsNull() {
        val contractsDir = File(tempFilesDir, "data-contracts")
        contractsDir.mkdirs()
        File(contractsDir, "en.yaml").writeText("nouns: [invalid: yaml: :")

        val contract = loader.loadContract("EN")

        assertNull(contract)
    }

    @Test
    fun parseContract_validYaml_returnsDataContract() {
        val contract = loader.parseContract(sampleYaml)
        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
    }

    @Test
    fun parseContract_validJson_returnsDataContract() {
        val contract = loader.parseContract(sampleJson)
        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
    }

    @Test
    fun parseContract_invalidYaml_returnsNull() {
        val contract = loader.parseContract("invalid: yaml: [")
        assertNull(contract)
    }

    @Test
    fun loadContract_jsonContent_parsesSuccessfully() {
        val contractsDir = File(tempFilesDir, "data-contracts")
        contractsDir.mkdirs()
        File(contractsDir, "en.yaml").writeText(sampleJson)

        val contract = loader.loadContract("EN")
        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
        assertEquals(
            "nominativeSingular",
            contract
                ?.nouns
                ?.numbers
                ?.get(1)
                ?.singular,
        )
    }

    @Test
    fun saveContract_withJsonContent_savesAsSingleContractFile() {
        val saved = loader.saveContract("ES", sampleJson)
        assertTrue(saved)
        assertEquals(listOf("es.yaml"), File(tempFilesDir, "data-contracts").list()?.toList())

        val contract = loader.loadContract("ES")
        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
    }

    @Test
    fun saveContract_invalidContent_returnsFalseAndDoesNotOverwriteExisting() {
        // Save initial working contract
        val initialSave = loader.saveContract("DE", sampleYaml)
        assertTrue(initialSave)

        // Try to overwrite with malformed content
        val badSave = loader.saveContract("DE", "malformed: [yaml: {")
        assertFalse(badSave)

        // Verify the original contract is untouched and still loads
        val contract = loader.loadContract("DE")
        assertNotNull(contract)
        assertEquals(listOf("gender"), contract?.nouns?.genders?.canonical)
    }

    @Test
    fun saveContract_sqlInjectionInColumnName_returnsFalseAndDoesNotOverwriteExisting() {
        // Save initial working contract
        val initialSave = loader.saveContract("DE", sampleJson)
        assertTrue(initialSave)

        // Payload with SQL injection in column name
        val injectionJson =
            sampleJson.replace("nominativeSingular", "singular_col; DROP TABLE nouns;--")
        val injectionSave = loader.saveContract("DE", injectionJson)
        assertFalse(injectionSave)

        // Verify original contract is preserved
        val contract = loader.loadContract("DE")
        assertNotNull(contract)
        assertEquals(
            "nominativeSingular",
            contract
                ?.nouns
                ?.numbers
                ?.get(1)
                ?.singular,
        )
    }

    @Test
    fun saveContractThenReplaceData_savesContractBeforeReplacingData() {
        assertTrue(loader.saveContract("DE", sampleYaml))

        var contractDuringReplace: String? = null
        val replaced =
            loader.saveContractThenReplaceData("DE", sampleJson) {
                contractDuringReplace = loader.contractFile("DE").readText()
            }

        assertTrue(replaced)
        assertEquals(sampleJson, contractDuringReplace)
        assertEquals(sampleJson, loader.contractFile("DE").readText())
    }

    @Test
    fun saveContractThenReplaceData_whenReplaceFails_restoresPreviousContract() {
        assertTrue(loader.saveContract("DE", sampleYaml))

        assertThrows(IllegalStateException::class.java) {
            loader.saveContractThenReplaceData("DE", sampleJson) { error("sync failed") }
        }

        assertEquals(sampleYaml, loader.contractFile("DE").readText())
    }

    @Test
    fun saveContractThenReplaceData_whenFirstReplaceFails_leavesNoContract() {
        assertThrows(IllegalStateException::class.java) {
            loader.saveContractThenReplaceData("DE", sampleJson) { error("sync failed") }
        }

        assertFalse(loader.contractFile("DE").exists())
    }

    @Test
    fun saveContractThenReplaceData_whenContractCannotBeSaved_keepsData() {
        var replaced = false

        assertFalse(loader.saveContractThenReplaceData("DE", "malformed: [yaml: {") { replaced = true })
        assertFalse(replaced)
    }

    @Test
    fun validateContract_validContract_returnsTrue() {
        val contract = loader.parseContract(sampleJson)
        assertNotNull(contract)
        assertTrue(loader.validateContract(contract!!))
    }

    @Test
    fun validateContract_bracketedAuxiliaryForms_returnsTrue() {
        val germanStyle =
            sampleJson.replace(
                "\"value\": \"simplePresent\"",
                "\"value\": \"{indicativePresentFirstPersonSingular auxiliaryVerb} pastParticiple\"",
            )
        val englishStyle = sampleJson.replace("\"value\": \"simplePresent\"", "\"value\": \"[had been] presentParticiple\"")

        assertTrue(loader.validateContract(loader.parseContract(germanStyle)!!))
        assertTrue(loader.validateContract(loader.parseContract(englishStyle)!!))
    }
}
