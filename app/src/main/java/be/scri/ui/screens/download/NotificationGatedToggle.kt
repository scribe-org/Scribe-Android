// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

/**
 * Decides when the "Regularly update data" switch may actually turn on.
 * A check whose result can never be shown is pointless, so turning it on needs notifications to be allowed:
 * the notification permission on Android 13 and newer, and notifications not blocked for the app
 * in the system settings on every version. When they are blocked, or the permission is denied,
 * the switch stays off and the app notification settings open instead. The change is applied only
 * once notifications work, so nothing is saved or scheduled for a blocked switch. Turning it off
 * never needs anything.
 */
internal class NotificationGatedToggle(
    private val needsPermission: () -> Boolean,
    private val requestPermission: () -> Unit,
    private val notificationsEnabled: () -> Boolean,
    private val openNotificationSettings: () -> Unit,
    private val apply: (Boolean) -> Unit,
) {
    /** The user flipped the switch to [checked]. */
    fun onUserToggle(checked: Boolean) {
        when {
            !checked -> apply(false)
            needsPermission() -> requestPermission()
            else -> turnOn()
        }
    }

    /** The system permission dialog was answered. A denial opens the notification settings. */
    fun onPermissionResult(granted: Boolean) {
        if (granted) turnOn() else openNotificationSettings()
    }

    private fun turnOn() {
        if (notificationsEnabled()) apply(true) else openNotificationSettings()
    }
}
