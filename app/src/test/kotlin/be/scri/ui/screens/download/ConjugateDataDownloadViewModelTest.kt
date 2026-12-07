// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import be.scri.R
import be.scri.helpers.NetworkMonitor
import be.scri.helpers.dataupdate.CONJUGATE_DOWNLOAD_PREFS_NAME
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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class ConjugateDataDownloadViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var application: Application
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var sharedPreferencesEditor: SharedPreferences.Editor

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        application = mockk(relaxed = true)
        sharedPreferences = mockk(relaxed = true)
        sharedPreferencesEditor = mockk(relaxed = true)

        every {
            application.getSharedPreferences(CONJUGATE_DOWNLOAD_PREFS_NAME, Context.MODE_PRIVATE)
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
    fun initializeStates_withSavedTimestamp_setsCompleted() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_conjugate_update_de", null) } returns "2026-01-01"

            val viewModel = ConjugateDataDownloadViewModel(application)
            viewModel.initializeStates(listOf("german"))

            assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
        }

    @Test
    fun initializeStates_withoutSavedTimestamp_setsReady() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_conjugate_update_de", null) } returns null

            val viewModel = ConjugateDataDownloadViewModel(application)
            viewModel.initializeStates(listOf("german"))

            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_clearsDatabaseAndPreference_resetsStateToReady() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_conjugate_update_de", null) } returns "2026-01-01"

            val viewModel = ConjugateDataDownloadViewModel(application)
            viewModel.initializeStates(listOf("german"))
            assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])

            viewModel.deleteLanguageData("german", testDispatcher)
            advanceUntilIdle()

            verify { application.deleteDatabase("DEConjugateData.sqlite") }
            verify { sharedPreferencesEditor.remove("last_conjugate_update_de") }
            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_whenDownloadIsRunning_cancelsDownloadAndDeletesData() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_conjugate_update_de", null) } returns "2026-01-01"

            val viewModel = ConjugateDataDownloadViewModel(application)
            viewModel.initializeStates(listOf("german"))

            var downloadFinallyExecuted = false
            val runningJob =
                launch {
                    try {
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        downloadFinallyExecuted = true
                    }
                }
            viewModel.downloadJobs["german"] = runningJob

            viewModel.deleteLanguageData("german", testDispatcher)
            advanceUntilIdle()

            assertTrue(runningJob.isCancelled)
            assertTrue(downloadFinallyExecuted)
            verify { application.deleteDatabase("DEConjugateData.sqlite") }
            verify { sharedPreferencesEditor.remove("last_conjugate_update_de") }
            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_setsStateToDownloadingImmediately_beforeCompletingAsReady() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_conjugate_update_de", null) } returns "2026-01-01"

            val viewModel = ConjugateDataDownloadViewModel(application)
            viewModel.initializeStates(listOf("german"))

            viewModel.deleteLanguageData("german", testDispatcher)
            assertEquals(DownloadState.Downloading, viewModel.downloadStates["german"])

            advanceUntilIdle()
            assertEquals(DownloadState.Ready, viewModel.downloadStates["german"])
        }

    @Test
    fun deleteLanguageData_cancelsInFlightVersionCheckJob() =
        runTest(testDispatcher) {
            every { sharedPreferences.getString("last_conjugate_update_de", null) } returns "2026-01-01"

            val viewModel = ConjugateDataDownloadViewModel(application)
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
                val viewModel = ConjugateDataDownloadViewModel(application)
                viewModel.downloadStates["german"] = DownloadState.Completed
                viewModel.downloadStates["french"] = DownloadState.Update
                viewModel.downloadStates["english"] = DownloadState.Ready

                viewModel.handleDownloadAllLanguages()

                assertEquals(DownloadState.Downloading, viewModel.downloadStates["french"])
                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])
                assertEquals(DownloadState.Ready, viewModel.downloadStates["english"])
                viewModel.downloadJobs["french"]?.cancel()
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

                val viewModel = ConjugateDataDownloadViewModel(application)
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
    fun handleDownloadAllLanguages_waitsForActiveUpdateCheck_beforeShowingToastOrUpdating() =
        runTest(testDispatcher) {
            mockkObject(NetworkMonitor)
            try {
                every { NetworkMonitor.isOnline(any()) } returns true
                every {
                    application.getString(R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date)
                } returns "Already up to date!"

                val viewModel = ConjugateDataDownloadViewModel(application)
                viewModel.downloadStates["german"] = DownloadState.Completed

                val gate = CompletableDeferred<Unit>()
                viewModel.checkUpdateJobs["german"] =
                    launch {
                        gate.await()
                        viewModel.downloadStates["german"] = DownloadState.Update
                    }

                viewModel.handleDownloadAllLanguages()
                runCurrent()

                assertNull(viewModel.toastMessage.value)
                assertEquals(DownloadState.Completed, viewModel.downloadStates["german"])

                gate.complete(Unit)
                runCurrent()

                assertEquals(DownloadState.Downloading, viewModel.downloadStates["german"])
                assertNull(viewModel.toastMessage.value)
                viewModel.downloadJobs["german"]?.cancel()
            } finally {
                unmockkObject(NetworkMonitor)
            }
        }
}
