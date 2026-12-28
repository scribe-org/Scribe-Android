// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class DownloadRetryTest {
    private val delays = listOf(1L, 2L)

    @Test
    fun succeedsAfterTransientFailures() =
        runBlocking {
            var attempts = 0

            val result =
                DownloadRetry.withBackoff(delays) {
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
                    DownloadRetry.withBackoff<String>(delays) {
                        attempts++
                        throw IOException("offline")
                    }
                }.exceptionOrNull()

            assertTrue(failure is IOException)
            assertEquals(3, attempts)
        }

    @Test
    fun retriesTransientServerErrors() =
        runBlocking {
            listOf(408, 429, 500, 503).forEach { code ->
                var attempts = 0

                val result =
                    DownloadRetry.withBackoff(delays) {
                        if (++attempts < 2) throw httpException(code)
                        "data"
                    }

                assertEquals("data", result)
                assertEquals(2, attempts)
            }
        }

    @Test
    fun failsRightAwayOnPermanentServerErrors() =
        runBlocking {
            var attempts = 0

            val failure =
                runCatching {
                    DownloadRetry.withBackoff<String>(delays) {
                        attempts++
                        throw httpException(404)
                    }
                }.exceptionOrNull()

            assertEquals(404, (failure as HttpException).code())
            assertEquals(1, attempts)
        }

    private fun httpException(code: Int) = HttpException(Response.error<String>(code, "".toResponseBody()))
}
