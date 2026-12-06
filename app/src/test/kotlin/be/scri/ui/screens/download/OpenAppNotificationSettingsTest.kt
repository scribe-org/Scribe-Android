// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenAppNotificationSettingsTest {
    @Test
    fun opensNotificationSettingsFirst() {
        val started = mutableListOf<Intent>()

        openAppNotificationSettings("be.scri") { started += it }

        assertEquals(1, started.size)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, started[0].action)
        assertEquals("be.scri", started[0].getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }

    @Test
    fun fallsBackToAppDetailsWhenNotificationSettingsAreMissing() {
        val started = mutableListOf<Intent>()

        openAppNotificationSettings("be.scri") { intent ->
            started += intent
            if (intent.action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                throw ActivityNotFoundException()
            }
        }

        assertEquals(2, started.size)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started[1].action)
        assertEquals("package", started[1].data?.scheme)
        assertEquals("be.scri", started[1].data?.schemeSpecificPart)
    }

    @Test
    fun aDeviceWithoutEitherScreenDoesNotThrow() {
        openAppNotificationSettings("be.scri") { throw ActivityNotFoundException() }
    }
}
