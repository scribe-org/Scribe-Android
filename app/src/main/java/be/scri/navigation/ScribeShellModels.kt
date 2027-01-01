// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.navigation

import be.scri.ui.screens.download.CheckUpdateActions
import be.scri.ui.screens.download.DownloadActions

/**
 * Aggregated download/update action holders and active toast message for the app shell.
 */
data class AppDownloadWiring(
    val downloadActions: DownloadActions,
    val checkUpdateActions: CheckUpdateActions,
    val conjugateDownloadActions: DownloadActions,
    val conjugateCheckUpdateActions: CheckUpdateActions,
    val activeToastMessage: String?,
)

/**
 * Callbacks and theme state passed from the root activity/app shell down to the pager tabs.
 */
data class PagerCallbacks(
    val isDarkTheme: Boolean,
    val onDarkModeChange: (Boolean) -> Unit,
    val onIncreaseTextSizeChange: (Boolean) -> Unit,
    val resetHints: () -> Unit,
    val onDismissHint: (Int) -> Unit,
)
