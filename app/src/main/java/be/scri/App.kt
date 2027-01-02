// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("ktlint:standard:kdoc")
/**
 * Handles application-level initialization and sets the default night mode based on user configuration.
 */

package be.scri

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import be.scri.navigation.AppToastBanner
import be.scri.navigation.PagerCallbacks
import be.scri.navigation.ScribeNavGraph
import be.scri.navigation.rememberAppDownloadWiring
import be.scri.ui.common.bottombar.BottomBarScreen
import be.scri.ui.common.bottombar.ScribeBottomBar
import be.scri.ui.screens.download.ConjugateDataDownloadViewModel
import be.scri.ui.screens.download.DataDownloadViewModel
import be.scri.ui.theme.ScribeTheme
import kotlinx.coroutines.launch

/**
 * The root composable function that sets up the app's theme, navigation, and screen layout.
 *
 * This function provides the primary navigation structure of the app using [ScribeNavGraph] and configures
 * the bottom navigation bar using [ScribeBottomBar].
 *
 * @param pagerState The pager state managing horizontal screen swipes.
 * @param navController Navigation controller for composable destinations.
 * @param onDarkModeChange Callback triggered when the user changes the dark mode setting.
 * @param onIncreaseTextSizeChange Callback triggered when the user changes the text size setting.
 * @param resetHints Callback to reset all hint dialog states.
 * @param isHintChanged A map indicating which hints have been changed or dismissed.
 * @param onDismiss Callback called when a hint dialog is dismissed.
 * @param context The Android application context.
 * @param isDarkTheme Flag to indicate if dark theme is enabled.
 * @param isIncreaseTextSize Flag to indicate if increased text size is enabled.
 * @param modifier Optional layout modifier for UI customization.
 * @param downloadViewModel ViewModel managing general language data downloads.
 * @param conjugateDownloadViewModel ViewModel managing conjugate data downloads.
 */
@Suppress("LongParameterList")
@SuppressLint("ComposeModifierMissing", "LongParameterList")
@Composable
fun ScribeApp(
    pagerState: PagerState,
    navController: NavHostController,
    onDarkModeChange: (Boolean) -> Unit,
    onIncreaseTextSizeChange: (Boolean) -> Unit,
    resetHints: () -> Unit,
    @SuppressLint("ComposeUnstableCollections") isHintChanged: Map<Int, Boolean>,
    onDismiss: (Int) -> Unit,
    context: Context,
    isDarkTheme: Boolean,
    isIncreaseTextSize: Boolean,
    modifier: Modifier = Modifier,
    downloadViewModel: DataDownloadViewModel = viewModel(),
    conjugateDownloadViewModel: ConjugateDataDownloadViewModel = viewModel(),
) {
    val coroutineScope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val downloadWiring = rememberAppDownloadWiring(downloadViewModel, conjugateDownloadViewModel)
    val screens = remember(context) { BottomBarScreen.getScreens() }
    val callbacks =
        remember(isDarkTheme, onDarkModeChange, onIncreaseTextSizeChange, resetHints, onDismiss) {
            PagerCallbacks(
                isDarkTheme = isDarkTheme,
                onDarkModeChange = onDarkModeChange,
                onIncreaseTextSizeChange = onIncreaseTextSizeChange,
                resetHints = resetHints,
                onDismissHint = onDismiss,
            )
        }

    ScribeTheme(
        useDarkTheme = isDarkTheme,
        isIncreaseTextSize = isIncreaseTextSize,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Scaffold(
                bottomBar = {
                    ScribeBottomBar(
                        onItemClick = {
                            coroutineScope.launch {
                                if (navBackStackEntry?.destination?.route != "pager") {
                                    navController.popBackStack()
                                }
                                pagerState.animateScrollToPage(it)
                            }
                        },
                        pagerState = pagerState,
                        modifier = Modifier,
                        screens = screens,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) { innerPadding ->
                ScribeNavGraph(
                    navController = navController,
                    pagerState = pagerState,
                    screens = screens,
                    isHintChanged = isHintChanged,
                    callbacks = callbacks,
                    downloadWiring = downloadWiring,
                    context = context,
                    innerPadding = innerPadding,
                )
            }

            AppToastBanner(
                activeToastMessage = downloadWiring.activeToastMessage,
                isDarkTheme = isDarkTheme,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 120.dp, start = 16.dp, end = 16.dp),
            )
        }
    }
}
