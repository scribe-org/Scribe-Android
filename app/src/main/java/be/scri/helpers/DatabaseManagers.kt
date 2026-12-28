// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import DataContract
import android.content.Context
import be.scri.helpers.data.AutoSuggestionDataManager
import be.scri.helpers.data.AutocompletionDataManager
import be.scri.helpers.data.ConjugateDataManager
import be.scri.helpers.data.ContractDataLoader
import be.scri.helpers.data.DeclensionDataManager
import be.scri.helpers.data.EmojiDataManager
import be.scri.helpers.data.GenderDataManager
import be.scri.helpers.data.PluralFormsManager
import be.scri.helpers.data.PrepositionDataManager
import be.scri.helpers.data.TranslationDataManager
import be.scri.helpers.data.getProfanity
import java.io.File

/**
 * The primary entry point for all data-related operations.
 * This class acts as a facade, providing simple access to specialized managers
 * for features like emojis, gender, plurals, and conjugations.
 * @param context The application context.
 */
class DatabaseManagers(
    private val context: Context,
) {
    // Centralized providers for file and contract loading.
    private val fileManager = DatabaseFileManager(context)
    private val contractLoader = ContractDataLoader(context)

    // Specialized data managers, ready for use.
    val emojiManager = EmojiDataManager(fileManager)
    val genderManager = GenderDataManager(fileManager)
    val pluralManager = PluralFormsManager(fileManager)
    val prepositionManager = PrepositionDataManager(fileManager)
    val translationDataManager = TranslationDataManager(context, fileManager)
    val conjugateDataManager = ConjugateDataManager(fileManager)
    val suggestionManager = AutoSuggestionDataManager(fileManager)
    val autocompletionManager = AutocompletionDataManager(fileManager)

    val declensionManager = DeclensionDataManager()

    /**
     * A facade method to load the data contract for a given language.
     * It delegates the loading and parsing logic to the [ContractDataLoader].
     * If the contract is missing, it is downloaded in the background for the next load.
     *
     * @param language The language code (e.g., "DE", "FR") for which to load the contract.
     *
     * @return A [DataContract] object containing the language's structural metadata, or `null`
     * if not found or on error.
     */
    fun getLanguageContract(language: String): DataContract? {
        val contract = contractLoader.loadContract(language)
        if (contract == null) contractLoader.downloadMissingContractInBackground(language)
        return contract
    }

    /**
     * Loads the lowercase profane words for a given language, which are never shown as suggestions.
     *
     * @param language The language code (e.g., "DE", "FR").
     *
     * @return The set of profane words, or an empty set if the language data has none.
     */
    fun getProfanity(language: String): Set<String> = fileManager.getLanguageDatabase(language)?.use { it.getProfanity() } ?: emptySet()

    /** Returns whether the local database contains usable language data tables. */
    fun hasLanguageData(language: String): Boolean = fileManager.getLanguageDatabase(language)?.use { true } ?: false

    /**
     * Returns a key that changes whenever the language's data files change,
     * such as after a data download, a data update or a newly saved contract.
     *
     * @param language The language code (e.g., "DE", "FR").
     *
     * @return A string built from the name, modification time and size of each data file.
     */
    fun getLanguageDataVersion(language: String): String {
        val dbFile = context.getDatabasePath("${language.uppercase()}LanguageData.sqlite")
        val walFile = File(dbFile.path + "-wal")
        val contractFile = contractLoader.contractFile(language)
        return listOf(dbFile, walFile, contractFile).joinToString("|") { "${it.name}:${it.lastModified()}:${it.length()}" }
    }
}
