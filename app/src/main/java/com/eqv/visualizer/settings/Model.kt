package com.eqv.visualizer.settings

import kotlinx.serialization.Serializable

/*
 * The single typed settings model. Every tunable number the renderer, audio pipeline,
 * haptics and service use lives here (or in [Limits]); render code never hardcodes them.
 *
 * Split:
 *  - [Look]       everything a preset captures (layers, colors, motion, beat, haptics, thump)
 *  - [Behavior]   device/app behavior, global (not part of presets)
 *  - [Performance], [DebugOptions] global
 */

@Serializable
data class AppSettings(
    val enabled: Boolean = false,
    val look: Look = BuiltInPresets.defaultLook,
    val activePresetId: String = BuiltInPresets.DEFAULT_ID,
    val userPresets: List<Preset> = emptyList(),
    /** Your edits to built-in presets, by preset id (built-ins themselves are code, read-only). */
    val presetEdits: Map<String, Look> = emptyMap(),
    /** Beat haptics are global (not per preset), so switching presets never starts vibrating. */
    val haptics: Haptics = Haptics(),
    val behavior: Behavior = Behavior(),
    val performance: Performance = Performance(),
    val debug: DebugOptions = DebugOptions(),
    val onboardingDone: Boolean = false,
    /** While creating a preset: the one that was on before, to go back to. */
    val draftFrom: String? = null,
    /** Full-screen "green screen room" (global, not part of presets). */
    val room: Room = Room(),
    /** Guides already shown once (by screen name), so they only pop up the first time. */
    val guidesSeen: Set<String> = emptySet(),
    /** Coach cards at the top of each Create step. */
    val craftTips: Boolean = true,
    /** Colors of the app's own screens (the visuals are not affected). */
    val theme: ThemeMode = ThemeMode.AUTO,
)

/** AUTO follows the phone's own dark mode. */
@Serializable
enum class ThemeMode { AUTO, DARK, DAY }

/**
 * The room: the visuals full screen on a plain background you pick (chroma green for keying
 * in a video editor, black for a light show, any color you like).
 */
@Serializable
data class Room(
    val background: Int = RoomColors.GREEN,
    /** Draw the preset's screen filter in the room (off keeps the key color clean). */
    val showFilter: Boolean = false,
    /** Show the "now playing" card (song from Spotify or any player). */
    val showInfo: Boolean = false,
    /** What the now-playing card shows. */
    val showCover: Boolean = true,
    val showTitle: Boolean = true,
    val showArtist: Boolean = true,
    val showAlbum: Boolean = false,
    val showPreset: Boolean = true,
    val showProgress: Boolean = false,
    val infoPosition: RoomCorner = RoomCorner.TOP_LEFT,
    /** Card size, 1 = normal. */
    val infoSize: Float = 1f,
    val coverStyle: CoverStyle = CoverStyle.ROUNDED,
    /** Dark see-through card behind it (easier to read; not for keying). */
    val infoBackdrop: Boolean = false,
    /** Which way the room is shown; landscape fills a TV-shaped frame for recording. */
    val orientation: RoomOrientation = RoomOrientation.AUTO,
    /** What fills the background: the solid [background] color, or something from the album. */
    val backdrop: RoomBackdrop = RoomBackdrop.SOLID,
    /** Album backgrounds: how dark they are, so the visuals stay in front, 0..1. */
    val dim: Float = 0.35f,
    /** Album backgrounds: how fast the glow drifts and the cover pans, 0..1. */
    val drift: Float = 0.35f,
    /** Album backgrounds: how much they swell with the bass and lift on beats, 0..1. */
    val react: Float = 0.6f,
    /** Soft floating lights in the album colors, 0..1 (0 = none). */
    val particles: Float = 0.35f,
    /** Blurred cover: how soft the blur is, 0..1. */
    val blur: Float = 0.7f,
    /** Soft visuals: blurs the visuals' edges into a dreamy glow, 0..1 (0 = sharp). */
    val soften: Float = 0.3f,
) {
    companion object {
        const val MIN_SIZE = 0.6f
        const val MAX_SIZE = 2f
    }
}

@Serializable
enum class RoomBackdrop {
    /** The chosen solid color (green screen). */
    SOLID,
    /** Soft blobs of the album's colors drifting and breathing with the music. */
    ALBUM_GLOW,
    /** The album cover, blurred and slowly panning, pulsing with the bass. */
    ALBUM_COVER,
}

@Serializable
enum class RoomCorner { TOP_LEFT, TOP_CENTER, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT }

@Serializable
enum class CoverStyle {
    SQUARE,
    ROUNDED,
    CIRCLE,
    /** Round and spinning like a record while the song plays. */
    VINYL,
}

@Serializable
enum class RoomOrientation {
    /** Follows the phone (and the system auto-rotate switch). */
    AUTO,
    PORTRAIT,
    /** Either way up: turn the phone whichever side suits the camera or stand. */
    LANDSCAPE,
}

object RoomColors {
    const val GREEN: Int = 0xFF00B140.toInt()
    const val BRIGHT_GREEN: Int = 0xFF00FF00.toInt()
    const val BLUE: Int = 0xFF0047BB.toInt()
    const val MAGENTA: Int = 0xFFFF00FF.toInt()
    const val BLACK: Int = 0xFF000000.toInt()
    const val WHITE: Int = 0xFFFFFFFF.toInt()
    const val GREY: Int = 0xFF808080.toInt()

    val presets: List<Pair<String, Int>> = listOf(
        "Green screen" to GREEN,
        "Bright green" to BRIGHT_GREEN,
        "Blue screen" to BLUE,
        "Magenta" to MAGENTA,
        "Black" to BLACK,
        "White" to WHITE,
        "Grey" to GREY,
    )
}

@Serializable
data class Preset(
    val id: String,
    val name: String,
    val look: Look,
    val builtIn: Boolean = false,
)

@Serializable
data class Look(
    val edge: EdgeLayer = EdgeLayer(),
    val bars: BarsLayer = BarsLayer(),
    val radial: RadialLayer = RadialLayer(),
    val wave: WaveLayer = WaveLayer(),
    val pulse: PulseLayer = PulseLayer(),
    val filter: FilterLayer = FilterLayer(),
    val motion: Motion = Motion(),
    val beat: BeatConfig = BeatConfig(),
    val thump: Thump = Thump(),
)

// ---------------------------------------------------------------- color

@Serializable
enum class ColorMode { SOLID, GRADIENT, RAINBOW, ALBUM, BANDS }

/**
 * Color of one layer. [primary]/[secondary]/[tertiary] are ARGB ints.
 * - SOLID: primary
 * - GRADIENT: primary → secondary along the layer
 * - RAINBOW: hue cycles along the layer and over time ([rainbowSpeed] cycles/sec)
 * - ALBUM: the three dominant album-art colors (falls back to primary/secondary/tertiary)
 * - BANDS: per-band mapping, bass=primary, mids=secondary, treble=tertiary
 */
@Serializable
data class ColorSpec(
    val mode: ColorMode = ColorMode.SOLID,
    val primary: Int = BaseColors.RED,
    val secondary: Int = BaseColors.WHITE,
    val tertiary: Int = BaseColors.RED_DEEP,
    val rainbowSpeed: Float = 0.08f,
    /** Bloom/glow amount 0..1 (blur radius and glow-pass opacity). */
    val glow: Float = 0.5f,
    /** Layer opacity 0..1 (multiplied with the window alpha cap). */
    val opacity: Float = 1f,
)

/** Starting colors of a fresh layer. Values are stable: saved presets and imports rely on them. */
object BaseColors {
    const val RED: Int = 0xFFD71921.toInt()
    const val RED_DEEP: Int = 0xFF7A0A10.toInt()
    const val WHITE: Int = 0xFFFFFFFF.toInt()
    const val GREY: Int = 0xFF8A8A8A.toInt()
    const val BLACK: Int = 0xFF000000.toInt()
}

// ---------------------------------------------------------------- layers

@Serializable
enum class EdgeStyle { FULL, RUNNING, SPLIT, BASS_CORNERS }

/** Which part of the sound drives one edge. ALL = the layer's normal "Reacts to" mix. */
@Serializable
enum class EdgeBand { ALL, BASS, MID, TREBLE }

/** Which way the glow spreads from the core line. */
@Serializable
enum class EdgeDirection { INWARD, OUTWARD, BOTH }

/** Shape of the glow falloff. Keep ordinals in sync with the shader's uFall branches. */
@Serializable
enum class EdgeFalloff { SOFT, SHARP, NEON }

@Serializable
data class EdgeLayer(
    val enabled: Boolean = true,
    val style: EdgeStyle = EdgeStyle.FULL,
    val color: ColorSpec = ColorSpec(mode = ColorMode.GRADIENT),
    /** Core line thickness in dp. */
    val thicknessDp: Float = 3f,
    /** Glow falloff width in dp. */
    val glowWidthDp: Float = 26f,
    /** Fraction of the perimeter that is lit (RUNNING/SPLIT styles). */
    val length: Float = 0.35f,
    /** Laps per second for RUNNING style. */
    val speed: Float = 0.15f,
    /** Light both directions from the start point. */
    val mirror: Boolean = true,
    /** Extra corner radius in dp added to the display's real rounded corners (can be negative). */
    val cornerRadiusAdjustDp: Float = 0f,
    /** Draw a ring around the punch-hole camera. */
    val cutoutRing: Boolean = true,
    /** 0 = reacts to bass only, 1 = reacts to full level. */
    val reactivity: Float = 0.25f,
    /** Base visibility when the music is silent, 0..1. */
    val idleLevel: Float = 0.08f,

    // ---- per-edge controls (defaults reproduce the old look exactly)
    val topOn: Boolean = true,
    val bottomOn: Boolean = true,
    val leftOn: Boolean = true,
    val rightOn: Boolean = true,
    /** Brightness multiplier per edge, 0..1. */
    val topStrength: Float = 1f,
    val bottomStrength: Float = 1f,
    val leftStrength: Float = 1f,
    val rightStrength: Float = 1f,
    /** Which frequencies drive each edge. */
    val topBand: EdgeBand = EdgeBand.ALL,
    val bottomBand: EdgeBand = EdgeBand.ALL,
    val leftBand: EdgeBand = EdgeBand.ALL,
    val rightBand: EdgeBand = EdgeBand.ALL,

    // ---- glow shape
    val direction: EdgeDirection = EdgeDirection.INWARD,
    val falloff: EdgeFalloff = EdgeFalloff.SOFT,
    /** Distance of the core line from the screen edge, in dp (lets the glow spread outward). */
    val gapDp: Float = 0f,
    /** Dashes around the screen, 0 = solid. */
    val segments: Int = 0,
    /** Lit fraction of each dash, 0..1. */
    val segmentFill: Float = 0.6f,

    // ---- motion
    /** Extra brightness and line swell on each beat, 0..1. */
    val beatPulse: Float = 0f,
    /** Rise time in ms (0 = instant). */
    val attackMs: Float = 0f,
    /** Fall time in ms (0 = as the analyzer decays). */
    val releaseMs: Float = 0f,
)

@Serializable
enum class BarsPosition { BOTTOM, TOP, TOP_AND_BOTTOM, SIDES }

@Serializable
enum class BarsStyle {
    ROUNDED,
    BLOCKS,
    DOTS,
    LINE,
    /** See-through colored glass with a bright core. */
    GLASS,
}

@Serializable
data class BarsLayer(
    val enabled: Boolean = true,
    val position: BarsPosition = BarsPosition.BOTTOM,
    val style: BarsStyle = BarsStyle.ROUNDED,
    val color: ColorSpec = ColorSpec(mode = ColorMode.GRADIENT, glow = 0.35f),
    /** Max bar length as fraction of the screen height (or width for SIDES). */
    val height: Float = 0.12f,
    /** Bar thickness as fraction of the slot (rest is gap). */
    val thickness: Float = 0.62f,
    /** Fraction of the edge the bars span, centered. */
    val span: Float = 1f,
    val cornerRadiusDp: Float = 6f,
    /** Mirror the spectrum around the center (bass in the middle). */
    val mirror: Boolean = false,
    /** Little caps that hang at recent peaks (retro EQ look). */
    val peakHold: Boolean = false,
    /** Distance from the screen edge in dp. */
    val marginDp: Float = 0f,
)

@Serializable
enum class RadialStyle { BARS, DOTS, LINE, FILLED, SEGMENTS }

/** Which way the ring's bars grow from the circle. */
@Serializable
enum class RadialDirection { OUT, IN, BOTH }

@Serializable
data class RadialLayer(
    val enabled: Boolean = false,
    val style: RadialStyle = RadialStyle.BARS,
    val color: ColorSpec = ColorSpec(mode = ColorMode.RAINBOW),
    /** Center as fraction of the screen. */
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    /** Inner radius as fraction of the short screen side. */
    val radius: Float = 0.22f,
    /** Max bar length as fraction of the short screen side. */
    val length: Float = 0.18f,
    val thicknessDp: Float = 4f,
    /** Rotations per second. */
    val rotationSpeed: Float = 0.02f,
    val mirror: Boolean = true,
    /** Scale the ring on beats, 0..1. */
    val beatScale: Float = 0.25f,
    val direction: RadialDirection = RadialDirection.OUT,
    /** How much of the circle is used, 0.1..1 (0.5 = half ring). */
    val arc: Float = 1f,
    /** Where the ring starts, in degrees clockwise from the top. */
    val startAngle: Float = 0f,
    /** Bars around the ring; 0 = one per band (Motion → Bands). */
    val barCount: Int = 0,
    /** 1 = circle, below 1 = wide oval, above 1 = tall oval. */
    val aspect: Float = 1f,
    /** The ring breathes with the bass all the time, 0..1. */
    val bassScale: Float = 0f,
    /** Spin kick on each beat, 0..1. */
    val beatSpin: Float = 0f,
    /** Opacity of a thin circle drawn at the base of the bars, 0..1. */
    val baseCircle: Float = 0f,
    /** Opacity of a filled disc inside the ring, 0..1. */
    val centerFill: Float = 0f,
    /** Small dots that hang at recent peaks. */
    val peakDots: Boolean = false,
    val roundCaps: Boolean = true,
)

@Serializable
enum class WaveStyle { LINE, FILLED, MIRRORED }

@Serializable
enum class WaveSourceKind { WAVEFORM, SPECTRUM }

@Serializable
data class WaveLayer(
    val enabled: Boolean = false,
    val style: WaveStyle = WaveStyle.LINE,
    val source: WaveSourceKind = WaveSourceKind.SPECTRUM,
    val color: ColorSpec = ColorSpec(mode = ColorMode.SOLID, primary = BaseColors.WHITE, glow = 0.6f),
    /** Vertical position as fraction of the screen height. */
    val positionY: Float = 0.85f,
    /** Amplitude as fraction of the screen height. */
    val amplitude: Float = 0.08f,
    val thicknessDp: Float = 3f,
    /** 0..1, higher = smoother curve (fewer control points). */
    val smoothness: Float = 0.6f,
    val mirror: Boolean = false,
)

@Serializable
enum class PulseStyle { VIGNETTE, FLASH, RING }

@Serializable
data class PulseLayer(
    val enabled: Boolean = false,
    val style: PulseStyle = PulseStyle.VIGNETTE,
    val color: ColorSpec = ColorSpec(mode = ColorMode.SOLID),
    /** Peak opacity of the pulse, 0..1. */
    val strength: Float = 0.35f,
    val decayMs: Float = 260f,
    /** Vignette inner clear area as fraction of the screen diagonal. */
    val size: Float = 0.55f,
    /** RING: starting size as fraction of the short screen side. */
    val ringStart: Float = 0.15f,
    /** RING: how far it grows while it fades, fraction of the short screen side. */
    val ringGrowth: Float = 0.7f,
    /** RING: line width in dp at the moment of the beat. */
    val ringWidthDp: Float = 10f,
    /** RING: 1..3 rings following each other. */
    val ringCount: Int = 1,
    /** RING: fill the ring with a soft glow instead of only a line, 0..1. */
    val ringFill: Float = 0f,
)

// ---------------------------------------------------------------- screen filter

@Serializable
enum class FilterStyle { CRT, VHS, FILM, NIGHT_VISION, POCKET_LCD, DOT_MATRIX, GLITCH, CUSTOM }

/** What the filter does on a beat (replaces the overlay shake as the "hit"). */
@Serializable
enum class BeatFx { NONE, FLICKER, SCAN_JUMP, GLITCH, GRAIN_BURST, VIGNETTE_PUMP, COLOR_PULSE }

/**
 * Full-screen filter drawn over everything, Opera GX style. Android doesn't let an app change
 * other apps' pixels, so every component is light or shade drawn on top: lines, RGB stripes,
 * a pixel grid, grain, vignette, a color wash. Each amount is 0..1, 0 = off.
 * [FilterStyles] holds the starting points; [style] only labels which one was picked.
 */
@Serializable
data class FilterLayer(
    val enabled: Boolean = false,
    val style: FilterStyle = FilterStyle.CRT,
    /** Master strength, multiplies every component. */
    val amount: Float = 1f,
    val scanlines: Float = 0f,
    /** Distance between scanlines in dp. */
    val scanlineDp: Float = 3f,
    /** Scanline drift in lines per second. */
    val scanlineRoll: Float = 0f,
    /** RGB aperture-grille stripes. */
    val mask: Float = 0f,
    /** Width of one R/G/B stripe in dp. */
    val maskDp: Float = 1.5f,
    /** Dark gaps between "pixels" (dot matrix / LCD). */
    val grid: Float = 0f,
    val gridDp: Float = 5f,
    /** Round dots (dot matrix) or square cells (LCD). */
    val gridRound: Boolean = true,
    /** Dark corners. */
    val vignette: Float = 0f,
    /** Rounded tube edge shadow + glass highlight (fakes CRT curvature). */
    val bezel: Float = 0f,
    val tint: Int = BaseColors.WHITE,
    /** Color wash strength (it lightens dark areas too, so keep it low). */
    val tintAmount: Float = 0f,
    val grain: Float = 0f,
    /** How often the grain pattern changes per second (film is 24). */
    val grainFps: Float = 24f,
    /** Bright band rolling down the screen. */
    val rollBar: Float = 0f,
    /** Roll bar speed in screens per second. */
    val rollSpeed: Float = 0.1f,
    /** Constant random brightness flicker. */
    val flicker: Float = 0f,
    /** VHS tracking noise at the bottom + a wandering noise line. */
    val tracking: Float = 0f,
    /**
     * How much the filter follows the music's level, 0 = static. Bass drives scanlines, vignette
     * and the tube edge; mids the RGB stripes and pixel grid; treble the grain, flicker and
     * tracking noise; loudness the roll bar and drift speed and the color wash.
     */
    val react: Float = 0.6f,
    /**
     * How hard each part pumps when its band jumps (kicks for bass, snares/chords for mids,
     * hats for treble), measured against the song's own recent peaks. Also lurches the
     * scanlines and roll bar forward on kicks and pulses the color wash. 0 = no pumping.
     */
    val punch: Float = 0.6f,
    /** Take the wash color from the album art instead of [tint]. */
    val tintFromAlbum: Boolean = false,
    val beatFx: BeatFx = BeatFx.NONE,
    val beatFxStrength: Float = 0.6f,
    val beatFxMs: Float = 220f,
)

/** Starting points for each [FilterStyle]. */
object FilterStyles {
    fun of(style: FilterStyle): FilterLayer = when (style) {
        FilterStyle.CRT -> FilterLayer(
            enabled = true, style = style,
            scanlines = 0.5f, scanlineDp = 3f, mask = 0.25f, maskDp = 1.5f,
            vignette = 0.3f, bezel = 0.4f, grain = 0.08f, rollBar = 0.25f, rollSpeed = 0.08f, flicker = 0.08f,
            react = 0.65f, punch = 0.7f, beatFx = BeatFx.SCAN_JUMP, beatFxStrength = 0.6f, beatFxMs = 200f,
        )
        FilterStyle.VHS -> FilterLayer(
            enabled = true, style = style,
            scanlines = 0.25f, scanlineDp = 4f, vignette = 0.3f, tint = 0xFFFFD9B0.toInt(), tintAmount = 0.06f,
            grain = 0.2f, grainFps = 30f, tracking = 0.45f, rollBar = 0.12f, rollSpeed = 0.05f, flicker = 0.05f,
            react = 0.7f, punch = 0.7f, beatFx = BeatFx.GLITCH, beatFxStrength = 0.7f, beatFxMs = 240f,
        )
        FilterStyle.FILM -> FilterLayer(
            enabled = true, style = style,
            vignette = 0.45f, tint = 0xFFFFC98A.toInt(), tintAmount = 0.1f, grain = 0.3f, grainFps = 24f, flicker = 0.15f,
            react = 0.55f, punch = 0.55f, beatFx = BeatFx.FLICKER, beatFxStrength = 0.5f, beatFxMs = 160f,
        )
        FilterStyle.NIGHT_VISION -> FilterLayer(
            enabled = true, style = style,
            scanlines = 0.25f, scanlineDp = 2.5f, vignette = 0.85f, tint = 0xFF39FF6A.toInt(), tintAmount = 0.22f,
            grain = 0.28f, grainFps = 30f, flicker = 0.06f,
            react = 0.65f, punch = 0.7f, beatFx = BeatFx.FLICKER, beatFxStrength = 0.5f, beatFxMs = 180f,
        )
        FilterStyle.POCKET_LCD -> FilterLayer(
            enabled = true, style = style,
            grid = 0.45f, gridDp = 4f, gridRound = false, vignette = 0.15f, tint = 0xFF9BBC0F.toInt(), tintAmount = 0.25f,
            react = 0.5f, punch = 0.5f, beatFx = BeatFx.COLOR_PULSE, beatFxStrength = 0.45f, beatFxMs = 220f,
        )
        FilterStyle.DOT_MATRIX -> FilterLayer(
            enabled = true, style = style,
            grid = 0.6f, gridDp = 5f, gridRound = true, vignette = 0.2f,
            react = 0.75f, punch = 0.85f, beatFx = BeatFx.VIGNETTE_PUMP, beatFxStrength = 0.5f, beatFxMs = 260f,
        )
        FilterStyle.GLITCH -> FilterLayer(
            enabled = true, style = style,
            scanlines = 0.2f, scanlineDp = 2f, mask = 0.15f, grain = 0.2f, grainFps = 30f, tracking = 0.2f,
            react = 0.9f, punch = 0.9f, beatFx = BeatFx.GLITCH, beatFxStrength = 1f, beatFxMs = 260f,
        )
        FilterStyle.CUSTOM -> FilterLayer(enabled = true, style = style)
    }
}

// ---------------------------------------------------------------- dynamics

@Serializable
data class Motion(
    /** Output gain multiplier, 0.2..3. */
    val sensitivity: Float = 1.1f,
    val attackMs: Float = 25f,
    val decayMs: Float = 220f,
    val peakHoldMs: Float = 450f,
    /** Peak marker fall speed in levels per second. */
    val peakFallPerSec: Float = 0.9f,
    val bandCount: Int = 32,
    val minHz: Float = 35f,
    val maxHz: Float = 14000f,
    val bassWeight: Float = 1f,
    val midWeight: Float = 1f,
    val trebleWeight: Float = 1.15f,
    /** Spectral tilt compensation in dB/octave around 1 kHz (music falls off ~3 dB/oct). */
    val tiltDbPerOctave: Float = 3f,
    val autoGain: Boolean = true,
    /** Dynamic range shown, in dB. */
    val rangeDb: Float = 48f,
    /** Fixed reference level (dBFS) used when auto-gain is off. */
    val fixedCeilingDb: Float = -12f,
    /** FFT size for stream sources: 1024 or 2048. */
    val fftSize: Int = 2048,
)

@Serializable
data class BeatConfig(
    /** 0..1; higher = more beats detected. */
    val sensitivity: Float = 0.55f,
    val cooldownMs: Float = 180f,
    /** Overall strength of beat-driven ripples/pulses, 0..1. */
    val rippleStrength: Float = 0.6f,
    /** Low-frequency band used for kick detection. */
    val lowHz: Float = 30f,
    val highHz: Float = 180f,
)

@Serializable
enum class HapticPattern { TAP, KICK, SHARP, SOFT, DOUBLE, RUMBLE }

@Serializable
data class Haptics(
    val enabled: Boolean = false,
    val intensity: Float = 0.5f,
    /** Beats weaker than this (0..1) do not vibrate: only real kicks get through. */
    val minStrength: Float = 0.5f,
    val pattern: HapticPattern = HapticPattern.TAP,
    /** Minimum gap between vibrations so the motor never machine-guns. */
    val cooldownMs: Float = 250f,
)

@Serializable
data class Thump(
    val enabled: Boolean = false,
    /** 0..1: scale/offset amount of the overlay layers. */
    val strength: Float = 0.5f,
    val durationMs: Float = 140f,
    val edgeFlash: Boolean = true,
    /** Chromatic (RGB split) amount on the edge flash, 0..1. */
    val chromatic: Float = 0.6f,
    /** Trigger the beat haptic together with the thump even when beat haptics are off. */
    val withHaptic: Boolean = true,
    /** Minimum beat strength to thump, 0..1. */
    val minStrength: Float = 0.45f,
    /** In the in-app preview only: shake the whole simulated screen for real. */
    val realShakeInPreview: Boolean = true,
)

// ---------------------------------------------------------------- behavior

@Serializable
enum class AudioSourceMode {
    AUTO, VISUALIZER, PLAYBACK_CAPTURE, MIC, DEMO,

    /** Phone media and microphone together. */
    BOTH,

    /** Not listening at all: the shapes move calmly by themselves. */
    NONE;

    /** Has something to show whether or not a music app is playing. */
    val withoutMusicApp: Boolean get() = this == MIC || this == BOTH || this == NONE || this == DEMO
}

@Serializable
enum class AppFilterMode { ALL, ONLY_LISTED, ALL_EXCEPT_LISTED }

@Serializable
data class Behavior(
    val autoStart: Boolean = true,
    /** Seconds to keep visuals after playback stops (avoids flicker between tracks). */
    val stopDelaySec: Float = 3f,
    val audioSource: AudioSourceMode = AudioSourceMode.AUTO,
    /** Which *playing* apps trigger the visualizer. */
    val sourceFilter: AppFilterMode = AppFilterMode.ALL,
    val sourceApps: List<String> = emptyList(),
    /** Hide the overlay while one of these apps is in the foreground (needs Usage access). */
    val hideInApps: List<String> = emptyList(),
    val hideInFullscreen: Boolean = true,
    val pauseScreenOff: Boolean = true,
    val pauseInCall: Boolean = true,
    /** Pause below this battery % when not charging; 0 = never. */
    val batterySaverPercent: Int = 15,
    /** A/V sync: delay visuals+haptics by this much per output route. */
    val syncSpeakerMs: Int = 0,
    val syncWiredMs: Int = 0,
    val syncBluetoothMs: Int = 180,
    /** Switch to the next source when a session plays but the source stays silent. */
    val silenceFallback: Boolean = true,
)

@Serializable
enum class RenderQuality { LOW, MEDIUM, HIGH }

@Serializable
data class Performance(
    val fpsCap: Int = 60,
    val quality: RenderQuality = RenderQuality.HIGH,
    val showFps: Boolean = false,
    /** Window opacity. Android blocks touches through overlays above 0.8, so this is capped. */
    val windowAlpha: Float = Limits.MAX_WINDOW_ALPHA,
)

@Serializable
data class DebugOptions(
    val showPanel: Boolean = false,
    val overlayDebug: Boolean = false,
)

/** Hard limits used by UI sliders and by sanitizing imported presets. */
object Limits {
    const val MAX_WINDOW_ALPHA = 0.8f
    const val MIN_BANDS = 8
    const val MAX_BANDS = 64
    val FPS_OPTIONS = listOf(30, 60, 90, 120)
    val FFT_OPTIONS = listOf(1024, 2048)
    const val MAX_SYNC_MS = 400
    const val SILENCE_FALLBACK_MS = 2000L
    const val SILENCE_LEVEL = 0.015f
    const val MIN_HZ = 20f
    const val MAX_HZ = 20000f
    const val MIN_RING_BARS = 8
    const val MAX_RING_BARS = 180
}

fun Look.sanitized(): Look = copy(
    motion = motion.copy(
        bandCount = motion.bandCount.coerceIn(Limits.MIN_BANDS, Limits.MAX_BANDS),
        minHz = motion.minHz.coerceIn(Limits.MIN_HZ, 2000f),
        maxHz = motion.maxHz.coerceIn(motion.minHz.coerceIn(Limits.MIN_HZ, 2000f) * 2f, Limits.MAX_HZ),
        fftSize = if (motion.fftSize in Limits.FFT_OPTIONS) motion.fftSize else 2048,
        sensitivity = motion.sensitivity.coerceIn(0.1f, 4f),
        attackMs = motion.attackMs.coerceIn(1f, 1000f),
        decayMs = motion.decayMs.coerceIn(1f, 3000f),
        rangeDb = motion.rangeDb.coerceIn(12f, 90f),
    ),
    radial = radial.copy(
        arc = radial.arc.coerceIn(0.1f, 1f),
        barCount = if (radial.barCount == 0) 0 else radial.barCount.coerceIn(Limits.MIN_RING_BARS, Limits.MAX_RING_BARS),
        aspect = radial.aspect.coerceIn(0.4f, 2.5f),
    ),
    pulse = pulse.copy(
        ringCount = pulse.ringCount.coerceIn(1, 3),
        ringWidthDp = pulse.ringWidthDp.coerceIn(1f, 40f),
    ),
    filter = filter.copy(
        scanlineDp = filter.scanlineDp.coerceIn(1f, 12f),
        maskDp = filter.maskDp.coerceIn(0.5f, 6f),
        gridDp = filter.gridDp.coerceIn(2f, 16f),
        grainFps = filter.grainFps.coerceIn(1f, 60f),
        beatFxMs = filter.beatFxMs.coerceIn(40f, 1000f),
    ),
)

fun Room.sanitized(): Room = copy(
    infoSize = infoSize.coerceIn(Room.MIN_SIZE, Room.MAX_SIZE),
    dim = dim.coerceIn(0f, 0.9f),
    drift = drift.coerceIn(0f, 1f),
    react = react.coerceIn(0f, 1f),
    particles = particles.coerceIn(0f, 1f),
    blur = blur.coerceIn(0f, 1f),
    soften = soften.coerceIn(0f, 1f),
)

fun Performance.sanitized(): Performance = copy(
    fpsCap = if (fpsCap in Limits.FPS_OPTIONS) fpsCap else 60,
    windowAlpha = windowAlpha.coerceIn(0.1f, Limits.MAX_WINDOW_ALPHA),
)
