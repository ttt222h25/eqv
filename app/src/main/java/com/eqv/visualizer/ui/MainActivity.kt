package com.eqv.visualizer.ui

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.settings.Craft
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.ui.theme.EqvTheme
import com.eqv.visualizer.ui.theme.Tone
import com.eqv.visualizer.ui.theme.glass
import com.eqv.visualizer.ui.theme.pageBackground

enum class Screen(val title: String, val preview: Boolean = true) {
    HOME("EQV"),
    LAYERS("Visuals"),
    FILTER("Filter"),
    MOTION("Motion"),
    BEAT("Beat"),
    HAPTICS("Haptics"),
    THUMP("Shake"),
    BEHAVIOR("Behavior", preview = false),
    AUDIO("Audio source", preview = false),
    PERFORMANCE("Performance"),
    PRESETS("Presets"),
    LAB("Test lab", preview = false),
    CRAFT("Create"),
    DEBUG("Debug", preview = false),
    PERMISSIONS("Setup", preview = false),
    ROOM("Room", preview = false),
    GUIDES("Guides", preview = false),
    SETTINGS("Settings", preview = false),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { EqvTheme { App() } }
    }

    override fun onStop() {
        super.onStop()
        // Demo and Test lab audio are for tuning in the app; keep them only when testing the
        // overlay on the real screen.
        if (!RuntimeState.testOverlay.value) RuntimeState.stopTests()
    }
}

@Composable
fun App(start: Screen = Screen.HOME) {
    val ctx = LocalContext.current
    val repo = remember { SettingsRepository.get(ctx) }
    val ready by repo.ready.collectAsStateWithLifecycle()
    val settings by repo.state.collectAsStateWithLifecycle()
    val stack = remember { mutableStateListOf(Screen.HOME).apply { if (start != Screen.HOME) add(start) } }
    val screen = stack.last()
    val go: (Screen) -> Unit = { stack.add(it) }
    val tourStep = rememberSaveable { mutableStateOf<TourStep?>(null) }
    val tour = remember { Tour(tourStep, repo) }
    val back: () -> Unit = {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    // Only once the saved settings are in: until then everyone looks new.
    LaunchedEffect(ready, settings.onboardingDone) {
        if (!ready) return@LaunchedEffect
        // Android closed the app halfway: the half-made EQV is gone, so start making it again.
        if (tour.step?.making == true && settings.activePresetId != Craft.DRAFT_ID) tour.goTo(TourStep.START)
        if (!settings.onboardingDone && tour.step == null && stack.size == 1) tour.goTo(TourStep.WELCOME)
    }
    var guideOpen by remember { mutableStateOf<Guide?>(null) }
    BackHandler(enabled = stack.size > 1) { back() }
    BackHandler(enabled = stack.size == 1 && tour.step != null && tour.step != TourStep.WELCOME) { tour.back() }

    // The room is the visuals full screen: no header, no bars.
    if (screen == Screen.ROOM) {
        RoomScreen(onExit = back, onHelp = { guideOpen = Guides.room })
        guideOpen?.let { g -> GuideDialog(g) { guideOpen = null } }
        return
    }

    if (screen == Screen.HOME && tour.step?.onOwnPage == true) {
        TourPage(tour, settings)
        return
    }

    // Home draws edge to edge and has its own header.
    if (screen == Screen.HOME) {
        HomeScreen(go, tour)
        return
    }

    val guide = Guides.forScreen(screen)
    BoxWithConstraints(Modifier.fillMaxSize().pageBackground().systemBarsPadding().imePadding()) {
        // The preview is what these pages are about: as big as leaves room for the controls.
        // Not from the size: an open keyboard makes an upright phone wider than tall.
        val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val previewHeight = maxHeight * 0.42f
        Row(Modifier.fillMaxSize()) {
            if (wide && screen.preview) LivePreviewBeside(Modifier.weight(0.7f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Header(screen, onBack = back, onHelp = guide?.let { g -> { guideOpen = g } })
                if (!wide && screen.preview) LivePreview(previewHeight)
                // Create has its own tips per step; every other page offers its guide once.
                if (guide != null && screen != Screen.CRAFT && tour.step == null) GuideBanner(guide) { guideOpen = guide }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (screen) {
                        Screen.HOME, Screen.ROOM -> {}
                        Screen.SETTINGS -> SettingsScreen(go)
                        Screen.LAYERS -> LayersScreen(go)
                        Screen.FILTER -> FilterScreen()
                        Screen.MOTION -> MotionScreen()
                        Screen.BEAT -> BeatScreen()
                        Screen.HAPTICS -> HapticsScreen()
                        Screen.THUMP -> ThumpScreen()
                        Screen.BEHAVIOR -> BehaviorScreen(go)
                        Screen.AUDIO -> AudioScreen()
                        Screen.PERFORMANCE -> PerformanceScreen()
                        Screen.PRESETS -> PresetsScreen(go)
                        Screen.LAB -> TestLabScreen(go)
                        Screen.CRAFT -> CraftScreen(onDone = back)
                        Screen.DEBUG -> DebugScreen()
                        Screen.PERMISSIONS -> PermissionsScreen()
                        Screen.GUIDES -> GuidesScreen(
                            onTour = {
                                stack.removeRange(1, stack.size)
                                tour.goTo(TourStep.WELCOME)
                            },
                        )
                    }
                }
            }
        }
    }
    guideOpen?.let { g -> GuideDialog(g) { guideOpen = null } }
}

@Composable
private fun Header(screen: Screen, onBack: () -> Unit, onHelp: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).glass(23.dp).clickable(onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { BackIcon(Tone.text) }
        Spacer(Modifier.width(14.dp))
        Text(screen.title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, modifier = Modifier.weight(1f))
        if (onHelp != null) HelpButton(onHelp)
    }
}
