// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteException
import android.util.Log
import be.scri.R
import be.scri.data.model.DataVersionResponse
import be.scri.data.model.requireComplete
import be.scri.data.remote.DownloadRetry
import be.scri.data.remote.RetrofitClient
import be.scri.helpers.StringUtils
import be.scri.helpers.data.ContractDataLoader
import com.google.gson.JsonParseException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.format.DateTimeParseException
import kotlin.coroutines.coroutineContext

/**
 * Outcome of executing one language data download.
 */
data class DataDownloadOutcome(
    val succeeded: Boolean,
    val message: String,
)

/**
 * Performs the network download, contract refresh, and SQLite sync for one language pack.
 * Shared by [DataDownloadWorker] and directly unit-testable without WorkManager runtime setup.
 */
class DataDownloadExecutor(
    private val application: Application,
    private val target: DataDownloadTarget,
    private val retryDelaysMillis: List<Long> = DownloadRetry.DEFAULT_DELAYS_MILLIS,
    private val contractLoaderFactory: (Application, List<Long>) -> ContractDataLoader = ::ContractDataLoader,
    private val mutex: Mutex = sharedMutex,
) {
    suspend fun execute(
        languageKey: String,
        langCode: String,
        forceDownload: Boolean,
    ): DataDownloadOutcome =
        mutex.withLock {
            val prefs = application.getSharedPreferences(target.prefsName, Context.MODE_PRIVATE)
            val localLastUpdate =
                prefs.getString("${target.lastUpdatePrefix}$langCode", DEFAULT_TIMESTAMP) ?: DEFAULT_TIMESTAMP
            val displayLang = languageKey.replaceFirstChar { it.uppercase() }

            try {
                runDownload(prefs, langCode, displayLang, localLastUpdate, forceDownload)
            } catch (e: SocketTimeoutException) {
                Log.w(target.logTag, "Download timed out for $langCode", e)
                DataDownloadOutcome(false, application.getString(R.string.i18n_app_download_error_timeout))
            } catch (e: IOException) {
                val template = application.getString(R.string.i18n_app_download_error_network)
                DataDownloadOutcome(false, StringUtils.formatStringWithParams(template, e.message ?: ""))
            } catch (e: SQLiteException) {
                val template = application.getString(R.string.i18n_app_download_error_database)
                DataDownloadOutcome(false, StringUtils.formatStringWithParams(template, e.message ?: ""))
            } catch (e: HttpException) {
                val template = application.getString(R.string.i18n_app_download_error_server)
                DataDownloadOutcome(false, StringUtils.formatStringWithParams(template, e.code().toString()))
            } catch (e: DateTimeParseException) {
                Log.w(target.logTag, "Invalid server timestamp for $langCode", e)
                DataDownloadOutcome(false, application.getString(R.string.i18n_app_download_error_invalid_response))
            } catch (e: JsonParseException) {
                Log.w(target.logTag, "Unusable data response for $langCode", e)
                DataDownloadOutcome(false, application.getString(R.string.i18n_app_download_error_invalid_response))
            }
        }

    private suspend fun runDownload(
        prefs: SharedPreferences,
        langCode: String,
        displayLang: String,
        localLastUpdate: String,
        forceDownload: Boolean,
    ): DataDownloadOutcome {
        val dataVersion = fetchDataVersion(langCode)
        val serverVersion =
            dataVersion?.let {
                val relevantVersions =
                    target.dataTables?.let { tables ->
                        DataVersionComparator.versionsForTables(it.versions.orEmpty(), tables)
                    } ?: it.versions.orEmpty()
                DataVersionComparator.latestVersion(relevantVersions)
            }
        val alreadyCurrent =
            !forceDownload &&
                DataVersionComparator.isValid(serverVersion) &&
                !DataVersionComparator.isUpdateAvailable(localLastUpdate, serverVersion)
        val response =
            if (alreadyCurrent) {
                null
            } else {
                DownloadRetry.withBackoff(retryDelaysMillis) {
                    RetrofitClient.apiService.getData(langCode).requireComplete(langCode)
                }
            }
        val serverLastUpdate = serverVersion ?: response?.contract?.updatedAt

        if (!forceDownload && !DataVersionComparator.isValid(serverLastUpdate)) {
            throw DateTimeParseException("Invalid timestamp", serverLastUpdate.orEmpty(), 0)
        }

        val updateNeeded =
            response != null &&
                (forceDownload || DataVersionComparator.isUpdateAvailable(localLastUpdate, serverLastUpdate))
        val contractLoader = contractLoaderFactory(application, retryDelaysMillis)
        val newContract = if (updateNeeded) contractLoader.fetchContract(langCode) else null
        val contractReady =
            if (updateNeeded) {
                storageMutex.withLock {
                    coroutineContext.ensureActive()
                    val saved =
                        newContract != null &&
                            contractLoader.saveContractThenReplaceData(langCode, newContract) {
                                target.syncDatabase(application, langCode, checkNotNull(response))
                            }
                    if (saved && DataVersionComparator.isValid(serverLastUpdate)) {
                        coroutineContext.ensureActive()
                        prefs.edit().putString("${target.lastUpdatePrefix}$langCode", serverLastUpdate).apply()
                    }
                    saved
                }
            } else {
                contractLoader.loadOrDownloadContract(langCode) != null
            }

        if (!contractReady) {
            val template = application.getString(R.string.i18n_app_download_error_server)
            val errorMsg = StringUtils.formatStringWithParams(template, "Contract download failed")
            return DataDownloadOutcome(false, errorMsg)
        }

        val message =
            when {
                dataVersion?.hasNewerApiVersion == true ->
                    application.getString(R.string.i18n_app_update_required_for_new_data)
                updateNeeded -> {
                    val template = application.getString(target.downloadSuccessResId)
                    StringUtils.formatStringWithParams(template, displayLang)
                }
                else ->
                    application.getString(
                        R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date,
                    )
            }
        return DataDownloadOutcome(true, message)
    }

    private suspend fun fetchDataVersion(langCode: String): DataVersionResponse? =
        try {
            RetrofitClient.apiService.getDataVersion(langCode)
        } catch (e: IOException) {
            Log.w(target.logTag, "Could not fetch data version for $langCode", e)
            null
        } catch (e: HttpException) {
            Log.w(target.logTag, "Data version request failed for $langCode: ${e.code()}")
            null
        } catch (e: JsonParseException) {
            Log.w(target.logTag, "Unreadable data version for $langCode", e)
            null
        }

    companion object {
        private const val DEFAULT_TIMESTAMP = "1970-01-01"
        internal val sharedMutex = Mutex()
        private val storageMutex = Mutex()

        /**
         * Serializes local SQLite, contract, and timestamp mutations so deletions cannot race
         * with an active worker writing data, without stalling deletes on slow network calls.
         */
        suspend fun <T> withStorageLock(block: suspend () -> T): T = storageMutex.withLock { block() }
    }
}
