// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyHeightDimensTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun keyHeightDp(): Float {
        val resources = context.resources
        return resources.getDimension(R.dimen.key_height) / resources.displayMetrics.density
    }

    @Test
    @Config(qualifiers = "w600dp-h960dp-port")
    fun keyHeightOnFoldableWidthIsNotSquashed() {
        assertEquals(58f, keyHeightDp(), 0.01f)
    }

    @Test
    @Config(qualifiers = "w719dp-h960dp-port")
    fun keyHeightJustBelowTabletWidthIsNotSquashed() {
        assertEquals(58f, keyHeightDp(), 0.01f)
    }

    @Test
    @Config(qualifiers = "w720dp-h1000dp-port")
    fun keyHeightOnTabletWidthIsUnchanged() {
        assertEquals(72f, keyHeightDp(), 0.01f)
    }

    @Test
    @Config(qualifiers = "w600dp-h960dp-port")
    fun keyHeightOnFoldableWidthMeetsTouchTargetMinimum() {
        assertTrue(keyHeightDp() >= 48f)
    }
}
