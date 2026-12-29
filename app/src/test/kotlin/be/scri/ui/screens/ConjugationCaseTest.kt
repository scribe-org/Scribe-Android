// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ConjugationCaseTest {
    @Test
    fun apply_lowerCase_keepsStoredText() {
        assertEquals("habe gesprochen", ConjugationCase.LOWER.apply("habe gesprochen"))
    }

    @Test
    fun apply_capitalized_upperCasesOnlyTheFirstLetter() {
        assertEquals("Habe gesprochen", ConjugationCase.CAPITALIZED.apply("habe gesprochen"))
        assertEquals("Été", ConjugationCase.CAPITALIZED.apply("été"))
    }

    @Test
    fun apply_upperCase_upperCasesEveryLetter() {
        assertEquals("HABE GESPROCHEN", ConjugationCase.UPPER.apply("habe gesprochen"))
        assertEquals("STRASSE", ConjugationCase.UPPER.apply("straße"))
    }

    @Test
    fun apply_usesTheLanguageLocale() {
        val turkish = Locale.forLanguageTag("tr")
        assertEquals("İstemek", ConjugationCase.CAPITALIZED.apply("istemek", turkish))
        assertEquals("ISTEMEK", ConjugationCase.UPPER.apply("istemek", Locale.ROOT))
    }

    @Test
    fun apply_emptyText_staysEmpty() {
        ConjugationCase.entries.forEach { assertEquals("", it.apply("")) }
    }

    @Test
    fun next_singlePress_switchesBetweenLowerCaseAndCapitalized() {
        assertEquals(ConjugationCase.CAPITALIZED, ConjugationCase.LOWER.next())
        assertEquals(ConjugationCase.LOWER, ConjugationCase.CAPITALIZED.next())
        assertEquals(ConjugationCase.LOWER, ConjugationCase.UPPER.next())
    }

    @Test
    fun fromQuery_followsTheCaseOfTheQuery() {
        assertEquals(ConjugationCase.LOWER, ConjugationCase.fromQuery("sein"))
        assertEquals(ConjugationCase.CAPITALIZED, ConjugationCase.fromQuery("Sein"))
        assertEquals(ConjugationCase.CAPITALIZED, ConjugationCase.fromQuery("S"))
        assertEquals(ConjugationCase.UPPER, ConjugationCase.fromQuery("SEIN"))
        assertEquals(ConjugationCase.UPPER, ConjugationCase.fromQuery("SE"))
        assertEquals(ConjugationCase.CAPITALIZED, ConjugationCase.fromQuery("SeIN"))
        assertEquals(ConjugationCase.LOWER, ConjugationCase.fromQuery(""))
        assertEquals(ConjugationCase.LOWER, ConjugationCase.fromQuery("  "))
    }

    @Test
    fun fromName_returnsTheMatchingCaseOrLowerCase() {
        assertEquals(ConjugationCase.UPPER, ConjugationCase.fromName("UPPER"))
        assertEquals(ConjugationCase.CAPITALIZED, ConjugationCase.fromName("CAPITALIZED"))
        assertEquals(ConjugationCase.LOWER, ConjugationCase.fromName("unknown"))
        assertEquals(ConjugationCase.LOWER, ConjugationCase.fromName(null))
    }

    @Test
    fun localeFor_usesTheLanguageAlias() {
        assertEquals("de", ConjugationCase.localeFor("DE").language)
    }
}
