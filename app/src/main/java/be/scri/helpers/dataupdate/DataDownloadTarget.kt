// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.app.Application
import be.scri.R
import be.scri.data.model.DataResponse
import be.scri.data.remote.ConjugateDynamicDbHelper
import be.scri.data.remote.DynamicDbHelper

/**
 * Identifies which downloadable dataset a WorkManager download operates on.
 */
enum class DataDownloadTarget {
    KEYBOARDS {
        override val prefsName = DOWNLOAD_PREFS_NAME
        override val lastUpdatePrefix = LAST_UPDATE_PREFIX
        override val alreadyUpToDateResId = R.string.i18n_app_download_menu_ui_download_data_already_up_to_date
        override val downloadSuccessResId = R.string.i18n_app_download_menu_ui_download_data_download_success
        override val channelNameResId = R.string.i18n_app_download_menu_option_scribe_title
        override val notificationRoute = DataUpdateNotifier.ROUTE_KEYBOARDS
        override val primaryDbSuffix = "LanguageData.sqlite"
        override val secondaryDbSuffix = "ConjugateData.sqlite"
        override val logTag = "DownloadVM"
        override val dataTables: Set<String>? = null

        override fun syncDatabase(
            app: Application,
            langCode: String,
            response: DataResponse,
        ) {
            DynamicDbHelper(app, langCode).syncDatabase(response)
        }
    },
    CONJUGATE {
        override val prefsName = CONJUGATE_DOWNLOAD_PREFS_NAME
        override val lastUpdatePrefix = CONJUGATE_LAST_UPDATE_PREFIX
        override val alreadyUpToDateResId = R.string.i18n_app_download_menu_ui_conjugate_data_already_up_to_date
        override val downloadSuccessResId = R.string.i18n_app_download_menu_ui_conjugate_data_download_success
        override val channelNameResId = R.string.i18n_app_download_menu_option_conjugate_title
        override val notificationRoute = DataUpdateNotifier.ROUTE_CONJUGATE
        override val primaryDbSuffix = "ConjugateData.sqlite"
        override val secondaryDbSuffix = "LanguageData.sqlite"
        override val logTag = "ConjugateDownloadVM"
        override val dataTables: Set<String> = CONJUGATE_DATA_TABLES

        override fun syncDatabase(
            app: Application,
            langCode: String,
            response: DataResponse,
        ) {
            ConjugateDynamicDbHelper(app, langCode).syncConjugateDatabase(response)
        }
    },
    ;

    abstract val prefsName: String
    abstract val lastUpdatePrefix: String
    abstract val alreadyUpToDateResId: Int
    abstract val downloadSuccessResId: Int
    abstract val channelNameResId: Int
    abstract val notificationRoute: String
    abstract val primaryDbSuffix: String
    abstract val secondaryDbSuffix: String
    abstract val logTag: String
    abstract val dataTables: Set<String>?

    abstract fun syncDatabase(
        app: Application,
        langCode: String,
        response: DataResponse,
    )

    fun uniqueWorkName(langCode: String): String = "data_download_${name.lowercase()}_${langCode.lowercase()}"

    fun workTag(): String = "data_download_target_${name.lowercase()}"

    fun notificationChannelId(): String = "scribe_data_downloads_${name.lowercase()}"

    companion object {
        fun fromName(name: String?): DataDownloadTarget? = entries.firstOrNull { it.name == name }
    }
}
