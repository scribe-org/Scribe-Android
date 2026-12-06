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
        // Hint and confirmation dialog buttons, were light_scribe_blue #75CEFA and dark_scribe_blue #4CADE6.
        assertShared(R.color.scribe_accent_blue, light = 0xFF75CEFA.toInt(), dark = 0xFF4CADE6.toInt())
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
        // The bar reads it with colorResource and no dark flag, which is only safe while both modes match.
        assertShared(R.color.scribe_nav_unselected, light = 0xFF808080.toInt(), dark = 0xFF808080.toInt())
        assertEquals(0xFF808080.toInt(), ContextCompat.getColor(context(), R.color.scribe_nav_unselected))
    }

    @Test
    @Config(qualifiers = "night")
    fun navUnselectedIsTheSameGreyOnANightDevice() {
        assertEquals(0xFF808080.toInt(), ContextCompat.getColor(context(), R.color.scribe_nav_unselected))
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
    fun hintDialogIconIsScribeButtonLikeTheConfirmationDialog() {
        // Was #FDAD0D in both modes. Light is unchanged, dark moves to the button orange as Andrew asked on #812.
        assertShared(R.color.scribe_button, light = 0xFFFDAD0D.toInt(), dark = 0xFFD17B0F.toInt())
    }

    @Test
    fun linksAreAccentBlueInBothModes() {
        // Update all and Keyboard settings were #4CADE6 in both modes. Dark is unchanged, light moves to #75CEFA.
        assertShared(R.color.scribe_accent_blue, light = 0xFF75CEFA.toInt(), dark = 0xFF4CADE6.toInt())
    }

    @Test
    @Config(qualifiers = "night")
    fun hintIconLinksAndErrorFollowTheFlagOnANightDevice() {
        assertShared(R.color.scribe_button, light = 0xFFFDAD0D.toInt(), dark = 0xFFD17B0F.toInt())
        assertShared(R.color.scribe_accent_blue, light = 0xFF75CEFA.toInt(), dark = 0xFF4CADE6.toInt())
    }

    @Test
    fun tutorialErrorIsScribeDeleteInBothModes() {
        // Was #E53935 in both modes. Andrew asked for scribe_delete on #812, so one red for delete and errors.
        assertShared(R.color.scribe_delete, light = 0xFFE4572E.toInt(), dark = 0xFFD11149.toInt())
    }

    @Test
    fun colorsKeptAsTheyAreStillDifferFromTheirNearestSharedName() {
        val context = context()
        // The confirmation dialog change button is #AEB3BE in light and #202020 in dark,
        // scribe_key_special is the Figma value from #783.
        assertEquals(0xFFADB3BD.toInt(), context.scribeColorInt(R.color.scribe_key_special, dark = false))
        assertEquals(0xFF2D2D2D.toInt(), context.scribeColorInt(R.color.scribe_key_special, dark = true))
    }

    private fun assertShared(
        id: Int,
        light: Int,
        dark: Int,
    ) = assertEquals(light to dark, context().bothModes(id))

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun Context.bothModes(id: Int): Pair<Int, Int> = scribeColorInt(id, dark = false) to scribeColorInt(id, dark = true)
}
