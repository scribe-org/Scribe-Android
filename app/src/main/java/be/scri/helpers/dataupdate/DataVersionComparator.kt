// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.util.Log
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Compares the saved language-data timestamp with dates from `data-version/{lang}`.
 * A value that cannot be parsed is not treated as an update.
 */
object DataVersionComparator {
    private const val DATE_LENGTH = 10

    /**
     * Returns true when [serverUpdatedAt] is a later calendar day than [localUpdatedAt].
     * Both values are compared on their first ten characters (`yyyy-MM-dd`).
     */
    fun isUpdateAvailable(
        localUpdatedAt: String,
        serverUpdatedAt: String?,
    ): Boolean {
        val localDate = parseDate(localUpdatedAt) ?: return false
        val serverDate = parseDate(serverUpdatedAt) ?: return false
        return serverDate.isAfter(localDate)
    }

    /**
     * Returns true when any entry in [serverVersions] is newer than [localUpdatedAt].
     */
    fun anyVersionNewer(
        localUpdatedAt: String,
        serverVersions: Map<String, String?>,
    ): Boolean = serverVersions.values.any { serverDate -> isUpdateAvailable(localUpdatedAt, serverDate) }

    /**
     * Returns only the entries of [serverVersions] whose table is in [tables].
     * A null [tables] keeps every entry, for apps that store all of a language's tables.
     */
    fun versionsForTables(
        serverVersions: Map<String, String?>,
        tables: Set<String>?,
    ): Map<String, String?> = if (tables == null) serverVersions else serverVersions.filterKeys { it in tables }

    /**
     * Returns the latest date in [serverVersions] as `yyyy-MM-dd`, or null when none can be parsed.
     */
    fun latestVersion(serverVersions: Map<String, String?>): String? =
        serverVersions.values
            .mapNotNull { parseDate(it) }
            .maxOrNull()
            ?.toString()

    /**
     * Returns true when [serverUpdatedAt] is later than the date we last notified about.
     * A language that was never notified about, or whose saved date cannot be read, counts as new.
     * A server date that cannot be parsed is not new.
     */
    fun isNewerThanNotified(
        lastNotifiedAt: String?,
        serverUpdatedAt: String?,
    ): Boolean {
        val notifiedDate = parseDate(lastNotifiedAt) ?: return true
        val serverDate = parseDate(serverUpdatedAt) ?: return false
        return serverDate.isAfter(notifiedDate)
    }

    private fun parseDate(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        return try {
            LocalDate.parse(value.take(DATE_LENGTH))
        } catch (e: DateTimeParseException) {
            Log.w(TAG, "Ignoring unparseable data-version date: $value", e)
            null
        }
    }

    private const val TAG = "DataVersionComparator"
}
