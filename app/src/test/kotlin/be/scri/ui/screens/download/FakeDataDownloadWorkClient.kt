// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import androidx.work.WorkInfo
import be.scri.helpers.dataupdate.DataDownloadRequest
import be.scri.helpers.dataupdate.DataDownloadTarget
import be.scri.helpers.dataupdate.DataDownloadWorkClient
import be.scri.helpers.dataupdate.DataDownloadWorkSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

/**
 * In-memory [DataDownloadWorkClient] for unit-testing download ViewModels without starting WorkManager.
 */
class FakeDataDownloadWorkClient : DataDownloadWorkClient {
    val enqueuedRequests = mutableListOf<DataDownloadRequest>()
    val cancelledTargets = mutableListOf<Pair<DataDownloadTarget, String>>()
    private val snapshotsFlow = MutableStateFlow<List<DataDownloadWorkSnapshot>>(emptyList())

    override fun enqueue(request: DataDownloadRequest): UUID {
        enqueuedRequests.add(request)
        val id = UUID.randomUUID()
        val updated =
            snapshotsFlow.value
                .filterNot { it.languageKey == request.languageKey && it.state.isActive() }
                .plus(
                    DataDownloadWorkSnapshot(
                        id = id,
                        languageKey = request.languageKey,
                        state = WorkInfo.State.ENQUEUED,
                        message = null,
                        fallbackState = request.fallbackState,
                    ),
                )
        snapshotsFlow.value = updated
        return id
    }

    override fun cancel(
        target: DataDownloadTarget,
        langCode: String,
    ) {
        cancelledTargets.add(target to langCode)
    }

    override fun observe(target: DataDownloadTarget): Flow<List<DataDownloadWorkSnapshot>> = snapshotsFlow

    fun emit(snapshots: List<DataDownloadWorkSnapshot>) {
        snapshotsFlow.value = snapshots
    }

    fun emitResult(
        id: UUID,
        languageKey: String,
        succeeded: Boolean,
        message: String,
        fallbackState: DownloadState = DownloadState.Ready,
    ) {
        val state = if (succeeded) WorkInfo.State.SUCCEEDED else WorkInfo.State.FAILED
        val updated =
            snapshotsFlow.value
                .filterNot { it.id == id }
                .plus(
                    DataDownloadWorkSnapshot(
                        id = id,
                        languageKey = languageKey,
                        state = state,
                        message = message,
                        fallbackState = fallbackState,
                    ),
                )
        snapshotsFlow.value = updated
    }

    private fun WorkInfo.State.isActive(): Boolean =
        this == WorkInfo.State.ENQUEUED ||
            this == WorkInfo.State.RUNNING ||
            this == WorkInfo.State.BLOCKED
}
