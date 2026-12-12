package be.scri.helpers.dataupdate

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.database.sqlite.SQLiteException
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import be.scri.R
import be.scri.data.remote.ConjugateDynamicDbHelper
import be.scri.data.remote.DynamicDbHelper
import be.scri.data.remote.RetrofitClient
import be.scri.helpers.StringUtils
import be.scri.helpers.data.ContractDataLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException

class DataDownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val languageKey = inputData.getString(KEY_LANGUAGE) ?: return Result.failure()
        val langCode = inputData.getString(KEY_LANG_CODE) ?: return Result.failure()
        val isConjugate = inputData.getBoolean(KEY_IS_CONJUGATE, false)
        val forceDownload = inputData.getBoolean(KEY_FORCE, false)
        val displayLang = languageKey.replaceFirstChar { it.uppercase() }

        val prefsName = if (isConjugate) CONJUGATE_DOWNLOAD_PREFS_NAME else DOWNLOAD_PREFS_NAME
        val lastUpdatePrefix = if (isConjugate) CONJUGATE_LAST_UPDATE_PREFIX else LAST_UPDATE_PREFIX
        val prefs = applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

        setForegroundSafe(createForegroundInfo(displayLang))

        return withContext(Dispatchers.IO) {
            try {
                val localLastUpdate = prefs.getString("$lastUpdatePrefix$langCode", "1970-01-01") ?: "1970-01-01"
                val response =
                    withTimeout(300_000) {
                        RetrofitClient.apiService.getData(langCode)
                    }
                val serverLastUpdate = response.contract.updatedAt

                if (!forceDownload && !isValidTimestamp(serverLastUpdate)) {
                    throw DateTimeParseException("Invalid timestamp", serverLastUpdate.orEmpty(), 0)
                }

                val updateNeeded = forceDownload || isUpdateAvailable(localLastUpdate, serverLastUpdate)
                if (updateNeeded) {
                    if (isConjugate) {
                        ConjugateDynamicDbHelper(applicationContext, langCode).syncConjugateDatabase(response)
                    } else {
                        DynamicDbHelper(applicationContext, langCode).syncDatabase(response)
                    }
                }

                val contractLoader = ContractDataLoader(applicationContext)
                val contractReady =
                    if (updateNeeded) {
                        contractLoader.downloadAndSaveContract(langCode)
                    } else {
                        contractLoader.loadOrDownloadContract(langCode) != null
                    }
                if (!contractReady) {
                    val template = applicationContext.getString(R.string.i18n_app_download_error_server)
                    val errorMsg = StringUtils.formatStringWithParams(template, "Contract download failed")
                    showCompletionNotification(displayLang, errorMsg, false)
                    return@withContext Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
                }

                if (updateNeeded && isValidTimestamp(serverLastUpdate)) {
                    prefs.edit().putString("$lastUpdatePrefix$langCode", serverLastUpdate).apply()
                }

                val msg =
                    if (updateNeeded) {
                        val template =
                            applicationContext.getString(
                                if (isConjugate) {
                                    R.string.i18n_app_download_menu_ui_conjugate_data_download_success
                                } else {
                                    R.string.i18n_app_download_menu_ui_download_data_download_success
                                },
                            )
                        StringUtils.formatStringWithParams(template, displayLang)
                    } else {
                        applicationContext.getString(R.string.i18n_app_download_menu_ui_download_data_generic_already_up_to_date)
                    }

                showCompletionNotification(displayLang, msg, true)
                Result.success(workDataOf(KEY_LANGUAGE to languageKey, KEY_MESSAGE to msg, KEY_UP_TO_DATE to (!updateNeeded)))
            } catch (e: IOException) {
                val template = applicationContext.getString(R.string.i18n_app_download_error_network)
                val errorMsg = StringUtils.formatStringWithParams(template, e.message ?: "")
                showCompletionNotification(displayLang, errorMsg, false)
                Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
            } catch (e: SQLiteException) {
                val template = applicationContext.getString(R.string.i18n_app_download_error_database)
                val errorMsg = StringUtils.formatStringWithParams(template, e.message ?: "")
                showCompletionNotification(displayLang, errorMsg, false)
                Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
            } catch (e: HttpException) {
                val template = applicationContext.getString(R.string.i18n_app_download_error_server)
                val errorMsg = StringUtils.formatStringWithParams(template, e.code().toString())
                showCompletionNotification(displayLang, errorMsg, false)
                Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
            } catch (e: DateTimeParseException) {
                val errorMsg = applicationContext.getString(R.string.i18n_app_download_error_invalid_response)
                showCompletionNotification(displayLang, errorMsg, false)
                Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
            } catch (e: TimeoutCancellationException) {
                val errorMsg = applicationContext.getString(R.string.i18n_app_download_error_timeout)
                showCompletionNotification(displayLang, errorMsg, false)
                Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val template = applicationContext.getString(R.string.i18n_app_download_error_server)
                val errorMsg = StringUtils.formatStringWithParams(template, e.message ?: e::class.simpleName ?: "")
                showCompletionNotification(displayLang, errorMsg, false)
                Result.failure(workDataOf(KEY_LANGUAGE to languageKey, KEY_ERROR to errorMsg))
            }
        }
    }

    private suspend fun setForegroundSafe(info: ForegroundInfo) {
        try {
            setForeground(info)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private fun createForegroundInfo(displayLang: String): ForegroundInfo {
        createChannel()
        val title = applicationContext.getString(R.string.i18n_app_download_menu_ui_download_data_title)
        val notification =
            NotificationCompat
                .Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_data_update)
                .setContentTitle(title)
                .setContentText(displayLang)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID + displayLang.hashCode(), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID + displayLang.hashCode(), notification)
        }
    }

    private fun showCompletionNotification(
        displayLang: String,
        message: String,
        success: Boolean,
    ) {
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return
        createChannel()
        val title =
            if (success) {
                applicationContext.getString(R.string.i18n_app_download_menu_ui_download_data_title)
            } else {
                applicationContext.getString(R.string.i18n_app_download_menu_ui_download_data_title)
            }
        val notification =
            NotificationCompat
                .Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_data_update)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(COMPLETION_NOTIFICATION_ID + displayLang.hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    private fun createChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.i18n_app_download_menu_ui_download_data_title),
                NotificationManager.IMPORTANCE_LOW,
            )
        manager.createNotificationChannel(channel)
    }

    private fun isUpdateAvailable(localUpdatedAt: String, serverUpdatedAt: String?): Boolean =
        DataVersionComparator.isUpdateAvailable(localUpdatedAt, serverUpdatedAt)

    private fun isValidTimestamp(value: String?): Boolean = runCatching { LocalDate.parse(value.orEmpty().take(10)) }.isSuccess

    companion object {
        const val KEY_LANGUAGE = "key_language"
        const val KEY_LANG_CODE = "key_lang_code"
        const val KEY_IS_CONJUGATE = "key_is_conjugate"
        const val KEY_FORCE = "key_force"
        const val KEY_ERROR = "key_error"
        const val KEY_MESSAGE = "key_message"
        const val KEY_UP_TO_DATE = "key_up_to_date"
        const val CHANNEL_ID = "scribe_data_downloads"
        private const val NOTIFICATION_ID = 2000
        private const val COMPLETION_NOTIFICATION_ID = 3000

        fun uniqueWorkName(isConjugate: Boolean, langCode: String): String {
            val type = if (isConjugate) "conjugate" else "keyboard"
            return "data_download_${type}_$langCode"
        }

        fun workTag(isConjugate: Boolean): String = if (isConjugate) "data_download_conjugate" else "data_download_keyboard"
    }
}
