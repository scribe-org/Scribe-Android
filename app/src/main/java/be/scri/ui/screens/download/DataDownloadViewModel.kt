// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.app.Application
import be.scri.helpers.dataupdate.DataDownloadTarget
import be.scri.helpers.dataupdate.DataDownloadWorkClient
import be.scri.helpers.dataupdate.WorkManagerDataDownloadClient

/** ViewModel to manage data download states and actions. */
class DataDownloadViewModel(
    application: Application,
    workClient: DataDownloadWorkClient,
) : BaseDataDownloadViewModel(
        application = application,
        config = DownloadViewModelConfig(target = DataDownloadTarget.KEYBOARDS),
        workClient = workClient,
    ) {
    constructor(application: Application) : this(
        application = application,
        workClient = WorkManagerDataDownloadClient(application),
    )
}
