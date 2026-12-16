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
    fun secondPublishOnTheSameDayIsAnUpdate() {
        assertTrue(DataVersionComparator.isUpdateAvailable("2024-01-01T01:00:00Z", "2024-01-01T23:59:59Z"))
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01T23:59:59Z", "2024-01-01T01:00:00Z"))
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01T01:00:00Z", "2024-01-01T01:00:00Z"))
    }

    @Test
    fun dateOnlySavedValueCountsAsStartOfThatDay() {
        // Timestamps saved by older versions may be date-only; a publish
        // later that day is still newer than the start of the day.
        assertTrue(DataVersionComparator.isUpdateAvailable("2024-01-01", "2024-01-01T01:00:00Z"))
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01T01:00:00Z", "2024-01-01"))
        assertFalse(DataVersionComparator.isUpdateAvailable("2024-01-01", "2024-01-01"))
    }

    @Test
    fun offsetAndZoneLessTimestampsAreComparedAsInstants() {
        assertTrue(DataVersionComparator.isUpdateAvailable("2024-01-01T01:00:00Z", "2024-01-01T03:00:00+01:00"))
        assertTrue(DataVersionComparator.isUpdateAvailable("2024-01-01T01:00:00", "2024-01-01T02:00:00Z"))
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
    fun latestVersionPicksTheNewestParsableDate() {
        val versions = mapOf("nouns" to "2024-01-01", "verbs" to "2024-08-01T10:00:00Z", "emoji" to "x", "a" to null)
        assertEquals("2024-08-01T10:00:00Z", DataVersionComparator.latestVersion(versions))
    }

    @Test
    fun latestVersionKeepsTheFullTimestampOfTheNewestEntry() {
        val versions = mapOf("nouns" to "2024-08-01T01:00:00Z", "verbs" to "2024-08-01T23:00:00Z")
        assertEquals("2024-08-01T23:00:00Z", DataVersionComparator.latestVersion(versions))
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
        // A second publish later the same day is newer than the notified one.
        assertTrue(DataVersionComparator.isNewerThanNotified("2024-01-01T01:00:00Z", "2024-01-01T23:00:00Z"))
        assertFalse(DataVersionComparator.isNewerThanNotified("2024-01-01T23:00:00Z", "2024-01-01T23:00:00Z"))
        assertFalse(DataVersionComparator.isNewerThanNotified("2024-06-01", "2024-01-01"))
        assertFalse(DataVersionComparator.isNewerThanNotified("2024-01-01", null))
    }

    @Test
    fun mapWithNoNewerEntryIsNotAnUpdate() {
        val versions = mapOf("nouns" to "2024-01-01", "verbs" to null)
        assertFalse(DataVersionComparator.anyVersionNewer("2024-06-01", versions))
    }
}
