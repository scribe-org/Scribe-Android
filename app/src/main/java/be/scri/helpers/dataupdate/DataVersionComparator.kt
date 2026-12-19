// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.util.Log
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

/**
 * Compares the saved language-data timestamp with timestamps from `data-version/{lang}`.
 * Values are compared down to the second, so a second publish on the same day is detected.
 * Accepted formats are `yyyy-MM-dd`, `yyyy-MM-dd HH:mm:ss` and ISO-8601 with `T` and an optional offset.
 * Values without an offset are read as UTC, and a date-only value counts as the start of that day.
 * A value that cannot be parsed is not treated as an update.
 */
object DataVersionComparator {
    private const val DATE_LENGTH = 10

    /**
     * Returns true when [serverUpdatedAt] is a later moment than [localUpdatedAt].
     */
    fun isUpdateAvailable(
        localUpdatedAt: String,
        serverUpdatedAt: String?,
    ): Boolean {
        val localTime = parseTimestamp(localUpdatedAt) ?: return false
        val serverTime = parseTimestamp(serverUpdatedAt) ?: return false
        return serverTime.isAfter(localTime)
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
     * Returns the newest timestamp in [serverVersions] exactly as the server sent it, including
     * its time of day, or null when none can be parsed.
     */
    fun latestVersion(serverVersions: Map<String, String?>): String? =
        serverVersions.values
            .filterNotNull()
            .mapNotNull { value -> parseTimestamp(value)?.let { it to value } }
            .maxByOrNull { it.first }
            ?.second

    /**
     * Returns true when [serverUpdatedAt] is later than the date we last notified about.
     * A language that was never notified about, or whose saved date cannot be read, counts as new.
     * A server date that cannot be parsed is not new.
     */
    fun isNewerThanNotified(
        lastNotifiedAt: String?,
        serverUpdatedAt: String?,
    ): Boolean {
        val notifiedTime = parseTimestamp(lastNotifiedAt) ?: return true
        val serverTime = parseTimestamp(serverUpdatedAt) ?: return false
        return serverTime.isAfter(notifiedTime)
    }

    /**
     * Returns true when [value] is a timestamp this comparator can read.
     * Use this before saving a value, so a saved value is always one that later comparisons can parse.
     */
    fun isValid(value: String?): Boolean = parseTimestamp(value) != null

    private fun parseTimestamp(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        val text = value.trim().replace(' ', 'T')
        return try {
            when {
                text.length <= DATE_LENGTH -> LocalDate.parse(text).atStartOfDay().toInstant(ZoneOffset.UTC)
                hasOffset(text) -> OffsetDateTime.parse(text).toInstant()
                else -> LocalDateTime.parse(text).toInstant(ZoneOffset.UTC)
            }
        } catch (e: DateTimeParseException) {
            Log.w(TAG, "Ignoring unparseable data-version date: $value", e)
            null
        }
    }

    private fun hasOffset(text: String): Boolean {
        val time = text.substringAfter('T', "")
        return time.endsWith("Z", ignoreCase = true) || time.contains('+') || time.contains('-')
    }

    private const val TAG = "DataVersionComparator"
}
