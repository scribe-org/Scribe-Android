// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import androidx.annotation.StringRes
import be.scri.helpers.dataupdate.DataDownloadTarget

/**
 * Configuration describing a specific language data download target (general or conjugate).
 */
data class DownloadViewModelConfig(
    val target: DataDownloadTarget,
    val prefsName: String = target.prefsName,
    val lastUpdatePrefix: String = target.lastUpdatePrefix,
    @StringRes
    val alreadyUpToDateResId: Int = target.alreadyUpToDateResId,
    @StringRes
    val downloadSuccessResId: Int = target.downloadSuccessResId,
    val primaryDbSuffix: String = target.primaryDbSuffix,
    /** Suffix of the companion database; only checked to decide whether the shared contract file can be deleted. */
    val secondaryDbSuffix: String = target.secondaryDbSuffix,
    val logTag: String = target.logTag,
    /** Table names to consider when checking for updates; `null` means every table counts towards updates. */
    val dataTables: Set<String>? = target.dataTables,
)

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
