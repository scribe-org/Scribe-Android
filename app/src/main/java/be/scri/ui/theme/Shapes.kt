// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corner shapes for the application, named like the Material 3 slots.
 * These are the same values as the `shape_corner_*` dimens for XML.
 * The large value is 14dp, not the Material default of 16dp, to match `rounded_corner_radius_standard`.
 *
 * They are not passed to `MaterialTheme` yet, so Material components keep their default shapes.
 */
val ScribeShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

/**
 * Fully rounded ends, whatever the size of the element. XML drawables cannot use a percent, so this is Compose only.
 */
val ScribePillShape = RoundedCornerShape(percent = 50)

/**
 * Border widths. These are the same values as the `shape_border_width*` dimens for XML.
 */
object ScribeBorderWidth {
    val Default = 1.dp
    val Strong = 2.dp
}

/**
 * Elevations. These are the same values as the `shape_elevation_*` dimens for XML.
 */
object ScribeElevation {
    val None = 0.dp
    val ExtraSmall = 1.dp
    val Small = 2.dp
    val Medium = 4.dp
    val Large = 8.dp
}
