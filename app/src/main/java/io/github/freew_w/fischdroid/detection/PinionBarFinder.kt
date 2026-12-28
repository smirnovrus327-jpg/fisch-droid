package io.github.freew_w.fischdroid.detection

import kotlin.math.abs
import kotlin.math.max

/**
 * Bar extent for [PinionAriaDetector], from per-column counts over the track rows.
 *
 * 1. The strict mask at two thirds of the rows accepts a normal bar (at least 1/8 of the track).
 * 2. Otherwise a narrow bar (at least 1/22) is searched with note pixels removed, because a single
 *    landing note is now wide enough to pass as a bar. In and just after Resonance this pass also
 *    takes dimmer colours and half of the rows. It must stay close to the previous bar.
 */
internal object PinionBarFinder {
    private const val WIDE_DIVISOR = 8
    private const val NARROW_DIVISOR = 22
    private const val MIN_NARROW_WIDTH = 8
    private const val MAX_JUMP_DIVISOR = 6

    /**
     * Returns the bar in frame pixels, or null. [rows] and [columns] are frame coordinates inside
     * the ROI that starts at ([roiX0], [roiY0]). [previous] is null when there is no recent bar.
     */
    fun find(
        pixels: IntArray,
        roiX0: Int,
        roiY0: Int,
        roiW: Int,
        columns: IntRange,
        rows: IntRange,
        trackWidth: Int,
        previous: Bar?,
        relaxed: Boolean,
    ): Bar? {
        val rowCount = rows.last - rows.first + 1
        val counts = IntArray(columns.last - columns.first + 1)

        fun scan(threshold: Int, matches: (Int) -> Boolean): Bar? {
            counts.fill(0)
            for (y in rows) {
                val rowBase = (y - roiY0) * roiW - roiX0
                for (x in columns) {
                    if (matches(pixels[rowBase + x])) counts[x - columns.first]++
                }
            }
            val first = counts.indexOfFirst { it >= threshold }
            if (first < 0) return null
            val last = counts.indexOfLast { it >= threshold }
            return Bar(columns.first + first, columns.first + last)
        }

        val strictThreshold = max(4, rowCount * 2 / 3)
        val wide = scan(strictThreshold) { isBorder(it) || isRed(it) }
        if (wide != null && widthOf(wide) >= max(16, trackWidth / WIDE_DIVISOR)) return wide

        val narrow = if (relaxed) {
            scan(max(4, (rowCount + 1) / 2)) {
                !isNoteBody(it) && (isBorder(it) || isRed(it) || isDimBorder(it) || isDimRed(it))
            }
        } else {
            scan(strictThreshold) { !isNoteBody(it) && (isBorder(it) || isRed(it)) }
        } ?: return null

        if (widthOf(narrow) < max(MIN_NARROW_WIDTH, trackWidth / NARROW_DIVISOR)) return null
        val maxJump = trackWidth / MAX_JUMP_DIVISOR
        if (previous != null && abs(narrow.center - previous.center) > maxJump) return null
        return narrow
    }

    private fun widthOf(bar: Bar) = bar.x2 - bar.x1 + 1

    private fun isBorder(color: Int): Boolean =
        redOf(color) >= 175 && greenOf(color) >= 205 && blueOf(color) >= 235

    private fun isRed(color: Int): Boolean {
        val r = redOf(color)
        return r > 180 && r - greenOf(color) > 55 && r - blueOf(color) > 50
    }

    /** A thinner, dimmer cyan border. The plain track (blue about 207) stays below the floor. */
    private fun isDimBorder(color: Int): Boolean {
        val r = redOf(color)
        val g = greenOf(color)
        val b = blueOf(color)
        return r >= 160 && g >= 190 && b >= 222 && g - r >= 5 && b - r >= 25
    }

    private fun isDimRed(color: Int): Boolean {
        val r = redOf(color)
        return r > 160 && r - greenOf(color) > 40 && r - blueOf(color) > 35
    }

    /** Periwinkle: a note pixel whose green sits near red. Pale cyan has green near blue. */
    private fun isNoteBody(color: Int): Boolean {
        val r = redOf(color)
        val g = greenOf(color)
        val b = blueOf(color)
        return b > 235 && g > 185 && r > 155 && b - r > 35 && b - g > 20 && g - r < 30
    }
}
