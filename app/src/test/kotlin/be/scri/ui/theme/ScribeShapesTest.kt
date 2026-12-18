// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import android.content.Context
import androidx.annotation.DimenRes
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScribeShapesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    // At 1x density, one dp is one px.
    private val density = Density(1f)

    private fun cornerDp(shape: CornerBasedShape): Dp = shape.topStart.toPx(Size(100f, 100f), density).dp

    private fun dimenDp(
        @DimenRes id: Int,
    ): Float = context.resources.getDimension(id) / context.resources.displayMetrics.density

    private fun assertDimen(
        expected: Dp,
        @DimenRes id: Int,
    ) = assertEquals(expected.value, dimenDp(id), 0f)

    @Test
    fun cornerShapesHaveTheNamedSizes() {
        assertEquals(4.dp, cornerDp(ScribeShapes.extraSmall))
        assertEquals(8.dp, cornerDp(ScribeShapes.small))
        assertEquals(12.dp, cornerDp(ScribeShapes.medium))
        assertEquals(14.dp, cornerDp(ScribeShapes.large))
        assertEquals(24.dp, cornerDp(ScribeShapes.extraLarge))
    }

    @Test
    fun pillShapeRoundsHalfOfTheShortestSide() {
        assertEquals(10f, ScribePillShape.topStart.toPx(Size(100f, 20f), density), 0f)
        assertEquals(10f, ScribePillShape.bottomEnd.toPx(Size(20f, 100f), density), 0f)
    }

    @Test
    fun borderWidthsAndElevationsHaveTheNamedValues() {
        assertEquals(1.dp, ScribeBorderWidth.Default)
        assertEquals(2.dp, ScribeBorderWidth.Strong)
        assertEquals(
            listOf(0.dp, 1.dp, 2.dp, 4.dp, 8.dp),
            listOf(
                ScribeElevation.None,
                ScribeElevation.ExtraSmall,
                ScribeElevation.Small,
                ScribeElevation.Medium,
                ScribeElevation.Large,
            ),
        )
    }

    @Test
    fun dimensMatchTheComposeValues() {
        assertDimen(cornerDp(ScribeShapes.extraSmall), R.dimen.shape_corner_extra_small)
        assertDimen(cornerDp(ScribeShapes.small), R.dimen.shape_corner_small)
        assertDimen(cornerDp(ScribeShapes.medium), R.dimen.shape_corner_medium)
        assertDimen(cornerDp(ScribeShapes.large), R.dimen.shape_corner_large)
        assertDimen(cornerDp(ScribeShapes.extraLarge), R.dimen.shape_corner_extra_large)
        assertDimen(ScribeBorderWidth.Default, R.dimen.shape_border_width)
        assertDimen(ScribeBorderWidth.Strong, R.dimen.shape_border_width_strong)
        assertDimen(ScribeElevation.None, R.dimen.shape_elevation_none)
        assertDimen(ScribeElevation.ExtraSmall, R.dimen.shape_elevation_extra_small)
        assertDimen(ScribeElevation.Small, R.dimen.shape_elevation_small)
        assertDimen(ScribeElevation.Medium, R.dimen.shape_elevation_medium)
        assertDimen(ScribeElevation.Large, R.dimen.shape_elevation_large)
    }

    @Test
    fun existingRadiusNamesKeepTheirValues() {
        assertDimen(cornerDp(ScribeShapes.large), R.dimen.rounded_corner_radius_standard)
        assertDimen(cornerDp(ScribeShapes.extraSmall), R.dimen.rounded_corner_radius_small)
        assertDimen(10.dp, R.dimen.rounded_corner_radius_big)
        assertDimen(14.dp, R.dimen.command_button_corner_radius)
        assertDimen(24.dp, R.dimen.bottom_sheet_corner_radius)
    }

    @Test
    @Config(qualifiers = "land")
    fun landscapeRadiiAreNotChanged() {
        assertDimen(12.dp, R.dimen.command_button_corner_radius)
        assertDimen(20.dp, R.dimen.bottom_sheet_corner_radius)
        assertDimen(3.dp, R.dimen.rounded_corner_radius_small)
        assertDimen(14.dp, R.dimen.rounded_corner_radius_standard)
    }

    @Test
    @Config(qualifiers = "w1240dp")
    fun wideScreenRadiiAreNotChanged() {
        assertDimen(16.dp, R.dimen.command_button_corner_radius)
        assertDimen(28.dp, R.dimen.bottom_sheet_corner_radius)
        assertDimen(6.dp, R.dimen.rounded_corner_radius_small)
        assertDimen(14.dp, R.dimen.rounded_corner_radius_standard)
    }
}
