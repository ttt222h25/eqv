package com.eqv.visualizer.shots

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
import com.eqv.visualizer.audio.AudioEngine
import com.eqv.visualizer.media.NowPlayingListener
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.RoomColors
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.settings.ThemeMode
import com.eqv.visualizer.ui.App
import com.eqv.visualizer.ui.MainActivity
import com.eqv.visualizer.ui.Screen
import com.eqv.visualizer.ui.theme.EqvTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import java.io.File

/** The main screens exactly as big as a phone shows them, dark and day, with everything set up. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ShotApp::class, qualifiers = "w412dp-h915dp-420dpi")
class PhoneShots(private val name: String, private val screen: Screen, private val theme: ThemeMode, private val preset: String) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params(): List<Array<Any>> = listOf(
            arrayOf("home-dark", Screen.HOME, ThemeMode.DARK, "builtin.club"),
            arrayOf("home-day", Screen.HOME, ThemeMode.DAY, "builtin.club"),
            arrayOf("home-start", Screen.HOME, ThemeMode.DARK, BuiltInPresets.DEFAULT_ID),
            arrayOf("edit-dark", Screen.LAYERS, ThemeMode.DARK, BuiltInPresets.DEFAULT_ID),
            arrayOf("edit-day", Screen.LAYERS, ThemeMode.DAY, BuiltInPresets.DEFAULT_ID),
            arrayOf("presets-dark", Screen.PRESETS, ThemeMode.DARK, "builtin.club"),
            arrayOf("settings-day", Screen.SETTINGS, ThemeMode.DAY, "builtin.club"),
            arrayOf("home-on", Screen.HOME, ThemeMode.DARK, "builtin.club"),
            arrayOf("create-dark", Screen.CRAFT, ThemeMode.DARK, BuiltInPresets.DEFAULT_ID),
            arrayOf("lab-dark", Screen.LAB, ThemeMode.DARK, BuiltInPresets.DEFAULT_ID),
            arrayOf("filter-dark", Screen.FILTER, ThemeMode.DARK, "builtin.crt"),
            arrayOf("guides-dark", Screen.GUIDES, ThemeMode.DARK, BuiltInPresets.DEFAULT_ID),
            arrayOf("home-bloom", Screen.HOME, ThemeMode.DAY, "builtin.calm"),
            arrayOf("room", Screen.ROOM, ThemeMode.DARK, BuiltInPresets.DEFAULT_ID),
        )
    }

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun shot() {
        val watchdog = Watchdog("phone-$name")
        val app = rule.activity.application
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationListenerAccessGranted(ComponentName(app, NowPlayingListener::class.java), true)
        rule.mainClock.autoAdvance = false
        SettingsRepository.get(app).update { s ->
            PresetOps.apply(s, preset).copy(
                theme = theme,
                onboardingDone = true,
                guidesSeen = com.eqv.visualizer.ui.Guides.all.map { it.key }.toSet(),
                room = s.room.copy(background = RoomColors.BLACK),
            )
        }
        SimulatedAudio(BuiltInPresets.byId(preset)!!.look, AudioEngine.ring).advanceTo(3_200_000_000L)
        val on = name == "home-on"
        if (screen == Screen.ROOM || on) showFakeSong(rule.activity)
        if (on) {
            SettingsRepository.get(app).update { it.copy(enabled = true) }
            RuntimeState.service.value = ServiceStatus(ServiceMode.ACTIVE, micGranted = true)
        }
        rule.runOnUiThread {
            val root = rule.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent { EqvTheme { App(screen) } }
        }
        rule.mainClock.advanceTimeBy(1500)
        if (screen == Screen.ROOM) {
            // Tap the empty middle: hides the controls.
            rule.onRoot().performTouchInput { click(Offset(centerX, height * 0.3f)) }
            rule.mainClock.advanceTimeBy(800)
        }
        rule.onRoot().captureRoboImage(File(shotsDir, "phone-$name.png").path)
        watchdog.done()
    }
}
