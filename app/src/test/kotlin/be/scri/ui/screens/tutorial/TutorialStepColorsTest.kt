// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.tutorial

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import be.scri.ui.theme.clearScribeColorCache
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The tutorial success, error and next-button colors must follow Scribe's
 * dark setting, even when the phone is in the opposite night mode.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialStepColorsTest {
    @Before
    fun resetColorCache() = clearScribeColorCache()

    @Test
    fun colorsFollowScribeWhenTheDeviceIsDay() {
        assertLight(colors(isDarkTheme = false))
        assertDark(colors(isDarkTheme = true))
    }

    @Test
    @Config(qualifiers = "night")
    fun colorsFollowScribeWhenTheDeviceIsNight() {
        assertLight(colors(isDarkTheme = false))
        assertDark(colors(isDarkTheme = true))
    }

    private fun colors(isDarkTheme: Boolean): TutorialStepColors = tutorialStepColors(context(), isDarkTheme)

    private fun assertLight(colors: TutorialStepColors) {
        // Success was 0xFF9BC53D, error is scribe_delete, the button label was Color.Black.
        assertEquals(0xFF9BC53D.toInt(), colors.success.toArgb())
        assertEquals(0xFFE4572E.toInt(), colors.error.toArgb())
        assertEquals(0xFF000000.toInt(), colors.buttonLabel.toArgb())
    }

    private fun assertDark(colors: TutorialStepColors) {
        // Success was 0xFF08A045, error is scribe_delete, the button label was Color.White.
        assertEquals(0xFF08A045.toInt(), colors.success.toArgb())
        assertEquals(0xFFD11149.toInt(), colors.error.toArgb())
        assertEquals(0xFFFFFFFF.toInt(), colors.buttonLabel.toArgb())
    }

    private fun context(): Context = ApplicationProvider.getApplicationContext()
}
