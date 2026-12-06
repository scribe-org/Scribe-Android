// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.scri.R
import be.scri.ui.common.ScribeBaseScreen
import be.scri.ui.screens.tutorial.TutorialNavigator
import be.scri.ui.theme.scribeColorResource

/**
 * The installation page of the application with details for installing Scribe keyboards and downloading data.
 */
@Suppress("MagicNumber")
@Composable
fun InstallationScreen(
    isDark: Boolean,
    context: Context,
    onNavigateToDownloadData: () -> Unit,
    onTutorialClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTutorial by remember { mutableStateOf(false) }

    if (showTutorial) {
        TutorialNavigator(
            onTutorialExit = { showTutorial = false },
            isDarkTheme = isDark,
        )
        return
    }

    val layoutDirection = LocalLayoutDirection.current
    val localConfiguration = LocalConfiguration.current
    val resource: Int =
        if (isDark) {
            R.drawable.keyboard_dark
        } else {
            R.drawable.keyboard_light
        }
    val scrollState = rememberScrollState()

    val dynamicSpacing = localConfiguration.screenHeightDp.dp * 0.1f
    ScribeBaseScreen {
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = Dimensions.PaddingMedium)
                    .padding(vertical = Dimensions.PaddingLarge)
                    .testTag("backgroundContainer")
                    .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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

            Text(
                text = stringResource(R.string.i18n_app_installation_keyboard_title),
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
                            val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                            context.startActivity(intent)
                        }.testTag("keyboardSettingsCard"),
                shape = RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard)),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier =
                            Modifier
                                .padding(Dimensions.PaddingMedium)
                                .fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(top = Dimensions.PaddingSmall)) {
                            Text(
                                text = "1. ",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = stringResource(R.string.i18n_app_installation_keyboard_keyboard_settings),
                                color = scribeColorResource(R.color.scribe_accent_blue, dark = isDark),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        Row(modifier = Modifier.padding(top = Dimensions.PaddingSmall)) {
                            Text(
                                text = "2. ",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = stringResource(R.string.i18n_app_installation_keyboard_text_2),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = Dimensions.PaddingSmall),
                        ) {
                            Text(
                                text = "3. ",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = stringResource(R.string.i18n_app_installation_keyboard_text_3),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Image(
                                painter = painterResource(resource),
                                contentDescription = stringResource(R.string.i18n_app_installation_select_keyboard_icon_description),
                                modifier =
                                    Modifier
                                        .size(30.dp)
                                        .alpha(Alpha.HIGH)
                                        .padding(horizontal = Dimensions.PaddingSmall),
                                contentScale = ContentScale.Fit,
                            )
                            Text(
                                text = stringResource(R.string.i18n_app_installation_keyboard_text_4),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    Image(
                        painter = painterResource(R.drawable.corner_polygon),
                        contentDescription = null,
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(75.dp)
                                .alpha(Alpha.HIGH)
                                .rotate(
                                    if (layoutDirection == LayoutDirection.Rtl) {
                                        Dimensions.RIGHT_LAYOUT_DIRECTION
                                    } else {
                                        Dimensions.LEFT_LAYOUT_DIRECTION
                                    },
                                ),
                        colorFilter =
                            ColorFilter.tint(
                                MaterialTheme.colorScheme.surfaceContainer,
                            ),
                    )
                    Image(
                        painter = painterResource(R.drawable.cog),
                        contentDescription = null,
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(Dimensions.PaddingSmall)
                                .size(26.dp),
                        colorFilter =
                            ColorFilter.tint(
                                MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }

            Text(
                text = stringResource(R.string.i18n_app_download_menu_option_scribe_title),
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
                            text = stringResource(R.string.i18n_app_download_menu_option_scribe_download_data),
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
                        text = stringResource(R.string.i18n_app_download_menu_option_scribe_description),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = Alpha.MEDIUM),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    onTutorialClick()
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimensions.PaddingLarge)
                        .shadow(Dimensions.ElevationSmall, RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard))),
                shape = RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard)),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.i18n_app__global_quick_tutorial),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(vertical = Dimensions.PaddingLarge),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/**
 * Defines commonly used dimensions for the Installation screen UI.
 * Includes padding, text sizes, icon size, and elevation values.
 */
object Dimensions {
    val PaddingSmall = 8.dp
    val PaddingMedium = 16.dp
    val PaddingLarge = 20.dp

    val TextSizeExtraLarge = 24.sp
    val TextSizeLarge_I = 20.sp

    val TextSizeLarge = 20.sp
    val TextSizeMedium = 14.sp
    val TextSizeSmall = 12.sp

    val IconSize = 24.dp

    val ElevationSmall = 4.dp

    const val RIGHT_LAYOUT_DIRECTION = 270f
    const val LEFT_LAYOUT_DIRECTION = 0f
}

/**
 * Defines commonly used alpha (transparency) values for UI elements.
 */
object Alpha {
    const val HIGH = 0.9f
    const val MEDIUM = 0.6f
}
