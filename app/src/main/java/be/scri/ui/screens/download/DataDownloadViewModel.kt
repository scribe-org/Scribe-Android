// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import be.scri.R
import be.scri.data.remote.DynamicDbHelper
import be.scri.helpers.dataupdate.DOWNLOAD_PREFS_NAME
import be.scri.helpers.dataupdate.LAST_UPDATE_PREFIX

/** ViewModel to manage data download states and actions. */
class DataDownloadViewModel(
    application: Application,
) : BaseDataDownloadViewModel(
        application = application,
        config =
            DownloadViewModelConfig(
                prefsName = DOWNLOAD_PREFS_NAME,
                lastUpdatePrefix = LAST_UPDATE_PREFIX,
                alreadyUpToDateResId = R.string.i18n_app_download_menu_ui_download_data_already_up_to_date,
                downloadSuccessResId = R.string.i18n_app_download_menu_ui_download_data_download_success,
                primaryDbSuffix = "LanguageData.sqlite",
                secondaryDbSuffix = "ConjugateData.sqlite",
                logTag = "DownloadVM",
                syncDatabase = { app, langCode, response ->
                    DynamicDbHelper(app, langCode).syncDatabase(response)
                },
            ),
    )
