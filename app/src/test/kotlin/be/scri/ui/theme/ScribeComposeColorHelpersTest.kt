// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.ui.common.bottombar.bottomBarUnselectedColor
import be.scri.ui.common.components.getTextColor
import be.scri.ui.screens.download.DownloadState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * [scribeColorResource] and the Compose call sites built on it, in an activity that needs no manifest entry.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScribeComposeColorHelpersTest {
    @Before
    fun resetColorCache() = clearScribeColorCache()

    @Test
    fun scribeColorResourceFollowsTheFlag() {
        assertEquals(0xFF9BC53D.toInt(), composedColor { scribeColorResource(R.color.scribe_success, dark = false) })
        assertEquals(0xFF08A045.toInt(), composedColor { scribeColorResource(R.color.scribe_success, dark = true) })
    }

    @Test
    fun scribeColorResourceIgnoresTheDeviceNightMode() {
        RuntimeEnvironment.setQualifiers("+night")
        assertEquals(0xFF000000.toInt(), composedColor { scribeColorResource(R.color.scribe_text, dark = false) })
        assertEquals(0xFFFFFFFF.toInt(), composedColor { scribeColorResource(R.color.scribe_text, dark = true) })
    }

    @Test
    fun bottomBarUnselectedColorIsTheOldNavGreyInBothModes() {
        // nav_item_grey was #808080 in light and in dark.
        assertEquals(0xFF808080.toInt(), composedColor { bottomBarUnselectedColor(isDarkTheme = false) })
        assertEquals(0xFF808080.toInt(), composedColor { bottomBarUnselectedColor(isDarkTheme = true) })
    }

    @Test
    fun downloadButtonLabelIsTheOldBlackInLightAndOrangeInDark() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val readyStates = listOf(DownloadState.Ready, DownloadState.Downloading, DownloadState.Update)
        for (dark in listOf(false, true)) {
            val scheme = context.scribeColorScheme(dark)
            for (state in readyStates) {
                // Was `if (isDarkTheme) colorScheme.outline else Color.Black`.
                val old = if (dark) scheme.outline else Color.Black
                assertEquals("$state dark=$dark", old.toArgb(), getTextColor(state, dark, scheme).toArgb())
            }
        }
        assertEquals(0xFF000000.toInt(), getTextColor(DownloadState.Ready, false, context.scribeColorScheme(false)).toArgb())
        assertEquals(0xFFD17B0F.toInt(), getTextColor(DownloadState.Ready, true, context.scribeColorScheme(true)).toArgb())
    }

    @Test
    fun downloadButtonLabelWhenUpToDateStaysAsItWas() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val light = context.scribeColorScheme(dark = false)
        val dark = context.scribeColorScheme(dark = true)
        assertEquals(Color.Black.toArgb(), getTextColor(DownloadState.Completed, false, light).toArgb())
        assertEquals(dark.surfaceVariant.toArgb(), getTextColor(DownloadState.Completed, true, dark).toArgb())
    }

    // Composes [color] once in an activity that needs no manifest entry and returns what it picked.
    private fun composedColor(color: @Composable () -> Color): Int {
        var picked: Int? = null
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent { picked = color().toArgb() }
        shadowOf(Looper.getMainLooper()).idle()
        controller.destroy()
        return requireNotNull(picked) { "The content was never composed" }
    }
}
