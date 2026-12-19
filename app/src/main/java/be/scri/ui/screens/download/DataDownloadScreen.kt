// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import be.scri.R
import be.scri.helpers.LanguageMappingConstants
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.StringUtils
import be.scri.helpers.dataupdate.DOWNLOAD_PREFS_NAME
import be.scri.helpers.dataupdate.LAST_UPDATE_PREFIX
import be.scri.ui.common.ScribeBaseScreen
import be.scri.ui.common.appcomponents.ConfirmationDialog
import be.scri.ui.common.appcomponents.InstallKeyboardButton
import be.scri.ui.common.components.CircleClickableItemComp
import be.scri.ui.common.components.LanguageItemComp
import be.scri.ui.screens.settings.SettingsUtil
import be.scri.ui.screens.settings.SettingsViewModel
import be.scri.ui.screens.settings.SettingsViewModelFactory
import be.scri.ui.theme.ScribeBorderWidth
import be.scri.ui.theme.ScribeShapes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Screen for downloading and managing language data.
 *
 * @param onBackNavigation Callback for back navigation action.
 * @param onNavigateToTranslation Callback for navigating to translation language selection.
 * @param isDarkTheme Boolean indicating if the dark theme is enabled.
 * @param checkUpdateActions Actions related to checking for data updates.
 * @param downloadActions Actions related to downloading language data.
 * @param modifier Modifier for layout and styling.
 */
@Composable
fun DownloadDataScreen(
    onBackNavigation: () -> Unit,
    onNavigateToTranslation: (String) -> Unit,
    isDarkTheme: Boolean,
    checkUpdateActions: CheckUpdateActions,
    downloadActions: DownloadActions,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel =
        viewModel(
            factory = SettingsViewModelFactory(LocalContext.current),
        ),
) {
    val currentInitializeStates by rememberUpdatedState(downloadActions.initializeStates)
    val scrollState = rememberScrollState()
    val selectedLanguage = remember { mutableStateOf<LanguageItem?>(null) }
    val languagePendingDeletion = remember { mutableStateOf<LanguageItem?>(null) }
    val context = LocalContext.current
    val sharedPref = context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
    val scribePrefs =
        remember(context) {
            context.getSharedPreferences(DOWNLOAD_PREFS_NAME, Context.MODE_PRIVATE)
        }
    val installedKeyboardLanguages by viewModel.languages.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshSettings(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Prepare the list of languages to display.
    val languages: ImmutableList<LanguageItem> =
        remember(installedKeyboardLanguages, isDarkTheme) {
            buildList {
                installedKeyboardLanguages.forEach { languageCode ->
                    val displayName =
                        when (languageCode.lowercase()) {
                            "english" -> context.getString(R.string.i18n_app__global_english)
                            "french" -> context.getString(R.string.i18n_app__global_french)
                            "german" -> context.getString(R.string.i18n_app__global_german)
                            "italian" -> context.getString(R.string.i18n_app__global_italian)
                            "portuguese" -> context.getString(R.string.i18n_app__global_portuguese)
                            "russian" -> context.getString(R.string.i18n_app__global_russian)
                            "spanish" -> context.getString(R.string.i18n_app__global_spanish)
                            "swedish" -> context.getString(R.string.i18n_app__global_swedish)
                            else -> languageCode.replaceFirstChar { it.uppercase() }
                        }
                    add(LanguageItem(languageCode.lowercase(), displayName, isDarkTheme))
                }
            }.toImmutableList()
        }

    val languageKeys = remember(languages) { languages.map { it.key } }
    LaunchedEffect(languageKeys) {
        currentInitializeStates(languageKeys)
    }

    ScribeBaseScreen(
        pageTitle = stringResource(R.string.i18n_app__global_download_data),
        lastPage = stringResource(R.string.i18n_app_installation_title),
        onBackNavigation = onBackNavigation,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Update Data Section
            Column {
                Text(
                    text = stringResource(R.string.i18n_app_download_menu_ui_update_data),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp),
                )
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    shape = ScribeShapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.padding(vertical = 10.dp, horizontal = 4.dp)) {
                        if (installedKeyboardLanguages.isNotEmpty()) {
                            CircleClickableItemComp(
                                checkState = checkUpdateActions.checkUpdateState,
                                onStartCheck = checkUpdateActions.checkForNewData,
                                onCancel = checkUpdateActions.cancelCheckForNewData,
                                title = stringResource(R.string.i18n_app_download_menu_ui_update_data_check_new),
                                isDarkTheme = isDarkTheme,
                            )
                            HorizontalDivider(
                                color = Color.Gray.copy(alpha = 0.3f),
                                thickness = 1.dp,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                            )
                        }
                        RegularDataCheckSwitch()
                    }
                }
            }

            // Download Data Section
            Column {
                Text(
                    text = stringResource(R.string.i18n_app_download_menu_ui_download_data_title),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp),
                )

                if (installedKeyboardLanguages.isEmpty()) {
                    EmptyStateSection(context)
                } else {
                    LanguagesListSection(
                        languages = languages,
                        downloadStates = downloadActions.downloadStates,
                        isDarkTheme = isDarkTheme,
                        isCheckingUpdates = checkUpdateActions.checkUpdateState == CheckUpdateState.Checking,
                        isLanguageDownloaded = { lang ->
                            isPackDownloaded(
                                state = downloadActions.downloadStates[lang.key] ?: DownloadState.Ready,
                                languageKey = lang.key,
                                prefs = scribePrefs,
                                timestampPrefix = LAST_UPDATE_PREFIX,
                            )
                        },
                        onLanguageSelect = { selectedLanguage.value = it },
                        onDownloadAll = downloadActions.onDownloadAll,
                        onDownloadAction = downloadActions.onDownloadAction,
                        onDeleteAction =
                            if (downloadActions.onDeleteAction != null) {
                                { lang -> languagePendingDeletion.value = lang }
                            } else {
                                null
                            },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                selectedLanguage.value?.let { lang ->
                    val (key, title, _) = lang
                    val languageId = key.replaceFirstChar { it.uppercase() }
                    val sourceLang = sharedPref.getString("translation_source_$languageId", "English") ?: "English"
                    ConfirmationDialog(
                        text =
                            StringUtils.stringResourceWithParams(
                                R.string.i18n_app_download_menu_ui_translation_source_tooltip_download_warning,
                                sourceLang,
                                title,
                            ),
                        textConfirm =
                            StringUtils.stringResourceWithParams(
                                R.string.i18n_app_download_menu_ui_translation_source_tooltip_use_source_language,
                                sourceLang,
                            ),
                        textChange = stringResource(R.string.i18n_app_download_menu_ui_translation_source_tooltip_change_language),
                        onConfirm = {
                            downloadActions.onDownloadAction(key, false)
                            selectedLanguage.value = null
                        },
                        onChange = { onNavigateToTranslation(languageId) },
                        onDismiss = { selectedLanguage.value = null },
                    )
                }

                languagePendingDeletion.value?.let { lang ->
                    ConfirmationDialog(
                        text =
                            StringUtils.stringResourceWithParams(
                                R.string.i18n_app_download_menu_ui_download_data_delete_confirmation,
                                lang.displayName,
                            ),
                        textConfirm = stringResource(R.string.i18n_app__global_delete),
                        textChange = stringResource(R.string.i18n_app_settings_option_cancel),
                        iconRes = R.drawable.ic_warning_vector,
                        onConfirm = {
                            downloadActions.onDeleteAction?.invoke(lang.key)
                            languagePendingDeletion.value = null
                        },
                        onChange = { languagePendingDeletion.value = null },
                        onDismiss = { languagePendingDeletion.value = null },
                    )
                }
            }
        }
    }
}

@Immutable
data class LanguageItem(
    val key: String,
    val displayName: String,
    val isDark: Boolean,
)

/**
 * Represents empty state when no languages are available for download.
 */
@Composable
private fun EmptyStateSection(context: Context) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            shape = ScribeShapes.medium,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.i18n_app__global_no_keyboards_installed),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        InstallKeyboardButton(
            onClick = { SettingsUtil.navigateToKeyboardSettings(context) },
            modifier = Modifier.padding(12.dp),
        )
    }
}

internal fun isPackDownloaded(
    state: DownloadState,
    languageKey: String,
    prefs: SharedPreferences,
    timestampPrefix: String,
): Boolean {
    if (state == DownloadState.Completed || state == DownloadState.Update) return true
    val langCode =
        LanguageMappingConstants
            .getLanguageAlias(languageKey.replaceFirstChar { it.uppercase() })
            .lowercase()
    return prefs.getString("$timestampPrefix$langCode", null) != null
}

/**
 * Composable function to display the list of languages available for download, grouped into
 * downloaded packs (with an "Update all" action) followed by remaining non-downloaded packs.
 *
 * @param languages List of [LanguageItem] representing the available languages.
 * @param downloadStates Map of individual language keys to their respective [DownloadState].
 * @param onLanguageSelect Optional callback invoked when a non-downloaded language needs confirmation before download.
 * @param onDownloadAll Callback invoked when "Update all" is clicked.
 * @param onDownloadAction Callback invoked when a specific language's download action is triggered.
 * @param onDeleteAction Callback invoked when a specific language's downloaded data should be deleted.
 * @param isDarkTheme Boolean indicating if the dark theme is enabled.
 * @param isLanguageDownloaded Predicate determining whether a language belongs in the downloaded group.
 */
@Composable
internal fun LanguagesListSection(
    languages: ImmutableList<LanguageItem>,
    downloadStates: Map<String, DownloadState>,
    onLanguageSelect: ((LanguageItem) -> Unit)?,
    onDownloadAll: () -> Unit,
    onDownloadAction: (String, Boolean) -> Unit,
    onDeleteAction: ((LanguageItem) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    isCheckingUpdates: Boolean = false,
    isLanguageDownloaded: (LanguageItem) -> Boolean = { lang ->
        val state = downloadStates[lang.key] ?: DownloadState.Ready
        state == DownloadState.Completed || state == DownloadState.Update
    },
) {
    val (downloadedLanguages, availableLanguages) =
        remember(languages, downloadStates.toMap(), isLanguageDownloaded) {
            languages.partition { isLanguageDownloaded(it) }
        }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        shape = ScribeShapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(vertical = 10.dp, horizontal = 4.dp)) {
            if (downloadedLanguages.isNotEmpty()) {
                LanguageGroupRows(
                    languages = downloadedLanguages,
                    downloadStates = downloadStates,
                    onLanguageSelect = onLanguageSelect,
                    onDownloadAction = onDownloadAction,
                    onDeleteAction = onDeleteAction,
                    isDarkTheme = isDarkTheme,
                )
                HorizontalDivider(
                    color = Color.Gray.copy(alpha = 0.3f),
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                )
                Button(
                    onClick = onDownloadAll,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    border =
                        if (isDarkTheme) {
                            BorderStroke(ScribeBorderWidth.Default, MaterialTheme.colorScheme.outline)
                        } else {
                            null
                        },
                    shape = ScribeShapes.small,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier =
                        Modifier
                            .align(Alignment.End)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .height(40.dp),
                ) {
                    if (isCheckingUpdates) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.i18n_app_download_menu_ui_download_data_update_all),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
            if (availableLanguages.isNotEmpty()) {
                LanguageGroupRows(
                    languages = availableLanguages,
                    downloadStates = downloadStates,
                    onLanguageSelect = onLanguageSelect,
                    onDownloadAction = onDownloadAction,
                    onDeleteAction = onDeleteAction,
                    isDarkTheme = isDarkTheme,
                )
            }
        }
    }
}

@Composable
private fun LanguageGroupRows(
    languages: List<LanguageItem>,
    downloadStates: Map<String, DownloadState>,
    onLanguageSelect: ((LanguageItem) -> Unit)?,
    onDownloadAction: (String, Boolean) -> Unit,
    onDeleteAction: ((LanguageItem) -> Unit)?,
    isDarkTheme: Boolean,
) {
    languages.forEachIndexed { index, lang ->
        val currentStatus = downloadStates[lang.key] ?: DownloadState.Ready

        LanguageItemComp(
            title = lang.displayName,
            onClick = { },
            onButtonClick = {
                if (currentStatus == DownloadState.Ready && onLanguageSelect != null) {
                    onLanguageSelect(lang)
                } else {
                    onDownloadAction(lang.key, false)
                }
            },
            onDeleteClick = onDeleteAction?.let { action -> { action(lang) } },
            isDarkTheme = isDarkTheme,
            buttonState = currentStatus,
        )
        if (index < languages.lastIndex) {
            HorizontalDivider(
                color = Color.Gray.copy(alpha = 0.3f),
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
            )
        }
    }
}
