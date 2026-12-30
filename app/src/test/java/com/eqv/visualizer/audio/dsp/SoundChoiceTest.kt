package com.eqv.visualizer.audio.dsp

import com.eqv.visualizer.settings.AppSettings
import com.eqv.visualizer.settings.AudioSourceMode
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.Look
import com.eqv.visualizer.settings.SettingsJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundChoiceTest {
    /** None: every band of every preset moves over time, and no beat is ever found. */
    @Test
    fun calmTonesMoveWithoutBeats() {
        val looks = BuiltInPresets.all.map { it.name to it.look } + ("Most bands" to BuiltInPresets.defaultLook.let {
            it.copy(motion = it.motion.copy(bandCount = BandMapper.MAX_BANDS))
        })
        val stuck = looks.distinctBy { it.second.motion }.mapNotNull { (name, look) -> stuckBands(look)?.let { "$name: $it" } }
        assertEquals("", stuck.joinToString("\n"))
    }

    private fun stuckBands(look: Look): String? {
        val rate = 48000
        val size = look.motion.fftSize
        val tones = CalmTones(rate)
        val win = StreamWindower(4096)
        val p = SpectrumPipeline().apply { findBeats = false }
        val out = AnalysisFrame()
        var now = 1_000_000_000L
        val low = FloatArray(BandMapper.MAX_BANDS) { 1f }
        val high = FloatArray(BandMapper.MAX_BANDS)
        win.resize(size)
        while (now < 24_000_000_000L) {
            win.advance { b, o, n -> tones.fill(b, o, n); now += n * 1_000_000_000L / rate; n }
            p.process(win.window, size, rate, now, look.motion, look.beat, out)
            assertFalse(out.silent)
            if (now < 6_000_000_000L) continue
            for (b in 0 until out.bandCount) {
                low[b] = minOf(low[b], out.bands[b])
                high[b] = maxOf(high[b], out.bands[b])
            }
        }
        assertEquals("no beats", 0, out.beatSeq)
        val dead = (0 until out.bandCount).filter { high[it] - low[it] < 0.12f }
        return if (dead.isEmpty()) null else "${dead.size} of ${out.bandCount} bands, " + dead.take(4).joinToString { "$it ${low[it]}..${high[it]}" }
    }

    private fun frame(level: Float, beats: Int, quiet: Boolean = false) = AnalysisFrame().apply {
        bandCount = 2
        bands[0] = level
        bands[1] = 1f - level
        beatSeq = beats
        silent = quiet
    }

    /** Both: each band shows the stronger one, and a hit heard by both counts once. */
    @Test
    fun bothShowsTheStrongerAndCountsABeatOnce() {
        val mixer = FrameMixer()
        val out = AnalysisFrame()
        mixer.mix(frame(0.2f, 0), frame(0.7f, 0), out)
        assertEquals(0.7f, out.bands[0], 0f)
        assertEquals(0.8f, out.bands[1], 0f)
        mixer.mix(frame(0.2f, 0), frame(0.7f, 1), out)
        assertEquals(1, out.beatSeq)
        // The room hears the same hit a moment later.
        mixer.mix(frame(0.2f, 1), frame(0.7f, 1), out)
        assertEquals(1, out.beatSeq)
        // The phone stops: now the room's beats count, but not the ones already heard.
        mixer.mix(frame(0.2f, 1), frame(0f, 1, quiet = true), out)
        assertEquals(1, out.beatSeq)
        mixer.mix(frame(0.2f, 2), frame(0f, 1, quiet = true), out)
        assertEquals(2, out.beatSeq)
        assertFalse(out.silent)
    }

    @Test
    fun choicesSaveAndLoad() {
        for (m in AudioSourceMode.entries) {
            val s = AppSettings().let { it.copy(behavior = it.behavior.copy(audioSource = m)) }
            val text = SettingsJson.encodeToString(AppSettings.serializer(), s)
            assertEquals(m, SettingsJson.decodeFromString(AppSettings.serializer(), text).behavior.audioSource)
        }
        assertEquals(AudioSourceMode.AUTO, AppSettings().behavior.audioSource)
        assertFalse(AudioSourceMode.AUTO.withoutMusicApp)
    }
}
