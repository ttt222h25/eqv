package com.eqv.visualizer.ui

import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
import com.eqv.visualizer.SourceKind
import com.eqv.visualizer.settings.AppSettings
import com.eqv.visualizer.settings.AudioSourceMode
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.Craft
import com.eqv.visualizer.settings.Look
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.PulseStyle
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.ui.theme.Tone
import com.eqv.visualizer.ui.theme.candy
import com.eqv.visualizer.ui.theme.pageBackground
import kotlinx.coroutines.delay

/*
 * The first-run tour: one question per screen, and at the end you have made your own EQV and
 * switched it on. The first and last steps run on the real home screen, the ones in between on
 * [TourPage] with a big live preview. Every step can be passed or skipped.
 */

enum class TourStep(val onOwnPage: Boolean = false, val making: Boolean = false) {
    WELCOME,
    ALLOW,
    SOUND(onOwnPage = true),
    START(onOwnPage = true, making = true),
    SHAPE(onOwnPage = true, making = true),
    COLOR(onOwnPage = true, making = true),
    MOVE(onOwnPage = true, making = true),
    NAME(onOwnPage = true, making = true),
    ON,
}

@Stable
class Tour(state: MutableState<TourStep?>, private val repo: SettingsRepository) {
    var step by state
        private set

    /** The demo beat is playing because of the tour, so the tour must stop it. */
    private var startedDemo = false

    fun goTo(to: TourStep) {
        if (!to.making) stopDemo()
        // From here on you work on a draft; the preset that was on stays as it is.
        if (to == TourStep.START) repo.update { PresetOps.startDraft(it) }
        step = to
    }

    fun next() {
        val s = step ?: return
        if (s == TourStep.ON) end() else goTo(TourStep.entries[s.ordinal + 1])
    }

    fun back() {
        when (val s = step) {
            null, TourStep.WELCOME -> {}
            // Your EQV is saved: going back would only make it twice.
            TourStep.ON -> end()
            else -> goTo(TourStep.entries[s.ordinal - 1])
        }
    }

    /** Changes the draft, also if something else managed to switch the preset meanwhile. */
    fun edit(t: (Look) -> Look) = repo.update { s -> PresetOps.startDraft(s).let { it.copy(look = t(it.look)) } }

    fun save(name: String) {
        repo.update { PresetOps.saveAsNew(it, name.trim()) }
        next()
    }

    /** Finished or skipped: a draft that wasn't saved is dropped. */
    fun end() {
        stopDemo()
        step = null
        repo.update { PresetOps.dropDraft(it).copy(onboardingDone = true) }
    }

    /** Nothing would move by itself: no music, and a source that needs some. */
    fun needsDemo(ctx: Context, perms: PermState, source: AudioSourceMode): Boolean = when (source) {
        AudioSourceMode.NONE, AudioSourceMode.DEMO -> false
        // On the last step the microphone should show what it really hears.
        AudioSourceMode.MIC, AudioSourceMode.BOTH -> !perms.mic || step != TourStep.ON && !musicPlaying(ctx)
        else -> !perms.mic || !musicPlaying(ctx)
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

/** The card for the steps on the home screen. */
@Composable
fun TourCard(
    tour: Tour, perms: PermState, service: ServiceStatus, s: AppSettings, maxHeight: Dp, onSetup: () -> Unit, modifier: Modifier = Modifier,
) {
    val step = tour.step ?: return
    val ask = rememberPermAsk()
    when (step) {
        TourStep.WELCOME -> TourPanel(
            tour, modifier, maxHeight, if (s.userPresets.isEmpty()) "Make your first EQV" else "Make a new EQV",
            "EQV draws moving shapes on top of any app. Build your own now, one small choice at a time.",
        ) { PrimaryButton("Start", onClick = tour::next) }

        TourStep.ALLOW -> TourPanel(
            tour, modifier, maxHeight, if (perms.essentialsOk) "Both allowed" else "Two things to allow", null,
            extra = {
                AllowRow("Display over other apps", "So the visuals can sit on top of Spotify, YouTube and the rest.", perms.overlay, ask.overlay)
                AllowRow("Microphone", "Android asks for this to read any sound, even the phone's own. EQV never records you.", perms.mic, ask.mic)
            },
        ) {
            if (perms.essentialsOk) PrimaryButton("Next", onClick = tour::next) else {
                GhostButton("Android says no?", onClick = onSetup)
                GhostButton("Not now", onClick = tour::next)
            }
        }

        TourStep.ON -> OnStep(tour, perms, service, s, maxHeight, ask, modifier)
        else -> {}
    }
}

@Composable
private fun OnStep(tour: Tour, perms: PermState, service: ServiceStatus, s: AppSettings, maxHeight: Dp, ask: PermAsk, modifier: Modifier) {
    val ctx = LocalContext.current
    val demo by RuntimeState.demoOverride.collectAsStateWithLifecycle()
    var music by remember { mutableStateOf(musicPlaying(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(800)
            music = musicPlaying(ctx)
        }
    }
    val source = s.behavior.audioSource
    val reason = service.pausedReason
    val name = PresetOps.find(s, s.activePresetId)?.name ?: "Your EQV"
    val later = "To change it, tap the glass in front. To try others, swipe down."
    @Composable
    fun panel(title: String, text: String, buttons: @Composable () -> Unit = { PrimaryButton("Finish", onClick = tour::end) }) =
        TourPanel(tour, modifier, maxHeight, title, text, buttons = buttons)
    when {
        !perms.overlay -> panel("One thing is missing", "$name is saved, but EQV isn't allowed to draw over other apps yet, so it has nowhere to show.") {
            GhostButton("Not now", onClick = tour::end)
            PrimaryButton("Allow", onClick = ask.overlay)
        }
        !s.enabled -> panel("Now switch it on", "$name is saved. Tap the ringed power button at the top.") { GhostButton("Not now", onClick = tour::end) }
        service.mode != ServiceMode.OFF && reason != null -> panel("On, but out of sight", "What's keeping it away right now: $reason.")
        demo -> panel("$name is on", "This is a demo beat. After this it follows real sound. $later")
        source == AudioSourceMode.NONE -> panel("$name is on", "It moves by itself, without listening. $later")
        !perms.mic -> panel("$name is on", "Without the microphone permission it can't hear anything. The demo beat still works.") {
            GhostButton("Play a demo beat", onClick = tour::playDemo)
            PrimaryButton("Finish", onClick = tour::end)
        }
        source == AudioSourceMode.MIC || source == AudioSourceMode.BOTH && !music ->
            panel("$name is on", "It's listening to the room. Clap, talk or play something. $later")
        music -> panel("$name is on", "It's moving with your music, and stays on when you switch apps. $later")
        else -> panel("$name is on", "It's waiting for music. $later") {
            GhostButton("Play a demo beat", onClick = tour::playDemo)
            PrimaryButton("Finish", onClick = tour::end)
        }
    }
}

/** Looks to start from: a few that differ as much as possible. */
private val STARTERS = listOf("nothing", "minimal", "halo", "ocean", "sunset", "disco", "club", "datenight")

/** One question with a big live preview above it (beside it when the phone lies sideways). */
@Composable
fun TourPage(tour: Tour, s: AppSettings) {
    val step = tour.step ?: return
    val ctx = LocalContext.current
    val perms = rememberPerms()
    var name by rememberSaveable { mutableStateOf("") }
    val demo by RuntimeState.demoOverride.collectAsStateWithLifecycle()
    val engine by RuntimeState.engine.collectAsStateWithLifecycle()
    EngineWhileStarted("tour")
    // Again after coming back to the app, which stops every demo when you leave.
    LifecycleStartEffect(step, perms) {
        if (step.making && tour.needsDemo(ctx, perms, s.behavior.audioSource)) tour.playDemo()
        onStopOrDispose {}
    }

    BoxWithConstraints(Modifier.fillMaxSize().pageBackground().systemBarsPadding().imePadding()) {
        // Not from the size: an open keyboard makes an upright phone wider than tall.
        val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val most = maxHeight * if (wide) 1f else 0.48f
        val preview: @Composable (Modifier) -> Unit = { m ->
            Column(m, Arrangement.Center, Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f, fill = false), Alignment.Center) { PreviewSurface() }
                Text(
                    when {
                        demo -> "Playing a demo beat"
                        s.behavior.audioSource == AudioSourceMode.NONE -> "Moving by itself"
                        engine.active == SourceKind.NONE -> "Not hearing anything yet"
                        else -> "Hearing: ${engine.active.label}"
                    },
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = Tone.textDim,
                )
            }
        }
        Row(Modifier.fillMaxSize()) {
            if (wide) preview(Modifier.weight(0.42f).fillMaxHeight().padding(start = 16.dp, top = 12.dp, bottom = 12.dp))
            Column(Modifier.weight(0.58f).fillMaxHeight()) {
                StepRow(tour, Modifier.padding(start = 24.dp, end = 12.dp))
                if (!wide) preview(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp))
                Column(Modifier.then(if (wide) Modifier.weight(1f) else Modifier.heightIn(max = most)).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                    val (title, text) = question(step)
                    Column(Modifier.padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(title, style = MaterialTheme.typography.headlineMedium)
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tone.textDim)
                    }
                    Spacer(Modifier.height(10.dp))
                    when (step) {
                        TourStep.SOUND -> SoundQuestion(s, perms)
                        TourStep.START -> StartQuestion(tour, s.look)
                        TourStep.SHAPE -> ShapeQuestion(tour, s.look)
                        TourStep.COLOR -> Choices { for (p in Craft.palettes) PaletteChip(p, p == Craft.paletteOf(s.look)) { tour.edit { Craft.applyPalette(it, p) } } }
                        TourStep.MOVE -> for (f in Craft.feels) RadioRow(f.name, feelHint(f), f == Craft.feelOf(s.look.motion)) { tour.edit { Craft.applyFeel(it, f) } }
                        TourStep.NAME -> NameQuestion(s, name) { name = it }
                        else -> {}
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    GhostButton("Back", onClick = tour::back)
                    if (step == TourStep.NAME) PrimaryButton("Save my EQV") { tour.save(name.ifBlank { defaultName(s) }) }
                    else PrimaryButton("Next", onClick = tour::next)
                }
            }
        }
    }
}

private fun question(step: TourStep): Pair<String, String> = when (step) {
    TourStep.SOUND -> "What should it listen to?" to "You can change this any time in Settings."
    TourStep.START -> "Pick a starting look" to "Whichever is closest. You change it in the next steps."
    TourStep.SHAPE -> "Which shapes?" to "Tap to add or remove. Mix as many as you like."
    TourStep.COLOR -> "Which colors?" to "Album art takes them from the song's cover."
    TourStep.MOVE -> "How should it move?" to "Watch the preview while you try them."
    else -> "Give it a name" to "It becomes the first glass on your home screen."
}

@Composable
private fun SoundQuestion(s: AppSettings, perms: PermState) {
    val ctx = LocalContext.current
    val repo = remember { SettingsRepository.get(ctx) }
    val ask = rememberPermAsk()
    val source = s.behavior.audioSource
    for (m in mainSources) RadioRow(sourceName(m), sourceHint(m), source == m) {
        repo.update { it.copy(behavior = it.behavior.copy(audioSource = m)) }
    }
    if (!perms.mic && source != AudioSourceMode.NONE) {
        Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp)) {
            AllowRow("Microphone", "Every choice except None needs this permission.", false, ask.mic)
        }
    }
}

@Composable
private fun StartQuestion(tour: Tour, look: Look) {
    val ctx = LocalContext.current
    val starters = remember { STARTERS.mapNotNull { BuiltInPresets.byId("builtin.$it") } }
    val sleeves = remember { SleeveArt.forPresets(starters) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
        starters.forEachIndexed { i, p ->
            val on = look == p.look
            Column(
                Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) Tone.picked else Tone.groove)
                    .border(1.2.dp, if (on) Tone.rim else Color.Transparent, RoundedCornerShape(20.dp))
                    .selectable(on, role = Role.RadioButton) { tour.edit { p.look } }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(SleeveArt.image(ctx, sleeves[i], Tone.dark), null, Modifier.size(104.dp))
                Text(p.name, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ShapeQuestion(tour: Tour, look: Look) {
    val pulse = look.pulse.enabled && look.pulse.style == PulseStyle.RING
    val shapes = listOf<Triple<String, Boolean, (Look, Boolean) -> Look>>(
        Triple("Bars", look.bars.enabled) { l, v -> l.copy(bars = l.bars.copy(enabled = v)) },
        Triple("Ring", look.radial.enabled) { l, v -> l.copy(radial = l.radial.copy(enabled = v)) },
        Triple("Wave", look.wave.enabled) { l, v -> l.copy(wave = l.wave.copy(enabled = v)) },
        Triple("Edge glow", look.edge.enabled) { l, v -> l.copy(edge = l.edge.copy(enabled = v)) },
        Triple("Beat ring", pulse) { l, v -> l.copy(pulse = l.pulse.copy(enabled = v, style = PulseStyle.RING)) },
    )
    // Beat ring only shows on beats, so it can't be the only one.
    val steady = shapes.dropLast(1).count { it.second }
    Choices {
        for ((label, on, set) in shapes) {
            // The last one stays: an empty EQV shows nothing.
            val last = on && steady == 1 && label != "Beat ring"
            Box(
                Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Tone.picked else Tone.groove)
                    .border(1.2.dp, if (on) Tone.rim else Color.Transparent, RoundedCornerShape(18.dp))
                    .toggleable(on, enabled = !last, role = Role.Checkbox) { v -> tour.edit { set(it, v) } }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, style = MaterialTheme.typography.titleMedium, color = if (on) Tone.text else Tone.textDim) }
        }
    }
}

@Composable
private fun NameQuestion(s: AppSettings, name: String, onName: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(MAX_NAME)) },
        singleLine = true,
        label = { Text("Name") },
        placeholder = { Text(defaultName(s)) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Tone.text, unfocusedBorderColor = Tone.line,
            focusedLabelColor = Tone.text, unfocusedLabelColor = Tone.textDim, cursorColor = Tone.accent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    )
}

private fun defaultName(s: AppSettings) = if (s.userPresets.isEmpty()) "My first EQV" else "My EQV"

private fun feelHint(f: Craft.Feel) = when (f.name) {
    "Snappy" -> "Jumps and drops fast."
    "Punchy" -> "Hits hard, falls quickly."
    "Smooth" -> "Calm and flowing."
    else -> "Slow and floating."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(content: @Composable () -> Unit) = FlowRow(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
) { content() }

/** Where you are, and the way out. */
@Composable
private fun StepRow(tour: Tour, modifier: Modifier = Modifier) {
    val step = tour.step ?: return
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).semantics { contentDescription = "Step ${step.ordinal + 1} of ${TourStep.entries.size}" },
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            for (s in TourStep.entries) {
                if (s == step) Box(Modifier.size(22.dp, 8.dp).candy(Tone.accent, 4.dp))
                else Box(Modifier.size(8.dp).clip(CircleShape).background(if (s < step) Tone.textDim else Tone.line))
            }
        }
        if (step != TourStep.ON) {
            Box(
                Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = tour::end).heightIn(min = 48.dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Skip tour", style = MaterialTheme.typography.labelMedium, color = Tone.textDim) }
        }
    }
}

@Composable
private fun TourPanel(
    tour: Tour, modifier: Modifier, maxHeight: Dp, title: String, text: String?,
    extra: (@Composable () -> Unit)? = null,
    buttons: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().heightIn(max = maxHeight).padding(start = 22.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) {
        StepRow(tour)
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
