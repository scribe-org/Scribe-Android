// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import android.util.Log
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

internal object DownloadRetry {
    private const val TAG = "DownloadRetry"
    private const val REQUEST_TIMEOUT = 408
    private const val TOO_MANY_REQUESTS = 429
    private val SERVER_ERRORS = 500..599

    val DEFAULT_DELAYS_MILLIS = listOf(2_000L, 8_000L)

    suspend fun <T> withBackoff(
        delaysMillis: List<Long> = DEFAULT_DELAYS_MILLIS,
        request: suspend () -> T,
    ): T {
        for (delayMillis in delaysMillis) {
            try {
                return request()
            } catch (e: IOException) {
                Log.w(TAG, "Request failed, retrying", e)
            } catch (e: HttpException) {
                if (!isTransient(e.code())) throw e
                Log.w(TAG, "Server returned ${e.code()}, retrying")
            }
            delay(delayMillis)
        }
        return request()
    }

    private fun isTransient(code: Int): Boolean {
        val isThrottled = code == REQUEST_TIMEOUT || code == TOO_MANY_REQUESTS
        return isThrottled || code in SERVER_ERRORS
    }
}
