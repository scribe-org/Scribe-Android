// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.models

import be.scri.R
import be.scri.ui.models.ScribeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScribeLanguageTest {
    @Test
    fun defaultLayout_isCorrect_forAllLanguages() {
        assertEquals("QWERTY", ScribeLanguage.ENGLISH.defaultLayout)
        assertEquals("AZERTY", ScribeLanguage.FRENCH.defaultLayout)
        assertEquals("QWERTZ", ScribeLanguage.GERMAN.defaultLayout)
        assertEquals("QWERTY", ScribeLanguage.ITALIAN.defaultLayout)
        assertEquals("QWERTY", ScribeLanguage.PORTUGUESE.defaultLayout)
        assertEquals("ЙЦУКЕН", ScribeLanguage.RUSSIAN.defaultLayout)
        assertEquals("QWERTY", ScribeLanguage.SPANISH.defaultLayout)
        assertEquals("QWERTY", ScribeLanguage.SWEDISH.defaultLayout)
    }

    @Test
    fun fromDisplayName_resolvesDefaultLayoutCorrectly() {
        assertEquals("QWERTZ", ScribeLanguage.fromDisplayName("German").defaultLayout)
        assertEquals("AZERTY", ScribeLanguage.fromDisplayName("French").defaultLayout)
        assertEquals("ЙЦУКЕН", ScribeLanguage.fromDisplayName("Russian").defaultLayout)
        assertEquals("QWERTY", ScribeLanguage.fromDisplayName("Spanish").defaultLayout)
        assertEquals("QWERTY", ScribeLanguage.fromDisplayName("Unknown").defaultLayout)
    }

    @Test
    fun localizedNameRes_mapsIsoCodesAndIgnoresCase() {
        assertEquals(R.string.i18n_app__global_english, ScribeLanguage.localizedNameRes("en"))
        assertEquals(R.string.i18n_app__global_french, ScribeLanguage.localizedNameRes("FR"))
        assertEquals(R.string.i18n_app__global_swedish, ScribeLanguage.localizedNameRes("sv"))
    }

    @Test
    fun everyLanguageHasItsOwnLocalizedName() {
        ScribeLanguage.entries.forEach { language ->
            assertEquals(language.localizedNameRes, ScribeLanguage.localizedNameRes(language.isoCode))
            assertNotEquals(R.string.i18n_app_settings_menu_app_language, language.localizedNameRes)
        }
    }

    @Test
    fun unknownOrBlankIsoCodeHasNoLocalizedName() {
        assertNull(ScribeLanguage.localizedNameRes("xx"))
        assertNull(ScribeLanguage.localizedNameRes(""))
        assertNull(ScribeLanguage.localizedNameRes(null))
        assertNull(ScribeLanguage.localizedNameRes("  "))
    }

    @Test
    fun unknownIsoCodeFallsBackToTheUppercaseCode() {
        assertEquals("XX", ScribeLanguage.localizedNameOrCode("xx") { error("must not resolve") })
        assertEquals("French", ScribeLanguage.localizedNameOrCode("fr") { "French" })
    }

    @Test
    fun clickableItem_holdsValue() {
        val item =
            ScribeItem.ClickableItem(
                title = 0,
                value = "QWERTY",
                action = {},
            )
        assertEquals("QWERTY", item.value)
    }
}
