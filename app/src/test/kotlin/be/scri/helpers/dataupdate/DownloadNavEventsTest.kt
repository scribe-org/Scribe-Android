// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.content.Intent
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DownloadNavEventsTest {
    private fun intentWith(route: String?): Intent {
        val intent = mockk<Intent>(relaxed = true)
        every { intent.getStringExtra(DataUpdateNotifier.EXTRA_NAVIGATE_TO) } returns route
        return intent
    }

    @Test
    fun publishingRecordsTheRouteAndConsumesTheExtra() {
        val events = DownloadNavEvents()
        val intent = intentWith(DataUpdateNotifier.ROUTE_KEYBOARDS)

        events.publish(intent)

        assertEquals(DataUpdateNotifier.ROUTE_KEYBOARDS, events.request?.route)
        verify(exactly = 1) { intent.removeExtra(DataUpdateNotifier.EXTRA_NAVIGATE_TO) }
    }

    @Test
    fun anIntentWithoutTheExtraChangesNothing() {
        val events = DownloadNavEvents()
        val intent = intentWith(null)

        events.publish(intent)

        assertNull(events.request)
        verify(exactly = 0) { intent.removeExtra(any<String>()) }
    }
}
