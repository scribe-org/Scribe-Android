// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.ui.common.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.scri.R
import be.scri.ui.screens.download.DownloadState
import be.scri.ui.theme.scribeColorInt

/**
 * A button component that reflects the state of a data download.
 *
 * @param isDarkTheme Whether the dark theme is active.
 * @param modifier Modifier for layout and styling.
 * @param downloadState The current state of the download.
 * @param onClick Callback triggered when the button is clicked.
 */
@Composable
fun DownloadDataOptionComp(
    onClick: () -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    downloadState: DownloadState = DownloadState.Ready,
) {
    val colorScheme = MaterialTheme.colorScheme

    val backgroundColor = getBackgroundColor(downloadState, isDarkTheme, colorScheme)
    val textColor = getTextColor(downloadState, isDarkTheme, colorScheme)
    val iconColor = getIconColor(isDarkTheme, textColor)
    val border = getBorder(downloadState, isDarkTheme, colorScheme)

    Button(
        onClick = onClick,
        enabled = true,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = backgroundColor,
                contentColor = textColor,
                disabledContainerColor = backgroundColor,
                disabledContentColor = textColor,
            ),
        border = border,
        shape = RoundedCornerShape(8.dp),
        modifier =
            modifier
                .height(40.dp)
                .widthIn(min = 100.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        DownloadButtonContent(downloadState, iconColor)
    }
}

/**
 * A button component that allows the user to delete downloaded language data.
 *
 * @param onClick Callback triggered when the delete button is clicked.
 * @param isDarkTheme Whether the dark theme is active.
 * @param modifier Modifier for layout and styling.
 */
@Composable
fun DeleteDataOptionComp(
    onClick: () -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val deleteColor = Color(LocalContext.current.scribeColorInt(R.color.scribe_delete, dark = isDarkTheme))
    val backgroundColor = if (isDarkTheme) deleteColor.copy(alpha = 0.25f) else deleteColor
    val iconColor = if (isDarkTheme) deleteColor else Color.Black
    val border = if (isDarkTheme) BorderStroke(1.dp, deleteColor) else null

    Button(
        onClick = onClick,
        enabled = true,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = backgroundColor,
                contentColor = iconColor,
                disabledContainerColor = backgroundColor,
                disabledContentColor = iconColor,
            ),
        border = border,
        shape = RoundedCornerShape(8.dp),
        modifier =
            modifier
                .height(40.dp)
                .width(44.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.trash),
            contentDescription = stringResource(R.string.i18n_app__global_delete),
            modifier = Modifier.size(24.dp),
            tint = iconColor,
        )
    }
}

@Composable
private fun DownloadButtonContent(
    downloadState: DownloadState,
    iconColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.wrapContentWidth(),
    ) {
        Text(
            text =
                when (downloadState) {
                    DownloadState.Ready -> stringResource(R.string.i18n_app__global_download_data)
                    DownloadState.Downloading -> stringResource(R.string.i18n_app_download_menu_ui_download_data_downloading)
                    DownloadState.Completed -> stringResource(R.string.i18n_app_download_menu_ui_download_data_up_to_date)
                    DownloadState.Update -> stringResource(R.string.i18n_app_download_menu_ui_download_data_update)
                },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
        )

        DownloadStateIcon(downloadState, iconColor)
    }
}

private fun getBackgroundColor(
    downloadState: DownloadState,
    isDarkTheme: Boolean,
    colorScheme: androidx.compose.material3.ColorScheme,
): Color =
    when (downloadState) {
        DownloadState.Ready, DownloadState.Downloading, DownloadState.Update -> {
            if (isDarkTheme) colorScheme.outline.copy(alpha = 0.25f) else colorScheme.primary
        }

        DownloadState.Completed -> {
            if (isDarkTheme) colorScheme.surfaceVariant.copy(alpha = 0.25f) else colorScheme.surfaceVariant
        }
    }

internal fun getTextColor(
    downloadState: DownloadState,
    isDarkTheme: Boolean,
    colorScheme: androidx.compose.material3.ColorScheme,
): Color =
    when (downloadState) {
        DownloadState.Ready, DownloadState.Downloading, DownloadState.Update -> {
            // `scribe_on_button`: black in light and orange in dark.
            colorScheme.onPrimary
        }

        DownloadState.Completed -> {
            if (isDarkTheme) colorScheme.surfaceVariant else Color.Black
        }
    }

private fun getIconColor(
    isDarkTheme: Boolean,
    textColor: Color,
): Color = if (isDarkTheme) textColor else Color.Black

private fun getBorder(
    downloadState: DownloadState,
    isDarkTheme: Boolean,
    colorScheme: androidx.compose.material3.ColorScheme,
): BorderStroke? =
    if (isDarkTheme) {
        val color =
            when (downloadState) {
                DownloadState.Ready, DownloadState.Downloading, DownloadState.Update -> colorScheme.outline
                DownloadState.Completed -> colorScheme.surfaceVariant
            }
        BorderStroke(1.dp, color)
    } else {
        null
    }

/**
 * Icon to show for the current download state.
 *
 * @param downloadState Current state of the download.
 * @param iconColor Tint color of the icon or progress.
 */
@Composable
private fun DownloadStateIcon(
    downloadState: DownloadState,
    iconColor: Color,
) {
    when (downloadState) {
        DownloadState.Ready -> {
            Icon(
                painter = painterResource(id = R.drawable.clouddownload),
                contentDescription = stringResource(R.string.i18n_app__global_download),
                modifier = Modifier.size(24.dp),
                tint = iconColor,
            )
        }

        DownloadState.Downloading -> {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = iconColor,
                strokeWidth = 2.dp,
            )
        }

        DownloadState.Completed -> {
            Icon(
                painter = painterResource(id = R.drawable.check),
                contentDescription = stringResource(R.string.i18n_app__global_check),
                modifier = Modifier.size(24.dp),
                tint = iconColor,
            )
        }

        DownloadState.Update -> {
            Icon(
                painter = painterResource(id = R.drawable.clouddownload),
                contentDescription = stringResource(R.string.i18n_app_download_menu_ui_download_data_update),
                modifier = Modifier.size(24.dp),
                tint = iconColor,
            )
        }
    }
}
