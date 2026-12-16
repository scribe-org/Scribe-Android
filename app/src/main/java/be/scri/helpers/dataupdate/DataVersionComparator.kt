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
 * Compares the saved language-data timestamp with dates from `data-version/{lang}`.
 * A value that cannot be parsed is not treated as an update.
 *
 * Timestamps are compared at full precision, not by calendar day: a second
 * data publish on the same day is still an update (#869). A date-only value
 * (`yyyy-MM-dd`, saved by older versions) counts as the start of that day.
 */
object DataVersionComparator {

    /**
     * Returns true when [serverUpdatedAt] is later than [localUpdatedAt].
     */
    fun isUpdateAvailable(
        localUpdatedAt: String,
        serverUpdatedAt: String?,
    ): Boolean {
        val local = parseTimestamp(localUpdatedAt) ?: return false
        val server = parseTimestamp(serverUpdatedAt) ?: return false
        return server.isAfter(local)
    }

    /**
     * Returns true when any entry in [serverVersions] is newer than [localUpdatedAt].
     */
    fun anyVersionNewer(
        localUpdatedAt: String,
        serverVersions: Map<String, String?>,
    ): Boolean = serverVersions.values.any { serverDate -> isUpdateAvailable(localUpdatedAt, serverDate) }

    /**
     * Returns the latest timestamp in [serverVersions] exactly as the server
     * sent it, or null when none can be parsed. Keeping the full timestamp
     * (instead of truncating to a day) is what lets a second publish on the
     * same day count as newer than the one already notified about.
     */
    fun latestVersion(serverVersions: Map<String, String?>): String? =
        serverVersions.values
            .mapNotNull { value -> parseTimestamp(value)?.let { it to value } }
            .maxByOrNull { it.first }
            ?.second

    /**
     * Returns true when [serverUpdatedAt] is later than the timestamp we last notified about.
     * A language that was never notified about, or whose saved timestamp cannot be read, counts as new.
     * A server timestamp that cannot be parsed is not new.
     */
    fun isNewerThanNotified(
        lastNotifiedAt: String?,
        serverUpdatedAt: String?,
    ): Boolean {
        val notified = parseTimestamp(lastNotifiedAt) ?: return true
        val server = parseTimestamp(serverUpdatedAt) ?: return false
        return server.isAfter(notified)
    }

    private fun parseTimestamp(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        val trimmed = value.trim()
        // Full timestamps first: Instant ("...Z"), then offset date-times,
        // then zone-less date-times (read as UTC, matching the server).
        try {
            return Instant.parse(trimmed)
        } catch (e: DateTimeParseException) {
            // Not an instant; try the next shape.
        }
        try {
            return OffsetDateTime.parse(trimmed).toInstant()
        } catch (e: DateTimeParseException) {
            // Not an offset date-time; try the next shape.
        }
        try {
            return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC)
        } catch (e: DateTimeParseException) {
            // Not a date-time; try a plain date.
        }
        return try {
            LocalDate.parse(trimmed).atStartOfDay(ZoneOffset.UTC).toInstant()
        } catch (e: DateTimeParseException) {
            Log.w(TAG, "Ignoring unparseable data-version date: $value", e)
            null
        }
    }

    private const val TAG = "DataVersionComparator"
}
