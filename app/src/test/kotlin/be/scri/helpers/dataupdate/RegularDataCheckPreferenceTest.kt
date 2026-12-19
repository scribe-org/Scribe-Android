// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.content.Context
import android.content.SharedPreferences
import be.scri.helpers.PreferencesHelper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RegularDataCheckPreferenceTest {
    @Test
    fun regularlyCheckForDataUpdatesDefaultsToFalse() {
        val prefs = mockk<SharedPreferences>()
        val context = mockk<Context>()
        every { context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE) } returns prefs
        every { prefs.getBoolean("regularly_check_for_data_updates", false) } returns false

        assertFalse(PreferencesHelper.getRegularlyCheckForDataUpdates(context))

        verify { prefs.getBoolean("regularly_check_for_data_updates", false) }
    }

    @Test
    fun lastNotifiedDataUpdateIsReadPerLanguage() {
        val prefs = mockk<SharedPreferences>()
        val context = mockk<Context>()
        every { context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE) } returns prefs
        every { prefs.getString("last_notified_data_update_fr", null) } returns "2025-01-10"
        every { prefs.getString("last_notified_data_update_de", null) } returns null

        assertEquals("2025-01-10", PreferencesHelper.getLastNotifiedDataUpdate(context, "fr"))
        assertNull(PreferencesHelper.getLastNotifiedDataUpdate(context, "de"))
    }

    @Test
    fun lastNotifiedDataUpdateIsSavedUnderTheLanguageKey() {
        val prefs = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        val context = mockk<Context>()
        every { context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE) } returns prefs
        every { prefs.edit() } returns editor

        PreferencesHelper.setLastNotifiedDataUpdate(context, "fr", "2025-01-10")

        verify { editor.putString("last_notified_data_update_fr", "2025-01-10") }
        verify { editor.apply() }
    }
}
