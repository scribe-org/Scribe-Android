// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import be.scri.ui.screens.download.BaseDataDownloadViewModel
import be.scri.ui.screens.download.CheckUpdateActions
import be.scri.ui.screens.download.ConjugateDataDownloadViewModel
import be.scri.ui.screens.download.DataDownloadViewModel
import be.scri.ui.screens.download.DownloadActions

/**
 * Observes both [DataDownloadViewModel] and [ConjugateDataDownloadViewModel] and builds
 * [AppDownloadWiring] for use by the navigation graph and toast banner.
 */
@Composable
fun rememberAppDownloadWiring(
    downloadViewModel: DataDownloadViewModel,
    conjugateDownloadViewModel: ConjugateDataDownloadViewModel,
): AppDownloadWiring {
    val downloadToastMessage by downloadViewModel.toastMessage.collectAsState()
    val conjugateToastMessage by conjugateDownloadViewModel.toastMessage.collectAsState()

    return AppDownloadWiring(
        downloadActions = downloadViewModel.toDownloadActions(),
        checkUpdateActions = downloadViewModel.toCheckUpdateActions(),
        conjugateDownloadActions = conjugateDownloadViewModel.toDownloadActions(),
        conjugateCheckUpdateActions = conjugateDownloadViewModel.toCheckUpdateActions(),
        activeToastMessage = downloadToastMessage ?: conjugateToastMessage,
    )
}

private fun BaseDataDownloadViewModel.toDownloadActions(): DownloadActions =
    DownloadActions(
        downloadStates = downloadStates,
        onDownloadAction = ::handleDownloadAction,
        onDownloadAll = ::handleDownloadAllLanguages,
        initializeStates = ::initializeStates,
        onDeleteAction = { key -> deleteLanguageData(key) },
    )

@Composable
private fun BaseDataDownloadViewModel.toCheckUpdateActions(): CheckUpdateActions {
    val checkUpdateState by checkUpdateState.collectAsState()
    return CheckUpdateActions(
        checkUpdateState = checkUpdateState,
        checkForNewData = ::checkForNewData,
        cancelCheckForNewData = ::cancelCheckForNewData,
    )
}

/**
 * Displays a transient toast banner at the bottom of the screen when [activeToastMessage] is non-null.
 */
@Composable
fun AppToastBanner(
    activeToastMessage: String?,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = activeToastMessage != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color =
                if (isDarkTheme) {
                    MaterialTheme.colorScheme.primary
                        .copy(alpha = 0.2f)
                        .compositeOver(Color.Black)
                } else {
                    MaterialTheme.colorScheme.primary
                },
            border =
                if (isDarkTheme) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                } else {
                    null
                },
            shadowElevation = 8.dp,
        ) {
            Text(
                text = activeToastMessage ?: "",
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
