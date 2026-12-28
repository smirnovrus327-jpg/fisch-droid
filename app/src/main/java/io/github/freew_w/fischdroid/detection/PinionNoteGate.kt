package io.github.freew_w.fischdroid.detection

import kotlin.math.abs
import kotlin.math.max

/**
 * Keeps the bird's static decorative notes out of the low part of the Resonance band.
 *
 * Above [filter]'s gateY every note is accepted. Below it a note is accepted only as the
 * continuation of one already tracked from higher up, and only while it keeps falling.
 */
internal class PinionNoteGate {
    private class Track(val note: Note, val still: Int, val misses: Int)

    private var tracks = emptyList<Track>()

    fun filter(
        candidates: List<Note>,
        gateY: Int,
        frameWidth: Int,
        frameHeight: Int,
        resonance: Boolean,
    ): List<Note> {
        val maxDx = max(8, frameWidth / 48)
        val maxFall = max(8, frameHeight / 10)
        val jitter = max(2, frameHeight / 270)
        val free = tracks.toMutableList()
        val next = mutableListOf<Track>()
        val accepted = mutableListOf<Note>()

        // Lowest first, and each track is used once.
        for (note in candidates.sortedByDescending { it.y }) {
            val previous = free
                .filter {
                    abs(it.note.x - note.x) <= maxDx &&
                        note.y - it.note.y in -jitter..maxFall
                }
                .minByOrNull { abs(it.note.y - note.y) }
            if (previous != null) free.remove(previous)

            val moved = previous != null && note.y > previous.note.y
            val still = if (previous == null || moved) 0 else previous.still + 1
            val low = resonance && note.y > gateY
            if (low && (previous == null || still > MAX_STILL_FRAMES)) continue

            accepted += note
            next += Track(note, still, 0)
        }

        // Survive a short detection dropout.
        free.filter { it.misses < MAX_MISSED_FRAMES }
            .forEach { next += Track(it.note, it.still, it.misses + 1) }
        tracks = next
        return accepted
    }

    fun reset() {
        tracks = emptyList()
    }

    private companion object {
        const val MAX_STILL_FRAMES = 6
        const val MAX_MISSED_FRAMES = 3
    }
}
