// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import be.scri.inputmethod.keyboard.ProximityInfo
import kotlin.math.sqrt

/**
 * Pure key geometry record extracted from [KeyboardBase.Key].
 */
data class KeyGeometry(
    val code: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
) {
    val centerX: Int get() = x + width / 2
    val centerY: Int get() = y + height / 2
}

/**
 * Precomputed arrays needed to construct a native [ProximityInfo] instance.
 */
@Suppress("LongParameterList")
class ProximityGeometryData(
    val displayWidth: Int,
    val displayHeight: Int,
    val gridWidth: Int,
    val gridHeight: Int,
    val mostCommonKeyWidth: Int,
    val mostCommonKeyHeight: Int,
    val proximityCharsArray: IntArray,
    val keyCount: Int,
    val keyXCoordinates: IntArray,
    val keyYCoordinates: IntArray,
    val keyWidths: IntArray,
    val keyHeights: IntArray,
    val keyCharCodes: IntArray,
    val sweetSpotCenterXs: FloatArray,
    val sweetSpotCenterYs: FloatArray,
    val sweetSpotRadii: FloatArray,
    val keyCenters: Map<Int, Pair<Int, Int>>,
) {
    fun toNativeProximityInfo(): ProximityInfo =
        ProximityInfo(
            displayWidth,
            displayHeight,
            gridWidth,
            gridHeight,
            mostCommonKeyWidth,
            mostCommonKeyHeight,
            proximityCharsArray,
            keyCount,
            keyXCoordinates,
            keyYCoordinates,
            keyWidths,
            keyHeights,
            keyCharCodes,
            sweetSpotCenterXs,
            sweetSpotCenterYs,
            sweetSpotRadii,
        )
}

/**
 * Builds native [ProximityInfo] spatial grids from the active [KeyboardBase] layout.
 */
object ProximityInfoBuilder {
    private const val GRID_WIDTH = 32
    private const val GRID_HEIGHT = 16
    private const val MAX_KEYS = 100
    internal const val MAX_PROXIMITY_CHARS_SIZE = 16
    private const val PROXIMITY_RADIUS_FACTOR = 1.5f
    private const val MIN_DIMENSION = 1

    /**
     * Pure builder that converts printable [keys] and keyboard dimensions into
     * [ProximityGeometryData] without touching Android or JNI.
     */
    fun buildGeometryData(
        keys: List<KeyGeometry>,
        keyboardWidth: Int,
        keyboardHeight: Int,
    ): ProximityGeometryData? {
        val printableKeys =
            keys
                .filter { it.code > 0 && it.width > 0 && it.height > 0 && !it.code.toChar().isWhitespace() }
                .take(MAX_KEYS)
        if (printableKeys.isEmpty() || keyboardWidth <= 0 || keyboardHeight <= 0) return null

        val mostCommonKeyWidth =
            printableKeys
                .groupingBy { it.width }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?.coerceAtLeast(MIN_DIMENSION)
                ?: MIN_DIMENSION
        val mostCommonKeyHeight =
            printableKeys
                .groupingBy { it.height }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?.coerceAtLeast(MIN_DIMENSION)
                ?: MIN_DIMENSION

        val keyCount = printableKeys.size
        val keyX = IntArray(keyCount)
        val keyY = IntArray(keyCount)
        val keyW = IntArray(keyCount)
        val keyH = IntArray(keyCount)
        val keyCodes = IntArray(keyCount)
        val sweetX = FloatArray(keyCount)
        val sweetY = FloatArray(keyCount)
        val sweetR = FloatArray(keyCount)
        val keyCenters = HashMap<Int, Pair<Int, Int>>(keyCount * 2)

        for (i in printableKeys.indices) {
            val k = printableKeys[i]
            keyX[i] = k.x
            keyY[i] = k.y
            keyW[i] = k.width
            keyH[i] = k.height
            keyCodes[i] = k.code
            sweetX[i] = k.x + k.width * 0.5f
            sweetY[i] = k.y + k.height * 0.5f
            sweetR[i] = 0.0f
            val center = k.centerX to k.centerY
            keyCenters[k.code] = center
            keyCenters[
                k.code
                    .toChar()
                    .lowercaseChar()
                    .code,
            ] = center
        }

        val cellW = (keyboardWidth + GRID_WIDTH - 1) / GRID_WIDTH
        val cellH = (keyboardHeight + GRID_HEIGHT - 1) / GRID_HEIGHT
        val maxDist = mostCommonKeyWidth * PROXIMITY_RADIUS_FACTOR
        val maxChars = MAX_PROXIMITY_CHARS_SIZE
        val proxArray = IntArray(GRID_WIDTH * GRID_HEIGHT * maxChars)

        for (gy in 0 until GRID_HEIGHT) {
            val cy = gy * cellH + cellH * 0.5f
            for (gx in 0 until GRID_WIDTH) {
                val cx = gx * cellW + cellW * 0.5f
                val nearby =
                    printableKeys
                        .mapNotNull { k ->
                            val dx = cx - (k.x + k.width * 0.5f)
                            val dy = cy - (k.y + k.height * 0.5f)
                            val dist = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                            if (dist <= maxDist) dist to k.code else null
                        }.sortedBy { it.first }
                val base = (gy * GRID_WIDTH + gx) * maxChars
                val count = minOf(nearby.size, maxChars)
                for (i in 0 until count) {
                    proxArray[base + i] = nearby[i].second
                }
            }
        }

        return ProximityGeometryData(
            displayWidth = keyboardWidth,
            displayHeight = keyboardHeight,
            gridWidth = GRID_WIDTH,
            gridHeight = GRID_HEIGHT,
            mostCommonKeyWidth = mostCommonKeyWidth,
            mostCommonKeyHeight = mostCommonKeyHeight,
            proximityCharsArray = proxArray,
            keyCount = keyCount,
            keyXCoordinates = keyX,
            keyYCoordinates = keyY,
            keyWidths = keyW,
            keyHeights = keyH,
            keyCharCodes = keyCodes,
            sweetSpotCenterXs = sweetX,
            sweetSpotCenterYs = sweetY,
            sweetSpotRadii = sweetR,
            keyCenters = keyCenters,
        )
    }

    /**
     * Extracts [ProximityGeometryData] from a [KeyboardBase] instance.
     */
    fun fromKeyboard(keyboard: KeyboardBase?): ProximityGeometryData? {
        if (keyboard == null) return null
        val keys =
            keyboard.mKeys
                ?.filterNotNull()
                ?.map { KeyGeometry(it.code, it.x, it.y, it.width, it.height) }
                ?: return null
        val width = keyboard.mMinWidth.takeIf { it > 0 } ?: keys.maxOfOrNull { it.x + it.width } ?: return null
        val height = keyboard.mHeight.takeIf { it > 0 } ?: keys.maxOfOrNull { it.y + it.height } ?: return null
        return buildGeometryData(keys, width, height)
    }
}
