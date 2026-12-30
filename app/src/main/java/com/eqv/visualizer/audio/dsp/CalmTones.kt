package com.eqv.visualizer.audio.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * What the shapes move to when EQV isn't listening: soft tones across the whole range, with two
 * slow waves travelling through their loudness. No hits, so nothing pulses. Allocation-free.
 */
class CalmTones(private val sampleRate: Int) {
    // Close enough together that every bar has one, but never two in the same analysis bin.
    private val hz = generateSequence(47.0) { max(it * 1.06, it + 47.0) }.takeWhile { it < 0.42 * sampleRate }.toList().toDoubleArray()
    private val phase = DoubleArray(hz.size) { it * 2.4 }
    private val level = DoubleArray(hz.size)
    private var sample = 0L

    fun fill(buf: FloatArray, offset: Int, len: Int) {
        buf.fill(0f, offset, offset + len)
        val t = sample.toDouble() / sampleRate
        for (k in hz.indices) {
            val x = k.toDouble() / hz.size
            val swell = 0.5 + 0.3 * sin(2 * PI * (t / 7.3 - x * 1.5)) + 0.2 * sin(2 * PI * (t / 4.7 + x * 2.6))
            val target = swell * swell * 0.05
            val ramp = (target - level[k]) / len
            // A sine without calling sin() for every sample.
            val step = 2 * PI * hz[k] / sampleRate
            val c = 2 * cos(step)
            var before = sin(phase[k] - step)
            var y = sin(phase[k])
            var a = level[k]
            for (i in offset until offset + len) {
                buf[i] += (y * a).toFloat()
                val next = c * y - before
                before = y
                y = next
                a += ramp
            }
            level[k] = target
            phase[k] = (phase[k] + step * len) % (2 * PI)
        }
        sample += len
    }
}
