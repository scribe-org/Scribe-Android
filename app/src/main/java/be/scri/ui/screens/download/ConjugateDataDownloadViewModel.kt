// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import be.scri.R
import be.scri.data.remote.ConjugateDynamicDbHelper
import be.scri.helpers.dataupdate.CONJUGATE_DATA_TABLES
import be.scri.helpers.dataupdate.CONJUGATE_DOWNLOAD_PREFS_NAME
import be.scri.helpers.dataupdate.CONJUGATE_LAST_UPDATE_PREFIX

/** ViewModel to manage conjugate data download states and actions. */
class ConjugateDataDownloadViewModel(
    application: Application,
) : BaseDataDownloadViewModel(
        application = application,
        config =
            DownloadViewModelConfig(
                prefsName = CONJUGATE_DOWNLOAD_PREFS_NAME,
                lastUpdatePrefix = CONJUGATE_LAST_UPDATE_PREFIX,
                alreadyUpToDateResId = R.string.i18n_app_download_menu_ui_conjugate_data_already_up_to_date,
                downloadSuccessResId = R.string.i18n_app_download_menu_ui_conjugate_data_download_success,
                primaryDbSuffix = "ConjugateData.sqlite",
                secondaryDbSuffix = "LanguageData.sqlite",
                logTag = "ConjugateDownloadVM",
                dataTables = CONJUGATE_DATA_TABLES,
                syncDatabase = { app, langCode, response ->
                    ConjugateDynamicDbHelper(app, langCode).syncConjugateDatabase(response)
                },
            ),
    )
