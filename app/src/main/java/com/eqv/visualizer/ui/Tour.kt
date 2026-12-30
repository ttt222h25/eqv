package com.eqv.visualizer.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
import com.eqv.visualizer.ui.theme.Tone
import com.eqv.visualizer.ui.theme.candy
import com.eqv.visualizer.ui.theme.glass
import kotlinx.coroutines.delay

/*
 * The first-run tour. It runs on the real home screen with the real controls: everything that
 * isn't part of the current step is asleep. Every step can be passed without doing it.
 */

enum class TourStep { WELCOME, ALLOW, PICK, ON, EDIT, DONE }

@Stable
class Tour(state: MutableState<TourStep?>, private val onEnd: () -> Unit) {
    var step by state
        private set

    /** The demo beat is playing because of the tour, so the tour must stop it. */
    private var startedDemo = false

    fun goTo(next: TourStep) {
        if (next != TourStep.ON) stopDemo()
        step = next
    }

    fun next(perms: PermState) = when (step) {
        // Nothing to allow: don't ask.
        TourStep.WELCOME -> goTo(if (perms.essentialsOk) TourStep.PICK else TourStep.ALLOW)
        TourStep.DONE, null -> end()
        else -> goTo(TourStep.entries[step!!.ordinal + 1])
    }

    fun back(perms: PermState) {
        val s = step ?: return
        if (s != TourStep.WELCOME) goTo(if (s == TourStep.PICK && perms.essentialsOk) TourStep.WELCOME else TourStep.entries[s.ordinal - 1])
    }

    fun end() {
        stopDemo()
        step = null
        onEnd()
    }

    fun playDemo() {
        startedDemo = true
        RuntimeState.demoOverride.value = true
    }

    private fun stopDemo() {
        if (startedDemo) RuntimeState.demoOverride.value = false
        startedDemo = false
    }
}

/** True while any app plays sound. Needs no permission, unlike the now-playing info. */
fun musicPlaying(ctx: Context): Boolean = ctx.getSystemService(AudioManager::class.java)?.isMusicActive == true

/** Not part of this step: dimmed, and taps do nothing. */
fun Modifier.asleep(on: Boolean): Modifier = if (!on) this else this
    .alpha(0.28f)
    .clearAndSetSemantics {}
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

/** Rings running out from the round button the step is about. */
@Composable
fun Modifier.beckon(on: Boolean): Modifier {
    if (!on) return this
    val t by rememberInfiniteTransition(label = "beckon").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = LinearOutSlowInEasing)), label = "ring",
    )
    return drawBehind {
        val r = size.minDimension / 2
        drawCircle(Tone.accent, r + 3.dp.toPx(), style = Stroke(2.5.dp.toPx()))
        drawCircle(Tone.accent.copy(alpha = 1f - t), r + 3.dp.toPx() + 16.dp.toPx() * t, style = Stroke(2.5.dp.toPx()))
    }
}

/** The card for the current step. */
@Composable
fun TourCard(
    tour: Tour,
    perms: PermState,
    service: ServiceStatus,
    enabled: Boolean,
    presetName: String,
    presetCount: Int,
    maxHeight: Dp,
    onSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = tour.step ?: return
    val ask = rememberPermAsk()
    val next = { tour.next(perms) }
    when (step) {
        TourStep.WELCOME -> TourPanel(
            tour, modifier, maxHeight, "Your music, on top of everything",
            "EQV draws moving shapes over any app while music plays. Setting it up takes about a minute.",
        ) { PrimaryButton("Start", onClick = next) }

        TourStep.ALLOW -> TourPanel(
            tour, modifier, maxHeight, "Two things to allow", null,
            extra = {
                AllowRow("Display over other apps", "So the visuals can sit on top of Spotify, YouTube and the rest.", perms.overlay, ask.overlay)
                AllowRow("Microphone", "Android asks for this to read the sound. EQV never records you.", perms.mic, ask.mic)
            },
        ) {
            if (perms.essentialsOk) PrimaryButton("Next", onClick = next) else {
                GhostButton("Android says no?", onClick = onSetup)
                GhostButton("Not now", onClick = next)
            }
        }

        TourStep.PICK -> {
            val first = remember { presetName }
            var picked by remember { mutableStateOf(false) }
            if (presetName != first) picked = true
            TourPanel(
                tour, modifier, maxHeight,
                if (picked) "$presetName it is" else "Pick your look",
                if (picked) "Keep swiping if you like. There are $presetCount to try."
                else "Swipe the glass up or down. The one in front is the one you get.",
            ) { if (picked) PrimaryButton("Next", onClick = next) else GhostButton("Next", onClick = next) }
        }

        TourStep.ON -> OnStep(tour, perms, service, enabled, maxHeight, ask, next, modifier)

        TourStep.EDIT -> TourPanel(
            tour, modifier, maxHeight, "Make it yours",
            "Tap the glass in front to change its shapes and colors.",
        ) { GhostButton("Next", onClick = next) }

        TourStep.DONE -> TourPanel(
            tour, modifier, maxHeight, "You're all set",
            "Room fills the whole screen. Test lab plays your own songs. Everything else is in Settings, and so is this tour, under Guides.",
        ) { PrimaryButton("Finish", onClick = next) }
    }
}

@Composable
private fun OnStep(
    tour: Tour, perms: PermState, service: ServiceStatus, enabled: Boolean, maxHeight: Dp, ask: PermAsk, next: () -> Unit, modifier: Modifier,
) {
    val ctx = LocalContext.current
    val demo = RuntimeState.demoOverride.collectAsStateWithLifecycle().value
    var music by remember { mutableStateOf(musicPlaying(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(800)
            music = musicPlaying(ctx)
        }
    }
    val reason = service.pausedReason
    when {
        !perms.overlay -> TourPanel(
            tour, modifier, maxHeight, "One thing is missing",
            "EQV isn't allowed to draw over other apps yet, so it has nowhere to show.",
        ) {
            GhostButton("Not now", onClick = next)
            PrimaryButton("Allow", onClick = ask.overlay)
        }
        !enabled -> TourPanel(
            tour, modifier, maxHeight, "Switch it on", "Tap the ringed power button at the top.",
        ) { GhostButton("Not now", onClick = next) }
        service.mode != ServiceMode.OFF && reason != null -> TourPanel(
            tour, modifier, maxHeight, "On, but out of sight", "What's keeping it away right now: $reason.",
        ) { PrimaryButton("Next", onClick = next) }
        demo -> TourPanel(
            tour, modifier, maxHeight, "It's on",
            "This is a built-in demo beat. After the tour, EQV follows whatever you play.",
        ) { PrimaryButton("Next", onClick = next) }
        music && perms.mic -> TourPanel(
            tour, modifier, maxHeight, "It's on", "EQV is moving with your music. It stays on when you switch apps.",
        ) { PrimaryButton("Next", onClick = next) }
        else -> TourPanel(
            tour, modifier, maxHeight, "It's on",
            if (perms.mic) "EQV is waiting for music. Want to see it move now?" else "Without the microphone EQV can't hear your music. The demo beat still works.",
        ) {
            GhostButton("Play a demo beat") { tour.playDemo() }
            PrimaryButton("Next", onClick = next)
        }
    }
}

/** Shown under the Edit page while the tour is there. */
@Composable
fun TourEditBar(onDone: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp).glass(24.dp)
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Change anything", style = MaterialTheme.typography.titleMedium)
            Text("It saves by itself, and built-in looks can be reset.", style = MaterialTheme.typography.bodySmall)
        }
        PrimaryButton("Done", onClick = onDone)
    }
}

@Composable
private fun TourPanel(
    tour: Tour, modifier: Modifier, maxHeight: Dp, title: String, text: String?,
    extra: (@Composable () -> Unit)? = null,
    buttons: @Composable () -> Unit,
) {
    val step = tour.step ?: return
    Column(modifier.fillMaxWidth().heightIn(max = maxHeight).padding(start = 22.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).semantics { contentDescription = "Step ${step.ordinal + 1} of ${TourStep.entries.size}" },
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                for (s in TourStep.entries) {
                    if (s == step) Box(Modifier.size(22.dp, 8.dp).candy(Tone.accent, 4.dp))
                    else Box(Modifier.size(8.dp).clip(CircleShape).background(if (s < step) Tone.textDim else Tone.line))
                }
            }
            if (step != TourStep.DONE) {
                Box(
                    Modifier.clip(CircleShape).clickable(role = Role.Button) { tour.end() }.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Skip tour", style = MaterialTheme.typography.labelMedium, color = Tone.textDim) }
            }
        }
        // Large text on a small phone: the words scroll, the buttons stay.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(end = 8.dp)) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                if (text != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            extra?.invoke()
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) { buttons() }
    }
}

@Composable
private fun AllowRow(title: String, why: String, granted: Boolean, onAllow: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(why, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        if (granted) Text("Allowed", style = MaterialTheme.typography.labelMedium, color = Tone.textDim)
        else PrimaryButton("Allow", Modifier.semantics { contentDescription = "Allow $title" }, onClick = onAllow)
    }
}
