// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import be.scri.latin.common.Constants

/**
 * Tracks touch `(x, y)` coordinates for each character of the word currently
 * being typed, keeping them aligned with backspace and cursor movement.
 */
class TouchPointTracker {
    private val points = ArrayList<Pair<Int, Int>>()

    @Synchronized
    fun record(
        x: Int,
        y: Int,
    ) {
        points.add(x to y)
    }

    @Synchronized
    fun backspace() {
        if (points.isNotEmpty()) {
            points.removeAt(points.lastIndex)
        }
    }

    @Synchronized
    fun clear() {
        points.clear()
    }

    /**
     * Returns touch coordinates aligned 1:1 with the code points of [word].
     * Uses recorded points when sizes match, otherwise falls back to [keyCenterFallback]
     * and finally [Constants.NOT_A_COORDINATE].
     */
    @Synchronized
    fun snapshotForWord(
        word: String,
        keyCenterFallback: (Int) -> Pair<Int, Int>?,
    ): List<Pair<Int, Int>> {
        val codePoints = word.codePoints().toArray()
        val hasAlignedPoints = points.size == codePoints.size
        return codePoints.mapIndexed { index, cp ->
            val recorded = if (hasAlignedPoints) points[index] else null
            if (recorded != null && recorded.first >= 0 && recorded.second >= 0) {
                recorded
            } else {
                keyCenterFallback(cp)
                    ?: keyCenterFallback(Character.toLowerCase(cp))
                    ?: (Constants.NOT_A_COORDINATE to Constants.NOT_A_COORDINATE)
            }
        }
    }
}
