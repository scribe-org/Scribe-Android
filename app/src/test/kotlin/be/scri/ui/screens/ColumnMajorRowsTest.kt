// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ColumnMajorRowsTest {
    @Test
    fun evenFormsAreOrderedByColumn() {
        val forms = listOf("soy", "eres", "es", "somos", "sois", "son")

        assertEquals(
            listOf(
                listOf("soy", "somos"),
                listOf("eres", "sois"),
                listOf("es", "son"),
            ),
            columnMajorRows(forms),
        )
    }

    @Test
    fun missingFormKeepsPluralFormsInRightColumn() {
        val forms =
            listOf(
                "yo" to "soy",
                "tu" to "",
                "el" to "es",
                "nosotros" to "somos",
                "vosotros" to "sois",
                "ellos" to "son",
            )

        assertEquals(
            listOf(
                listOf("yo" to "soy", "nosotros" to "somos"),
                listOf("tu" to "", "vosotros" to "sois"),
                listOf("el" to "es", "ellos" to "son"),
            ),
            columnMajorRows(forms),
        )
    }

    @Test
    fun oddFormsLeaveLastRowWithSingleForm() {
        val forms = listOf("a", "b", "c", "d", "e")

        assertEquals(
            listOf(
                listOf("a", "d"),
                listOf("b", "e"),
                listOf("c"),
            ),
            columnMajorRows(forms),
        )
    }

    @Test
    fun singleFormStaysInOneRow() {
        assertEquals(
            listOf(listOf("a")),
            columnMajorRows(listOf("a")),
        )
    }

    @Test
    fun emptyFormsProduceNoRows() {
        assertEquals(
            emptyList<List<String>>(),
            columnMajorRows(emptyList<String>()),
        )
    }
}
