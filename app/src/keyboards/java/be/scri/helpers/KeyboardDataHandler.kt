// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import DataContract
import DeclensionNode
import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import be.scri.helpers.LanguageMappingConstants.getLanguageAlias
import be.scri.helpers.data.AutocompletionDataManager
import be.scri.helpers.english.ENInterfaceVariables.ALREADY_PLURAL_MSG

/**
 * Manages database initializations, data contract loading, dictionary queries,
 * translations, plurals, and autocompletion data for the keyboard system.
 */
class KeyboardDataHandler {
    private companion object {
        private const val TAG = "KeyboardDataHandler"
    }

    lateinit var dbManagers: DatabaseManagers
        private set

    lateinit var autocompletionManager: AutocompletionDataManager
        private set

    var dataContract: DataContract? = null
        internal set

    @Volatile
    var profanity: Set<String> = emptySet()
        internal set

    var emojiKeywords: HashMap<String, MutableList<String>>? = null
        internal set

    var emojiMaxKeywordLength: Int = 0
        internal set

    var pluralWords: Set<String>? = null
        internal set

    lateinit var nounKeywords: HashMap<String, List<String>>
        internal set

    lateinit var suggestionWords: HashMap<String, List<String>>
        internal set

    lateinit var caseAnnotation: HashMap<String, MutableList<String>>
        internal set

    var conjugateOutput: Map<String, Map<String, List<Pair<String, String>>>>? = null
        internal set

    var conjugateLabels: Set<String> = emptySet()
        internal set

    var declensions: LinkedHashMap<String, List<DeclensionNode>>? = null
        internal set

    val isInitialized: Boolean
        get() = this::dbManagers.isInitialized

    var hasLanguageData: Boolean = false
        private set

    // Language and data version of the last load, so unchanged data is not reloaded on every field focus.
    private var loadedDataKey: String? = null

    /**
     * Initializes the database managers using the given [context].
     */
    fun initialize(context: Context) = initialize(DatabaseManagers(context))

    /**
     * Initializes the handler with the given [managers]; also used by tests.
     */
    internal fun initialize(managers: DatabaseManagers) {
        dbManagers = managers
        autocompletionManager = dbManagers.autocompletionManager
        loadedDataKey = null
        hasLanguageData = false
    }

    /**
     * Loads dictionary, emoji, plural, gender, preposition, and autocompletion data for [language].
     * Does nothing if this language's data is already loaded and its files have not changed since.
     */
    fun loadLanguageData(language: String) {
        val languageAlias = getLanguageAlias(language)
        val dataKey = "$languageAlias|${dbManagers.getLanguageDataVersion(languageAlias)}"
        if (dataKey == loadedDataKey) return

        hasLanguageData = dbManagers.hasLanguageData(languageAlias)
        dataContract = dbManagers.getLanguageContract(languageAlias)
        profanity = dbManagers.getProfanity(languageAlias)
        emojiKeywords = dbManagers.emojiManager.getEmojiKeywords(languageAlias)
        emojiMaxKeywordLength = dbManagers.emojiManager.maxKeywordLength
        pluralWords =
            dbManagers.pluralManager
                .getAllPluralForms(languageAlias, dataContract)
                ?.map { it.lowercase() }
                ?.toSet()
        nounKeywords = dbManagers.genderManager.findGenderOfWord(languageAlias, dataContract)
        suggestionWords = dbManagers.suggestionManager.getSuggestions(languageAlias, profanity)
        val numbersColumns =
            dataContract
                ?.nouns
                ?.numbers
                ?.values
                ?.flatMap { listOf(it.singular, it.plural) }
                ?.distinct() ?: emptyList()
        autocompletionManager.loadWords(languageAlias, numbersColumns, profanity)
        caseAnnotation = dbManagers.prepositionManager.getCaseAnnotations(languageAlias)

        // Conjugations are looked up when the user conjugates a verb (see CommandHandler).
        conjugateOutput = null
        conjugateLabels = emptySet()
        loadedDataKey = dataKey

        declensions = dbManagers.declensionManager.getDeclensions(dataContract)
    }

    /**
     * Queries autocompletion suggestions for [prefix] up to [limit].
     */
    fun getAutocompletions(
        prefix: String,
        limit: Int = 3,
    ): List<String> =
        try {
            autocompletionManager.getAutocompletions(prefix, limit)
        } catch (e: SQLiteException) {
            Log.e(TAG, "Database error in autocompletion", e)
            emptyList()
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Illegal state in autocompletion", e)
            emptyList()
        }

    /**
     * Retrieves the plural form of [word] for [language].
     */
    fun getPluralRepresentation(
        language: String,
        word: String?,
    ): String? {
        if (word.isNullOrEmpty()) return null
        val langAlias = getLanguageAlias(language)
        val lowercaseWord = word.lowercase()
        if (pluralWords?.contains(lowercaseWord) == true) return ALREADY_PLURAL_MSG
        return dbManagers.pluralManager
            .getPluralRepresentation(langAlias, dataContract, word)
            .values
            .firstOrNull()
    }

    /**
     * Retrieves the translation for [commandBarInput] in [language].
     */
    fun getTranslation(
        language: String,
        commandBarInput: String,
    ): String {
        val sourceDest = dbManagers.translationDataManager.getSourceAndDestinationLanguage(language)
        return dbManagers.translationDataManager.getTranslationDataForAWord(sourceDest, commandBarInput)
    }

    /**
     * Queries conjugate labels and headings for [searchInput] in [language].
     */
    fun queryConjugateData(
        language: String,
        searchInput: String,
    ): Pair<Map<String, Map<String, List<Pair<String, String>>>>?, Set<String>> {
        val languageAlias = getLanguageAlias(language)
        val tempOutput = dbManagers.conjugateDataManager.getStructuredConjugations(languageAlias, dataContract, searchInput)
        val output =
            if (tempOutput?.isEmpty() == true || tempOutput?.values?.all { it.isEmpty() } == true) {
                null
            } else {
                tempOutput
            }
        val labels = dbManagers.conjugateDataManager.extractConjugateHeadings(dataContract, searchInput)
        return Pair(output, labels)
    }
}
