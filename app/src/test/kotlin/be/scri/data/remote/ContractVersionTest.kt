// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractVersionTest {
    @Test
    fun supportedMajorVersionDoesNotNeedAnAppUpdate() {
        assertFalse(ContractVersion.requiresAppUpdate("1.0.0"))
        assertFalse(ContractVersion.requiresAppUpdate("1.9.3"))
    }

    @Test
    fun newerMajorVersionNeedsAnAppUpdate() {
        assertTrue(ContractVersion.requiresAppUpdate("2.0.0"))
    }

    @Test
    fun unreadableVersionDoesNotBlockDownloads() {
        assertFalse(ContractVersion.requiresAppUpdate(null))
        assertFalse(ContractVersion.requiresAppUpdate("latest"))
    }
}
