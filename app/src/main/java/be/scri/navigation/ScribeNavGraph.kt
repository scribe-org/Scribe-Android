// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.navigation

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import be.scri.helpers.PreferencesHelper
import be.scri.ui.common.bottombar.BottomBarScreen
import be.scri.ui.screens.ConjugationCase
import be.scri.ui.screens.ConjugationSelectionScreen
import be.scri.ui.screens.DefaultCurrencySymbolScreen
import be.scri.ui.screens.LanguageSettingsScreen
import be.scri.ui.screens.PrivacyPolicyScreen
import be.scri.ui.screens.SelectTranslationSourceLanguageScreen
import be.scri.ui.screens.ThirdPartyScreen
import be.scri.ui.screens.WikimediaScreen
import be.scri.ui.screens.download.ConjugateDownloadDataScreen
import be.scri.ui.screens.download.DownloadDataScreen
import be.scri.ui.screens.tutorial.TutorialNavigator

/**
 * Defines the top-level [NavHost] route graph for the Scribe / Conjugate app.
 */
@Composable
fun ScribeNavGraph(
    navController: NavHostController,
    pagerState: PagerState,
    @SuppressLint("ComposeUnstableCollections") screens: List<BottomBarScreen>,
    @SuppressLint("ComposeUnstableCollections") isHintChanged: Map<Int, Boolean>,
    callbacks: PagerCallbacks,
    downloadWiring: AppDownloadWiring,
    context: Context,
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = callbacks.isDarkTheme
    NavHost(
        navController = navController,
        startDestination = "pager",
        modifier = modifier,
    ) {
        composable("pager") {
            ScribePagerContent(
                pagerState = pagerState,
                navController = navController,
                screens = screens,
                isHintChanged = isHintChanged,
                callbacks = callbacks,
                context = context,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable("tutorial") {
            TutorialNavigator(
                onTutorialExit = {
                    navController.popBackStack()
                },
                isDarkTheme = isDarkTheme,
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable("download_data") {
            DownloadDataScreen(
                onBackNavigation = {
                    navController.popBackStack()
                },
                onNavigateToTranslation = { language ->
                    navController.navigate(
                        "translation_language_detail/$language",
                    )
                },
                isDarkTheme = isDarkTheme,
                downloadActions = downloadWiring.downloadActions,
                checkUpdateActions = downloadWiring.checkUpdateActions,
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable("conjugate_download_data") {
            ConjugateDownloadDataScreen(
                onBackNavigation = {
                    navController.popBackStack()
                },
                isDarkTheme = isDarkTheme,
                downloadActions = downloadWiring.conjugateDownloadActions,
                checkUpdateActions = downloadWiring.conjugateCheckUpdateActions,
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable("${Screen.ConjugationSelection.route}/{verb}/{languageAlias}/{case}") { backStackEntry ->
            val verb = backStackEntry.arguments?.getString("verb") ?: ""
            val languageAlias = backStackEntry.arguments?.getString("languageAlias") ?: ""
            val conjugationCase = ConjugationCase.fromName(backStackEntry.arguments?.getString("case"))
            ConjugationSelectionScreen(
                verb = verb,
                languageAlias = languageAlias,
                onBackNavigation = { navController.popBackStack() },
                modifier = Modifier.padding(innerPadding),
                initialCase = conjugationCase,
            )
        }

        composable("${Screen.LanguageSettings.route}/{languageName}") {
            val language = it.arguments?.getString("languageName")
            if (language != null) {
                LanguageSettingsScreen(
                    language = language,
                    onBackNavigation = {
                        navController.popBackStack()
                    },
                    modifier = Modifier.padding(innerPadding),
                    onTranslationLanguageSelect = {
                        navController.navigate("translation_language_detail/$language")
                    },
                    onCurrencySelect = {
                        val currentSymbol = PreferencesHelper.getDefaultCurrencySymbol(context, language)
                        navController.navigate("currency_symbol_detail/$currentSymbol/$language")
                    },
                )
            }
        }

        composable("translation_language_detail/{languageName}") { backStackEntry ->
            val language = backStackEntry.arguments?.getString("languageName") ?: ""
            SelectTranslationSourceLanguageScreen(
                onBackNavigation = {
                    navController.popBackStack()
                },
                onNavigateToDownloadData = {
                    navController.navigate("download_data")
                },
                onDownloadAction = downloadWiring.downloadActions.onDownloadAction,
                modifier = Modifier.padding(innerPadding),
                currentLanguage = language,
            )
        }

        composable("currency_symbol_detail/{symbolName}/{languageName}") { backStackEntry ->
            val language = backStackEntry.arguments?.getString("languageName") ?: ""
            DefaultCurrencySymbolScreen(
                currentLanguage = language,
                onBackNavigation = {
                    navController.popBackStack()
                },
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable(Screen.WikimediaScribe.route) {
            WikimediaScreen(
                onBackNavigation = {
                    navController.popBackStack()
                },
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable(Screen.PrivacyPolicy.route) {
            PrivacyPolicyScreen(
                onBackNavigation = {
                    navController.popBackStack()
                },
                modifier = Modifier.padding(innerPadding),
            )
        }

        composable(Screen.ThirdParty.route) {
            ThirdPartyScreen(
                onBackNavigation = {
                    navController.popBackStack()
                },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
