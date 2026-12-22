// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class DownloadRetryTest {
    private val originalDelays = DownloadRetry.delaysMillis

    @Before
    fun setUp() {
        DownloadRetry.delaysMillis = listOf(1L, 2L)
    }

    @After
    fun tearDown() {
        DownloadRetry.delaysMillis = originalDelays
    }

    @Test
    fun succeedsAfterTransientFailures() =
        runBlocking {
            var attempts = 0

            val result =
                DownloadRetry.withBackoff {
                    if (++attempts < 3) throw IOException("dropped")
                    "data"
                }

            assertEquals("data", result)
            assertEquals(3, attempts)
        }

    @Test
    fun givesUpAfterTheLastAttempt() =
        runBlocking {
            var attempts = 0

            val failure =
                runCatching {
                    DownloadRetry.withBackoff<String> {
                        attempts++
                        throw IOException("offline")
                    }
                }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals(3, attempts)
        }
}
