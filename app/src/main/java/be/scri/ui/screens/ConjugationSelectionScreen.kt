// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import be.scri.R
import be.scri.ui.common.ScribeBaseScreen
import be.scri.ui.theme.ScribeShapes
import be.scri.ui.theme.scribeColorResource

// MARK: Screen

/**
 * Displays conjugation tables for a selected verb using a beautiful grid-based layout.
 *
 * @param verb The verb selected by the user.
 * @param languageAlias The language code (e.g. "DE", "ES").
 * @param onBackNavigation Called when the user presses the back button.
 * @param modifier Optional modifier.
 * @param initialCase The letter case to show the verb and its conjugations in when the screen opens.
 */
@Composable
fun ConjugationSelectionScreen(
    verb: String,
    languageAlias: String,
    onBackNavigation: () -> Unit,
    modifier: Modifier = Modifier,
    initialCase: ConjugationCase = ConjugationCase.LOWER,
    viewModel: ConjugationSelectionViewModel = viewModel(),
) {
    var conjugationCase by rememberSaveable(verb, languageAlias) { mutableStateOf(initialCase) }
    val locale = remember(languageAlias) { ConjugationCase.localeFor(languageAlias) }
    val pageTitle = "${conjugationCase.apply(verb, locale)} (${getLanguageDisplayName(languageAlias)})"
    val backLabel = stringResource(R.string.i18n_app_conjugate_title)

    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(verb, languageAlias) {
        viewModel.loadConjugations(verb, languageAlias)
    }

    val conjugationData = (uiState as? ConjugationSelectionUiState.Data)?.conjugationData
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    var tenseSelectorWidth by remember { mutableStateOf(0.dp) }

    // Dark: Orange with transparency with orange text and border; Light: Orange with black text.
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tenseSelectorBorder = if (isDarkTheme) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null
    var selectedTenseGroup by rememberSaveable(verb, languageAlias) { mutableStateOf<String?>(null) }
    val tenseGroupsList = conjugationData?.keys?.toList() ?: emptyList()

    ScribeBaseScreen(
        pageTitle = pageTitle,
        lastPage = backLabel,
        onBackNavigation = onBackNavigation,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimensions.PaddingMedium)
                    .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(Dimensions.PaddingMedium))

            Text(
                text = stringResource(R.string.i18n_app_conjugate_choose_conjugation_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp, bottom = Dimensions.PaddingMedium),
            )

            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = Dimensions.PaddingLarge)
                        .animateContentSize(),
                shape = ScribeShapes.medium,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(12.dp))

                    CapitalizeConjugationsButton(
                        conjugationCase = conjugationCase,
                        onClick = { conjugationCase = conjugationCase.next() },
                        onDoubleClick = { conjugationCase = ConjugationCase.UPPER },
                        modifier =
                            Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                    )

                    // Dropdown Tense Selector (padded on sides).
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(35.dp)
                                    .onSizeChanged { tenseSelectorWidth = with(density) { it.width.toDp() } }
                                    .background(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = ScribeShapes.small,
                                    ).then(
                                        if (tenseSelectorBorder != null) {
                                            Modifier.border(tenseSelectorBorder, ScribeShapes.small)
                                        } else {
                                            Modifier
                                        },
                                    ).clickable { expanded = !expanded }
                                    .padding(horizontal = Dimensions.PaddingMedium),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = selectedTenseGroup ?: stringResource(R.string.i18n_app_conjugate_choose_conjugation_select_tense),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Image(
                                painter = painterResource(id = R.drawable.ic_chevron_expand),
                                contentDescription = stringResource(R.string.i18n_app_accessibility_expand_tenses),
                                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.width(tenseSelectorWidth),
                            offset = DpOffset(x = 0.dp, y = 6.dp),
                            shape = ScribeShapes.small,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            border = tenseSelectorBorder,
                        ) {
                            DropdownMenuItem(
                                text = { TenseOptionText(stringResource(R.string.i18n_app_conjugate_choose_conjugation_all_tenses)) },
                                onClick = {
                                    selectedTenseGroup = null
                                    expanded = false
                                },
                            )
                            tenseGroupsList.forEach { group ->
                                DropdownMenuItem(
                                    text = { TenseOptionText(group) },
                                    onClick = {
                                        selectedTenseGroup = group
                                        expanded = false
                                    },
                                )
                            }
                        }
                    }

                    Crossfade(
                        targetState = uiState,
                        label = "loadingTransition",
                    ) { state ->
                        when (state) {
                            is ConjugationSelectionUiState.Empty -> {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.i18n_app_conjugate_data_not_present_in_wikidata),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    )
                                }
                            }

                            is ConjugationSelectionUiState.NoData -> {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp, horizontal = Dimensions.PaddingMedium),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.i18n_app_download_menu_option_conjugate_download_data_start),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            is ConjugationSelectionUiState.Error -> {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp, horizontal = Dimensions.PaddingMedium),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.i18n_app_download_error_no_network),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(Dimensions.PaddingMedium))
                                    Button(
                                        onClick = { viewModel.loadConjugations(verb, languageAlias) },
                                    ) {
                                        Text(text = stringResource(R.string.i18n_app__global_check))
                                    }
                                }
                            }

                            is ConjugationSelectionUiState.Loading -> {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.i18n_app_conjugate_loading_tables),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    )
                                }
                            }

                            is ConjugationSelectionUiState.Data -> {
                                val currentData = state.conjugationData
                                Crossfade(
                                    targetState = selectedTenseGroup,
                                    label = "tenseGroupTransition",
                                ) { currentTenseGroup ->
                                    val filteredGroups =
                                        if (currentTenseGroup != null) {
                                            currentData.filterKeys { it == currentTenseGroup }
                                        } else {
                                            currentData
                                        }

                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        filteredGroups.entries.forEachIndexed { groupIndex, (groupTitle, categories) ->
                                            TenseGroupGridSection(
                                                groupTitle = groupTitle,
                                                categories = categories,
                                                formatForm = { form -> conjugationCase.apply(form, locale) },
                                                showTopSpacing = groupIndex > 0,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(Dimensions.PaddingLarge))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimensions.PaddingLarge))
        }
    }
}

// MARK: Sub-composables

/**
 * The Capitalize Conjugations Button: a single press switches between lower case and capitalized
 * conjugations, and a double press switches to upper case.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CapitalizeConjugationsButton(
    conjugationCase: ConjugationCase,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The button sits on the surface card, which is white in light mode and dark in dark mode.
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isActive = conjugationCase != ConjugationCase.LOWER

    val backgroundColor =
        if (isActive) {
            scribeColorResource(R.color.scribe_button_active, dark = isDarkTheme)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }

    val contentColor = MaterialTheme.colorScheme.onPrimary
    val label = stringResource(R.string.i18n_app_conjugate_capitalize_conjugations)
    val icon =
        when (conjugationCase) {
            ConjugationCase.LOWER -> R.drawable.ic_caps_outline_vector
            ConjugationCase.CAPITALIZED -> R.drawable.ic_caps_vector
            ConjugationCase.UPPER -> R.drawable.ic_caps_underlined_vector
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(35.dp)
                .clip(ScribeShapes.small)
                .background(color = backgroundColor)
                .then(
                    if (isDarkTheme) {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outline, ScribeShapes.small)
                    } else {
                        Modifier
                    },
                ).combinedClickable(
                    onClickLabel = label,
                    role = Role.Button,
                    onClick = onClick,
                    onDoubleClick = onDoubleClick,
                ).padding(horizontal = Dimensions.PaddingMedium),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
        )
        Image(
            painter = painterResource(id = icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier.size(20.dp),
        )
    }
}

internal fun <T> columnMajorRows(forms: List<T>): List<List<T>> {
    val rowCount = (forms.size + 1) / 2
    return List(rowCount) { rowIndex ->
        listOfNotNull(
            forms.getOrNull(rowIndex),
            forms.getOrNull(rowIndex + rowCount),
        )
    }
}

@Composable
private fun TenseOptionText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimary,
    )
}

@Composable
private fun TenseGroupGridSection(
    groupTitle: String,
    categories: Map<String, List<Pair<String, String>>>,
    modifier: Modifier = Modifier,
    formatForm: (String) -> String = { it },
    showTopSpacing: Boolean = true,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
    ) {
        if (showTopSpacing) {
            Spacer(modifier = Modifier.height(Dimensions.PaddingLarge))
        }

        // Single Card containing BOTH the gray header bar and the conjugation cell grid.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = ScribeShapes.small,
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header with gray background bar inside the Card (rounded top corners).
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = groupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Divider line between Header and the first row of cells.
                Spacer(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                )

                // Grid Cells for categories.
                val showSubHeaders = categories.size > 1
                categories.entries.forEachIndexed { catIndex, (categoryTitle, forms) ->
                    if (showSubHeaders) {
                        Text(
                            text = categoryTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
                        )
                    }

                    val chunkedForms = columnMajorRows(forms)
                    chunkedForms.forEachIndexed { rowIndex, pair ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 100.dp)
                                    .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (pair.size > 1) {
                                // Left Cell
                                val left = pair[0]
                                Box(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                ) {
                                    ConjugationCell(label = left.first, form = formatForm(left.second))
                                }

                                // Vertical Divider
                                Box(
                                    modifier =
                                        Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                                )

                                // Right Cell
                                val right = pair[1]
                                Box(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                ) {
                                    ConjugationCell(label = right.first, form = formatForm(right.second))
                                }
                            } else {
                                // Only 1 form in this row -> span full width, no vertical divider.
                                val single = pair[0]
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(),
                                ) {
                                    ConjugationCell(label = single.first, form = formatForm(single.second))
                                }
                            }
                        }

                        // Horizontal Divider (between cell rows).
                        if (rowIndex < chunkedForms.lastIndex) {
                            Spacer(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                            )
                        }
                    }

                    // Horizontal Divider (between categories).
                    if (catIndex < categories.size - 1) {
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

@Composable
private fun ConjugationCell(
    label: String,
    form: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .clickable(enabled = form.isNotEmpty()) {
                    clipboardManager.setText(AnnotatedString(form))
                    Toast
                        .makeText(context, R.string.i18n_app_clipboard_copied_to_clipboard, Toast.LENGTH_SHORT)
                        .show()
                }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            )
            if (form.isNotEmpty()) {
                Image(
                    painter = painterResource(id = R.drawable.ic_copy_vector),
                    contentDescription = stringResource(R.string.i18n_app_accessibility_copy_conjugation),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)),
                    modifier =
                        Modifier
                            .size(18.dp),
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = form,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
