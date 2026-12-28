package io.github.freew_w.fischdroid.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Synthetic frames: they pin the rules, not the game's real colours. */
class PinionAriaDetectorTest {
    private val width = 1000
    private val height = 600
    private val spec = DetectionSpec(TrackGeometry(0, 400, width, 40, 0f), 0)

    private val track = rgb(168, 183, 207)
    private val border = rgb(200, 230, 255)
    private val dimBorder = rgb(166, 196, 228)
    private val note = rgb(190, 207, 255)

    @Test
    fun findsABarCompressedToEightPercent() {
        val frame = frame().apply { bar(300, 379, border) }
        assertEquals(Bar(300, 379), PinionAriaDetector().detect(frame, spec).bar)
    }

    @Test
    fun aNoteOnTheTrackIsNotANarrowBar() {
        val frame = frame().apply { fill(600, 649, 400, 439, note) }
        assertNull(PinionAriaDetector().detect(frame, spec).bar)
    }

    @Test
    fun dimBarIsFoundInAndAfterResonanceOnly() {
        val dim = { frame(resonance = false).apply { bar(300, 379, dimBorder) } }
        assertNull(PinionAriaDetector().detect(dim(), spec).bar)

        val detector = PinionAriaDetector()
        detector.detect(frame(resonance = true).apply { bar(300, 379, border) }, spec)
        assertEquals(Bar(300, 379), detector.detect(dim(), spec).bar)
    }

    @Test
    fun followsAResonanceNoteDownToTheNewBandEdge() {
        val detector = PinionAriaDetector()
        // Gate y = 304, band bottom y = 364.
        for (top in 200..330 step 20) {
            val frame = frame(resonance = true).apply { fill(500, 529, top, top + 29, note) }
            val notes = detector.detect(frame, spec).notes
            assertEquals("note lost at top=$top", 1, notes.size)
        }
    }

    @Test
    fun ignoresAStaticNoteBelowTheGate() {
        val detector = PinionAriaDetector()
        repeat(20) {
            val frame = frame(resonance = true).apply { fill(500, 529, 320, 349, note) }
            assertEquals(0, detector.detect(frame, spec).notes.size)
        }
    }

    private fun rgb(r: Int, g: Int, b: Int) = (255 shl 24) or (b shl 16) or (g shl 8) or r

    private fun frame(resonance: Boolean = false) =
        FramePixels.allocate(width, height).apply {
            pixels.fill(rgb(40, 40, 44))
            fill(0, width - 1, 400, 439, track)
            if (resonance) fill(0, width - 1, 500, height - 1, rgb(107, 117, 178))
        }

    private fun FramePixels.fill(x1: Int, x2: Int, y1: Int, y2: Int, color: Int) {
        for (y in y1..y2) pixels.fill(color, y * stride + x1, y * stride + x2 + 1)
    }

    /** Two 3 px vertical borders. */
    private fun FramePixels.bar(x1: Int, x2: Int, color: Int) {
        fill(x1, x1 + 2, 400, 439, color)
        fill(x2 - 2, x2, 400, 439, color)
    }
}
