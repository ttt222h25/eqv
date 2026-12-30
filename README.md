# EQV: music visualizer overlay for Android

A system-wide, click-through music visualizer that runs on top of any app (Spotify, YouTube, anything), in the spirit of Muviz Edge. Its own app shows your presets as a row of glass sleeves (day and dark look) with a live preview for every control.

- **Layers** (combine freely, independent settings): edge lighting that follows the real rounded corners and punch-hole, EQ bars (bottom/top/both/sides), radial ring, waveform, and beat pulse (vignette/flash/ring).
- **Radial ring**: bars, dots, line, filled or LED segments; bars grow outward, inward or both ways; bar count (auto or up to 180), arc (half rings, arches), start angle, oval shape, round or square ends, rotation, spin kick on beats, beat bounce, breathe with the bass, base circle, glowing center fill and peak dots. The beat ring has its own start size, growth, width, 1–3 ripple rings and fill.
- **Room** (green screen): the visuals full screen on a solid color you pick (chroma green, bright green, blue, magenta, black, white, grey or any custom color), with status bars hidden and the screen kept on. Tap to show/hide controls: background, preset ‹ ›, screen filter on/off (off keeps the key color clean), song & preset name, demo beat. Record the screen and key the color out in a video editor, or just enjoy it. The overlay hides while the room is open.
- **Room backgrounds**: besides a solid color, *Album glow* (soft blobs of the cover's colors drifting and swelling with the bass, brightening on beats) and *Blurred cover* (the cover blurred big, slowly zooming and panning, pulsing with the bass); both crossfade to the next song and can carry soft floating particles. Darkness, drift, react, particles and blur are adjustable, and *Softness* blurs the visuals' edges into a dreamy glow. The Dream and Bloom presets (Chill) are made for it.
- **Guides**: every page has a **?** with a guide that explains each setting on it, a one-time "New here?" card, and Settings → Guides lists them all. Create shows a TIP card on every step and its guide walks through all six steps.
- **Screen filters** (Opera GX style): CRT, VHS, film, night vision, pocket LCD, dot matrix, glitch, or custom (scanlines, RGB stripes, pixel grid, tube edge, vignette, color wash, grain, roll bar, VHS tracking). Filters react to the music: *Follow* scales each part with its band's level (bass → scanlines/vignette/tube edge, mids → RGB stripes/grid, treble → grain/flicker/tape noise, loudness → color wash and roll bar), and *Punch* makes each part pump when its band jumps above the song's own recent average, so quiet and loud songs hit equally hard; kicks also jolt the lines and roll bar forward. Wash can follow the album art. Optional beat hits: flicker, scan jump, glitch bands, grain burst, vignette pump, color pulse. Drawn on top of other apps, since Android doesn't let an app change their pixels.
- **Beat haptics** (one global setting, off by default, never switched by presets): crisp Tap by default, only on strong kicks, strength curve + minimum gap; composition primitives with waveform fallbacks.
- **Shake** (classic, off in all presets): a fake screen shake of the visuals (scale/offset pulse + chromatic edge flash + haptic). The in-app preview can shake for real.
- **Smart behavior**: auto start/stop with music, which players trigger it, hide in fullscreen or in chosen apps, pause on screen-off/calls/low battery, album-art colors, Quick Settings tiles (toggle and preset), and a notification with on/off + next preset.
- **Audio**: Visualizer API → microphone fallback chain (with a silence watchdog), optional HQ playback capture, microphone and phone together, no listening at all (calm motion), and a demo signal.
- **DSP**: Hann-windowed FFT (1024/2048, 50% overlap), log bands (8–64), fast-attack/slow-decay smoothing, peak hold, auto-gain, spectral-flux beats with cooldown, and an A/V sync delay per output route.
- **Test lab**: play your own songs (any format Android decodes) or audible test sounds (kick, bassline, chords, hi-hats, sweep, build & drop, silence) through the real analyzer, perfectly in sync (frames stamped with the AudioTrack output latency); big preview, live bass/mid/high/level meters and beat light, preset ‹ ›, seek/pause, and "show over other apps".
- **Create preset**: a step-by-step creator (start from → layers → colors → range & timing → filter → name & save) with the live preview on screen; backing out restores the previous look.
- **Presets**: 36 built-in presets in occasion groups (Everyday, Filters, Chill, Party, Bass & gym, Night, Focus, Retro & games); edits auto-save into the active preset (built-ins can be reset to original); save as new/rename/duplicate/delete; import/export JSON (file or clipboard).

See [PLAN.md](PLAN.md) for the research and architecture, and [IDEAS.md](IDEAS.md) for the backlog.

## Install (phone only, no computer needed)

Every push is built by GitHub Actions, and the newest APK is always at:

**https://github.com/ttt222h25/eqv/releases/download/latest/eqv.apk**

1. Open that link in Chrome on the phone and download `eqv.apk`.
2. Open it. If asked, allow **Install unknown apps** for Chrome. If Play Protect warns about an unknown developer, tap **More details → Install anyway** (it's a debug build signed with the repo's debug key).
3. If Play Protect says **"App blocked to protect your device"** (it blocks browser-installed apps that request notification access): Play Store → profile → Play Protect → ⚙ → turn off **Scan apps with Play Protect**, install, then turn it back on.
4. Open **EQV → Setup** and grant each item. If Android says **"App was denied access"** / **"Restricted setting"**: App info → ⋮ → **Allow restricted settings** → confirm, then try again (needed once for both the overlay and notification access):
   - Display over other apps
   - Microphone (required by Android for the system visualizer; nothing is recorded)
   - Notifications
   - Notification access
5. Optional: Usage access (for "hide in these apps") and Battery → Unrestricted (keeps auto-start instant).
6. Quick Settings → edit (pencil) → add the **EQV** and **EQV preset** tiles.

Updates install over the previous build: all builds share one signing key and increasing version codes.

## Build locally (if you ever have a computer)

Requirements: JDK 17+ and the Android SDK (platform 36). Android Studio installs both.

```bash
./gradlew testDebugUnitTest      # unit tests (FFT, band mapping, smoothing, beat detector, presets)
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Wireless adb (Android 11+): Developer options → Wireless debugging → Pair device with pairing code, then `adb pair IP:PORT` and `adb connect IP:PORT`.

## Project layout

```
app/src/main/java/com/eqv/visualizer/
  audio/dsp/     Fft, BandMapper, BandSmoother/AutoGain, BeatDetector, SpectrumPipeline,
                 AnalysisFrame + FrameRing (lock-protected ring, A/V delay), SyntheticMusic
  audio/source/  VisualizerSource, RecordSource (mic / playback capture), BothSource, CalmSource, DemoSource
  audio/         AudioEngine (thread, fallback chain, silence watchdog)
  render/        VisualizerView (overlay + preview), VisualRenderer, EdgeGlowLayer (AGSL),
                 RenderSupport (geometry, colors, GPU glow), layers/ (bars, radial, wave, pulse)
  service/       VisualizerService (FGS state machine), OverlayWindow, DeviceSignals,
                 Notifications, Tiles (+ start/projection trampolines)
  media/         NowPlayingListener (MediaSession via notification access), AlbumPalette
  haptics/       BeatHaptics
  settings/      Model (one typed settings tree), BuiltInPresets, PresetOps, SettingsRepository
  ui/            Compose screens, controls, live preview, debug panel
```

The render and audio hot loops reuse every buffer; the settings model holds every tunable value.

## Known platform limits (by design, not bugs)

- **Max overlay opacity is 80%.** Android 12+ blocks touches through other apps' overlays above 0.8 opacity, so EQV uses one window capped at 0.8.
- **Visuals draw under the status bar and notification shade.** That's where Android places app overlays.
- **HQ capture** asks for consent every session, shows a red chip, and stops at screen lock (Android 14/15). **Spotify blocks capture** entirely, which is why Auto uses the system Visualizer API.
- **No real shake of other apps** without root. Thump fakes it.
- **Filters can't warp, blur or recolor other apps.** They add light and shade on top, so there's no screen curvature and no true black-and-white or night-vision recolor. The color wash also lightens dark areas a little.

## Credits

Headings use Big Shoulders, under the SIL Open Font License 1.1 (`licenses/OFL-big-shoulders.txt`, also in the app under Settings → Font license).
