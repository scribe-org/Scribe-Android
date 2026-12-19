// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.common.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import be.scri.R

private const val GLOBE_ICON_ID = "globe_icon"
private const val KEYBOARD_ICON_ID = "keyboard_icon"
private const val MIC_ICON_ID = "mic_icon"

private val ICON_PLACEHOLDER_REGEX = Regex("""\{(globe_icon|keyboard_icon|mic_icon)\}""")

/**
 * Builds an [AnnotatedString] replacing `{globe_icon}`, `{keyboard_icon}`, and `{mic_icon}`
 * placeholders with inline content markers and readable accessibility [alternateTexts].
 */
internal fun buildKeyboardSwitcherAnnotatedString(
    text: String,
    alternateTexts: Map<String, String>,
): AnnotatedString =
    buildAnnotatedString {
        var lastIndex = 0
        for (match in ICON_PLACEHOLDER_REGEX.findAll(text)) {
            if (match.range.first > lastIndex) {
                append(text.substring(lastIndex, match.range.first))
            }
            val iconId = match.groupValues[1]
            appendInlineContent(
                id = iconId,
                alternateText = alternateTexts[iconId] ?: iconId,
            )
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
        }
    }

/**
 * Renders localized text containing `{globe_icon}`, `{keyboard_icon}`, and `{mic_icon}`
 * placeholders with inline vector icons tinted to [color].
 */
@Composable
fun KeyboardSwitcherInlineText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    val globeIconText = stringResource(R.string.i18n_app_accessibility_globe_icon)
    val keyboardIconText = stringResource(R.string.i18n_app_accessibility_keyboard_icon)
    val micIconText = stringResource(R.string.i18n_app_accessibility_mic_icon)
    val annotatedText =
        remember(text, globeIconText, keyboardIconText, micIconText) {
            buildKeyboardSwitcherAnnotatedString(
                text = text,
                alternateTexts =
                    mapOf(
                        GLOBE_ICON_ID to globeIconText,
                        KEYBOARD_ICON_ID to keyboardIconText,
                        MIC_ICON_ID to micIconText,
                    ),
            )
        }
    val inlineContent =
        remember(color) {
            mapOf(
                GLOBE_ICON_ID to
                    InlineTextContent(
                        Placeholder(
                            width = 1.18.em,
                            height = 1.08.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.globe),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                KEYBOARD_ICON_ID to
                    InlineTextContent(
                        Placeholder(
                            width = 1.18.em,
                            height = 0.84.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_keyboard_switcher),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                MIC_ICON_ID to
                    InlineTextContent(
                        Placeholder(
                            width = 0.80.em,
                            height = 1.05.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_microphone_vector),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
            )
        }

    Text(
        text = annotatedText,
        inlineContent = inlineContent,
        color = color,
        style = style,
        fontSize = fontSize,
        lineHeight = lineHeight,
        modifier = modifier,
    )
}
