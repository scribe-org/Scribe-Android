// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers.data

import DataContract
import android.database.sqlite.SQLiteDatabase
import be.scri.data.remote.SqlIdentifier
import android.database.sqlite.SQLiteException
import android.util.Log
import be.scri.helpers.DatabaseFileManager
import be.scri.helpers.StringUtils.isWordCapitalized

/**
 * Manages and queries plural forms of words from the database.
 * @param fileManager The central manager for database file access.
 */
class PluralFormsManager(
    private val fileManager: DatabaseFileManager,
) {
    /**
     * Retrieves a list of all known plural forms for a given language from the database.
     *
     * @param language The language code (e.g., "EN", "DE") to select the correct database.
     * @param yamlData The data contract, which specifies the names of the columns containing plural forms.
     *
     * @return A [List] of all plural word forms, or `null`
     * if the operation fails or no plural columns are defined.
     */
    fun getAllPluralForms(
        language: String,
        yamlData: DataContract?,
    ): List<String>? =
        yamlData?.nouns?.numbers?.values?.map { it.plural }?.takeIf { it.isNotEmpty() }?.let { pluralForms ->
            fileManager.getLanguageDatabase(language)?.use { db ->
                try {
                    val availableColumns = db.getTableColumns("nouns")
                    val availablePluralForms =
                        pluralForms.filter { column ->
                            availableColumns.any { it.equals(column, ignoreCase = true) }
                        }
                    queryAllPluralForms(db, availablePluralForms)
                } catch (e: SQLiteException) {
                    Log.w("PluralFormsManager", "Unable to load plural forms", e)
                    null
                }
            }
        }

    /**
     * Retrieves the specific plural representation for a single noun.
     *
     * @param language The language code to select the correct database.
     * @param yamlData The data contract, which specifies the singular and plural column names.
     * @param noun The singular noun to find the plural for.
     *
     * @return A [Map] containing the singular noun as the key and
     * its plural form as the value, or an empty map if not found.
     */
    fun getPluralRepresentation(
        language: String,
        yamlData: DataContract?,
        noun: String,
    ): Map<String, String?> =
        yamlData?.nouns?.numbers?.let { numbers ->
            val firstPair = numbers.values.firstOrNull()
            val singularCol = firstPair?.singular
            val pluralCol = firstPair?.plural

            if (singularCol != null && pluralCol != null) {
                val wasCapitalized = isWordCapitalized(noun)
                val lowerNoun = noun.lowercase()

                val result =
                    fileManager.getLanguageDatabase(language)?.use { db ->
                        try {
                            querySpecificPlural(db, singularCol, pluralCol, lowerNoun)
                        } catch (e: SQLiteException) {
                            Log.w("PluralFormsManager", "Unable to look up plural form", e)
                            emptyMap()
                        }
                    } ?: emptyMap()

                if (result.isEmpty()) return emptyMap()

                val (singular, plural) = result.entries.first()

                val singularOut = if (wasCapitalized) singular.replaceFirstChar { it.uppercase() } else singular

                val pluralOut = if (wasCapitalized) plural?.replaceFirstChar { it.uppercase() } else plural

                return mapOf(singularOut to pluralOut)
            } else {
                null
            }
        } ?: emptyMap()

    /**
     * Executes a database query to find the plural form for a specific noun.
     *
     * @param db The SQLite database to query.
     * @param singularCol The name of the column containing singular nouns.
     * @param pluralCol The name of the column containing the corresponding plural nouns.
     * @param noun The specific singular noun to search for.
     *
     * @return A map of the singular noun to its plural, or an empty map if not found.
     */
    private fun querySpecificPlural(
        db: SQLiteDatabase,
        singularCol: String,
        pluralCol: String,
        noun: String,
    ): Map<String, String?> {
        // SQLite treats an unknown double-quoted identifier as a string literal, so check the columns first.
        if (!db.columnExists("nouns", singularCol) || !db.columnExists("nouns", pluralCol)) return emptyMap()

        val singular = SqlIdentifier.quote(singularCol)
        val plural = SqlIdentifier.quote(pluralCol)
        val query = "SELECT $singular, $plural FROM nouns WHERE $singular = ? COLLATE NOCASE"

        return db.rawQuery(query, arrayOf(noun)).use { cursor ->
            if (cursor.moveToFirst()) {
                mapOf(cursor.getString(0) to cursor.getString(1))
            } else {
                emptyMap()
            }
        }
    }

    /**
     * Executes a database query to retrieve all values from all specified plural columns in the `nouns` table.
     *
     * @param db The SQLite database to query.
     * @param pluralColumns A list of column names that contain plural forms.
     *
     * @return A [List] of all plural words found in the specified columns.
     */
    private fun queryAllPluralForms(
        db: SQLiteDatabase,
        pluralColumns: List<String>,
    ): List<String> {
        if (pluralColumns.isEmpty()) return emptyList()

        val result = mutableListOf<String>()
        // SQLite treats an unknown double-quoted identifier as a string literal, so only select existing columns.
        val existingColumns = pluralColumns.filter { db.columnExists("nouns", it) }
        if (existingColumns.isEmpty()) return result

        val columns = existingColumns.joinToString(", ") { SqlIdentifier.quote(it) }
        val query = "SELECT $columns FROM nouns"

        db.rawQuery(query, null).use { cursor ->
            if (!cursor.moveToFirst()) return@use

            do {
                addPluralsFromRow(cursor, existingColumns.indices, result)
            } while (cursor.moveToNext())
        }
        return result
    }

    /**
     * Extracts all non-blank string values from the current cursor row for a given set of columns
     * and adds them to a result list.
     *
     * @param cursor The database cursor, positioned at the desired row.
     * @param columnIndices The range of column indices to read from.
     * @param result The list to which the plural forms will be added.
     */
    private fun addPluralsFromRow(
        cursor: android.database.Cursor,
        columnIndices: IntRange,
        result: MutableList<String>,
    ) {
        for (index in columnIndices) {
            val value = cursor.getString(index)
            if (value?.isNotBlank() == true) {
                result.add(value)
            }
        }
    }
}
