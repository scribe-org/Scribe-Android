// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The Compose colors moved onto the shared `scribe_*` names in #784 must paint the hex they did before.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScribeComposeColorsTest {
    @Before
    fun resetColorCache() = clearScribeColorCache()

    @Test
    fun accentBlueIsTheOldDialogButtonBlue() {
        // Hint and confirmation dialog buttons, was light_scribe_blue / dark_scribe_blue.
        assertShared(R.color.scribe_accent_blue, light = 0xFF75CEFA.toInt(), dark = 0xFF4CADE6.toInt())
        assertShared(R.color.scribe_accent_blue, light = old(R.color.light_scribe_blue), dark = old(R.color.dark_scribe_blue))
    }

    @Test
    fun textIsTheOldConfirmationButtonLabel() {
        // Confirmation dialog and tutorial next button labels, was Color.Black in light and Color.White in dark.
        assertShared(R.color.scribe_text, light = Color.Black.toArgb(), dark = Color.White.toArgb())
    }

    @Test
    fun successIsTheOldTutorialCorrectColor() {
        // Tutorial correct answer, was 0xFF9BC53D in light and 0xFF08A045 in dark.
        assertShared(R.color.scribe_success, light = 0xFF9BC53D.toInt(), dark = 0xFF08A045.toInt())
    }

    @Test
    fun navUnselectedIsTheOldBottomBarGrey() {
        // Bottom bar unselected items, was nav_item_grey (#808080) in both modes.
        assertShared(R.color.scribe_nav_unselected, light = old(R.color.nav_item_grey), dark = old(R.color.nav_item_grey))
        assertShared(R.color.scribe_nav_unselected, light = 0xFF808080.toInt(), dark = 0xFF808080.toInt())
    }

    @Test
    fun theSameHexIsPaintedOnADayAndANightDevice() {
        val ids = listOf(R.color.scribe_accent_blue, R.color.scribe_text, R.color.scribe_success, R.color.scribe_nav_unselected)
        val onDayDevice = ids.map { id -> context().bothModes(id) }
        clearScribeColorCache()
        RuntimeEnvironment.setQualifiers("+night")
        assertEquals(onDayDevice, ids.map { id -> context().bothModes(id) })
    }

    @Test
    fun colorsKeptAsTheyAreStillDifferFromTheirNearestSharedName() {
        val context = context()
        // The update-all and keyboard-settings links use dark_scribe_blue in both modes, scribe_accent_blue is lighter in light.
        assertEquals(0xFF4CADE6.toInt(), old(R.color.dark_scribe_blue))
        assertEquals(0xFF75CEFA.toInt(), context.scribeColorInt(R.color.scribe_accent_blue, dark = false))
        // The confirmation dialog change button, scribe_key_special is the Figma value from #783.
        assertEquals(0xFFAEB3BE.toInt(), old(R.color.light_special_key_color))
        assertEquals(0xFFADB3BD.toInt(), context.scribeColorInt(R.color.scribe_key_special, dark = false))
        assertEquals(0xFF202020.toInt(), old(R.color.dark_special_key_color))
        assertEquals(0xFF2D2D2D.toInt(), context.scribeColorInt(R.color.scribe_key_special, dark = true))
        // The dialog icon tint is #FDAD0D in both modes, scribe_button is the darker orange in dark.
        assertEquals(0xFFD17B0F.toInt(), context.scribeColorInt(R.color.scribe_button, dark = true))
    }

    private fun assertShared(
        id: Int,
        light: Int,
        dark: Int,
    ) = assertEquals(light to dark, context().bothModes(id))

    private fun old(id: Int): Int = ContextCompat.getColor(context(), id)

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun Context.bothModes(id: Int): Pair<Int, Int> = scribeColorInt(id, dark = false) to scribeColorInt(id, dark = true)
}
