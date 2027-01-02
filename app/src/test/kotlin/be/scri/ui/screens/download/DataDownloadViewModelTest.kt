// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModelStore
import androidx.work.WorkInfo
import be.scri.R
import be.scri.data.model.DataVersionResponse
import be.scri.data.remote.ApiService
import be.scri.data.remote.RetrofitClient
import be.scri.helpers.NetworkMonitor
import be.scri.helpers.dataupdate.DOWNLOAD_PREFS_NAME
import be.scri.helpers.dataupdate.DataDownloadTarget
import be.scri.helpers.dataupdate.DataDownloadWorkSnapshot
import be.scri.helpers.dataupdate.LAST_UPDATE_PREFIX
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class DataDownloadViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var application: Application
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var sharedPreferencesEditor: SharedPreferences.Editor
    private lateinit var workClient: FakeDataDownloadWorkClient

    private fun createViewModel() = DataDownloadViewModel(application, workClient)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        application = mockk(relaxed = true)
        sharedPreferences = mockk(relaxed = true)
        sharedPreferencesEditor = mockk(relaxed = true)
        workClient = FakeDataDownloadWorkClient()

        every {
            application.getSharedPreferences(DOWNLOAD_PREFS_NAME, Context.MODE_PRIVATE)
        } returns sharedPreferences
        every { application.filesDir } returns File(System.getProperty("java.io.tmpdir") ?: "")
        every { sharedPreferences.edit() } returns sharedPreferencesEditor
        every { sharedPreferencesEditor.remove(any()) } returns sharedPreferencesEditor
        every { sharedPreferencesEditor.apply() } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun hasSingleArgApplicationConstructorForViewModelFactory() {
        val constructor = DataDownloadViewModel::class.java.getConstructor(Application::class.java)
        assertEquals(1, constructor.parameterCount)
    }

    @Test
    fun initializeStates_withSavedTimestamp_setsCompleted() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))

            assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
        }

    @Test
    fun initializeStates_withoutSavedTimestamp_setsReady() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_update_de", null) } returns null

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))

            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_clearsDatabaseAndPreference_resetsStateToReady() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))
            assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])

            viewModel.deleteLanguageData("german", testDispatcher)
            advanceUntilIdle()

            verify { application.deleteDatabase("DELanguageData.sqlite") }
            verify { sharedPreferencesEditor.remove("last_update_de") }
            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_whenDownloadIsRunning_cancelsUniqueWorkAndDeletesData() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))

            viewModel.deleteLanguageData("german", testDispatcher)
            advanceUntilIdle()

            assertEquals(listOf(DataDownloadTarget.KEYBOARDS to "de"), workClient.cancelledTargets)
            verify { application.deleteDatabase("DELanguageData.sqlite") }
            verify { sharedPreferencesEditor.remove("last_update_de") }
            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_setsStateToDownloadingImmediately_beforeCompletingAsReady() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))

            viewModel.deleteLanguageData("german", testDispatcher)
            assertEquals(DownloadState.Downloading, viewModel.downloadStates["german"])

            advanceUntilIdle()
            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_cancelsInFlightVersionCheckJob() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))

            val versionCheckJob = launch { kotlinx.coroutines.awaitCancellation() }
            viewModel.checkUpdateJobs["german"] = versionCheckJob

            viewModel.deleteLanguageData("german", testDispatcher)
            advanceUntilIdle()

            assertTrue(versionCheckJob.isCancelled)
        }

    @Test
    fun handleDownloadAllLanguages_onlyUpdatesLanguagesInUpdateState() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            try {
                every { NetworkMonitor.isOnline(any()) } returns true
                val viewModel = createViewModel()
                viewModel.downloadStates["german"] = DownloadState.Completed
                viewModel.downloadStates["french"] = DownloadState.Update
                viewModel.downloadStates["english"] = DownloadState.Ready

                viewModel.handleDownloadAllLanguages()

                assertEquals(DownloadState.Downloading, viewModel.downloadStates["french"])
                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
                assertEquals(DownloadState.Ready, viewModel.downloadStates["english"])
                assertEquals(listOf("french"), workClient.enqueuedRequests.map { it.languageKey })
            } finally {
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun handleDownloadAllLanguages_whenNoUpdatesAvailable_showsUpToDateToast() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            try {
                every { NetworkMonitor.isOnline(any()) } returns true
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date)
                } returns "Already up to date!"

                val viewModel = createViewModel()
                viewModel.downloadStates["german"] = DownloadState.Completed
                viewModel.downloadStates["english"] = DownloadState.Ready

                viewModel.handleDownloadAllLanguages()
                runCurrent()

                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
                assertEquals(DownloadState.Ready, viewModel.downloadStates["english"])
                assertEquals("Already up to date!", viewModel.toastMessage.value)
            } finally {
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun isPackDownloaded_readyWithTimestamp_returnsTrue() {
        every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

        assertTrue(isPackDownloaded(DownloadState.Ready, "german", sharedPreferences, "last_update_"))
    }

    @Test
    fun isPackDownloaded_readyWithoutTimestamp_returnsFalse() {
        every { sharedPreferences.getString("last_update_de", null) } returns null

        assertFalse(isPackDownloaded(DownloadState.Ready, "german", sharedPreferences, "last_update_"))
    }

    @Test
    fun isPackDownloaded_downloadingWithTimestamp_returnsTrue() {
        every { sharedPreferences.getString("last_update_de", null) } returns "2026-01-01"

        assertTrue(isPackDownloaded(DownloadState.Downloading, "german", sharedPreferences, "last_update_"))
    }

    @Test
    fun isPackDownloaded_downloadingWithoutTimestamp_returnsFalse() {
        every { sharedPreferences.getString("last_update_de", null) } returns null

        assertFalse(isPackDownloaded(DownloadState.Downloading, "german", sharedPreferences, "last_update_"))
    }

    @Test
    fun isPackDownloaded_completedAndUpdate_returnTrueWithoutTimestamp() {
        every { sharedPreferences.getString(any(), any()) } returns null

        assertTrue(isPackDownloaded(DownloadState.Completed, "german", sharedPreferences, "last_update_"))
        assertTrue(isPackDownloaded(DownloadState.Update, "german", sharedPreferences, "last_update_"))
    }

    @Test
    fun handleDownloadAllLanguages_waitsForActiveUpdateCheck_beforeStartingUpdates() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            try {
                every { NetworkMonitor.isOnline(any()) } returns true
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date)
                } returns "Already up to date!"
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_checking_updates)
                } returns "Checking for updates..."

                val viewModel = createViewModel()
                viewModel.downloadStates["german"] = DownloadState.Completed

                val gate = CompletableDeferred<Unit>()
                viewModel.checkUpdateJobs["german"] =
                    launch {
                        gate.await()
                        viewModel.downloadStates["german"] = DownloadState.Update
                    }

                viewModel.handleDownloadAllLanguages()
                runCurrent()

                // Should show checking feedback and wait rather than saying "Already up to date!".
                assertEquals("Checking for updates...", viewModel.toastMessage.value)
                assertEquals(CheckUpdateState.Checking, viewModel.checkUpdateState.value)
                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])

                gate.complete(Unit)
                runCurrent()

                assertEquals(DownloadState.Downloading, viewModel.downloadStates["german"])
                assertEquals(CheckUpdateState.Idle, viewModel.checkUpdateState.value)
                assertEquals(listOf("german"), workClient.enqueuedRequests.map { it.languageKey })
            } finally {
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun handleDownloadAction_whenUpdateFails_keepsUpdateStateSoUpdateAllRetries() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            try {
                every { NetworkMonitor.isOnline(any()) } returns true
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", null) } returns "2026-01-01"

                val viewModel = createViewModel()
                viewModel.downloadStates["german"] = DownloadState.Update
                val toasts = mutableListOf<String>()
                val toastCollector =
                    launch(UnconfinedTestDispatcher(testScheduler)) {
                        viewModel.toastMessage.collect { msg -> if (msg != null) toasts.add(msg) }
                    }

                viewModel.handleDownloadAllLanguages()
                runCurrent()
                val firstWork = workClient.enqueuedRequests.single()
                assertEquals(DownloadState.Update, firstWork.fallbackState)

                val firstId =
                    workClient
                        .let { client ->
                            val id = UUID.randomUUID()
                            client.emit(
                                listOf(
                                    DataDownloadWorkSnapshot(
                                        id = id,
                                        languageKey = "german",
                                        state = WorkInfo.State.RUNNING,
                                        message = null,
                                        fallbackState = DownloadState.Update,
                                    ),
                                ),
                            )
                            id
                        }
                runCurrent()
                workClient.emitResult(
                    id = firstId,
                    languageKey = "german",
                    succeeded = false,
                    message = "Network error: Network down",
                    fallbackState = DownloadState.Update,
                )
                runCurrent()
                toastCollector.cancel()

                assertEquals(DownloadState.Update, viewModel.downloadStates["german"])
                assertTrue(toasts.contains("Network error: Network down"))

                // A second Update all tap should re-enqueue German instead of saying "Already up to date!".
                viewModel.handleDownloadAllLanguages()
                assertEquals(DownloadState.Downloading, viewModel.downloadStates["german"])
                assertEquals(2, workClient.enqueuedRequests.size)
            } finally {
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun handleDownloadAllLanguages_whenCheckForNewDataStartsWhileWaiting_waitsForNewCheck() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            mockkObject(RetrofitClient)
            try {
                val apiService = mockk<ApiService>()
                every { NetworkMonitor.isOnline(any()) } returns true
                every { RetrofitClient.apiService } returns apiService
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_checking_updates)
                } returns "Checking for updates..."
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", any()) } returns "2026-01-01"
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}fr", any()) } returns "2026-01-01"

                val initGate = CompletableDeferred<Unit>()
                val manualCheckGate = CompletableDeferred<DataVersionResponse>()
                coEvery { apiService.getDataVersion("de") } returns
                    DataVersionResponse("de", mapOf("nouns" to "2026-01-01"))
                coEvery { apiService.getDataVersion("fr") } coAnswers { manualCheckGate.await() }

                val viewModel = createViewModel()
                viewModel.downloadStates["german"] = DownloadState.Completed
                viewModel.downloadStates["french"] = DownloadState.Completed
                viewModel.checkUpdateJobs["init"] = launch { initGate.await() }

                viewModel.handleDownloadAllLanguages()
                runCurrent()
                assertEquals("Checking for updates...", viewModel.toastMessage.value)

                viewModel.checkForNewData()
                initGate.complete(Unit)
                runCurrent()

                assertEquals(CheckUpdateState.Checking, viewModel.checkUpdateState.value)
                assertEquals(DownloadState.Completed, viewModel.downloadStates["french"])

                manualCheckGate.complete(DataVersionResponse("fr", mapOf("nouns" to "2026-02-01")))
                runCurrent()

                assertEquals(CheckUpdateState.Done, viewModel.checkUpdateState.value)
                assertEquals(DownloadState.Downloading, viewModel.downloadStates["french"])
                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
                assertEquals(listOf("french"), workClient.enqueuedRequests.map { it.languageKey })
            } finally {
                unmockkObject(RetrofitClient)
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun handleDownloadAllLanguages_whenVersionCheckFails_showsCheckFailedToastInsteadOfUpToDate() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            mockkObject(RetrofitClient)
            try {
                val apiService = mockk<ApiService>()
                every { NetworkMonitor.isOnline(any()) } returns true
                every { RetrofitClient.apiService } returns apiService
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", null) } returns "2026-01-01"
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date)
                } returns "Already up to date!"
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_checking_updates)
                } returns "Checking for updates..."
                every {
                    application.getString(R.string.i18n_app_download_error_update_check_failed)
                } returns "Could not check for updates. Please try again."
                coEvery { apiService.getDataVersion("de") } throws IOException("Timeout")

                val viewModel = createViewModel()
                viewModel.initializeStates(listOf("german"))
                runCurrent()

                assertTrue(viewModel.failedUpdateCheckKeys.contains("german"))

                viewModel.handleDownloadAllLanguages()
                runCurrent()

                assertNotEquals("Already up to date!", viewModel.toastMessage.value)
                assertEquals("Could not check for updates. Please try again.", viewModel.toastMessage.value)
                assertEquals(CheckUpdateState.Idle, viewModel.checkUpdateState.value)
            } finally {
                unmockkObject(RetrofitClient)
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun initializeStates_preservesActiveCheckAndResetsDoneState() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor, RetrofitClient)
            try {
                val api = mockk<ApiService>()
                every { NetworkMonitor.isOnline(application) } returns true
                every { RetrofitClient.apiService } returns api
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}fr", any()) } returns "2026-01-01"
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", any()) } returns "2026-01-01"
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}fr", null) } returns "2026-01-01"
                val germanResponse = CompletableDeferred<DataVersionResponse>()
                coEvery { api.getDataVersion("de") } coAnswers { germanResponse.await() }
                coEvery { api.getDataVersion("fr") } returns DataVersionResponse("fr", emptyMap())

                val vm = createViewModel()
                vm.downloadStates["german"] = DownloadState.Completed
                vm.checkForNewData()
                runCurrent()
                vm.initializeStates(listOf("german", "french"))
                vm.initializeStates(listOf("german", "french"))
                runCurrent()

                assertEquals(CheckUpdateState.Checking, vm.checkUpdateState.value)
                coVerify(exactly = 1) { api.getDataVersion("de") }
                coVerify(exactly = 1) { api.getDataVersion("fr") }
                germanResponse.complete(DataVersionResponse("de", emptyMap()))
                runCurrent()
                assertEquals(CheckUpdateState.Done, vm.checkUpdateState.value)

                vm.initializeStates(listOf("german", "french"))
                assertEquals(CheckUpdateState.Idle, vm.checkUpdateState.value)
            } finally {
                unmockkObject(RetrofitClient, NetworkMonitor)
            }
        }

    @Test
    fun checkForNewData_whenNewerApiVersionExists_asksToUpdateTheApp() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor, RetrofitClient)
            try {
                val api = mockk<ApiService>()
                every { NetworkMonitor.isOnline(application) } returns true
                every { RetrofitClient.apiService } returns api
                every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", any()) } returns "2026-01-01"
                every { application.getString(R.string.i18n_app_update_required_for_new_data) } returns "Update the app"
                coEvery { api.getDataVersion("de") } returns
                    DataVersionResponse("de", emptyMap(), apiVersion = 1, latestApiVersion = 2)

                val viewModel = createViewModel()
                viewModel.downloadStates["german"] = DownloadState.Completed
                viewModel.checkForNewData()
                runCurrent()

                assertEquals("Update the app", viewModel.toastMessage.value)
                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
            } finally {
                unmockkObject(RetrofitClient, NetworkMonitor)
            }
        }

    @Test
    fun failedForcedReplacement_allowsRetryOfFirstDownload() = verifyFailedReplacement(null, DownloadState.Ready)

    @Test
    fun failedForcedReplacement_allowsRetryOfInstalledPack() = verifyFailedReplacement("2026-01-01", DownloadState.Update)

    @Test
    fun onCleared_doesNotCancelWorkManagerDownloads() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            try {
                every { NetworkMonitor.isOnline(application) } returns true
                val store = ViewModelStore()
                val viewModel = createViewModel()
                store.put("download", viewModel)

                viewModel.handleDownloadAction("german")
                store.clear()

                assertTrue(workClient.cancelledTargets.isEmpty())
            } finally {
                unmockkObject(NetworkMonitor)
            }
        }

    @Test
    fun staleFinishedWorkSnapshot_doesNotOverrideCompletedStateOrReplayToast() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", null) } returns "2026-01-01"
            workClient.emit(
                listOf(
                    DataDownloadWorkSnapshot(
                        id = UUID.randomUUID(),
                        languageKey = "german",
                        state = WorkInfo.State.FAILED,
                        message = "Old failure",
                        fallbackState = DownloadState.Update,
                    ),
                ),
            )

            val viewModel = createViewModel()
            viewModel.initializeStates(listOf("german"))
            runCurrent()

            assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
            assertEquals(null, viewModel.toastMessage.value)
        }

    private fun verifyFailedReplacement(
        timestamp: String?,
        retryState: DownloadState,
    ) = runTest(testDispatcher) {
        mockkObject(NetworkMonitor)
        try {
            every { NetworkMonitor.isOnline(application) } returns true
            every { sharedPreferences.getString("${LAST_UPDATE_PREFIX}de", null) } returns timestamp
            val vm = createViewModel()
            vm.downloadStates["german"] = retryState
            vm.handleDownloadAction("german")
            assertEquals(DownloadState.Downloading, vm.downloadStates["german"])

            vm.handleDownloadAction("german", forceDownload = true)
            val replacementRequest = workClient.enqueuedRequests.last()
            assertTrue(replacementRequest.forceDownload)
            assertEquals(retryState, replacementRequest.fallbackState)

            val replacementId = UUID.randomUUID()
            workClient.emit(
                listOf(
                    DataDownloadWorkSnapshot(
                        id = replacementId,
                        languageKey = "german",
                        state = WorkInfo.State.RUNNING,
                        message = null,
                        fallbackState = retryState,
                    ),
                ),
            )
            runCurrent()
            workClient.emitResult(
                id = replacementId,
                languageKey = "german",
                succeeded = false,
                message = "Replacement failed",
                fallbackState = retryState,
            )
            runCurrent()
            assertEquals(retryState, vm.downloadStates["german"])

            vm.handleDownloadAction("german")
            assertEquals(3, workClient.enqueuedRequests.size)
        } finally {
            unmockkObject(NetworkMonitor)
        }
    }
}
