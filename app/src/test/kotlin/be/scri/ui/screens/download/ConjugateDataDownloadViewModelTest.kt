// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import be.scri.R
import be.scri.helpers.NetworkMonitor
import be.scri.helpers.PreferencesHelper
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.collections.immutable.persistentListOf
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class ConjugateDataDownloadViewModelTest {
    @get:Rule
    val composeTestRule = createComposeRule()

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
            application.getSharedPreferences(PreferencesHelper.CONJUGATE_DOWNLOAD_PREFS, Context.MODE_PRIVATE)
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

    @Test
    fun languagesListSection_withNoDownloadedPacks_hidesUpdateAll() {
        every { sharedPreferences.getString(any(), any()) } returns null
        val updateAllText =
            RuntimeEnvironment.getApplication().getString(
                R.string.i18n_app_download_menu_ui_download_data_update_all,
            )
        val languages =
            persistentListOf(
                LanguageItem("german", "German", isDark = false),
                LanguageItem("english", "English", isDark = false),
            )
        val states = mapOf("german" to DownloadState.Ready, "english" to DownloadState.Ready)

        composeTestRule.setContent {
            LanguagesListSection(
                languages = languages,
                downloadStates = states,
                onLanguageSelect = null,
                onDownloadAll = {},
                onDownloadAction = { _, _ -> },
                isLanguageDownloaded = { lang ->
                    isPackDownloaded(
                        state = states[lang.key] ?: DownloadState.Ready,
                        languageKey = lang.key,
                        prefs = sharedPreferences,
                        timestampPrefix = PreferencesHelper.LAST_CONJUGATE_UPDATE_PREFIX,
                    )
                },
            )
        }

        composeTestRule.onNodeWithText(updateAllText).assertDoesNotExist()
        composeTestRule.onNodeWithText("German").assertIsDisplayed()
        composeTestRule.onNodeWithText("English").assertIsDisplayed()
    }

    @Test
    fun languagesListSection_withDownloadingPackHavingTimestamp_groupsAboveUpdateAll() {
        every {
            sharedPreferences.getString("${PreferencesHelper.LAST_CONJUGATE_UPDATE_PREFIX}de", null)
        } returns "2026-01-01"
        every {
            sharedPreferences.getString("${PreferencesHelper.LAST_CONJUGATE_UPDATE_PREFIX}en", null)
        } returns null
        val updateAllText =
            RuntimeEnvironment.getApplication().getString(
                R.string.i18n_app_download_menu_ui_download_data_update_all,
            )
        val languages =
            persistentListOf(
                LanguageItem("english", "English", isDark = false),
                LanguageItem("german", "German", isDark = false),
            )
        val states = mapOf("english" to DownloadState.Ready, "german" to DownloadState.Downloading)

        composeTestRule.setContent {
            LanguagesListSection(
                languages = languages,
                downloadStates = states,
                onLanguageSelect = null,
                onDownloadAll = {},
                onDownloadAction = { _, _ -> },
                isLanguageDownloaded = { lang ->
                    isPackDownloaded(
                        state = states[lang.key] ?: DownloadState.Ready,
                        languageKey = lang.key,
                        prefs = sharedPreferences,
                        timestampPrefix = PreferencesHelper.LAST_CONJUGATE_UPDATE_PREFIX,
                    )
                },
            )
        }

        val updateAllNode = composeTestRule.onNodeWithText(updateAllText).assertIsDisplayed()
        val germanNode = composeTestRule.onNodeWithText("German").assertIsDisplayed()
        val englishNode = composeTestRule.onNodeWithText("English").assertIsDisplayed()

        assertTrue(germanNode.getUnclippedBoundsInRoot().bottom <= updateAllNode.getUnclippedBoundsInRoot().top)
        assertTrue(englishNode.getUnclippedBoundsInRoot().top >= updateAllNode.getUnclippedBoundsInRoot().bottom)
    }
}
