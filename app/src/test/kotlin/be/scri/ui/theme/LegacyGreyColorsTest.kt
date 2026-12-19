// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.theme

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the greys that used to point at the removed `md_*` swatches. They now hold the
 * same hex directly, so the app must look exactly the same as before the swatches were deleted.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegacyGreyColorsTest {
    @Test
    fun greysKeepTheHexOfTheRemovedSwatches() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(0xFFBDBDBD.toInt(), color(context, R.color.grey_stroke_light))
        assertEquals(0xFF424242.toInt(), color(context, R.color.grey_stroke_dark))
        assertEquals(0xFF757575.toInt(), color(context, R.color.grey_icon))
        assertEquals(0xFF757575.toInt(), color(context, R.color.theme_light_text_color))
        assertEquals(0xFFEEEEEE.toInt(), color(context, R.color.theme_dark_text_color))
        assertEquals(0xFFFFFFFF.toInt(), color(context, R.color.theme_light_background_color))
        assertEquals(0xFF424242.toInt(), color(context, R.color.theme_dark_background_color))
        assertEquals(0xFFFFFFFF.toInt(), color(context, R.color.white))
        assertEquals(0xFFEEEEEE.toInt(), color(context, R.color.switch_selector_color_false))
    }

    @Test
    @Config(qualifiers = "night")
    fun switchTrackOffColorKeepsItsNightHex() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(0xFF2D2D2D.toInt(), color(context, R.color.switch_selector_color_false))
    }

    private fun color(
        context: Context,
        id: Int,
    ): Int = ContextCompat.getColor(context, id)
}
