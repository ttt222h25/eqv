package com.eqv.visualizer.audio.dsp

import kotlin.math.max

/**
 * Joins what the microphone and the phone hear. Each was analyzed on its own, with its own
 * automatic gain, so a loud song doesn't drown out the room: every band shows the stronger one.
 * Beats come from the phone while it plays, else from the room, so the same hit coming back
 * from the speaker never counts twice.
 */
class FrameMixer {
    private var micBeats = 0
    private var phoneBeats = 0

    fun mix(mic: AnalysisFrame, phone: AnalysisFrame, out: AnalysisFrame) {
        val lead = if (phone.silent) mic else phone
        val beat = if (phone.silent) mic.beatSeq != micBeats else phone.beatSeq != phoneBeats
        micBeats = mic.beatSeq
        phoneBeats = phone.beatSeq

        val seq = out.beatSeq
        out.copyFrom(lead)
        out.beatSeq = if (beat) seq + 1 else seq
        out.silent = mic.silent && phone.silent
        out.processNanos = mic.processNanos + phone.processNanos
        for (i in 0 until out.bandCount) {
            out.bands[i] = max(mic.bands[i], phone.bands[i])
            out.peaks[i] = max(mic.peaks[i], phone.peaks[i])
        }
        out.level = max(mic.level, phone.level)
        out.bass = max(mic.bass, phone.bass)
        out.mid = max(mic.mid, phone.mid)
        out.treble = max(mic.treble, phone.treble)
    }
}
