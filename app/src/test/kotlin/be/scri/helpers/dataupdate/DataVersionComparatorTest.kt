// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DataVersionComparatorTest {
    @Test
    fun newerDayIsAnUpdate() {
        assertTrue(DataVersionComparator.isUpdateAvailable("2024-01-01", "2024-01-02"))
    }

    @Test
    fun sameDayLaterTimeIsAnUpdate() {
        assertTrue(DataVersionComparator.isUpdateAvailable("2024-01-01T01:00:00Z", "2024-01-01T23:59:59Z"))
        assertTrue(DataVersionComparator.isUpdateAvailable("2026-12-14 02:40:56", "2026-12-14 23:50:39"))
    }

    @Test
    fun sameDayEarlierOrEqualTimeIsNotAnUpdate() {
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01T23:59:59Z", "2024-01-01T01:00:00Z"))
        assertFalse(DataVersionComparator.isUpdateAvailable("2026-12-14 23:50:39", "2026-12-14 23:50:39"))
    }

    @Test
    fun spaceSeparatedAndIsoTimestampsCompareEqually() {
        assertFalse(DataVersionComparator.isUpdateAvailable("2026-12-14 23:50:39", "2026-12-14T23:50:39Z"))
        assertTrue(DataVersionComparator.isUpdateAvailable("2026-12-14", "2026-12-14 00:00:01"))
    }

    @Test
    fun olderDayIsNotAnUpdate() {
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-06-01", "2024-01-01"))
    }

    @Test
    fun nullBlankAndUnparseableServerDatesAreNotUpdates() {
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01", null))
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01", ""))
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01", "not-a-date"))
        assertFalse(DataVersionComparator.isUpdateAvailable("not-a-date", "2024-06-01"))
        // Unparseable values are ignored rather than thrown, including in a mixed version map.
        assertFalse(
            DataVersionComparator.anyVersionNewer(
                "2024-01-01",
                mapOf("verbs" to "not-a-date", "nouns" to "2024-01-01"),
            ),
        )
    }

    @Test
    fun oneNewerEntryInAMixedMapIsAnUpdate() {
        val versions =
            mapOf(
                "nouns" to "2024-01-01",
                "verbs" to null,
                "emoji" to "yesterday",
                "prepositions" to "2024-08-01",
            )
        assertTrue(DataVersionComparator.anyVersionNewer("2024-02-01", versions))
    }

    @Test
    fun latestVersionPicksTheNewestParsableTimestamp() {
        val versions = mapOf("nouns" to "2024-01-01", "verbs" to "2024-08-01T10:00:00Z", "emoji" to "x", "a" to null)
        assertEquals("2024-08-01T10:00:00Z", DataVersionComparator.latestVersion(versions))
    }

    @Test
    fun latestVersionKeepsTheTimeWhenTwoEntriesShareADay() {
        val versions = mapOf("nouns" to "2026-12-14 02:40:56", "profanity" to "2026-12-14 23:50:39")
        assertEquals("2026-12-14 23:50:39", DataVersionComparator.latestVersion(versions))
    }

    @Test
    fun latestVersionIsNullWithoutAParsableDate() {
        assertNull(DataVersionComparator.latestVersion(mapOf("nouns" to null, "verbs" to "x")))
        assertNull(DataVersionComparator.latestVersion(emptyMap()))
    }

    @Test
    fun neverNotifiedOrUnreadableSavedDateCountsAsNew() {
        assertTrue(DataVersionComparator.isNewerThanNotified(null, "2024-01-01"))
        assertTrue(DataVersionComparator.isNewerThanNotified("garbage", "2024-01-01"))
    }

    @Test
    fun onlyALaterServerDateIsNewerThanTheNotifiedOne() {
        assertTrue(DataVersionComparator.isNewerThanNotified("2024-01-01", "2024-01-02"))
        assertTrue(DataVersionComparator.isNewerThanNotified("2024-01-01", "2024-01-01T23:00:00Z"))
        assertFalse(DataVersionComparator.isNewerThanNotified("2024-01-01T23:00:00Z", "2024-01-01T23:00:00Z"))
        assertFalse(DataVersionComparator.isNewerThanNotified("2024-06-01", "2024-01-01"))
        assertFalse(DataVersionComparator.isNewerThanNotified("2024-01-01", null))
    }

    @Test
    fun mapWithNoNewerEntryIsNotAnUpdate() {
        val versions = mapOf("nouns" to "2024-01-01", "verbs" to null)
        assertFalse(DataVersionComparator.anyVersionNewer("2024-06-01", versions))
    }

    @Test
    fun versionsForTablesKeepsOnlyTheNamedTables() {
        val versions = mapOf("nouns" to "2025-01-01", "verbs" to "2024-01-01", "emoji" to null)
        assertEquals(mapOf("verbs" to "2024-01-01"), DataVersionComparator.versionsForTables(versions, setOf("verbs")))
    }

    @Test
    fun versionsForTablesWithNullKeepsEveryTable() {
        val versions = mapOf("nouns" to "2025-01-01", "verbs" to "2024-01-01")
        assertEquals(versions, DataVersionComparator.versionsForTables(versions, null))
    }

    @Test
    fun savedLatestVersionIsNotAnUpdateRightAfterDownload() {
        val versions = mapOf("nouns" to "2026-12-09 02:40:56", "profanity" to "2026-12-14 23:50:39")
        val saved = DataVersionComparator.latestVersion(versions)!!
        assertFalse(DataVersionComparator.anyVersionNewer(saved, versions))
    }

    @Test
    fun isValidAcceptsSupportedFormats() {
        assertTrue(DataVersionComparator.isValid("2026-12-14"))
        assertTrue(DataVersionComparator.isValid("2026-12-14 23:50:39"))
        assertTrue(DataVersionComparator.isValid("2026-12-14T23:50:39Z"))
    }

    @Test
    fun isValidRejectsNullBlankAndMalformedValues() {
        assertFalse(DataVersionComparator.isValid(null))
        assertFalse(DataVersionComparator.isValid(""))
        assertFalse(DataVersionComparator.isValid("2026-12-14 garbage"))
        assertFalse(DataVersionComparator.isValid("not-a-date"))
    }

    @Test
    fun dateOnlySavedValueIsUpdatedByLaterSameDayTime() {
        // Legacy saved values (date only) count as midnight, so a same-day publish shows as an update once.
        assertTrue(DataVersionComparator.isUpdateAvailable("2026-12-09", "2026-12-09 02:40:56"))
    }
}
