package com.eqv.visualizer.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eqv.visualizer.BuildConfig
import com.eqv.visualizer.R
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.media.MediaMonitor
import com.eqv.visualizer.media.NowPlayingListener
import com.eqv.visualizer.service.DeviceSignals
import com.eqv.visualizer.service.VisualizerService
import com.eqv.visualizer.settings.AudioSourceMode
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.FilterStyle
import com.eqv.visualizer.settings.Look
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.settings.ThemeMode
import com.eqv.visualizer.ui.theme.Backdrop
import com.eqv.visualizer.ui.theme.Tone
import com.eqv.visualizer.ui.theme.backdropSource
import com.eqv.visualizer.ui.theme.candy
import com.eqv.visualizer.ui.theme.glassOver
import com.eqv.visualizer.ui.theme.pageBackground
import com.eqv.visualizer.ui.theme.rememberBackdrop

data class PermState(
    val overlay: Boolean,
    val mic: Boolean,
    val notifications: Boolean,
    val listener: Boolean,
    val usage: Boolean,
    val batteryUnrestricted: Boolean,
) {
    val essentialsOk: Boolean get() = overlay && mic
}

fun readPerms(ctx: Context) = PermState(
    overlay = Settings.canDrawOverlays(ctx),
    mic = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
    notifications = ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    listener = NowPlayingListener.isEnabled(ctx),
    usage = DeviceSignals.hasUsageAccess(ctx),
    batteryUnrestricted = ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true,
)

/** Permission state, re-read every time the app resumes (user returns from Settings). */
@Composable
fun rememberPerms(): PermState {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return remember(tick) { readPerms(ctx) }
}

/**
 * Home: your presets as a stack of glass sleeves. Swipe to flip through them (the front one is
 * switched on), tap the front one to edit it. The first-run [tour] plays right on this page.
 */
@Composable
fun HomeScreen(go: (Screen) -> Unit, tour: Tour) {
    val ctx = LocalContext.current
    val repo = remember { SettingsRepository.get(ctx) }
    val s by repo.state.collectAsStateWithLifecycle()
    val service by RuntimeState.service.collectAsStateWithLifecycle()
    val media by MediaMonitor.state.collectAsStateWithLifecycle()
    val perms = rememberPerms()
    val backdrop = rememberBackdrop()

    val presets = remember(s.userPresets, s.presetEdits) { PresetOps.allPresets(s) }
    val active = presets.indexOfFirst { it.id == s.activePresetId }.coerceAtLeast(0)
    var shown by remember { mutableIntStateOf(active) }
    val front = presets[shown.coerceIn(presets.indices)]

    fun toggle() {
        if (s.enabled) {
            RuntimeState.stopTests()
            VisualizerService.stop(ctx)
        } else if (!perms.overlay) {
            // The tour's card asks for it right here.
            if (tour.step == null) go(Screen.PERMISSIONS)
        } else {
            // First time on: show something moving even in silence.
            if (tour.step == TourStep.ON && tour.needsDemo(ctx, perms, s.behavior.audioSource)) tour.playDemo()
            VisualizerService.start(ctx)
        }
    }

    val top = media.top
    val status = when {
        service.mode != ServiceMode.OFF && service.pausedReason == null && top != null && top.playing -> listOfNotNull(top.title, top.artist).joinToString(" · ").ifBlank { top.packageName }
        else -> statusLine(service.mode, service.pausedReason, s.behavior.autoStart)
    }

    BoxWithConstraints(Modifier.fillMaxSize().pageBackground()) {
        val wide = maxWidth > maxHeight
        val step = tour.step
        val notice = if (step == null) homeNotice(perms, service.needsAudioResume, s.behavior.audioSource) else null
        // The step about the power button puts its card under it, clear of visuals at the bottom.
        val cardOnTop = step == TourStep.ON && !wide
        val cardBelow = step != null && !cardOnTop
        var belowPx by remember { mutableIntStateOf(0) }
        val below = with(LocalDensity.current) { belowPx.toDp() }
        val stackBottom by animateDpAsState(
            when {
                wide -> 28.dp
                cardBelow && belowPx > 0 -> below + 14.dp
                notice != null -> PANELS_HEIGHT + NOTICE_HEIGHT
                else -> PANELS_HEIGHT
            },
            label = "stack",
        )
        SleeveStack(
            presets = presets,
            active = active,
            onShown = { shown = it },
            onPick = { i -> if (presets[i].id != s.activePresetId) repo.update { PresetOps.apply(it, presets[i].id) } },
            onOpen = { if (step == null) go(Screen.LAYERS) },
            contentPadding = WindowInsets.systemBars.asPaddingValues(),
            reservedTop = if (wide) 8.dp else 72.dp,
            reservedBottom = stackBottom,
            reservedEnd = if (wide) WIDE_PANEL else 0.dp,
            modifier = Modifier.fillMaxSize().backdropSource(backdrop),
        )

        Row(
            Modifier.fillMaxWidth().systemBarsPadding().padding(start = 26.dp, end = 20.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("EQV", style = MaterialTheme.typography.displayMedium)
                Text(status, style = MaterialTheme.typography.labelMedium, color = Tone.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.asleep(step != null)) { RoundGlass(backdrop, "Create a preset", onClick = { go(Screen.CRAFT) }) { PlusIcon(Tone.text) } }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.asleep(step != null && step != TourStep.ON).beckon(step == TourStep.ON && !s.enabled && perms.overlay)) {
                PowerButton(backdrop, s.enabled, status, ::toggle)
            }
        }

        val card: @Composable () -> Unit = {
            TourCard(
                tour, perms, service, s, this.maxHeight * 0.62f,
                onSetup = { go(Screen.PERMISSIONS) },
                // Smoked: on small phones the card sits over bright sleeves and has to stay readable.
                modifier = Modifier.glassOver(backdrop, 28.dp, blur = 26.dp).background(Tone.bg.copy(alpha = 0.55f)),
            )
        }
        if (cardOnTop) Box(Modifier.systemBarsPadding().padding(start = 16.dp, end = 16.dp, top = 84.dp)) { card() }

        Column(
            Modifier
                .align(if (wide) Alignment.BottomEnd else Alignment.BottomCenter)
                .then(if (wide) Modifier.width(WIDE_PANEL) else Modifier.fillMaxWidth())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                .onSizeChanged { belowPx = it.height },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (notice != null) {
                NoticePanel(
                    backdrop, notice,
                    onAction = {
                        when (notice) {
                            HomeNotice.SETUP_OVERLAY, HomeNotice.SETUP_MIC, HomeNotice.SETUP_LISTENER -> go(Screen.PERMISSIONS)
                            HomeNotice.RESUME -> VisualizerService.start(ctx)
                        }
                    },
                )
            }
            if (cardBelow) card() else Row(
                Modifier.asleep(cardOnTop).fillMaxWidth().glassOver(backdrop, 28.dp).clickable(onClickLabel = "All presets") { go(Screen.PRESETS) }
                    .heightIn(min = 82.dp).padding(start = 22.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Row {
                        Text(front.name, Modifier.weight(1f, fill = false).alignByBaseline(), style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${shown + 1} of ${presets.size}", Modifier.alignByBaseline().padding(start = 10.dp),
                            style = MaterialTheme.typography.labelMedium, color = Tone.textDim, maxLines = 1,
                        )
                    }
                    Text(
                        (if (PresetOps.isEdited(s, front.id)) "Edited · " else "") + (BuiltInPresets.groupOf(front.id) ?: "Mine") + " · " + layersSummary(front.look),
                        style = MaterialTheme.typography.labelMedium, color = Tone.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Tone.groove).clickable { go(Screen.PRESETS) }
                        .semantics { contentDescription = "All presets" },
                    contentAlignment = Alignment.Center,
                ) { GridIcon(Tone.text) }
                Spacer(Modifier.width(10.dp))
                PrimaryButton("Edit") { go(Screen.LAYERS) }
            }
            if (!cardBelow) {
                Row(Modifier.asleep(cardOnTop).fillMaxWidth().glassOver(backdrop, 26.dp).height(70.dp), verticalAlignment = Alignment.CenterVertically) {
                    DockItem("Presets", true, { SleevesIcon(it) }) {}
                    DockItem("Room", false, { RoomIcon(it) }) { go(Screen.ROOM) }
                    DockItem("Test lab", false, { LabIcon(it) }) { go(Screen.LAB) }
                    DockItem("Settings", false, { SettingsIcon(it) }) { go(Screen.SETTINGS) }
                }
            }
        }
    }
}

/** Height of the two panels at the bottom plus their gaps. */
private val PANELS_HEIGHT = 178.dp
private val NOTICE_HEIGHT = 76.dp
private val WIDE_PANEL = 400.dp

/** The one thing home asks for, most important first. */
private enum class HomeNotice(val text: String, val action: String) {
    SETUP_OVERLAY("Let EQV draw over other apps, so the visuals can appear everywhere.", "Set up"),
    SETUP_MIC("Allow the microphone. Android needs it for the system audio visualizer.", "Set up"),
    SETUP_LISTENER("Allow notification access, so EQV starts with your music.", "Set up"),
    RESUME("Android restarted EQV without microphone access.", "Resume"),
}

private fun homeNotice(p: PermState, needsResume: Boolean, source: AudioSourceMode): HomeNotice? = when {
    needsResume -> HomeNotice.RESUME
    !p.overlay -> HomeNotice.SETUP_OVERLAY
    !p.mic && source != AudioSourceMode.NONE -> HomeNotice.SETUP_MIC
    !p.listener -> HomeNotice.SETUP_LISTENER
    else -> null
}

@Composable
private fun NoticePanel(b: Backdrop, n: HomeNotice, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glassOver(b, 24.dp).padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(n.text, style = MaterialTheme.typography.bodySmall, color = Tone.text, modifier = Modifier.weight(1f).padding(end = 10.dp))
        GhostButton(n.action, onClick = onAction)
    }
}

@Composable
private fun RoundGlass(b: Backdrop, label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier.size(48.dp).glassOver(b, 24.dp).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

@Composable
private fun PowerButton(b: Backdrop, on: Boolean, status: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp)
            .then(if (on) Modifier.candy(Tone.accent, 24.dp) else Modifier.glassOver(b, 24.dp))
            .toggleable(on, role = Role.Switch) { onClick() }
            .semantics {
                contentDescription = "Visualizer"
                stateDescription = status
            },
        contentAlignment = Alignment.Center,
    ) { PowerIcon(if (on) Color.White else Tone.text) }
}

@Composable
private fun RowScope.DockItem(label: String, here: Boolean, icon: @Composable (Color) -> Unit, onClick: () -> Unit) {
    val color = if (here) Tone.text else Tone.textDim
    Column(
        Modifier.weight(1f).fillMaxHeight().selectable(here, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(color)
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** Everything that isn't about one preset. */
@Composable
fun SettingsScreen(go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { SettingsRepository.get(ctx) }
    val s by repo.state.collectAsStateWithLifecycle()
    val perms = rememberPerms()
    var fonts by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Group("Look of the app") {
            ChoiceRow(null, ThemeMode.entries, s.theme, {
                when (it) {
                    ThemeMode.AUTO -> "Like the phone"
                    ThemeMode.DARK -> "Dark"
                    ThemeMode.DAY -> "Day"
                }
            }) { v -> repo.update { it.copy(theme = v) } }
        }
        Group("Visualizer") {
            NavRow("Audio source", value = sourceName(s.behavior.audioSource)) { go(Screen.AUDIO) }
            NavRow("Behavior", "Auto-start, hiding, pauses, sync") { go(Screen.BEHAVIOR) }
            NavRow("Haptics", value = if (s.haptics.enabled) "On" else "Off") { go(Screen.HAPTICS) }
            NavRow("Performance") { go(Screen.PERFORMANCE) }
            NavRow("Setup", value = if (perms.essentialsOk && perms.listener) "Done" else "To do") { go(Screen.PERMISSIONS) }
            if (s.debug.showPanel) NavRow("Debug") { go(Screen.DEBUG) }
        }
        Group("Help") {
            NavRow("Guides", "The tour, and how every page and setting works") { go(Screen.GUIDES) }
            NavRow("Font license", "Big Shoulders, SIL Open Font License 1.1") { fonts = true }
        }
        Text(
            "EQV ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = Tone.textFaint,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
        )
    }
    if (fonts) {
        val text = remember { ctx.resources.openRawResource(R.raw.ofl_big_shoulders).bufferedReader().use { it.readText() } }
        AlertDialog(
            onDismissRequest = { fonts = false },
            containerColor = Tone.surface,
            title = { Text("Font license", style = MaterialTheme.typography.headlineSmall) },
            text = { Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { fonts = false }) { Text("Close", style = MaterialTheme.typography.labelLarge, color = Tone.accentText) } },
        )
    }
}

private fun layersSummary(l: Look): String = listOfNotNull(
    "Edge".takeIf { l.edge.enabled },
    "Bars".takeIf { l.bars.enabled },
    "Ring".takeIf { l.radial.enabled },
    "Wave".takeIf { l.wave.enabled },
    "Pulse".takeIf { l.pulse.enabled },
    filterLabel(l.filter.style).takeIf { l.filter.enabled },
).joinToString(", ").ifEmpty { "Empty" }

fun filterLabel(st: FilterStyle) = when (st) {
    FilterStyle.CRT -> "CRT"
    FilterStyle.VHS -> "VHS"
    FilterStyle.FILM -> "Film"
    FilterStyle.NIGHT_VISION -> "Night vision"
    FilterStyle.POCKET_LCD -> "Pocket LCD"
    FilterStyle.DOT_MATRIX -> "Dot matrix"
    FilterStyle.GLITCH -> "Glitch"
    FilterStyle.CUSTOM -> "Custom"
}

fun statusLine(mode: ServiceMode, reason: String?, autoStart: Boolean): String = when (mode) {
    ServiceMode.OFF -> "Off"
    ServiceMode.ARMED -> reason ?: if (autoStart) "Armed · waiting for music" else "Armed"
    ServiceMode.ACTIVE -> reason?.let { "Active · hidden ($it)" } ?: "Active"
}

fun sourceName(m: AudioSourceMode) = when (m) {
    AudioSourceMode.AUTO -> "Automatic"
    AudioSourceMode.VISUALIZER -> "Phone media"
    AudioSourceMode.PLAYBACK_CAPTURE -> "HQ capture"
    AudioSourceMode.MIC -> "Microphone"
    AudioSourceMode.DEMO -> "Demo"
    AudioSourceMode.BOTH -> "Both"
    AudioSourceMode.NONE -> "None"
}

/** The ones everyone gets to pick from; the rest are under More in Audio source. */
val mainSources = listOf(AudioSourceMode.AUTO, AudioSourceMode.VISUALIZER, AudioSourceMode.MIC, AudioSourceMode.BOTH, AudioSourceMode.NONE)

fun sourceHint(m: AudioSourceMode) = when (m) {
    AudioSourceMode.AUTO -> "Best choice. Phone media, and the microphone if that stays silent."
    AudioSourceMode.VISUALIZER -> "Only what your phone plays, from any app."
    AudioSourceMode.PLAYBACK_CAPTURE -> "Full quality. Asks each time; Spotify blocks it."
    AudioSourceMode.MIC -> "The room around you. Listens the whole time EQV is on."
    AudioSourceMode.DEMO -> "A built-in beat, no music needed."
    AudioSourceMode.BOTH -> "Phone and room together. Listens the whole time EQV is on."
    AudioSourceMode.NONE -> "EQV doesn't listen. The shapes move calmly by themselves."
}

// ============================================================================ setup

/** Opens the right system dialog or settings page for each permission. */
class PermAsk(
    val overlay: () -> Unit, val mic: () -> Unit, val notifications: () -> Unit, val listener: () -> Unit,
    val usage: () -> Unit, val battery: () -> Unit, val appInfo: () -> Unit,
)

@Composable
fun rememberPermAsk(): PermAsk {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    fun open(intent: Intent) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    val pkg = Uri.parse("package:${ctx.packageName}")
    return PermAsk(
        overlay = { open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg)) },
        mic = { launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
        notifications = { launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) },
        listener = {
            val component = ComponentName(ctx, NowPlayingListener::class.java).flattenToString()
            open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component))
        },
        usage = { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
        battery = { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
        appInfo = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)) },
    )
}

@Composable
fun PermissionsScreen() {
    val perms = rememberPerms()
    val ask = rememberPermAsk()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Hint("Each permission says why it's needed. Nothing leaves your phone.")
        Group("Needed") {
            PermRow("Display over other apps", "Draws the visuals on top of every app. Touches pass through.", perms.overlay, ask.overlay)
            PermRow("Microphone", "Android requires it for the system audio visualizer. EQV never records you.", perms.mic, ask.mic)
            PermRow("Notifications", "The on/off and preset switch in the notification.", perms.notifications, ask.notifications)
            PermRow("Notification access", "Sees what's playing: starts with your music, album colors.", perms.listener, ask.listener)
        }
        if (!perms.overlay || !perms.mic || !perms.listener) {
            Group("Android says \"restricted setting\"?") {
                Text(
                    "Apps installed from a browser need one extra step:\n" +
                        "1. Tap Allow once (Android refuses).\n" +
                        "2. App info → ⋮ top right → Allow restricted settings.\n" +
                        "3. Come back and tap Allow again.\n" +
                        "Microphone won't ask any more? App info → Permissions → Microphone.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
                Row(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    GhostButton("Open app info", onClick = ask.appInfo)
                }
            }
        }
        Group("Optional") {
            PermRow("Usage access", "Only for hiding EQV in chosen apps.", perms.usage, ask.usage)
            PermRow("Battery: unrestricted", "Keeps auto-start instant. Some phones stop background apps early.", perms.batteryUnrestricted, ask.battery)
        }
        Group("Quick Settings tiles") {
            Hint("Pull down Quick Settings → pencil → drag in \"EQV\" and \"EQV preset\".")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermRow(title: String, why: String, granted: Boolean, onGrant: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(why, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        if (granted) Text("✓", style = MaterialTheme.typography.titleMedium, color = Tone.textDim)
        else PrimaryButton("Allow", onClick = onGrant)
    }
}
