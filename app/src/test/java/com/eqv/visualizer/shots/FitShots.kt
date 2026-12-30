package com.eqv.visualizer.shots

import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Where layouts break first: sideways, and a small phone with large text. Setup is not done yet. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ShotApp::class)
class FitShots {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String, screen: Screen, fontScale: Float = 1f) {
        val watchdog = Watchdog("fit-$name")
        rule.mainClock.autoAdvance = false
        SettingsRepository.get(rule.activity).update { it.copy(theme = ThemeMode.DARK, onboardingDone = true) }
        rule.runOnUiThread {
            val root = rule.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent {
                val d = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale),
                ) { EqvTheme { App(screen) } }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(File(shotsDir, "fit-$name.png").path)
        watchdog.done()
    }

    /** The launcher icon as a round-icon phone shows it. */
    @Test
    fun icon() {
        val icon = rule.activity.getDrawable(com.eqv.visualizer.R.mipmap.ic_launcher) as android.graphics.drawable.AdaptiveIconDrawable
        val px = 432
        val out = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        canvas.clipPath(android.graphics.Path().apply { addCircle(px / 2f, px / 2f, px / 2f, android.graphics.Path.Direction.CW) })
        // Layers are 108 dp of which the middle 72 show.
        for (layer in listOf(icon.background, icon.foreground)) {
            layer.setBounds(-px / 4, -px / 4, px + px / 4, px + px / 4)
            layer.draw(canvas)
        }
        File(shotsDir, "fit-icon.png").outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    @Config(qualifiers = "w915dp-h412dp-land-xhdpi")
    fun sideways() = shot("sideways", Screen.HOME)

    @Test
    @Config(qualifiers = "w915dp-h412dp-land-xhdpi")
    fun sidewaysEdit() = shot("sideways-edit", Screen.LAYERS)

    @Test
    @Config(qualifiers = "w915dp-h412dp-land-xhdpi")
    fun sidewaysCreate() = shot("sideways-create", Screen.CRAFT)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallHome() = shot("small-home", Screen.HOME, 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallEdit() = shot("small-edit", Screen.LAYERS, 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallCreate() = shot("small-create", Screen.CRAFT, 1.3f)
}
