// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import be.scri.R

val RobotoFontFamily =
    FontFamily(
        Font(R.font.roboto_regular, FontWeight.Normal),
        Font(R.font.roboto_medium, FontWeight.Medium),
        Font(R.font.roboto_semibold, FontWeight.SemiBold),
        Font(R.font.roboto_bold, FontWeight.Bold),
    )

/**
 * Text styles for the application.
 */
private fun TextUnit.scaled(scale: Float): TextUnit =
    if (isSp) {
        (value * scale).sp
    } else {
        this
    }

fun createTypography(scale: Float): Typography =
    Typography(
        headlineMedium =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp.scaled(scale),
            ),
        titleLarge =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp.scaled(scale),
            ),
        titleMedium =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp.scaled(scale),
            ),
        bodyLarge =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp.scaled(scale),
            ),
        bodyMedium =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp.scaled(scale),
            ),
        bodySmall =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp.scaled(scale),
            ),
        labelLarge =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp.scaled(scale),
            ),
        labelMedium =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp.scaled(scale),
            ),
        labelSmall =
            TextStyle(
                fontFamily = RobotoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp.scaled(scale),
            ),
    )

val ScribeTypography = createTypography(1f)
