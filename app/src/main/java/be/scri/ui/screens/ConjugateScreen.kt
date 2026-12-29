// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("MatchingDeclarationName")

package be.scri.ui.screens

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import be.scri.R
import be.scri.ui.common.ScribeBaseScreen
import be.scri.ui.common.appcomponents.ConfirmationDialog
import be.scri.ui.common.components.DeleteDataOptionComp
import be.scri.ui.theme.ScribeBorderWidth
import be.scri.ui.theme.ScribeShapes
import be.scri.ui.theme.scribeColorInt

/**
 * Colors and optional border for the Conjugate screen's "Clear all" action button.
 */
internal data class ClearAllButtonStyle(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color?,
)

/**
 * Computes light and dark mode colors for the "Clear all" button matching the download delete button.
 */
internal fun clearAllButtonStyle(
    context: Context,
    isDarkTheme: Boolean,
): ClearAllButtonStyle {
    val deleteColor = Color(context.scribeColorInt(R.color.scribe_delete, dark = isDarkTheme))
    val clearAllColor = Color(context.scribeColorInt(R.color.scribe_clear_all, dark = isDarkTheme))
    return ClearAllButtonStyle(
        containerColor = clearAllColor,
        contentColor = if (isDarkTheme) deleteColor else Color.Black,
        borderColor = if (isDarkTheme) deleteColor else null,
    )
}

/**
 * The conjugate page of the application with details for downloading conjugation data.
 */
@Composable
fun ConjugateScreen(
    onNavigateToDownloadData: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    onNavigateToConjugationSelection: (String, String, ConjugationCase) -> Unit = { _, _, _ -> },
    viewModel: ConjugateViewModel = viewModel(),
) {
    val context = LocalContext.current
    val localConfiguration = LocalConfiguration.current
    val scrollState = rememberScrollState()
    var showClearAllConfirmation by remember { mutableStateOf(false) }

    val searchQuery by viewModel.searchQuery.collectAsState()
    val displayResults by viewModel.displayResults.collectAsState()
    val recentlyConjugated by viewModel.recentlyConjugated.collectAsState()
    val downloadedLanguages by viewModel.downloadedLanguages.collectAsState()
    val hasDownloadedData = downloadedLanguages.isNotEmpty()
    val lifecycleOwner = LocalLifecycleOwner.current
    // Results are shown, and conjugations opened, in the letter case of the search query.
    val queryCase = ConjugationCase.fromQuery(searchQuery)

    LaunchedEffect(Unit) {
        viewModel.refreshDownloadedLanguages()
    }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshDownloadedLanguages()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val clearAllStyle = clearAllButtonStyle(context, isDarkTheme)

    val dynamicSpacing = localConfiguration.screenHeightDp.dp * 0.1f
    ScribeBaseScreen {
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = Dimensions.PaddingMedium)
                    .verticalScroll(scrollState)
                    .padding(vertical = Dimensions.PaddingLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!hasDownloadedData || searchQuery.isEmpty()) {
                Spacer(modifier = Modifier.height(dynamicSpacing))

                Image(
                    painter = painterResource(id = R.drawable.scribe_logo),
                    contentDescription = stringResource(R.string.app_launcher_name),
                    modifier =
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 16.dp)
                            .width(248.dp)
                            .height(122.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Spacer(modifier = Modifier.height(Dimensions.PaddingSmall))
            }

            if (hasDownloadedData) {
                // Header 1: Conjugate verbs
                Text(
                    text = stringResource(R.string.i18n_app_conjugate_verbs_search_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier =
                        Modifier
                            .padding(
                                start = 4.dp,
                                top = Dimensions.PaddingLarge,
                                bottom = Dimensions.PaddingSmall,
                            ).align(Alignment.Start),
                )

                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = Dimensions.PaddingMedium)
                            .animateContentSize(),
                    shape = RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard)),
                    colors =
                        CardDefaults.cardColors(
                            containerColor =
                                if (searchQuery.isEmpty()) {
                                    MaterialTheme.colorScheme.surfaceContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                        ),
                    border =
                        if (searchQuery.isEmpty()) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        } else {
                            null
                        },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Search Bar Row (Always at the exact same composition tree location!)
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = Dimensions.PaddingMedium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_search_vector),
                                contentDescription = stringResource(R.string.i18n_app_accessibility_search),
                                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.size(Dimensions.IconSize),
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.onSearchQueryChanged(it) },
                                textStyle =
                                    MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.i18n_app_conjugate_verbs_search_placeholder),
                                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                                                style =
                                                    MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                            )

                            if (searchQuery.isNotEmpty()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier =
                                        Modifier
                                            .size(Dimensions.IconSize)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                                            .border(
                                                ScribeBorderWidth.Default,
                                                MaterialTheme.colorScheme.outline,
                                                CircleShape,
                                            ).clickable { viewModel.clearSearchQuery() },
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.close),
                                        contentDescription = stringResource(R.string.i18n_app_accessibility_clear),
                                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary),
                                        modifier = Modifier.padding(3.dp).fillMaxSize(),
                                    )
                                }
                            }
                        }

                        if (searchQuery.isNotEmpty()) {
                            // Thin divider between Search Bar and Results
                            Spacer(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                            )

                            if (displayResults.isNotEmpty()) {
                                displayResults.forEachIndexed { index, result ->
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    viewModel.onVerbSelected(result)
                                                    onNavigateToConjugationSelection(result.verb, result.languageAlias, queryCase)
                                                }.padding(Dimensions.PaddingMedium),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text =
                                                "${queryCase.apply(result.verb, ConjugationCase.localeFor(result.languageAlias))} " +
                                                    "(${getLanguageDisplayName(result.languageAlias)})",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Image(
                                            painter = painterResource(id = R.drawable.right_arrow),
                                            contentDescription = stringResource(R.string.i18n_app_accessibility_right_arrow),
                                            modifier =
                                                Modifier
                                                    .size(Dimensions.IconSize)
                                                    .alpha(Alpha.HIGH),
                                        )
                                    }
                                    if (index < displayResults.lastIndex) {
                                        Spacer(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(1.dp)
                                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                                        )
                                    }
                                }
                            } else {
                                val downloaded = viewModel.getDownloadedLanguages()
                                val noResultsMessage =
                                    if (downloaded.isEmpty()) {
                                        "No results found. Please download verb data first."
                                    } else {
                                        "No results found in ${viewModel.getDownloadedLanguagesFormatted()}"
                                    }
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(Dimensions.PaddingMedium),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = noResultsMessage,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!hasDownloadedData || searchQuery.isEmpty()) {
                if (hasDownloadedData) {
                    Spacer(modifier = Modifier.height(Dimensions.PaddingMedium))
                }
                // normal screen flow when not searching

                // Header 2: Verb data
                Text(
                    text = stringResource(R.string.i18n_app_download_menu_option_conjugate_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier =
                        Modifier
                            .padding(
                                start = 4.dp,
                                top = Dimensions.PaddingLarge,
                                bottom = Dimensions.PaddingSmall,
                            ).align(Alignment.Start),
                )
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = Dimensions.PaddingSmall)
                            .clickable {
                                onNavigateToDownloadData()
                            },
                    shape = RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard)),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .padding(Dimensions.PaddingMedium)
                                .fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        if (hasDownloadedData) {
                                            R.string.i18n_app_download_menu_option_conjugate_download_data
                                        } else {
                                            R.string.i18n_app_download_menu_option_conjugate_download_data_start
                                        },
                                    ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Image(
                                painter = painterResource(R.drawable.right_arrow),
                                contentDescription = stringResource(R.string.i18n_app_accessibility_right_arrow),
                                modifier =
                                    Modifier
                                        .size(Dimensions.IconSize)
                                        .alpha(Alpha.HIGH),
                            )
                        }
                        Text(
                            text = stringResource(R.string.i18n_app_download_menu_option_conjugate_description),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = Alpha.MEDIUM),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                // Header 3: Recently conjugated — only shown when verb data and real items exist.
                if (hasDownloadedData && recentlyConjugated.isNotEmpty()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = Dimensions.PaddingLarge, bottom = Dimensions.PaddingSmall),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.i18n_app_conjugate_recently_conjugated_title),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineMedium,
                        )

                        Row(
                            modifier =
                                Modifier
                                    .clip(ScribeShapes.small)
                                    .background(clearAllStyle.containerColor, ScribeShapes.small)
                                    .then(
                                        clearAllStyle.borderColor?.let { borderColor ->
                                            Modifier.border(ScribeBorderWidth.Default, borderColor, ScribeShapes.small)
                                        } ?: Modifier,
                                    ).clickable { showClearAllConfirmation = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.i18n_app__global_clear_all),
                                fontWeight = FontWeight.Bold,
                                color = clearAllStyle.contentColor,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.trash),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = clearAllStyle.contentColor,
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard)),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            recentlyConjugated.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    DeleteDataOptionComp(
                                        onClick = { viewModel.removeFromRecentlyConjugated(item) },
                                        isDarkTheme = isDarkTheme,
                                        modifier =
                                            Modifier.padding(
                                                start = Dimensions.PaddingMedium,
                                                top = Dimensions.PaddingMedium,
                                                bottom = Dimensions.PaddingMedium,
                                            ),
                                    )
                                    Row(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .clickable {
                                                    viewModel.onVerbSelected(item)
                                                    onNavigateToConjugationSelection(item.verb, item.languageAlias, ConjugationCase.LOWER)
                                                }.padding(
                                                    start = 12.dp,
                                                    end = Dimensions.PaddingMedium,
                                                    top = Dimensions.PaddingMedium,
                                                    bottom = Dimensions.PaddingMedium,
                                                ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${item.verb} (${getLanguageDisplayName(item.languageAlias)})",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Image(
                                            painter = painterResource(id = R.drawable.right_arrow),
                                            contentDescription = stringResource(R.string.i18n_app_accessibility_right_arrow),
                                            modifier =
                                                Modifier
                                                    .size(Dimensions.IconSize)
                                                    .alpha(Alpha.HIGH),
                                        )
                                    }
                                }
                                if (index < recentlyConjugated.lastIndex) {
                                    Spacer(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(1.dp)
                                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showClearAllConfirmation) {
            ConfirmationDialog(
                text = stringResource(R.string.i18n_app_conjugate_clear_all_confirmation),
                textConfirm = stringResource(R.string.i18n_app__global_clear_all),
                textChange = stringResource(R.string.i18n_app_settings_option_cancel),
                iconRes = R.drawable.ic_warning_vector,
                onConfirm = {
                    viewModel.clearAllRecentlyConjugated()
                    showClearAllConfirmation = false
                },
                onChange = { showClearAllConfirmation = false },
                onDismiss = { showClearAllConfirmation = false },
            )
        }
    }
}

/**
 * Returns the native/endonym name of a language alias.
 */
fun getLanguageDisplayName(alias: String): String =
    when (alias.uppercase()) {
        "EN" -> "English"
        "FR" -> "Français"
        "DE" -> "Deutsch"
        "IT" -> "Italiano"
        "PT" -> "Português"
        "RU" -> "Русский"
        "ES" -> "Español"
        "SV" -> "Svenska"
        else -> alias
    }
