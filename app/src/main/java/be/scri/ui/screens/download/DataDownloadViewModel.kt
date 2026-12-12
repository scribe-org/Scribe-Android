package be.scri.ui.screens.download

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import be.scri.R
import be.scri.data.remote.RetrofitClient
import be.scri.helpers.LanguageMappingConstants
import be.scri.helpers.NetworkMonitor
import be.scri.helpers.StringUtils
import be.scri.helpers.dataupdate.DOWNLOAD_PREFS_NAME
import be.scri.helpers.dataupdate.DataDownloadWorker
import be.scri.helpers.dataupdate.DataVersionComparator
import be.scri.helpers.dataupdate.LAST_UPDATE_PREFIX
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** ViewModel to manage data download states and actions. */
@Suppress("TooManyFunctions")
class DataDownloadViewModel(
    application: Application,
) : AndroidViewModel(application) {
    val downloadStates = mutableStateMapOf<String, DownloadState>()
    @VisibleForTesting
    internal val downloadJobs = ConcurrentHashMap<String, Job>()

    @VisibleForTesting
    internal val checkUpdateJobs = ConcurrentHashMap<String, Job>()

    private val prefs = getApplication<Application>().getSharedPreferences(DOWNLOAD_PREFS_NAME, Context.MODE_PRIVATE)
    private val _checkUpdateState = MutableStateFlow(CheckUpdateState.Idle)
    val checkUpdateState = _checkUpdateState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage = _toastMessage.asStateFlow()

    private var checkUpdateJob: Job? = null

    private val workManager: WorkManager? = try {
        WorkManager.getInstance(application)
    } catch (_: Exception) {
        null
    }
    private val observedWorkIds = ConcurrentHashMap<String, UUID>()
    private val observerJobs = ConcurrentHashMap<String, Job>()
    private var activeDownloadsObserverStarted = false

    /**
     * Initializes the download states for the provided languages.
     *
     * @param languages A list of language keys to initialize states for.
     */
    fun initializeStates(languages: List<String>) {
        languages.forEach { key ->
            if (downloadStates.containsKey(key)) return@forEach

            val langCode = langCodeFor(key)

            // Check if a timestamp exists in SharedPreferences.
            val savedTimestamp = prefs.getString("$LAST_UPDATE_PREFIX$langCode", null)

            if (savedTimestamp != null) {
                downloadStates[key] = DownloadState.Completed
            } else {
                downloadStates[key] = DownloadState.Ready
            }
        }

        // After initializing, check for updates on all Completed languages.
        checkAllForUpdates()
        _checkUpdateState.value = CheckUpdateState.Idle
        observeActiveDownloads()
    }

    /**
     * Checks if an update is available by comparing local and server update timestamps.
     *
     * @param localUpdatedAt The last update timestamp stored locally.
     * @param serverUpdatedAt The last update timestamp from the server.
     * @return True if an update is available, false otherwise.
     */
    private fun isUpdateAvailable(
        localUpdatedAt: String,
        serverUpdatedAt: String?,
    ): Boolean = DataVersionComparator.isUpdateAvailable(localUpdatedAt, serverUpdatedAt)

    private fun langCodeFor(key: String): String =
        LanguageMappingConstants
            .getLanguageAlias(
                key.replaceFirstChar { it.uppercase() },
            ).lowercase()

    /**
     * Handles the download action based on the current state.
     *
     * @param key The key identifying the download item.
     * @param forceDownload If true, cancels any existing download and forces a new one.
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
                val template =
                    getApplication<Application>().getString(
                        R.string.i18n_app_download_menu_ui_download_data_already_up_to_date,
                    )
                val msg = StringUtils.formatStringWithParams(template, displayLang)
                showToast(msg)
                return
            }
        }

        val langCode = langCodeFor(key)
        val request =
            OneTimeWorkRequestBuilder<DataDownloadWorker>()
                .setInputData(
                    workDataOf(
                        DataDownloadWorker.KEY_LANGUAGE to key,
                        DataDownloadWorker.KEY_LANG_CODE to langCode,
                        DataDownloadWorker.KEY_IS_CONJUGATE to false,
                        DataDownloadWorker.KEY_FORCE to forceDownload,
                    ),
                ).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .addTag(DataDownloadWorker.workTag(false))
                .build()

        downloadStates[key] = DownloadState.Downloading
        workManager?.enqueueUniqueWork(
            DataDownloadWorker.uniqueWorkName(false, langCode),
            ExistingWorkPolicy.REPLACE,
            request,
        )
        observeWork(key, request.id)
    }

    /**
     * Handles the "All languages" download action by initiating downloads for all languages that are not already completed or downloading.
     */
    fun handleDownloadAllLanguages() {
        if (!NetworkMonitor.isOnline(getApplication())) {
            showToast(getApplication<Application>().getString(R.string.i18n_app_download_error_no_network))
            return
        }

        val toDownload =
            downloadStates.keys.filter { key ->
                downloadStates[key] != DownloadState.Completed && downloadStates[key] != DownloadState.Downloading
            }
        toDownload.forEach { key ->
            handleDownloadAction(key)
        }
    }

    private fun observeWork(
        key: String,
        id: UUID,
    ) {
        observedWorkIds[key] = id
        observerJobs.remove(key)?.cancel()
        observerJobs[key] =
            viewModelScope.launch {
                workManager?.getWorkInfoByIdFlow(id) ?: kotlinx.coroutines.flow.emptyFlow().collect { info ->
                    if (info == null) return@collect
                    when (info.state) {
                        WorkInfo.State.ENQUEUED,
                        WorkInfo.State.BLOCKED,
                        WorkInfo.State.RUNNING,
                        -> {
                            downloadStates[key] = DownloadState.Downloading
                        }

                        WorkInfo.State.SUCCEEDED -> {
                            downloadStates[key] = DownloadState.Completed
                            val msg = info.outputData.getString(DataDownloadWorker.KEY_MESSAGE)
                            if (!msg.isNullOrBlank()) showToast(msg)
                            cleanupObserver(key, id)
                        }

                        WorkInfo.State.FAILED -> {
                            downloadStates[key] = DownloadState.Ready
                            val msg = info.outputData.getString(DataDownloadWorker.KEY_ERROR)
                            if (!msg.isNullOrBlank()) showToast(msg)
                            cleanupObserver(key, id)
                        }

                        WorkInfo.State.CANCELLED -> {
                            val langCode = langCodeFor(key)
                            val hasData = prefs.getString("$LAST_UPDATE_PREFIX$langCode", null) != null
                            downloadStates[key] = if (hasData) DownloadState.Completed else DownloadState.Ready
                            cleanupObserver(key, id)
                        }
                    }
                }
            }
    }

    private fun cleanupObserver(
        key: String,
        id: UUID,
    ) {
        if (observedWorkIds[key] == id) {
            observedWorkIds.remove(key)
            observerJobs.remove(key)?.cancel()
        }
    }

    private fun observeActiveDownloads() {
        if (activeDownloadsObserverStarted) {
            reconcileKnownLanguages()
            return
        }
        activeDownloadsObserverStarted = true
        val wm = workManager ?: return
        viewModelScope.launch {
            wm.getWorkInfosByTagFlow(DataDownloadWorker.workTag(false)).collect {
                reconcileKnownLanguages()
            }
        }
    }

    private fun reconcileKnownLanguages() {
        downloadStates.keys.forEach { key ->
            val langCode = langCodeFor(key)
            val uniqueName = DataDownloadWorker.uniqueWorkName(false, langCode)
            // getWorkInfosForUniqueWork is async; use a one-shot check.
            viewModelScope.launch {
                val workInfos = withContext(Dispatchers.IO) { (workManager?.getWorkInfosForUniqueWork(uniqueName)?.get() ?: emptyList()) }
                val active = workInfos.firstOrNull { !it.state.isFinished }
                if (active != null) {
                    downloadStates[key] = DownloadState.Downloading
                    if (observedWorkIds[key] != active.id) observeWork(key, active.id)
                } else {
                    val finished = workInfos.firstOrNull { it.state.isFinished }
                    if (finished != null && !observedWorkIds.containsKey(key)) {
                        when (finished.state) {
                            WorkInfo.State.SUCCEEDED -> {
                                downloadStates[key] = DownloadState.Completed
                            }
                            WorkInfo.State.FAILED -> {
                                val hasData = prefs.getString("$LAST_UPDATE_PREFIX$langCode", null) != null
                                downloadStates[key] = if (hasData) DownloadState.Completed else DownloadState.Ready
                            }
                            WorkInfo.State.CANCELLED -> {
                                val hasData = prefs.getString("$LAST_UPDATE_PREFIX$langCode", null) != null
                                downloadStates[key] = if (hasData) DownloadState.Completed else DownloadState.Ready
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    /**
     * Checks for available updates using the data version API.
     * Sets state to Update if server has newer data.
     *
     * @param key The key identifying the download item.
     */
    private suspend fun checkForUpdates(key: String) {
        val currentState = downloadStates[key] ?: DownloadState.Ready
        if (currentState == DownloadState.Downloading) return

        val langCode = langCodeFor(key)

        val localLastUpdate = prefs.getString("$LAST_UPDATE_PREFIX$langCode", "1970-01-01") ?: "1970-01-01"

        try {
            val response = RetrofitClient.apiService.getDataVersion(langCode)

            val hasUpdate =
                response.versions.values.any { serverDate ->
                    isUpdateAvailable(localLastUpdate, serverDate)
                }

            withContext(Dispatchers.Main) {
                // Do not update state if data was deleted or is currently downloading.
                if (prefs.getString("$LAST_UPDATE_PREFIX$langCode", null) != null &&
                    downloadStates[key] != DownloadState.Downloading
                ) {
                    downloadStates[key] =
                        if (hasUpdate) DownloadState.Update else DownloadState.Completed
                }
            }
        } catch (e: IOException) {
            Log.w("DownloadVM", "Network error while checking updates for $key: ${e.message}")
        } catch (e: HttpException) {
            Log.w("DownloadVM", "Server error while checking updates for $key: ${e.code()}")
        } catch (e: SQLiteException) {
            Log.w("DownloadVM", "Database error while checking updates for $key: ${e.message}")
        } finally {
            coroutineContext[Job]?.let { checkUpdateJobs.remove(key, it) }
        }
    }

    /**
     * Checks all languages for updates.
     */
    private fun checkAllForUpdates() {
        downloadStates.keys.forEach { key ->
            // Only check languages that have been downloaded before.
            if (downloadStates[key] == DownloadState.Completed) {
                val job = viewModelScope.launch { checkForUpdates(key) }
                checkUpdateJobs[key] = job
            }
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
        checkUpdateJob?.cancel()
        checkUpdateJob = null
        checkUpdateJobs.values.forEach { it.cancel() }
        checkUpdateJobs.clear()
        _checkUpdateState.value = CheckUpdateState.Idle
    }

    /**
     * Cancels all ongoing downloads.
     */
    override fun onCleared() {
        super.onCleared()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        checkUpdateJobs.values.forEach { it.cancel() }
        checkUpdateJobs.clear()
        observerJobs.values.forEach { it.cancel() }
        observerJobs.clear()
    }

    /**
     * Deletes the downloaded data for the given language.
     * Clears local database, cached contract, and timestamp preference,
     * then resets state to Ready.
     *
     * @param key The key identifying the download item.
     * @param dispatcher The coroutine dispatcher for file/database I/O operations.
     */
    fun deleteLanguageData(
        key: String,
        dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
    ) {
        // Block new downloads immediately so Update or Update all cannot start a new download in this gap.
        downloadStates[key] = DownloadState.Downloading

        // Cancel any in-flight version check for this language.
        checkUpdateJobs.remove(key)?.cancel()

        val langCode = langCodeFor(key)
        workManager?.cancelUniqueWork(DataDownloadWorker.uniqueWorkName(false, langCode))

        viewModelScope.launch(dispatcher) {
            downloadJobs.remove(key)?.cancelAndJoin()

            val dbName = "${langCode.uppercase()}LanguageData.sqlite"
            getApplication<Application>().deleteDatabase(dbName)

            val conjugateDb =
                getApplication<Application>().getDatabasePath("${langCode.uppercase()}ConjugateData.sqlite")
            if (!conjugateDb.exists()) {
                val contractDir = File(getApplication<Application>().filesDir, "data-contracts")
                val contractFile = File(contractDir, "$langCode.yaml")
                if (contractFile.exists()) {
                    contractFile.delete()
                }
            }

            prefs.edit().remove("$LAST_UPDATE_PREFIX$langCode").apply()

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
        }
    }

    private fun showToast(msg: String) {
        viewModelScope.launch {
            _toastMessage.value = msg
            kotlinx.coroutines.delay(3000)
            _toastMessage.value = null
        }
    }
}

/**
 * Represents the state of the download button.
 */
enum class DownloadState {
    Ready,
    Downloading,
    Completed,
    Update,
}

/**
 * Represents the state of the check for updates button.
 */
enum class CheckUpdateState {
    Idle,
    Checking,
    Done,
}

/**
 * Data class to hold the state and actions related to downloading data.
 *
 * @param downloadStates A map of language keys to their current download states.
 * @param onDownloadAction Callback for handling download actions when a language is selected and confirmed.
 * @param onDownloadAll Callback for handling the action to download all languages.
 * @param initializeStates Callback to initialize download states for given languages.
 */
data class DownloadActions(
    val downloadStates: Map<String, DownloadState>,
    val onDownloadAction: (String, Boolean) -> Unit,
    val onDownloadAll: () -> Unit,
    val initializeStates: (List<String>) -> Unit,
    val onDeleteAction: ((String) -> Unit)? = null,
)

/**
 * Data class to hold the state and actions related to checking for updates.
 *
 * @param checkUpdateState The current state of checking for updates.
 * @param checkForNewData Callback to initiate checking for new data updates.
 * @param cancelCheckForNewData Callback to cancel the ongoing check for new data updates.
 */
data class CheckUpdateActions(
    val checkUpdateState: CheckUpdateState,
    val checkForNewData: () -> Unit,
    val cancelCheckForNewData: () -> Unit,
)
