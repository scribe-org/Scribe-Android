// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NotificationGatedToggleTest {
    private class Harness(
        var permissionMissing: Boolean = false,
        var notificationsOn: Boolean = true,
    ) {
        var permissionRequests = 0
        var settingsOpened = 0
        val applied = mutableListOf<Boolean>()
        val toggle =
            NotificationGatedToggle(
                needsPermission = { permissionMissing },
                requestPermission = { permissionRequests++ },
                notificationsEnabled = { notificationsOn },
                openNotificationSettings = { settingsOpened++ },
                apply = { applied.add(it) },
            )
    }

    @Test
    fun turningOnWithNotificationsAllowedAppliesAtOnce() {
        val h = Harness()

        h.toggle.onUserToggle(true)

        assertEquals(listOf(true), h.applied)
        assertEquals(0, h.permissionRequests)
        assertEquals(0, h.settingsOpened)
    }

    @Test
    fun turningOnWithoutPermissionAsksAndAppliesNothingYet() {
        val h = Harness(permissionMissing = true)

        h.toggle.onUserToggle(true)

        assertEquals(1, h.permissionRequests)
        assertEquals(emptyList<Boolean>(), h.applied)
    }

    @Test
    fun grantedPermissionTurnsTheSwitchOn() {
        val h = Harness(permissionMissing = true)

        h.toggle.onUserToggle(true)
        h.toggle.onPermissionResult(granted = true)

        assertEquals(listOf(true), h.applied)
        assertEquals(0, h.settingsOpened)
    }

    @Test
    fun deniedPermissionLeavesTheSwitchOffAndOpensTheSettings() {
        val h = Harness(permissionMissing = true)

        h.toggle.onUserToggle(true)
        h.toggle.onPermissionResult(granted = false)

        assertEquals(emptyList<Boolean>(), h.applied)
        assertEquals(1, h.settingsOpened)
    }

    @Test
    fun notificationsBlockedInSystemSettingsKeepTheSwitchOffAndOpenThoseSettings() {
        val h = Harness(notificationsOn = false)

        h.toggle.onUserToggle(true)

        assertEquals(emptyList<Boolean>(), h.applied)
        assertEquals(0, h.permissionRequests)
        assertEquals(1, h.settingsOpened)
    }

    @Test
    fun grantedPermissionWithNotificationsStillBlockedOpensTheSettings() {
        val h = Harness(permissionMissing = true, notificationsOn = false)

        h.toggle.onUserToggle(true)
        h.toggle.onPermissionResult(granted = true)

        assertEquals(emptyList<Boolean>(), h.applied)
        assertEquals(1, h.settingsOpened)
    }

    @Test
    fun turningOffNeedsNeitherPermissionNorNotifications() {
        val h = Harness(permissionMissing = true, notificationsOn = false)

        h.toggle.onUserToggle(false)

        assertEquals(listOf(false), h.applied)
        assertEquals(0, h.permissionRequests)
        assertEquals(0, h.settingsOpened)
    }
}
