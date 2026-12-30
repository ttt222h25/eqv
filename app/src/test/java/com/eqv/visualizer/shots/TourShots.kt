package com.eqv.visualizer.shots

import android.Manifest
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
import com.eqv.visualizer.audio.AudioEngine
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.render.VisualizerView
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.settings.ThemeMode
import com.eqv.visualizer.ui.App
import com.eqv.visualizer.ui.MainActivity
import com.eqv.visualizer.ui.theme.EqvTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import java.io.File

/** Every step of the first-run tour. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ShotApp::class)
class TourShots {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @After
    fun stop() {
        RuntimeState.stopTests()
        RuntimeState.service.value = ServiceStatus()
    }

    private fun settle(ms: Long = 1700) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        settle()
    }

    private fun walk(name: String, theme: ThemeMode, fontScale: Float = 1f) {
        val watchdog = Watchdog("tour-$name", 120)
        fun redraw(v: View) {
            if (v is VisualizerView) v.invalidate()
            if (v is ViewGroup) for (i in 0 until v.childCount) redraw(v.getChildAt(i))
        }
        fun shot(step: String) {
            // Previews stand still in tests: draw the current look once.
            rule.runOnUiThread { redraw(rule.activity.window.decorView) }
            settle(100)
            rule.onRoot().captureRoboImage(File(shotsDir, "tour-$name-$step.png").path)
        }
        rule.mainClock.autoAdvance = false
        ShadowSettings.setCanDrawOverlays(false)
        SettingsRepository.get(rule.activity).update { it.copy(theme = theme, enabled = false, onboardingDone = false, userPresets = emptyList()) }
        SimulatedAudio(BuiltInPresets.byId("builtin.halo")!!.look, AudioEngine.ring).advanceTo(3_200_000_000L)
        rule.runOnUiThread {
            val root = rule.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) { EqvTheme { App() } }
            }
        }
        settle()
        shot("1-welcome")
        tap("Start")
        shot("2-allow")
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(rule.activity.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        settle()
        tap("Next")
        shot("3-sound")
        tap("Next")
        tap("Halo")
        shot("4-start")
        tap("Next")
        shot("5-shape")
        tap("Next")
        tap("Candy")
        shot("6-color")
        tap("Next")
        tap("Smooth")
        shot("7-move")
        tap("Next")
        shot("8-name")
        tap("Save my EQV")
        shot("9-switch")
        rule.onNodeWithContentDescription("Visualizer").performClick()
        RuntimeState.service.value = ServiceStatus(ServiceMode.ACTIVE, micGranted = true)
        settle()
        shot("9-on")
        tap("Finish")
        shot("home")
        watchdog.done()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun dark() = walk("dark", ThemeMode.DARK)

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun day() = walk("day", ThemeMode.DAY)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun small() = walk("small", ThemeMode.DARK, 1.3f)

    @Test
    @Config(qualifiers = "w915dp-h412dp-land-xhdpi")
    fun sideways() = walk("side", ThemeMode.DARK)
}
