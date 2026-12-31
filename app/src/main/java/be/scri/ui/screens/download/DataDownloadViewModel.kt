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
import be.scri.R
import be.scri.data.model.DataVersionResponse
import be.scri.data.model.requireComplete
import be.scri.data.remote.DownloadRetry
import be.scri.data.remote.DynamicDbHelper
import be.scri.data.remote.RetrofitClient
import be.scri.helpers.LanguageMappingConstants
import be.scri.helpers.NetworkMonitor
import be.scri.helpers.StringUtils
import be.scri.helpers.data.ContractDataLoader
import be.scri.helpers.dataupdate.DOWNLOAD_PREFS_NAME
import be.scri.helpers.dataupdate.DataVersionComparator
import be.scri.helpers.dataupdate.LAST_UPDATE_PREFIX
import com.google.gson.JsonParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.format.DateTimeParseException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** ViewModel to manage data download states and actions. */
@Suppress("TooManyFunctions")
class DataDownloadViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private companion object {
        private const val TAG = "DownloadVM"
    }

    val downloadStates = mutableStateMapOf<String, DownloadState>()
    private val downloadSemaphore = kotlinx.coroutines.sync.Semaphore(1)

    @VisibleForTesting
    internal var retryDelaysMillis = DownloadRetry.DEFAULT_DELAYS_MILLIS

    @VisibleForTesting
    internal val downloadJobs = ConcurrentHashMap<String, Job>()

    @VisibleForTesting
    internal val checkUpdateJobs = ConcurrentHashMap<String, Job>()

    @VisibleForTesting
    internal val failedUpdateCheckKeys = ConcurrentHashMap.newKeySet<String>()

    private val prefs = getApplication<Application>().getSharedPreferences(DOWNLOAD_PREFS_NAME, Context.MODE_PRIVATE)
    private val _checkUpdateState = MutableStateFlow(CheckUpdateState.Idle)
    val checkUpdateState = _checkUpdateState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage = _toastMessage.asStateFlow()

    private var checkUpdateJob: Job? = null
    private var updateAllJob: Job? = null
    private var toastJob: Job? = null

    /**
     * Initializes the download states for the provided languages.
     *
     * @param languages A list of language keys to initialize states for.
     */
    fun initializeStates(languages: List<String>) {
        _checkUpdateState.compareAndSet(CheckUpdateState.Done, CheckUpdateState.Idle)

        languages.forEach { key ->
            if (downloadStates.containsKey(key)) return@forEach

            val langCode =
                LanguageMappingConstants
                    .getLanguageAlias(
                        key.replaceFirstChar { it.uppercase() },
                    ).lowercase()

            // Check if a timestamp exists in SharedPreferences.
            val savedTimestamp = prefs.getString("$LAST_UPDATE_PREFIX$langCode", null)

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

    /**
     * Returns the response of `data-version/{lang}`, the same source the update check uses.
     * Returns `null` if that request fails.
     */
    private suspend fun fetchDataVersion(langCode: String): DataVersionResponse? =
        try {
            RetrofitClient.apiService.getDataVersion(langCode)
        } catch (e: IOException) {
            Log.w(TAG, "Could not fetch data version for $langCode", e)
            null
        } catch (e: HttpException) {
            Log.w(TAG, "Data version request failed for $langCode: ${e.code()}")
            null
        } catch (e: JsonParseException) {
            Log.w(TAG, "Unreadable data version for $langCode", e)
            null
        }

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
        if (forceDownload) {
            downloadJobs[key]?.cancel()
        } else {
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

        val langCode =
            LanguageMappingConstants
                .getLanguageAlias(
                    key.replaceFirstChar { it.uppercase() },
                ).lowercase()

        val hasSavedTimestamp = !prefs.getString("$LAST_UPDATE_PREFIX$langCode", null).isNullOrBlank()
        val errorFallbackState =
            when {
                currentState == DownloadState.Downloading -> {
                    if (hasSavedTimestamp) DownloadState.Update else DownloadState.Ready
                }

                currentState == DownloadState.Update -> {
                    DownloadState.Update
                }

                hasSavedTimestamp && !forceDownload -> {
                    DownloadState.Update
                }

                else -> {
                    currentState
                }
            }

        // Set to downloading before hitting the network.
        downloadStates[key] = DownloadState.Downloading

        val localLastUpdate = prefs.getString("$LAST_UPDATE_PREFIX$langCode", "1970-01-01") ?: "1970-01-01"

        // Store the job so we can cancel it later if needed.
        downloadJobs[key] =
            viewModelScope.launch(Dispatchers.IO) {
                downloadSemaphore.acquire()
                try {
                    // Fetch API.
                    val dataVersion = fetchDataVersion(langCode)
                    val serverVersion = dataVersion?.let { DataVersionComparator.latestVersion(it.versions.orEmpty()) }
                    val alreadyCurrent =
                        !forceDownload &&
                            DataVersionComparator.isValid(serverVersion) &&
                            !isUpdateAvailable(localLastUpdate, serverVersion)
                    val response =
                        if (alreadyCurrent) {
                            null
                        } else {
                            DownloadRetry.withBackoff(retryDelaysMillis) {
                                RetrofitClient.apiService.getData(langCode).requireComplete(langCode)
                            }
                        }
                    val serverLastUpdate = serverVersion ?: response?.contract?.updatedAt

                    // Comparator treats a bad timestamp as "not newer", which would skip the download.
                    if (!forceDownload && !DataVersionComparator.isValid(serverLastUpdate)) {
                        throw DateTimeParseException("Invalid timestamp", serverLastUpdate.orEmpty(), 0)
                    }

                    // Always download when forcing, or when update is available.
                    val updateNeeded =
                        response != null && (forceDownload || isUpdateAvailable(localLastUpdate, serverLastUpdate))
                    // Refresh the contract along with new data; otherwise download it only if missing or unreadable.
                    val contractLoader = ContractDataLoader(getApplication(), retryDelaysMillis)
                    val newContract = if (updateNeeded) contractLoader.fetchContract(langCode) else null
                    val contractReady =
                        if (updateNeeded) {
                            newContract != null &&
                                contractLoader.saveContractThenReplaceData(langCode, newContract) {
                                    DynamicDbHelper(getApplication(), langCode).syncDatabase(checkNotNull(response))
                                }
                        } else {
                            contractLoader.loadOrDownloadContract(langCode) != null
                        }
                    if (!contractReady) {
                        val template =
                            getApplication<Application>().getString(
                                R.string.i18n_app_download_error_server,
                            )
                        val errorMsg = StringUtils.formatStringWithParams(template, "Contract download failed")
                        updateErrorState(key, errorMsg, errorFallbackState)
                        return@launch
                    }

                    // Save timestamp only if both database and contract saved successfully.
                    if (updateNeeded && DataVersionComparator.isValid(serverLastUpdate)) {
                        prefs.edit().putString("$LAST_UPDATE_PREFIX$langCode", serverLastUpdate).apply()
                    }

                    withContext(Dispatchers.Main) {
                        downloadStates[key] = DownloadState.Completed
                        val msg =
                            if (dataVersion?.hasNewerApiVersion == true) {
                                getApplication<Application>().getString(R.string.i18n_app_update_required_for_new_data)
                            } else if (updateNeeded) {
                                val template =
                                    getApplication<Application>().getString(
                                        R.string.i18n_app_download_menu_ui_download_data_download_success,
                                    )
                                StringUtils.formatStringWithParams(template, displayLang)
                            } else {
                                getApplication<Application>().getString(
                                    R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date,
                                )
                            }
                        showToast(msg)
                    }
                } catch (e: SocketTimeoutException) {
                    Log.w(TAG, "Download timed out for $langCode", e)
                    val errorMsg =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_error_timeout,
                        )
                    updateErrorState(key, errorMsg, errorFallbackState)
                } catch (e: IOException) {
                    val template =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_error_network,
                        )
                    val errorMsg = StringUtils.formatStringWithParams(template, e.message ?: "")
                    updateErrorState(key, errorMsg, errorFallbackState)
                } catch (e: SQLiteException) {
                    val template =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_error_database,
                        )
                    val errorMsg = StringUtils.formatStringWithParams(template, e.message ?: "")
                    updateErrorState(key, errorMsg, errorFallbackState)
                } catch (e: HttpException) {
                    val template =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_error_server,
                        )
                    val errorMsg = StringUtils.formatStringWithParams(template, e.code().toString())
                    updateErrorState(key, errorMsg, errorFallbackState)
                } catch (e: DateTimeParseException) {
                    val errorMsg =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_error_invalid_response,
                        )
                    updateErrorState(key, errorMsg, errorFallbackState)
                } catch (e: JsonParseException) {
                    Log.w(TAG, "Unusable data response for $langCode", e)
                    val errorMsg =
                        getApplication<Application>().getString(
                            R.string.i18n_app_download_error_invalid_response,
                        )
                    updateErrorState(key, errorMsg, errorFallbackState)
                } finally {
                    // Clean up the job reference when done.
                    downloadSemaphore.release()
                    coroutineContext[Job]?.let { downloadJobs.remove(key, it) }
                }
            }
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

    /**
     * Checks for available updates using the data version API.
     * Sets state to Update if server has newer data.
     *
     * @param key The key identifying the download item.
     */
    private suspend fun checkForUpdates(key: String) {
        val currentState = downloadStates[key] ?: DownloadState.Ready
        if (currentState == DownloadState.Downloading) return

        failedUpdateCheckKeys.remove(key)

        val langCode =
            LanguageMappingConstants
                .getLanguageAlias(key.replaceFirstChar { it.uppercase() })
                .lowercase()

        val localLastUpdate = prefs.getString("$LAST_UPDATE_PREFIX$langCode", "1970-01-01") ?: "1970-01-01"

        try {
            val response = RetrofitClient.apiService.getDataVersion(langCode)

            val hasUpdate =
                response.versions.orEmpty().values.any { serverDate ->
                    isUpdateAvailable(localLastUpdate, serverDate)
                }

            withContext(Dispatchers.Main) {
                // Do not update state if data was deleted or is currently downloading.
                if (prefs.getString("$LAST_UPDATE_PREFIX$langCode", null) != null &&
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
            Log.w(TAG, "Network error while checking updates for $key", e)
        } catch (e: HttpException) {
            failedUpdateCheckKeys.add(key)
            Log.w(TAG, "Server error while checking updates for $key: ${e.code()}")
        } catch (e: JsonParseException) {
            failedUpdateCheckKeys.add(key)
            Log.w(TAG, "Unreadable response while checking updates for $key", e)
        } catch (e: SQLiteException) {
            failedUpdateCheckKeys.add(key)
            Log.w(TAG, "Database error while checking updates for $key", e)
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
     * Updates the error state for a given key and shows a toast message.
     *
     * @param key The key identifying the download item.
     * @param message The error message to display in the toast.
     */
    private suspend fun updateErrorState(
        key: String,
        message: String,
        fallbackState: DownloadState = DownloadState.Ready,
    ) {
        withContext(Dispatchers.Main) {
            // Preserve Update state when an update fails so Update all can retry it.
            downloadStates[key] = fallbackState
            showToast(message)
        }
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
        failedUpdateCheckKeys.remove(key)

        val langCode =
            LanguageMappingConstants
                .getLanguageAlias(
                    key.replaceFirstChar { it.uppercase() },
                ).lowercase()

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
        toastJob?.cancel()
        toastJob =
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
