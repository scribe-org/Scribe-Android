// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import be.scri.data.model.DataResponse

/**
 * Helper class for managing dynamic SQLite databases for conjugate data (verbs only).
 * It creates only the verbs table and inserts verb data according to the provided DataResponse.
 */
class ConjugateDynamicDbHelper(
    context: Context,
    language: String,
) : SQLiteOpenHelper(context, "${language.uppercase()}ConjugateData.sqlite", null, 1) {
    private val appContext = context.applicationContext ?: context
    private val dbFileName = "${language.uppercase()}ConjugateData.sqlite"

    private companion object {
        private const val TAG = "CONJUGATE_DB"
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Tables are created dynamically via syncConjugateDatabase from API contract.
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        old: Int,
        new: Int,
    ) {
        // Dynamic schema updates are handled via syncConjugateDatabase.
    }

    /**
     * Synchronizes the conjugate database schema and data based on the provided DataResponse.
     * Only creates the verbs table and inserts verb data, ignoring other data types.
     * @param response The data response containing the contract and data to be inserted.
     */
    fun syncConjugateDatabase(response: DataResponse) {
        val existedBeforeSync = appContext.getDatabasePath(dbFileName).exists()
        var syncSucceeded = false
        val db = writableDatabase
        try {
            db.beginTransaction()

            // Check if verbs table exists in the contract
            val verbsColumns = response.contract.fields["verbs"]?.filterKeys { SqlIdentifier.isValid(it) }
            requireStored(
                !verbsColumns.isNullOrEmpty(),
                "No verbs table found in the contract for ${response.language}",
            )

            // Create verbs table
            val colDefinition = verbsColumns.orEmpty().keys.joinToString(", ") { "${SqlIdentifier.quote(it)} TEXT" }
            db.execSQL("DROP TABLE IF EXISTS verbs")
            db.execSQL(
                "CREATE TABLE verbs " +
                    "(id INTEGER PRIMARY KEY AUTOINCREMENT, $colDefinition)",
            )

            // Insert verbs data
            val cv = ContentValues()
            val storedRows =
                response.data["verbs"].orEmpty().count { row ->
                    cv.clear()
                    row.forEach { (key, value) ->
                        if (SqlIdentifier.isValid(key)) {
                            cv.put(key, value?.toString() ?: "")
                        }
                    }
                    db.insert("verbs", null, cv) != -1L
                }
            requireStored(storedRows > 0, "No verb rows were stored for ${response.language}")
            Log.i(TAG, "Successfully synced $storedRows verb records for ${response.language}")

            db.setTransactionSuccessful()
            syncSucceeded = true
        } catch (e: SQLiteException) {
            Log.e(TAG, "Error during conjugate database sync", e)
            throw e
        } finally {
            if (db.inTransaction()) {
                db.endTransaction()
            }
            db.close()
            if (!syncSucceeded && !existedBeforeSync) {
                appContext.deleteDatabase(dbFileName)
            }
        }
    }
}
