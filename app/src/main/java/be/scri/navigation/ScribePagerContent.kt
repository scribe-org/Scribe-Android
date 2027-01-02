// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.navigation

import android.annotation.SuppressLint
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import be.scri.R
import be.scri.helpers.AppFlavor
import be.scri.helpers.FlavorProvider
import be.scri.ui.common.appcomponents.HintDialog
import be.scri.ui.common.bottombar.BottomBarScreen
import be.scri.ui.screens.ConjugateScreen
import be.scri.ui.screens.InstallationScreen
import be.scri.ui.screens.about.AboutScreen
import be.scri.ui.screens.settings.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Renders the top-level [HorizontalPager] tabs and their hint dialogs and back-press handling.
 */
@Composable
fun ScribePagerContent(
    pagerState: PagerState,
    navController: NavHostController,
    @SuppressLint("ComposeUnstableCollections") screens: List<BottomBarScreen>,
    @SuppressLint("ComposeUnstableCollections") isHintChanged: Map<Int, Boolean>,
    callbacks: PagerCallbacks,
    context: Context,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = screens.size,
        modifier = modifier,
    ) { page ->
        when (screens[page]) {
            is BottomBarScreen.Installation -> {
                InstallationTab(
                    pagerState = pagerState,
                    page = page,
                    navController = navController,
                    screens = screens,
                    isHintChanged = isHintChanged[page] == true,
                    onDismissHint = callbacks.onDismissHint,
                    coroutineScope = coroutineScope,
                    context = context,
                    isDarkTheme = isDarkTheme,
                )
            }

            is BottomBarScreen.Conjugate -> {
                ConjugateTab(
                    pagerState = pagerState,
                    page = page,
                    navController = navController,
                    isHintChanged = isHintChanged[page] == true,
                    onDismissHint = callbacks.onDismissHint,
                    coroutineScope = coroutineScope,
                    isDarkTheme = isDarkTheme,
                )
            }

            is BottomBarScreen.Settings -> {
                SettingsTab(
                    pagerState = pagerState,
                    page = page,
                    navController = navController,
                    isHintChanged = isHintChanged[page] == true,
                    callbacks = callbacks,
                    coroutineScope = coroutineScope,
                    context = context,
                )
            }

            is BottomBarScreen.About -> {
                AboutTab(
                    pagerState = pagerState,
                    page = page,
                    navController = navController,
                    isHintChanged = isHintChanged[page] == true,
                    callbacks = callbacks,
                    coroutineScope = coroutineScope,
                    context = context,
                )
            }
        }
    }
}

@Composable
private fun InstallationTab(
    pagerState: PagerState,
    page: Int,
    navController: NavHostController,
    screens: List<BottomBarScreen>,
    isHintChanged: Boolean,
    onDismissHint: (Int) -> Unit,
    coroutineScope: CoroutineScope,
    context: Context,
    isDarkTheme: Boolean,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        InstallationScreen(
            isDark = isDarkTheme,
            context = context,
            onNavigateToDownloadData = {
                navController.navigate("download_data")
            },
            onTutorialClick = {
                navController.navigate("tutorial")

                coroutineScope.launch {
                    delay(400)
                    val aboutIndex = screens.indexOfFirst { it is BottomBarScreen.About }
                    if (aboutIndex != -1) {
                        pagerState.scrollToPage(aboutIndex)
                    }
                }
            },
        )
        HintDialog(
            pagerState = pagerState,
            currentPageIndex = page,
            sharedPrefsKey = "hint_shown_main",
            hintMessageResId = R.string.i18n_app_installation_app_hint_tooltip,
            isHintChanged = isHintChanged,
            onDismiss = { onDismissHint(it) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
        )
    }
    HandleBackPress(pagerState, coroutineScope)
}

@Composable
private fun ConjugateTab(
    pagerState: PagerState,
    page: Int,
    navController: NavHostController,
    isHintChanged: Boolean,
    onDismissHint: (Int) -> Unit,
    coroutineScope: CoroutineScope,
    isDarkTheme: Boolean,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        ConjugateScreen(
            isDarkTheme = isDarkTheme,
            onNavigateToDownloadData = {
                navController.navigate("conjugate_download_data")
            },
            onNavigateToConjugationSelection = { verb, languageAlias, conjugationCase ->
                navController.navigate(
                    "${Screen.ConjugationSelection.route}/$verb/$languageAlias/${conjugationCase.name}",
                )
            },
        )
        HintDialog(
            pagerState = pagerState,
            currentPageIndex = page,
            sharedPrefsKey = "hint_shown_main",
            hintMessageResId = R.string.i18n_app_conjugate_app_hint_tooltip,
            isHintChanged = isHintChanged,
            onDismiss = { onDismissHint(it) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
        )
    }
    HandleBackPress(pagerState, coroutineScope)
}

@Composable
private fun SettingsTab(
    pagerState: PagerState,
    page: Int,
    navController: NavHostController,
    isHintChanged: Boolean,
    callbacks: PagerCallbacks,
    coroutineScope: CoroutineScope,
    context: Context,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        SettingsScreen(
            onDarkModeChange = callbacks.onDarkModeChange,
            onIncreaseTextSizeChange = callbacks.onIncreaseTextSizeChange,
            onLanguageSettingsClick = { language ->
                navController.navigate(
                    "${Screen.LanguageSettings.route}/$language",
                )
            },
            context = context,
        )
        HintDialog(
            pagerState = pagerState,
            currentPageIndex = page,
            sharedPrefsKey = "hint_shown_settings",
            hintMessageResId =
                if (FlavorProvider.get() == AppFlavor.CONJUGATE) {
                    R.string.i18n_app_settings_conjugate_app_hint_tooltip
                } else {
                    R.string.i18n_app_settings_keyboard_app_hint_tooltip
                },
            isHintChanged = isHintChanged,
            onDismiss = { callbacks.onDismissHint(it) },
            modifier = Modifier.padding(8.dp),
        )
    }
    HandleBackPress(pagerState, coroutineScope)
}

@Composable
private fun AboutTab(
    pagerState: PagerState,
    page: Int,
    navController: NavHostController,
    isHintChanged: Boolean,
    callbacks: PagerCallbacks,
    coroutineScope: CoroutineScope,
    context: Context,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AboutScreen(
            onPrivacyPolicyClick = {
                navController.navigate(Screen.PrivacyPolicy.route)
            },
            onThirdPartyLicensesClick = {
                navController.navigate(Screen.ThirdParty.route)
            },
            onWikiClick = {
                navController.navigate(Screen.WikimediaScribe.route)
            },
            onTutorialClick = {
                navController.navigate("tutorial")
            },
            resetHints = callbacks.resetHints,
            context = context,
        )
        HintDialog(
            pagerState = pagerState,
            currentPageIndex = page,
            sharedPrefsKey = "hint_shown_about",
            hintMessageResId = R.string.i18n_app_about_app_hint_tooltip,
            isHintChanged = isHintChanged,
            onDismiss = { callbacks.onDismissHint(it) },
            modifier = Modifier.padding(8.dp),
        )
    }
    HandleBackPress(pagerState, coroutineScope)
}

/**
 * Handles the back press behavior within the pager.
 *
 * If the user is not on the first page, pressing the back button will scroll
 * the pager to the previous page instead of exiting the app.
 *
 * @param pagerState The pager state controlling the current screen.
 * @param coroutineScope Coroutine scope used to launch the scroll animation.
 */
@Composable
fun HandleBackPress(
    pagerState: PagerState,
    coroutineScope: CoroutineScope,
) {
    BackHandler(enabled = pagerState.currentPage > 0) {
        coroutineScope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        }
    }
}
