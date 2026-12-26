package com.eqv.visualizer.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.eqv.visualizer.R
import com.eqv.visualizer.settings.ColorMode
import com.eqv.visualizer.settings.ColorSpec
import com.eqv.visualizer.settings.Look
import com.eqv.visualizer.settings.Preset

/** The shape inside a preset's glass sleeve: its main layer. Order matches the picture tables. */
enum class SleeveKind { BARS, RING, WAVE, EDGE, PULSE, SCAN }

/** Glass colors there are pictures for. Order matches the picture tables. */
enum class SleeveHue(val argb: Int) {
    PINK(0xFFFF1A9C.toInt()), RED(0xFFFF1F1F.toInt()), ORANGE(0xFFFF6A00.toInt()), YELLOW(0xFFFFD200.toInt()),
    GREEN(0xFF2FD13A.toInt()), TEAL(0xFF00B39A.toInt()), BLUE(0xFF1F8DFF.toInt()), CLEAR(0xFFE4EEF6.toInt()),
}

data class Sleeve(val kind: SleeveKind, val hue: SleeveHue)

/**
 * Picks the glass sleeve that stands for a preset: the shape of its main layer in the color
 * closest to that layer's. Works for any look, so your own presets get a fitting one too.
 */
object SleeveArt {
    /** The sleeve for a look on its own (a draft in Create). */
    fun of(look: Look): Sleeve = forLooks(listOf(look)).single()

    /**
     * Sleeves for a whole row. Each takes its own main color where it can; next to a sleeve of
     * (nearly) the same color it takes its second color instead, so the row stays colorful.
     */
    fun forPresets(presets: List<Preset>): List<Sleeve> = forLooks(presets.map { it.look })

    private fun forLooks(looks: List<Look>): List<Sleeve> {
        val out = ArrayList<Sleeve>(looks.size)
        for (look in looks) {
            val (kind, color) = mainLayer(look)
            val before = out.lastOrNull()?.hue
            val twoBefore = out.getOrNull(out.size - 2)?.hue
            val own = (hues(color) + hues(look.edge.color).takeIf { look.edge.enabled }.orEmpty()).distinct()
            val spare = SleeveHue.entries.filter { it != SleeveHue.CLEAR }.let { l -> List(l.size) { k -> l[(out.size * 3 + k) % l.size] } }
            fun clashes(h: SleeveHue) = before != null && similar(h, before)
            val hue = own.firstOrNull { !clashes(it) } ?: spare.first { !clashes(it) && it != twoBefore }
            out += Sleeve(kind, hue)
        }
        return out
    }

    private fun mainLayer(look: Look): Pair<SleeveKind, ColorSpec> = when {
        look.radial.enabled -> SleeveKind.RING to look.radial.color
        look.wave.enabled -> SleeveKind.WAVE to look.wave.color
        look.filter.enabled -> SleeveKind.SCAN to if (look.bars.enabled) look.bars.color else look.edge.color
        look.bars.enabled -> SleeveKind.BARS to look.bars.color
        look.pulse.enabled && !look.edge.enabled -> SleeveKind.PULSE to look.pulse.color
        else -> SleeveKind.EDGE to look.edge.color
    }

    /** The glass colors a layer uses, main one first. Rainbow and album have none of their own. */
    private fun hues(c: ColorSpec): List<SleeveHue> = when (c.mode) {
        ColorMode.RAINBOW, ColorMode.ALBUM -> emptyList()
        ColorMode.SOLID -> listOf(hueOf(c.primary))
        ColorMode.GRADIENT -> listOf(hueOf(c.primary), hueOf(c.secondary))
        ColorMode.BANDS -> listOf(hueOf(c.primary), hueOf(c.secondary), hueOf(c.tertiary))
    }

    private fun similar(a: SleeveHue, b: SleeveHue): Boolean = a == b || setOf(a, b) in LOOKALIKES
    private val LOOKALIKES = setOf(
        setOf(SleeveHue.RED, SleeveHue.PINK), setOf(SleeveHue.RED, SleeveHue.ORANGE), setOf(SleeveHue.GREEN, SleeveHue.TEAL),
    )

    fun hueOf(argb: Int): SleeveHue {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val max = maxOf(r, g, b)
        val d = max - minOf(r, g, b)
        if (max == 0 || d < max * 0.22f) return SleeveHue.CLEAR
        val h = 60f * when (max) {
            r -> ((g - b).toFloat() / d + 6f) % 6f
            g -> (b - r).toFloat() / d + 2f
            else -> (r - g).toFloat() / d + 4f
        }
        return when {
            h < 12f -> SleeveHue.RED
            h < 38f -> SleeveHue.ORANGE
            h < 72f -> SleeveHue.YELLOW
            h < 150f -> SleeveHue.GREEN
            h < 186f -> SleeveHue.TEAL
            h < 262f -> SleeveHue.BLUE
            h < 350f -> SleeveHue.PINK
            else -> SleeveHue.RED
        }
    }

    fun resource(s: Sleeve, dark: Boolean): Int = (if (dark) DARK else DAY)[s.kind.ordinal][s.hue.ordinal]

    private val cache = object : LruCache<Int, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 4
    }

    /** Decoded once, then kept while it's being used. Safe to call from any thread. */
    fun image(ctx: Context, s: Sleeve, dark: Boolean): ImageBitmap {
        val id = resource(s, dark)
        cache.get(id)?.let { return it }
        val options = BitmapFactory.Options().apply { inScaled = false }
        val bitmap = BitmapFactory.decodeResource(ctx.resources, id, options).asImageBitmap()
        cache.put(id, bitmap)
        return bitmap
    }

    private const val CACHE_BYTES = 32 * 1024 * 1024

    private val DARK = arrayOf(
        intArrayOf(R.drawable.sleeve_bars_pink_dark, R.drawable.sleeve_bars_red_dark, R.drawable.sleeve_bars_orange_dark, R.drawable.sleeve_bars_yellow_dark, R.drawable.sleeve_bars_green_dark, R.drawable.sleeve_bars_teal_dark, R.drawable.sleeve_bars_blue_dark, R.drawable.sleeve_bars_clear_dark),
        intArrayOf(R.drawable.sleeve_ring_pink_dark, R.drawable.sleeve_ring_red_dark, R.drawable.sleeve_ring_orange_dark, R.drawable.sleeve_ring_yellow_dark, R.drawable.sleeve_ring_green_dark, R.drawable.sleeve_ring_teal_dark, R.drawable.sleeve_ring_blue_dark, R.drawable.sleeve_ring_clear_dark),
        intArrayOf(R.drawable.sleeve_wave_pink_dark, R.drawable.sleeve_wave_red_dark, R.drawable.sleeve_wave_orange_dark, R.drawable.sleeve_wave_yellow_dark, R.drawable.sleeve_wave_green_dark, R.drawable.sleeve_wave_teal_dark, R.drawable.sleeve_wave_blue_dark, R.drawable.sleeve_wave_clear_dark),
        intArrayOf(R.drawable.sleeve_edge_pink_dark, R.drawable.sleeve_edge_red_dark, R.drawable.sleeve_edge_orange_dark, R.drawable.sleeve_edge_yellow_dark, R.drawable.sleeve_edge_green_dark, R.drawable.sleeve_edge_teal_dark, R.drawable.sleeve_edge_blue_dark, R.drawable.sleeve_edge_clear_dark),
        intArrayOf(R.drawable.sleeve_pulse_pink_dark, R.drawable.sleeve_pulse_red_dark, R.drawable.sleeve_pulse_orange_dark, R.drawable.sleeve_pulse_yellow_dark, R.drawable.sleeve_pulse_green_dark, R.drawable.sleeve_pulse_teal_dark, R.drawable.sleeve_pulse_blue_dark, R.drawable.sleeve_pulse_clear_dark),
        intArrayOf(R.drawable.sleeve_scan_pink_dark, R.drawable.sleeve_scan_red_dark, R.drawable.sleeve_scan_orange_dark, R.drawable.sleeve_scan_yellow_dark, R.drawable.sleeve_scan_green_dark, R.drawable.sleeve_scan_teal_dark, R.drawable.sleeve_scan_blue_dark, R.drawable.sleeve_scan_clear_dark),
    )
    private val DAY = arrayOf(
        intArrayOf(R.drawable.sleeve_bars_pink_day, R.drawable.sleeve_bars_red_day, R.drawable.sleeve_bars_orange_day, R.drawable.sleeve_bars_yellow_day, R.drawable.sleeve_bars_green_day, R.drawable.sleeve_bars_teal_day, R.drawable.sleeve_bars_blue_day, R.drawable.sleeve_bars_clear_day),
        intArrayOf(R.drawable.sleeve_ring_pink_day, R.drawable.sleeve_ring_red_day, R.drawable.sleeve_ring_orange_day, R.drawable.sleeve_ring_yellow_day, R.drawable.sleeve_ring_green_day, R.drawable.sleeve_ring_teal_day, R.drawable.sleeve_ring_blue_day, R.drawable.sleeve_ring_clear_day),
        intArrayOf(R.drawable.sleeve_wave_pink_day, R.drawable.sleeve_wave_red_day, R.drawable.sleeve_wave_orange_day, R.drawable.sleeve_wave_yellow_day, R.drawable.sleeve_wave_green_day, R.drawable.sleeve_wave_teal_day, R.drawable.sleeve_wave_blue_day, R.drawable.sleeve_wave_clear_day),
        intArrayOf(R.drawable.sleeve_edge_pink_day, R.drawable.sleeve_edge_red_day, R.drawable.sleeve_edge_orange_day, R.drawable.sleeve_edge_yellow_day, R.drawable.sleeve_edge_green_day, R.drawable.sleeve_edge_teal_day, R.drawable.sleeve_edge_blue_day, R.drawable.sleeve_edge_clear_day),
        intArrayOf(R.drawable.sleeve_pulse_pink_day, R.drawable.sleeve_pulse_red_day, R.drawable.sleeve_pulse_orange_day, R.drawable.sleeve_pulse_yellow_day, R.drawable.sleeve_pulse_green_day, R.drawable.sleeve_pulse_teal_day, R.drawable.sleeve_pulse_blue_day, R.drawable.sleeve_pulse_clear_day),
        intArrayOf(R.drawable.sleeve_scan_pink_day, R.drawable.sleeve_scan_red_day, R.drawable.sleeve_scan_orange_day, R.drawable.sleeve_scan_yellow_day, R.drawable.sleeve_scan_green_day, R.drawable.sleeve_scan_teal_day, R.drawable.sleeve_scan_blue_day, R.drawable.sleeve_scan_clear_day),
    )
}
