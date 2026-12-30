package com.eqv.visualizer.ui

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.SourceKind
import com.eqv.visualizer.audio.AudioEngine
import com.eqv.visualizer.haptics.BeatHaptics
import com.eqv.visualizer.render.VisualizerView
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.ui.theme.Tone

/** Holds the audio engine while this screen is started (so it fully stops in the background). */
@Composable
fun EngineWhileStarted(tag: String) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, tag) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> AudioEngine.acquire(tag)
                Lifecycle.Event.ON_STOP -> AudioEngine.release(tag)
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose {
            owner.lifecycle.removeObserver(obs)
            AudioEngine.release(tag)
        }
    }
}

/**
 * Live preview: the exact overlay renderer on a scaled copy of this phone's screen
 * (real rounded corners + punch-hole), as big as the page allows, with its name, sound and a
 * demo toggle beside it.
 */
@Composable
fun LivePreview(height: Dp) {
    EngineWhileStarted("preview")
    Row(
        Modifier.fillMaxWidth().height(height).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PreviewSurface(Modifier.fillMaxHeight())
        Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Center, Alignment.CenterHorizontally) { PreviewInfo(sleeve = height > 260.dp) }
    }
}

/** The same for a phone lying sideways: the preview gets its own half of the page. */
@Composable
fun LivePreviewBeside(modifier: Modifier) {
    EngineWhileStarted("preview")
    Column(modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f, fill = false), Alignment.Center) { PreviewSurface() }
        Spacer(Modifier.height(10.dp))
        PreviewInfo(sleeve = false)
    }
}

@Composable
private fun PreviewInfo(sleeve: Boolean) {
    val demo by RuntimeState.demoOverride.collectAsStateWithLifecycle()
    val engine by RuntimeState.engine.collectAsStateWithLifecycle()
    val service by RuntimeState.service.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val s by remember { SettingsRepository.get(context) }.state.collectAsStateWithLifecycle()
    if (sleeve) {
        val art = remember(s.look, s.activePresetId, s.userPresets, s.presetEdits) {
            val all = PresetOps.allPresets(s)
            val i = all.indexOfFirst { it.id == s.activePresetId }
            if (i >= 0) SleeveArt.forPresets(all)[i] else SleeveArt.of(s.look)
        }
        // The sleeve follows your edits: change the main shape or its color and it changes too.
        Image(SleeveArt.image(context, art, Tone.dark), contentDescription = null, modifier = Modifier.size(104.dp))
    }
    Text(
        PresetOps.find(s, s.activePresetId)?.name ?: "New preset",
        style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    Text(
        when {
            demo -> "Playing the demo beat"
            engine.active != SourceKind.NONE -> "Hearing: ${engine.active.label}"
            else -> "Play music, or use the demo"
        } + if (service.mode == ServiceMode.ACTIVE) " · overlay on" else "",
        style = MaterialTheme.typography.labelSmall, color = Tone.textDim, maxLines = 2, overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    Chip(if (demo) "Stop demo" else "Demo beat", demo) { RuntimeState.demoOverride.value = !demo }
}

/**
 * The exact overlay renderer drawn on a scaled copy of this phone's screen (real rounded
 * corners + punch-hole). Fills the height of [modifier] at the phone's aspect ratio.
 */
@Composable
fun PreviewSurface(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository.get(context) }
    val haptics = remember { BeatHaptics(context) }
    val aspect = remember {
        val b = context.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
        b.width().toFloat() / b.height().coerceAtLeast(1)
    }
    val shape = RoundedCornerShape(22.dp)
    Box(modifier.aspectRatio(aspect).clip(shape).border(1.5.dp, Tone.line, shape)) {
        AndroidView(
            factory = { ctx ->
                VisualizerView(ctx, preview = true).also { v ->
                    v.renderer.onBeat = { strength, thumped ->
                        // Feel the haptics while tuning, unless the overlay is already doing it.
                        if (RuntimeState.service.value.mode != ServiceMode.ACTIVE) {
                            val s = repo.state.value
                            haptics.onBeat(strength, s.haptics, System.nanoTime(), force = thumped && s.look.thump.withHaptic)
                        }
                    }
                    v.start()
                }
            },
            onRelease = { it.stop() },
            modifier = Modifier.fillMaxHeight().aspectRatio(aspect),
        )
    }
}
