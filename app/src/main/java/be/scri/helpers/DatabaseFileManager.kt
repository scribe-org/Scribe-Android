// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Manages access to all SQLite database files.
 * Ensures DB files are copied from assets and provides read-only connections.
 *
 * @param context The application context.
 */
class DatabaseFileManager(
    private val context: Context,
) {
    /**
     * Companion object used for logging and shared constants.
     *
     * @see DatabaseFileManager
     */
    companion object {
        private const val TAG = "DatabaseFileManager"
        private const val ASSET_PREFS = "database_asset_prefs"
        private val copyLock = Any()
    }

    /**
     * Retrieves a read-only [SQLiteDatabase] instance for a specific language's data.
     * It handles copying the database from assets if it doesn't exist locally.
     *
     * @param language The language code (e.g., "DE", "FR") used to determine the database filename.
     *
     * @return An open, read-only [SQLiteDatabase] instance, or `null` on failure.
     */
    fun getLanguageDatabase(language: String): SQLiteDatabase? {
        val dbName = "${language.uppercase()}LanguageData.sqlite"
        return openValidatedDatabase(
            dbName = dbName,
            missingMessage = "Database $dbName not found. User needs to download data first",
        )
    }

    /**
     * Retrieves a read-only [SQLiteDatabase] instance for the translation data.
     * It handles copying the database from assets if it doesn't exist locally.
     *
     * @return An open, read-only [SQLiteDatabase] instance, or `null` on failure.
     */
    fun getTranslationDatabase(): SQLiteDatabase? {
        val dbName = "TranslationData.sqlite"
        return getDatabase(dbName, "data/$dbName")
    }

    /**
     * Retrieves a read-only [SQLiteDatabase] instance for conjugate data (verbs only).
     * This database is created specifically for the Conjugate app and contains only verb data.
     *
     * @param language The language code (e.g., "DE", "FR") used to determine the database filename.
     *
     * @return An open, read-only [SQLiteDatabase] instance, or `null` on failure.
     */
    fun getConjugateDatabase(language: String): SQLiteDatabase? {
        val dbName = "${language.uppercase()}ConjugateData.sqlite"
        return openValidatedDatabase(
            dbName = dbName,
            missingMessage = "Conjugate database $dbName not found. User needs to download conjugate data first",
        )
    }

    /**
     * Returns whether a valid, non-empty conjugate database exists for [language].
     */
    fun hasConjugateDatabase(language: String): Boolean = getConjugateDatabase(language)?.use { true } ?: false

    private fun openValidatedDatabase(
        dbName: String,
        missingMessage: String,
    ): SQLiteDatabase? {
        val dbFile = context.getDatabasePath(dbName)

        if (!dbFile.exists()) {
            Log.w(TAG, missingMessage)
            return null
        }

        val db =
            try {
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
            } catch (e: SQLiteException) {
                Log.e(TAG, "Failed to open database $dbName", e)
                return null
            }

        return try {
            // SQLiteOpenHelper creates the file before the language download commits its tables.
            val hasDataTables =
                db
                    .rawQuery(
                        "SELECT 1 FROM sqlite_master WHERE type = 'table' " +
                            "AND name NOT IN ('android_metadata', 'sqlite_sequence') LIMIT 1",
                        null,
                    ).use { it.moveToFirst() }

            if (hasDataTables) {
                db
            } else {
                db.close()
                null
            }
        } catch (e: SQLiteException) {
            db.close()
            Log.e(TAG, "Failed to read schema for $dbName", e)
            null
        }
    }

    /**
     * A generic function to get a database. It ensures the database file exists in the app's
     * private storage (copying it from assets if necessary) and then opens a read-only connection.
     *
     * @param dbName The filename of the database (e.g., "ENLanguageData.sqlite").
     * @param assetPath The path to the database file within the app's assets folder
     * (e.g., "data/ENLanguageData.sqlite").
     *
     * @return An open, read-only [SQLiteDatabase], or `null` if copying or opening fails.
     */
    private fun getDatabase(
        dbName: String,
        assetPath: String,
    ): SQLiteDatabase? {
        val dbFile = context.getDatabasePath(dbName)

        synchronized(copyLock) {
            val prefs = context.getSharedPreferences(ASSET_PREFS, Context.MODE_PRIVATE)
            val appUpdateTime = getAppLastUpdateTime()
            if (!dbFile.exists() || prefs.getLong(dbName, -1L) != appUpdateTime) {
                if (copyDatabaseFromAssets(dbFile, assetPath)) {
                    prefs.edit().putLong(dbName, appUpdateTime).apply()
                } else if (!dbFile.exists()) {
                    return null
                }
            }
        }

        // At this point, the file should exist. Attempt to open it.
        return try {
            SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        } catch (e: SQLiteException) {
            Log.e(TAG, "Failed to open database $dbName", e)
            null
        }
    }

    /**
     * Copies a database file from the app's assets folder to its internal database directory.
     * This is called when a database is accessed for the first time.
     *
     * @param dbFile The destination [File] in the app's database directory.
     * @param assetPath The path to the source file within the assets folder.
     *
     * @return true if the copy was successful, false otherwise.
     */
    private fun copyDatabaseFromAssets(
        dbFile: File,
        assetPath: String,
    ): Boolean {
        val tempFile = File("${dbFile.path}.tmp")
        return try {
            dbFile.parentFile?.mkdirs()

            context.assets.open(assetPath).use { inputStream ->
                FileOutputStream(tempFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                    outputStream.fd.sync()
                }
            }
            replaceFile(tempFile, dbFile)
            Log.i(TAG, "Database copied from assets to ${dbFile.path}")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Error copying database from assets to ${dbFile.path}", e)
            false
        } finally {
            tempFile.delete()
        }
    }

    private fun replaceFile(
        source: File,
        target: File,
    ) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (e: AtomicMoveNotSupportedException) {
            Log.w(TAG, "Atomic move not supported for ${target.path}", e)
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun getAppLastUpdateTime(): Long =
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Could not read the app update time", e)
            0L
        }
}
