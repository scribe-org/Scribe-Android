// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import be.scri.ui.screens.download.DownloadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Parameters needed to enqueue a background language data download.
 */
data class DataDownloadRequest(
    val target: DataDownloadTarget,
    val languageKey: String,
    val langCode: String,
    val forceDownload: Boolean,
    val fallbackState: DownloadState,
)

/**
 * Minimal snapshot of a WorkManager download job consumed by the download ViewModels.
 */
data class DataDownloadWorkSnapshot(
    val id: UUID,
    val languageKey: String,
    val state: WorkInfo.State,
    val message: String?,
    val fallbackState: DownloadState,
)

/**
 * Abstraction over WorkManager operations for language data downloads.
 */
interface DataDownloadWorkClient {
    fun enqueue(request: DataDownloadRequest): UUID

    fun cancel(
        target: DataDownloadTarget,
        langCode: String,
    )

    fun observe(target: DataDownloadTarget): Flow<List<DataDownloadWorkSnapshot>>
}

/**
 * Production [DataDownloadWorkClient] backed by [WorkManager].
 */
class WorkManagerDataDownloadClient(
    private val context: Context,
) : DataDownloadWorkClient {
    override fun enqueue(request: DataDownloadRequest): UUID {
        val workRequest =
            OneTimeWorkRequestBuilder<DataDownloadWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                ).addTag(request.target.workTag())
                .addTag(languageTag(request.languageKey))
                .setInputData(
                    workDataOf(
                        DataDownloadWorker.KEY_TARGET to request.target.name,
                        DataDownloadWorker.KEY_LANGUAGE_KEY to request.languageKey,
                        DataDownloadWorker.KEY_LANG_CODE to request.langCode,
                        DataDownloadWorker.KEY_FORCE_DOWNLOAD to request.forceDownload,
                        DataDownloadWorker.KEY_FALLBACK_STATE to request.fallbackState.name,
                    ),
                ).build()

        val policy = if (request.forceDownload) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(
            request.target.uniqueWorkName(request.langCode),
            policy,
            workRequest,
        )
        return workRequest.id
    }

    override fun cancel(
        target: DataDownloadTarget,
        langCode: String,
    ) {
        WorkManager.getInstance(context).cancelUniqueWork(target.uniqueWorkName(langCode))
    }

    override fun observe(target: DataDownloadTarget): Flow<List<DataDownloadWorkSnapshot>> =
        WorkManager.getInstance(context).getWorkInfosByTagFlow(target.workTag()).map { infos ->
            infos.mapNotNull { info -> info.toSnapshot() }
        }

    companion object {
        private const val LANGUAGE_TAG_PREFIX = "data_download_lang_"

        fun languageTag(languageKey: String): String = "$LANGUAGE_TAG_PREFIX$languageKey"

        internal fun WorkInfo.toSnapshot(): DataDownloadWorkSnapshot? {
            val languageKey =
                outputData.getString(DataDownloadWorker.KEY_LANGUAGE_KEY)
                    ?: tags
                        .firstOrNull { it.startsWith(LANGUAGE_TAG_PREFIX) }
                        ?.removePrefix(LANGUAGE_TAG_PREFIX)
                    ?: return null
            val fallbackName = outputData.getString(DataDownloadWorker.KEY_FALLBACK_STATE)
            val fallbackState =
                DownloadState.entries.firstOrNull { it.name == fallbackName } ?: DownloadState.Ready
            return DataDownloadWorkSnapshot(
                id = id,
                languageKey = languageKey,
                state = state,
                message = outputData.getString(DataDownloadWorker.KEY_MESSAGE),
                fallbackState = fallbackState,
            )
        }
    }
}
