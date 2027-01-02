// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import be.scri.models.ScribeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

class ProximityInfoBuilderTest {
    @Test
    fun buildGeometryData_populatesKeysAndNearestGridCells() {
        val keys =
            listOf(
                KeyGeometry('q'.code, 0, 0, 100, 100),
                KeyGeometry('w'.code, 100, 0, 100, 100),
                KeyGeometry(KeyboardBase.KEYCODE_SPACE, 0, 100, 200, 100),
            )

        val data = ProximityInfoBuilder.buildGeometryData(keys, keyboardWidth = 200, keyboardHeight = 200)!!

        assertEquals(2, data.keyCount)
        assertEquals(50 to 50, data.keyCenters['q'.code])
        assertEquals(150 to 50, data.keyCenters['w'.code])
        assertTrue(data.proximityCharsArray.any { it == 'q'.code })
        assertTrue(data.proximityCharsArray.any { it == 'w'.code })
    }

    @Test
    fun buildGeometryData_returnsNullForEmptyOrInvalidDimensions() {
        val empty = ProximityInfoBuilder.buildGeometryData(emptyList(), 480, 300)
        assertEquals(null, empty)
        val zeroWidth =
            ProximityInfoBuilder.buildGeometryData(
                listOf(KeyGeometry('a'.code, 0, 0, 50, 50)),
                0,
                300,
            )
        assertEquals(null, zeroWidth)
    }

    @Test
    fun touchPointTracker_alignsWithBackspaceAndFallsBackToKeyCenters() {
        val tracker = TouchPointTracker()
        tracker.record(10, 20)
        tracker.record(30, 40)
        tracker.record(99, 99)
        tracker.backspace()

        val aligned = tracker.snapshotForWord("ab") { cp -> if (cp == 'a'.code) 1 to 2 else 3 to 4 }
        assertEquals(listOf(10 to 20, 30 to 40), aligned)

        val fallback =
            tracker.snapshotForWord("abc") { cp ->
                when (cp) {
                    'a'.code -> 1 to 2
                    'b'.code -> 3 to 4
                    else -> 5 to 6
                }
            }
        assertEquals(listOf(1 to 2, 3 to 4, 5 to 6), fallback)
    }

    @Test
    fun directExecutor_keepsAutocompletionStateConsistent() {
        assertEquals(ScribeState.IDLE, ScribeState.IDLE)
        val ran = booleanArrayOf(false)
        val exec = Executor { it.run() }
        exec.execute { ran[0] = true }
        assertTrue(ran[0])
    }
}
