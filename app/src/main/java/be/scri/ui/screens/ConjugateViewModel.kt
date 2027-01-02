// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.scri.helpers.DatabaseFileManager
import be.scri.helpers.data.getInfinitiveColumnName
import be.scri.helpers.data.tableExists
import be.scri.models.ScribeLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Data class representing a search result for a verb.
 */
data class ConjugateSearchResult(
    val verb: String,
    val languageAlias: String,
    /** True when this entry is a static placeholder shown before DB data is available. */
    val isDummy: Boolean = false,
)

/**
 * ViewModel to manage verb search and recently conjugated items on the Conjugate screen.
 */
class ConjugateViewModel internal constructor(
    application: Application,
    private val hasConjugateDatabase: (String) -> Boolean,
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        hasConjugateDatabase = { alias -> DatabaseFileManager(application).hasConjugateDatabase(alias) },
    )

    companion object {
        private const val TAG = "ConjugateViewModel"
        private val SUPPORTED_ALIASES = ScribeLanguage.entries.map { it.isoCode }

        /**
         * Lowercases [query] using [languageAlias]'s locale (so SQLite's ASCII-only `LIKE` matches
         * stored lowercase Cyrillic and accented verbs) and escapes `LIKE` wildcards.
         */
        internal fun buildLikePattern(
            query: String,
            languageAlias: String,
        ): String {
            val normalized = query.lowercase(ConjugationCase.localeFor(languageAlias))
            val escaped =
                normalized
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_")
            return "$escaped%"
        }

        internal fun searchVerbsInDatabase(
            db: SQLiteDatabase,
            alias: String,
            query: String,
        ): List<ConjugateSearchResult> {
            val columnName = db.getInfinitiveColumnName()
            if (columnName == null || !db.tableExists("verbs")) return emptyList()

            val results = mutableListOf<ConjugateSearchResult>()
            db
                .rawQuery(
                    "SELECT DISTINCT $columnName FROM verbs " +
                        "WHERE $columnName LIKE ? ESCAPE '\\' LIMIT 10",
                    arrayOf(buildLikePattern(query, alias)),
                ).use { cursor ->
                    val colIndex = cursor.getColumnIndex(columnName)
                    if (colIndex != -1) {
                        while (cursor.moveToNext()) {
                            val verb = cursor.getString(colIndex)
                            if (!verb.isNullOrBlank()) {
                                results.add(ConjugateSearchResult(verb, alias))
                            }
                        }
                    }
                }
            return results
        }
    }

    private val prefs = application.getSharedPreferences("scribe_conjugate_search_prefs", Context.MODE_PRIVATE)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<ConjugateSearchResult>>(emptyList())
    val searchResults = _searchResults.asStateFlow()

    private val _recentlyConjugated = MutableStateFlow<List<ConjugateSearchResult>>(emptyList())
    val recentlyConjugated = _recentlyConjugated.asStateFlow()

    private val _downloadedLanguages = MutableStateFlow<List<String>>(emptyList())
    val downloadedLanguages = _downloadedLanguages.asStateFlow()

    /**
     * Results shown in the search dropdown.
     * - Blank query → empty
     * - Real DB results → show them
     */
    val displayResults =
        combine(_searchQuery, _searchResults) { query, results ->
            if (query.isBlank()) {
                emptyList()
            } else {
                results
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /**
     * Returns a list of language aliases that have been downloaded (i.e. valid conjugate database exists).
     */
    fun getDownloadedLanguages(): List<String> = SUPPORTED_ALIASES.filter { alias -> hasConjugateDatabase(alias) }

    /**
     * Refreshes [downloadedLanguages] from disk and clears any active search query
     * if no verb data remains downloaded.
     */
    fun refreshDownloadedLanguages() {
        val downloaded = getDownloadedLanguages()
        _downloadedLanguages.value = downloaded
        if (downloaded.isEmpty() && _searchQuery.value.isNotEmpty()) {
            clearSearchQuery()
        }
    }

    /**
     * Formats the list of downloaded languages into a user-friendly display string.
     */
    fun getDownloadedLanguagesFormatted(): String {
        val downloaded = getDownloadedLanguages()
        val names = downloaded.map { getLanguageDisplayName(it) }
        return when {
            names.isEmpty() -> ""
            names.size == 1 -> names.first()
            else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
        }
    }

    init {
        refreshDownloadedLanguages()
        _recentlyConjugated.value = parseRecentlyConjugated(prefs.getString("recently_conjugated_list", null))
    }

    /**
     * Updates the search query and triggers database search if not blank.
     */
    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchResults.value = emptyList()
        } else {
            performSearch(query)
        }
    }

    /**
     * Clears the current search query.
     */
    fun clearSearchQuery() {
        onSearchQueryChanged("")
    }

    private fun performSearch(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val results = mutableListOf<ConjugateSearchResult>()
            val fileManager = DatabaseFileManager(getApplication())

            for (alias in SUPPORTED_ALIASES) {
                val db = fileManager.getConjugateDatabase(alias) ?: continue

                try {
                    results.addAll(searchVerbsInDatabase(db, alias, query))
                } catch (e: android.database.sqlite.SQLiteException) {
                    Log.e(TAG, "Error searching db for $alias", e)
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Error searching db for $alias", e)
                } finally {
                    try {
                        db.close()
                    } catch (e: android.database.sqlite.SQLiteException) {
                        Log.e(TAG, "Error closing db for $alias", e)
                    }
                }
            }

            withContext(Dispatchers.Main) {
                if (_searchQuery.value == query) {
                    val distinctResults = results.distinctBy { it.verb.lowercase() + "_" + it.languageAlias }
                    _searchResults.value =
                        distinctResults.sortedWith(
                            compareBy<ConjugateSearchResult> {
                                if (it.verb.equals(query, ignoreCase = true)) 0 else 1
                            }.thenBy {
                                it.verb.length
                            }.thenBy {
                                it.verb.lowercase()
                            },
                        )
                }
            }
        }
    }

    /**
     * Triggers when a verb is selected. Always persists to recently conjugated
     * (stripping isDummy) so the section shows real user history.
     */
    fun onVerbSelected(result: ConjugateSearchResult) {
        addToRecentlyConjugated(result.copy(isDummy = false))
        clearSearchQuery()
    }

    private fun addToRecentlyConjugated(item: ConjugateSearchResult) {
        val currentList = _recentlyConjugated.value.toMutableList()
        currentList.removeAll { it.verb.equals(item.verb, ignoreCase = true) && it.languageAlias == item.languageAlias }
        currentList.add(0, item)

        val updatedList = currentList.take(15)
        _recentlyConjugated.value = updatedList
        saveRecentlyConjugated(prefs, updatedList)
    }

    /**
     * Removes a single entry from the recently conjugated list and persists the change.
     * Matches by verb (case-insensitive) and language alias so identically spelled verbs
     * in different languages are kept distinct.
     */
    fun removeFromRecentlyConjugated(item: ConjugateSearchResult) {
        val updatedList =
            _recentlyConjugated.value.filterNot {
                it.verb.equals(item.verb, ignoreCase = true) &&
                    it.languageAlias.equals(item.languageAlias, ignoreCase = true)
            }
        if (updatedList.size == _recentlyConjugated.value.size) return
        _recentlyConjugated.value = updatedList
        if (updatedList.isEmpty()) {
            prefs.edit().remove("recently_conjugated_list").apply()
        } else {
            saveRecentlyConjugated(prefs, updatedList)
        }
    }

    /**
     * Clears all items in the recently conjugated list.
     */
    fun clearAllRecentlyConjugated() {
        _recentlyConjugated.value = emptyList()
        prefs.edit().remove("recently_conjugated_list").apply()
    }
}

private fun parseRecentlyConjugated(serialized: String?): List<ConjugateSearchResult> {
    if (serialized.isNullOrBlank()) return emptyList()
    return serialized.split(";").mapNotNull { part ->
        val tokens = part.split(",")
        if (tokens.size == 2) {
            ConjugateSearchResult(tokens[0], tokens[1])
        } else {
            null
        }
    }
}

private fun saveRecentlyConjugated(
    prefs: SharedPreferences,
    list: List<ConjugateSearchResult>,
) {
    val serialized = list.joinToString(";") { "${it.verb},${it.languageAlias}" }
    prefs.edit().putString("recently_conjugated_list", serialized).apply()
}
