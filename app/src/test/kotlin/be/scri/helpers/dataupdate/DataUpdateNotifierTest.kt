// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import be.scri.R
import be.scri.models.ScribeLanguage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DataUpdateNotifierTest {
    @Test
    fun isoCodesMapToTheLocalizedLanguageNames() {
        assertEquals(R.string.i18n_app__global_english, DataUpdateNotifier.languageNameRes("en"))
        assertEquals(R.string.i18n_app__global_swedish, DataUpdateNotifier.languageNameRes("sv"))
    }

    @Test
    fun theLookupIgnoresCase() {
        assertEquals(R.string.i18n_app__global_french, DataUpdateNotifier.languageNameRes("FR"))
    }

    @Test
    fun everyScribeLanguageHasAName() {
        ScribeLanguage.entries.forEach { language ->
            assertNotNull(DataUpdateNotifier.languageNameRes(language.isoCode), language.name)
        }
    }

    @Test
    fun anUnknownCodeHasNoName() {
        assertNull(DataUpdateNotifier.languageNameRes("xx"))
        assertNull(DataUpdateNotifier.languageNameRes(""))
    }
}
