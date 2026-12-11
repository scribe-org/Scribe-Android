// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RegularDataCheckSwitchTest {
    @Test
    fun theSwitchLooksOnOnlyWhenItIsEnabledAndNotificationsAreAllowed() {
        assertTrue(isRegularDataCheckSwitchOn(enabled = true, notificationsEnabled = true))
        assertFalse(isRegularDataCheckSwitchOn(enabled = true, notificationsEnabled = false))
        assertFalse(isRegularDataCheckSwitchOn(enabled = false, notificationsEnabled = true))
        assertFalse(isRegularDataCheckSwitchOn(enabled = false, notificationsEnabled = false))
    }
}
