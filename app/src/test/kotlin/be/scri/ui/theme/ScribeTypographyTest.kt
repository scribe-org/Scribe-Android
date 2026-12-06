// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import android.content.Context
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScribeTypographyTest {
    @Test
    fun robotoFontFamilyIncludesAllFourBundledWeights() {
        val fonts =
            (RobotoFontFamily as FontListFontFamily)
                .fonts
                .filterIsInstance<ResourceFont>()
                .map { it.resId to it.weight }
        assertEquals(
            listOf(
                R.font.roboto_regular to FontWeight.Normal,
                R.font.roboto_medium to FontWeight.Medium,
                R.font.roboto_semibold to FontWeight.SemiBold,
                R.font.roboto_bold to FontWeight.Bold,
            ),
            fonts,
        )
    }

    @Test
    fun scribeTypographyUsesBundledRobotoAcrossAllMaterialStyles() {
        val styles =
            listOf(
                ScribeTypography.displayLarge,
                ScribeTypography.displayMedium,
                ScribeTypography.displaySmall,
                ScribeTypography.headlineLarge,
                ScribeTypography.headlineMedium,
                ScribeTypography.headlineSmall,
                ScribeTypography.titleLarge,
                ScribeTypography.titleMedium,
                ScribeTypography.titleSmall,
                ScribeTypography.bodyLarge,
                ScribeTypography.bodyMedium,
                ScribeTypography.bodySmall,
                ScribeTypography.labelLarge,
                ScribeTypography.labelMedium,
                ScribeTypography.labelSmall,
            )
        assertEquals(15, styles.size)
        styles.forEach { style ->
            assertEquals(RobotoFontFamily, style.fontFamily)
        }
        assertEquals(20.sp, ScribeTypography.headlineMedium.fontSize)
        assertEquals(25.sp, createTypography(1.25f).headlineMedium.fontSize)
    }

    @Test
    fun xmlRobotoFontFamilyResourceResolves() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val typeface = ResourcesCompat.getFont(context, R.font.roboto)
        assertNotNull(typeface)
    }
}
