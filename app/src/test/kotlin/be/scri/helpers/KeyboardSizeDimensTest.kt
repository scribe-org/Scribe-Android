// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import android.util.TypedValue
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-port-xxhdpi")
class KeyboardSizeDimensTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun dimenDp(id: Int): Float {
        val resources = context.resources
        return resources.getDimension(id) / resources.displayMetrics.density
    }

    @Test
    fun keyHeightOnPhoneIs52dp() {
        assertEquals(52f, dimenDp(R.dimen.key_height), 0.01f)
    }

    @Test
    fun numberRowHeightsMatchCompactSpec() {
        assertEquals(42f, dimenDp(R.dimen.number_row_key_height), 0.01f)
        assertEquals(44f, dimenDp(R.dimen.key_height_with_number_row), 0.01f)
    }

    @Test
    fun keyboardBottomPaddingIs4dp() {
        assertEquals(4f, dimenDp(R.dimen.keyboard_bottom_padding), 0.01f)
    }

    @Test
    fun hintNumberSitsInTopRightCorner() {
        assertEquals(9f, dimenDp(R.dimen.top_small_number_margin_width), 0.01f)
        assertEquals(13f, dimenDp(R.dimen.top_small_number_margin_height), 0.01f)
    }

    @Test
    fun hintNumberTextIs9sp() {
        val resources = context.resources
        val expected = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 9f, resources.displayMetrics)
        assertEquals(expected, resources.getDimension(R.dimen.small_text_size), 0.01f)
    }
}
