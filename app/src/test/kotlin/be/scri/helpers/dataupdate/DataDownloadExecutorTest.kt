// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import be.scri.R
import be.scri.data.remote.ApiService
import be.scri.data.remote.RetrofitClient
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class DataDownloadExecutorTest {
    private lateinit var application: Application
    private lateinit var prefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor

    @Before
    fun setUp() {
        application = mockk(relaxed = true)
        prefs = mockk(relaxed = true)
        editor = mockk(relaxed = true)
        every { application.getSharedPreferences(DOWNLOAD_PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        every { prefs.edit() } returns editor
        every { editor.putString(any(), any()) } returns editor
        every { editor.apply() } returns Unit
    }

    @Test
    fun execute_whenNetworkFails_returnsFailureAndDoesNotSaveTimestamp() =
        runTest {
            val api = mockk<ApiService>()
            mockkObject(RetrofitClient)
            try {
                every { RetrofitClient.apiService } returns api
                every { prefs.getString("${LAST_UPDATE_PREFIX}de", any()) } returns "2026-01-01"
                every { application.getString(R.string.i18n_app_download_error_network) } returns "Network error: {error}"
                coEvery { api.getDataVersion("de") } throws IOException("No version")
                coEvery { api.getData("de") } throws IOException("Network down")

                val executor =
                    DataDownloadExecutor(
                        application = application,
                        target = DataDownloadTarget.KEYBOARDS,
                        retryDelaysMillis = emptyList(),
                    )
                val outcome = executor.execute("german", "de", forceDownload = false)

                assertFalse(outcome.succeeded)
                assertEquals("Network error: Network down", outcome.message)
                verify(exactly = 0) { editor.putString(any(), any()) }
            } finally {
                unmockkObject(RetrofitClient)
            }
        }

    @Test
    fun uniqueWorkNameAndTag_areScopedByTargetAndLanguage() {
        assertEquals("data_download_keyboards_de", DataDownloadTarget.KEYBOARDS.uniqueWorkName("DE"))
        assertEquals("data_download_conjugate_fr", DataDownloadTarget.CONJUGATE.uniqueWorkName("FR"))
        assertEquals("data_download_target_keyboards", DataDownloadTarget.KEYBOARDS.workTag())
        assertEquals("data_download_target_conjugate", DataDownloadTarget.CONJUGATE.workTag())
        assertEquals("scribe_data_downloads_keyboards", DataDownloadTarget.KEYBOARDS.notificationChannelId())
        assertEquals("scribe_data_downloads_conjugate", DataDownloadTarget.CONJUGATE.notificationChannelId())
    }
}
