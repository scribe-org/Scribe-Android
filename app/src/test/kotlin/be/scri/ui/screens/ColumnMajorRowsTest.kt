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
