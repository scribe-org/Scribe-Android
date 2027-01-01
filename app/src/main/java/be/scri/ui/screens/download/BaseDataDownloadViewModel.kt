// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import be.scri.R
import be.scri.data.remote.RetrofitClient
import be.scri.helpers.LanguageMappingConstants
import be.scri.helpers.NetworkMonitor
import be.scri.helpers.StringUtils
import be.scri.helpers.dataupdate.DataDownloadExecutor
import be.scri.helpers.dataupdate.DataDownloadRequest
import be.scri.helpers.dataupdate.DataDownloadWorkClient
import be.scri.helpers.dataupdate.DataDownloadWorkSnapshot
import be.scri.helpers.dataupdate.DataVersionComparator
import be.scri.helpers.dataupdate.WorkManagerDataDownloadClient
import com.google.gson.JsonParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/**
 * Shared base ViewModel managing language data download states, update checks, and deletions.
 * Actual downloads execute via WorkManager so they survive app switches and process restarts.
 */
@Suppress("TooManyFunctions")
abstract class BaseDataDownloadViewModel(
    application: Application,
    private val config: DownloadViewModelConfig,
    private val workClient: DataDownloadWorkClient = WorkManagerDataDownloadClient(application),
) : AndroidViewModel(application) {
    val downloadStates = mutableStateMapOf<String, DownloadState>()

    @VisibleForTesting
    internal val checkUpdateJobs = ConcurrentHashMap<String, Job>()

    @VisibleForTesting
    internal val failedUpdateCheckKeys = ConcurrentHashMap.newKeySet<String>()

    private val prefs = getApplication<Application>().getSharedPreferences(config.prefsName, Context.MODE_PRIVATE)
    private val _checkUpdateState = MutableStateFlow(CheckUpdateState.Idle)
    val checkUpdateState = _checkUpdateState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage = _toastMessage.asStateFlow()

    private val deletingKeys = ConcurrentHashMap.newKeySet<String>()
    private val trackedWorkIds = ConcurrentHashMap.newKeySet<UUID>()
    private val handledWorkIds = ConcurrentHashMap.newKeySet<UUID>()
    private val latestWorkIdByKey = ConcurrentHashMap<String, UUID>()

    private var checkUpdateJob: Job? = null
    private var updateAllJob: Job? = null
    private var toastJob: Job? = null

    init {
        observeDownloads()
    }

    /**
     * Initializes the download states for the provided languages.
     *
     * @param languages A list of language keys to initialize states for.
     */
    fun initializeStates(languages: List<String>) {
        _checkUpdateState.compareAndSet(CheckUpdateState.Done, CheckUpdateState.Idle)

        languages.forEach { key ->
            if (downloadStates.containsKey(key)) return@forEach

            val langCode = resolveLangCode(key)
            val savedTimestamp = prefs.getString("${config.lastUpdatePrefix}$langCode", null)

            if (savedTimestamp != null) {
                downloadStates[key] = DownloadState.Completed
                val job = viewModelScope.launch(start = CoroutineStart.LAZY) { checkForUpdates(key) }
                checkUpdateJobs[key] = job
                job.start()
            } else {
                downloadStates[key] = DownloadState.Ready
            }
        }
    }

    /**
     * Handles the download action based on the current state.
     *
     * @param key The key identifying the download item.
     * @param forceDownload If true, replaces any existing download with a new one.
     */
    fun handleDownloadAction(
        key: String,
        forceDownload: Boolean = false,
    ) {
        if (!NetworkMonitor.isOnline(getApplication())) {
            showToast(getApplication<Application>().getString(R.string.i18n_app_download_error_no_network))
            return
        }

        val currentState = downloadStates[key] ?: DownloadState.Ready
        val displayLang = key.replaceFirstChar { it.uppercase() }
        if (!forceDownload) {
            if (currentState == DownloadState.Downloading) {
                return
            }

            if (currentState == DownloadState.Completed) {
                val template = getApplication<Application>().getString(config.alreadyUpToDateResId)
                val msg = StringUtils.formatStringWithParams(template, displayLang)
                showToast(msg)
                return
            }
        }

        val langCode = resolveLangCode(key)
        val hasSavedTimestamp = !prefs.getString("${config.lastUpdatePrefix}$langCode", null).isNullOrBlank()
        val errorFallbackState =
            when {
                currentState == DownloadState.Downloading ->
                    if (hasSavedTimestamp) DownloadState.Update else DownloadState.Ready
                currentState == DownloadState.Update -> DownloadState.Update
                hasSavedTimestamp && !forceDownload -> DownloadState.Update
                else -> currentState
            }

        downloadStates[key] = DownloadState.Downloading

        if (forceDownload) {
            latestWorkIdByKey[key]?.let { handledWorkIds.add(it) }
        }
        val workId =
            workClient.enqueue(
                DataDownloadRequest(
                    target = config.target,
                    languageKey = key,
                    langCode = langCode,
                    forceDownload = forceDownload,
                    fallbackState = errorFallbackState,
                ),
            )
        latestWorkIdByKey[key] = workId
        trackedWorkIds.add(workId)
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            workClient.observe(config.target).collect { snapshots ->
                applyWorkSnapshots(snapshots)
            }
        }
    }

    private fun applyWorkSnapshots(snapshots: List<DataDownloadWorkSnapshot>) {
        snapshots.groupBy { it.languageKey }.forEach { (key, items) ->
            if (key !in deletingKeys) {
                applySnapshotsForKey(key, items)
            }
        }
    }

    private fun applySnapshotsForKey(
        key: String,
        items: List<DataDownloadWorkSnapshot>,
    ) {
        val active = items.filter { it.state.isActive() }
        if (active.isNotEmpty()) {
            active.forEach { trackedWorkIds.add(it.id) }
            downloadStates[key] = DownloadState.Downloading
            return
        }

        val latestId = latestWorkIdByKey[key]
        val terminal =
            items.firstOrNull { snapshot ->
                snapshot.id == latestId &&
                    snapshot.id !in handledWorkIds &&
                    snapshot.state.isTerminalResult()
            } ?: items.firstOrNull { snapshot ->
                snapshot.id in trackedWorkIds &&
                    snapshot.id !in handledWorkIds &&
                    snapshot.state.isTerminalResult()
            } ?: return

        handledWorkIds.add(terminal.id)
        downloadStates[key] =
            if (terminal.state == WorkInfo.State.SUCCEEDED) {
                DownloadState.Completed
            } else {
                terminal.fallbackState
            }
        terminal.message?.takeIf { it.isNotBlank() }?.let { showToast(it) }
    }

    /**
     * Handles the "Update all" action by initiating updates for all downloaded languages
     * that currently have an update available.
     */
    fun handleDownloadAllLanguages() {
        if (!NetworkMonitor.isOnline(getApplication())) {
            showToast(getApplication<Application>().getString(R.string.i18n_app_download_error_no_network))
            return
        }

        val retryKeys = failedUpdateCheckKeys.filter { downloadStates[it] == DownloadState.Completed }
        val hasActiveChecks = activeCheckJobs().isNotEmpty()

        if (!hasActiveChecks && retryKeys.isEmpty()) {
            executeDownloadAllLanguages()
        } else {
            showToast(
                getApplication<Application>().getString(
                    R.string.i18n_app_download_menu_ui_download_data_checking_updates,
                ),
            )
            if (updateAllJob?.isActive != true) {
                _checkUpdateState.value = CheckUpdateState.Checking
                updateAllJob = viewModelScope.launch { awaitChecksAndDownloadAll(retryKeys) }
            }
        }
    }

    private fun activeCheckJobs(): List<Job> =
        checkUpdateJobs.values.filter { it.isActive } +
            listOfNotNull(checkUpdateJob?.takeIf { it.isActive })

    private suspend fun awaitChecksAndDownloadAll(initialRetryKeys: List<String>) {
        try {
            var retryKeys = initialRetryKeys
            while (true) {
                val jobsToWait = activeCheckJobs()
                if (jobsToWait.isNotEmpty()) {
                    jobsToWait.joinAll()
                } else if (retryKeys.isNotEmpty() && NetworkMonitor.isOnline(getApplication())) {
                    val keys = retryKeys
                    retryKeys = emptyList()
                    coroutineScope {
                        keys.forEach { key ->
                            checkUpdateJobs[key] = launch { checkForUpdates(key) }
                        }
                    }
                } else {
                    break
                }
            }
            if (_checkUpdateState.value == CheckUpdateState.Checking) {
                _checkUpdateState.value = CheckUpdateState.Idle
            }
            if (NetworkMonitor.isOnline(getApplication())) {
                executeDownloadAllLanguages()
            } else {
                showToast(
                    getApplication<Application>().getString(R.string.i18n_app_download_error_no_network),
                )
            }
        } catch (e: CancellationException) {
            if (_checkUpdateState.value == CheckUpdateState.Checking && activeCheckJobs().isEmpty()) {
                _checkUpdateState.value = CheckUpdateState.Idle
            }
            throw e
        }
    }

    private fun executeDownloadAllLanguages() {
        val toUpdate =
            downloadStates.keys.filter { key ->
                downloadStates[key] == DownloadState.Update
            }
        if (toUpdate.isEmpty()) {
            val messageRes =
                if (failedUpdateCheckKeys.any { downloadStates[it] == DownloadState.Completed }) {
                    R.string.i18n_app_download_error_update_check_failed
                } else {
                    R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date
                }
            showToast(getApplication<Application>().getString(messageRes))
            return
        }
        toUpdate.forEach { key ->
            handleDownloadAction(key)
        }
    }

    private suspend fun checkForUpdates(key: String) {
        val currentState = downloadStates[key] ?: DownloadState.Ready
        if (currentState == DownloadState.Downloading) return

        failedUpdateCheckKeys.remove(key)

        val langCode = resolveLangCode(key)
        val localLastUpdate = prefs.getString("${config.lastUpdatePrefix}$langCode", DEFAULT_TIMESTAMP) ?: DEFAULT_TIMESTAMP

        try {
            val response = RetrofitClient.apiService.getDataVersion(langCode)
            // Restrict to configured tables (e.g. Conjugate only stores the verbs table).
            val versionsToCheck =
                config.dataTables?.let { tables ->
                    DataVersionComparator.versionsForTables(response.versions.orEmpty(), tables)
                } ?: response.versions.orEmpty()
            val hasUpdate =
                versionsToCheck.values.any { serverDate ->
                    isUpdateAvailable(localLastUpdate, serverDate)
                }

            withContext(Dispatchers.Main) {
                // Do not update state if data was deleted or is currently downloading.
                if (prefs.getString("${config.lastUpdatePrefix}$langCode", null) != null &&
                    downloadStates[key] != DownloadState.Downloading
                ) {
                    failedUpdateCheckKeys.remove(key)
                    downloadStates[key] =
                        if (hasUpdate) DownloadState.Update else DownloadState.Completed
                    if (response.hasNewerApiVersion) {
                        showToast(
                            getApplication<Application>().getString(R.string.i18n_app_update_required_for_new_data),
                        )
                    }
                }
            }
        } catch (e: IOException) {
            failedUpdateCheckKeys.add(key)
            Log.w(config.logTag, "Network error while checking updates for $key", e)
        } catch (e: HttpException) {
            failedUpdateCheckKeys.add(key)
            Log.w(config.logTag, "Server error while checking updates for $key: ${e.code()}")
        } catch (e: JsonParseException) {
            failedUpdateCheckKeys.add(key)
            Log.w(config.logTag, "Unreadable response while checking updates for $key", e)
        } catch (e: SQLiteException) {
            failedUpdateCheckKeys.add(key)
            Log.w(config.logTag, "Database error while checking updates for $key", e)
        } finally {
            coroutineContext[Job]?.let { checkUpdateJobs.remove(key, it) }
        }
    }

    /**
     * Checks for new data updates for all completed languages.
     */
    fun checkForNewData() {
        if (!NetworkMonitor.isOnline(getApplication())) {
            showToast(getApplication<Application>().getString(R.string.i18n_app_download_error_no_network))
            return
        }

        checkUpdateJob?.cancel()
        checkUpdateJobs.values.toList().forEach { it.cancel() }
        checkUpdateJobs.clear()

        val keysToCheck = downloadStates.keys.filter { downloadStates[it] == DownloadState.Completed }
        if (keysToCheck.isEmpty()) {
            _checkUpdateState.value = CheckUpdateState.Idle
            return
        }

        _checkUpdateState.value = CheckUpdateState.Checking
        checkUpdateJob =
            viewModelScope.launch {
                coroutineScope {
                    keysToCheck.forEach { key ->
                        val job = launch { checkForUpdates(key) }
                        checkUpdateJobs[key] = job
                    }
                }
                _checkUpdateState.value = CheckUpdateState.Done
            }
    }

    /**
     * Cancels the ongoing check for available updates.
     */
    fun cancelCheckForNewData() {
        updateAllJob?.cancel()
        updateAllJob = null
        checkUpdateJob?.cancel()
        checkUpdateJob = null
        checkUpdateJobs.values.forEach { it.cancel() }
        checkUpdateJobs.clear()
        _checkUpdateState.value = CheckUpdateState.Idle
    }

    /**
     * Cancels in-flight update checks only; WorkManager downloads continue running in the background.
     */
    override fun onCleared() {
        super.onCleared()
        checkUpdateJobs.values.forEach { it.cancel() }
        checkUpdateJobs.clear()
    }

    /**
     * Deletes the downloaded data for the given language.
     * Cancels any queued or running WorkManager download, clears local database,
     * cached contract, and timestamp preference, then resets state to Ready.
     *
     * @param key The key identifying the download item.
     * @param dispatcher The coroutine dispatcher for file/database I/O operations.
     */
    fun deleteLanguageData(
        key: String,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) {
        // Block new downloads immediately so Update or Update all cannot start a new download in this gap.
        downloadStates[key] = DownloadState.Downloading
        deletingKeys.add(key)

        // Cancel any in-flight version check and background download for this language.
        checkUpdateJobs.remove(key)?.cancel()
        failedUpdateCheckKeys.remove(key)
        val langCode = resolveLangCode(key)
        latestWorkIdByKey.remove(key)?.let { handledWorkIds.add(it) }
        workClient.cancel(config.target, langCode)

        viewModelScope.launch(dispatcher) {
            try {
                DataDownloadExecutor.withStorageLock {
                    val dbName = "${langCode.uppercase()}${config.primaryDbSuffix}"
                    getApplication<Application>().deleteDatabase(dbName)

                    val secondaryDb =
                        getApplication<Application>().getDatabasePath("${langCode.uppercase()}${config.secondaryDbSuffix}")
                    if (!secondaryDb.exists()) {
                        val contractDir = File(getApplication<Application>().filesDir, "data-contracts")
                        val contractFile = File(contractDir, "$langCode.yaml")
                        if (contractFile.exists()) {
                            contractFile.delete()
                        }
                    }

                    prefs.edit().remove("${config.lastUpdatePrefix}$langCode").apply()
                }

                withContext(Dispatchers.Main) {
                    downloadStates[key] = DownloadState.Ready
                    val displayLang = key.replaceFirstChar { it.uppercase() }
                    val template =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_menu_ui_download_data_delete_success,
                        )
                    val msg = StringUtils.formatStringWithParams(template, displayLang)
                    showToast(msg)
                }
            } finally {
                deletingKeys.remove(key)
            }
        }
    }

    private fun resolveLangCode(key: String): String =
        LanguageMappingConstants
            .getLanguageAlias(key.replaceFirstChar { it.uppercase() })
            .lowercase()

    private fun isUpdateAvailable(
        localUpdatedAt: String,
        serverUpdatedAt: String?,
    ): Boolean = DataVersionComparator.isUpdateAvailable(localUpdatedAt, serverUpdatedAt)

    private fun showToast(msg: String) {
        toastJob?.cancel()
        toastJob =
            viewModelScope.launch {
                _toastMessage.value = msg
                delay(TOAST_DURATION_MS)
                _toastMessage.value = null
            }
    }

    private fun WorkInfo.State.isActive(): Boolean =
        this == WorkInfo.State.ENQUEUED ||
            this == WorkInfo.State.RUNNING ||
            this == WorkInfo.State.BLOCKED

    private fun WorkInfo.State.isTerminalResult(): Boolean = this == WorkInfo.State.SUCCEEDED || this == WorkInfo.State.FAILED

    private companion object {
        private const val DEFAULT_TIMESTAMP = "1970-01-01"
        private const val TOAST_DURATION_MS = 3000L
    }
}
