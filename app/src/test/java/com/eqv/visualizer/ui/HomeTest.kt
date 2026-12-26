package com.eqv.visualizer.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.settings.ThemeMode
import com.eqv.visualizer.shots.ShotApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home by hand: swiping, tapping and the buttons do what they say. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ShotApp::class, qualifiers = "w412dp-h915dp-xhdpi")
class HomeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val repo get() = SettingsRepository.get(rule.activity)
    private val all = BuiltInPresets.all

    @Before
    fun start() {
        rule.mainClock.autoAdvance = false
        repo.update { PresetOps.apply(it, all[0].id) }
        settle(1500)
    }

    /** Lets the tap land, the screen change, then its animations finish (the clock is manual). */
    private fun settle(ms: Long) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    /** One sleeve is 96 dp of travel, counted right + down. */
    private fun swipeBy(dp: Float) {
        rule.onRoot().performTouchInput {
            val from = Offset(width * 0.55f, height * 0.62f)
            swipe(from, from + Offset(0f, dp * density), durationMillis = 900)
        }
        settle(2500)
    }

    @Test
    fun swipingPicksThePresetInFront() {
        swipeBy(110f)
        assertEquals(all[1].id, repo.state.value.activePresetId)
        assertEquals(all[1].look, repo.state.value.look)
        swipeBy(-110f)
        assertEquals(all[0].id, repo.state.value.activePresetId)
        // The row is endless: back from the first is the last.
        swipeBy(-110f)
        assertEquals(all.last().id, repo.state.value.activePresetId)
        assertFalse("swiping must not count as editing", repo.state.value.presetEdits.isNotEmpty())
    }

    @Test
    fun switchingElsewhereMovesTheRow() {
        repo.update { PresetOps.next(it) }
        settle(2500)
        rule.onNodeWithContentDescription("Preset ${all[1].name}").assertIsDisplayed()
        assertEquals(all[1].id, repo.state.value.activePresetId)
    }

    @Test
    fun tappingTheFrontSleeveOpensItsEditor() {
        rule.onRoot().performTouchInput { click(Offset(width * 0.62f, height * 0.62f)) }
        settle(1500)
        rule.onNodeWithText("Visuals").assertIsDisplayed()
    }

    @Test
    fun powerAsksForSetupFirst() {
        rule.onNodeWithContentDescription("Visualizer").performClick()
        settle(1500)
        rule.onNodeWithText("Display over other apps").assertIsDisplayed()
        assertFalse(repo.state.value.enabled)
    }

    @Test
    fun everythingIsReachableAndTheLookCanBeSwitched() {
        for ((button, title) in listOf("Create a preset" to "Create", "All presets" to "Presets")) {
            rule.onNodeWithContentDescription(button).performClick()
            settle(1500)
            rule.onNodeWithText(title).assertIsDisplayed()
            rule.onNodeWithContentDescription("Back").performClick()
            settle(1500)
        }
        rule.onNodeWithText("Settings").performClick()
        settle(1500)
        rule.onNodeWithText("Day").performClick()
        settle(1500)
        assertEquals(ThemeMode.DAY, repo.state.value.theme)
        for (row in listOf("Audio source", "Behavior", "Haptics", "Performance", "Setup", "Guides", "Font license")) rule.onNodeWithText(row).assertExists()
        rule.onNodeWithText("Font license").performClick()
        settle(1500)
        rule.onNodeWithText("Close").assertIsDisplayed()
    }
}
