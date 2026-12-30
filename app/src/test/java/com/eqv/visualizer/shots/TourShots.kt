package com.eqv.visualizer.shots

import android.Manifest
import android.view.ViewGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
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
        fun shot(step: String) = rule.onRoot().captureRoboImage(File(shotsDir, "tour-$name-$step.png").path)
        rule.mainClock.autoAdvance = false
        ShadowSettings.setCanDrawOverlays(false)
        SettingsRepository.get(rule.activity).update { it.copy(theme = theme, enabled = false, onboardingDone = false) }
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
        shot("3-pick")
        rule.onRoot().performTouchInput {
            val from = Offset(width * 0.4f, height * 0.42f)
            swipe(from, from + Offset(0f, 110f * density), durationMillis = 900)
        }
        settle(2500)
        shot("3-picked")
        tap("Next")
        shot("4-switch")
        rule.onNodeWithContentDescription("Visualizer").performClick()
        RuntimeState.service.value = ServiceStatus(ServiceMode.ACTIVE, micGranted = true)
        settle()
        shot("4-on")
        tap("Next")
        shot("5-edit")
        rule.onNodeWithContentDescription("Preset", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        shot("5-editing")
        tap("Done")
        shot("6-done")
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
