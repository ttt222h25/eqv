package com.eqv.visualizer.audio.dsp

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * What the shapes move to when EQV isn't listening: soft tones across the whole range, each
 * swelling and fading at its own slow pace. No hits, so nothing pulses. Allocation-free.
 */
class CalmTones(private val sampleRate: Int) {
    private val hz = DoubleArray(TONES) { 50.0 * (0.36 * sampleRate / 50.0).pow(it / (TONES - 1.0)) }
    private val phase = DoubleArray(TONES) { it * 2.4 }
    private var sample = 0L

    fun fill(buf: FloatArray, offset: Int, len: Int) {
        buf.fill(0f, offset, offset + len)
        val t = sample.toDouble() / sampleRate
        for (k in 0 until TONES) {
            // Periods of 5 to 11 seconds that never line up again.
            val swell = 0.5 + 0.5 * sin(2 * PI * t / (5.0 + (k * 2.618) % 6.0) + k * 1.9)
            val target = swell * swell * 0.09
            val from = level[k]
            val step = 2 * PI * hz[k] / sampleRate
            for (i in 0 until len) {
                val a = from + (target - from) * i / len
                buf[offset + i] += (sin(phase[k] + step * i) * a).toFloat()
            }
            level[k] = target
            phase[k] = (phase[k] + step * len) % (2 * PI)
        }
        sample += len
    }

    private val level = DoubleArray(TONES)

    private companion object {
        const val TONES = 22
    }
}
