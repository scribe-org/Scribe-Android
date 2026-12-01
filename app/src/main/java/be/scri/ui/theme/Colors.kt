// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import android.content.Context
import androidx.annotation.ColorRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import be.scri.R

/**
 * Compose color scheme from the shared `scribe_*` resources.
 * [dark] follows the app theme argument, not the device night mode.
 */
fun Context.scribeColorScheme(dark: Boolean): ColorScheme {
    val themed = scribeNightContext(dark)
    val button = themed.scribeColor(R.color.scribe_button)
    val onButton = themed.scribeColor(R.color.scribe_on_button)
    val background = themed.scribeColor(R.color.scribe_background)
    val text = themed.scribeColor(R.color.scribe_text)
    val surface = themed.scribeColor(R.color.scribe_surface)
    val outline = themed.scribeColor(R.color.scribe_outline)
    val selected = themed.scribeColor(R.color.scribe_selected)
    val switchThumb = themed.scribeColor(R.color.scribe_switch_thumb)
    val switchTrack = themed.scribeColor(R.color.scribe_switch_track)
    val switchThumbOff = themed.scribeColor(R.color.scribe_switch_thumb_off)
    val cornerButton = themed.scribeColor(R.color.scribe_corner_button)
    val success = themed.scribeColor(R.color.scribe_success)
    val caption = themed.scribeColor(R.color.scribe_caption)
    return if (dark) {
        darkColorScheme(
            primary = button,
            onPrimary = onButton,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            outline = outline,
            secondary = selected,
            tertiary = switchThumb,
            tertiaryContainer = switchTrack,
            outlineVariant = switchThumbOff,
            surfaceContainer = cornerButton,
            surfaceVariant = success,
            onSurfaceVariant = caption,
        )
    } else {
        lightColorScheme(
            primary = button,
            onPrimary = onButton,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            outline = outline,
            secondary = selected,
            tertiary = switchThumb,
            tertiaryContainer = switchTrack,
            outlineVariant = switchThumbOff,
            surfaceContainer = cornerButton,
            surfaceVariant = success,
            onSurfaceVariant = caption,
        )
    }
}

/**
 * A shared `scribe_*` color for light or dark, for colors that have no slot in [scribeColorScheme]
 * or that a screen picks with its own flag instead of the theme.
 * [dark] is the flag the caller already branches on, so the color stays what it was.
 */
@Composable
fun scribeColorResource(
    @ColorRes id: Int,
    dark: Boolean,
): Color {
    val context = LocalContext.current
    return remember(context, id, dark) { Color(context.scribeColorInt(id, dark)) }
}

private fun Context.scribeColor(id: Int): Color = Color(color = ContextCompat.getColor(this, id))
