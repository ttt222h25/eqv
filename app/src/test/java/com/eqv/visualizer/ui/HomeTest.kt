package com.eqv.visualizer.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eqv.visualizer.media.NowPlayingListener
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.settings.ThemeMode
import com.eqv.visualizer.shots.ShotApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings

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
        repo.update { PresetOps.apply(it, all[0].id).copy(onboardingDone = true) }
        settle(1500)
        // A fresh install opens with the tour (see TourTest).
        if (rule.onAllNodesWithText("Skip tour").fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithText("Skip tour").performClick()
            settle(1500)
        }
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
        rule.onNodeWithText("1 of ${all.size}").assertIsDisplayed()
        // The first one is the start: pushing further back stays there.
        swipeBy(-400f)
        assertEquals(all[0].id, repo.state.value.activePresetId)
        rule.onNodeWithText("1 of ${all.size}").assertIsDisplayed()
        assertFalse("swiping must not count as editing", repo.state.value.presetEdits.isNotEmpty())
    }

    @Test
    fun theRowEndsAtTheLastOne() {
        repo.update { PresetOps.apply(it, all.last().id) }
        settle(2500)
        rule.onNodeWithText("${all.size} of ${all.size}").assertIsDisplayed()
        swipeBy(400f)
        assertEquals(all.last().id, repo.state.value.activePresetId)
        // Nothing stands behind the last one, so a tap there does nothing.
        rule.onRoot().performTouchInput { click(Offset(width * 0.3f, height * 0.2f)) }
        settle(1500)
        assertEquals(all.last().id, repo.state.value.activePresetId)
        swipeBy(-110f)
        assertEquals(all[all.size - 2].id, repo.state.value.activePresetId)
    }

    /** Past an end the row gives, but never as far as half a sleeve. */
    @Test
    fun theEndsGiveALittle() {
        assertEquals(3f, held(3f, 9), 0f)
        assertEquals(0f, held(0f, 9), 0f)
        for (pull in listOf(0.2f, 1f, 5f, 50f)) {
            assertTrue(held(-pull, 9) in -0.45f..-0.01f)
            assertTrue(held(9 + pull, 9) in 9.01f..9.45f)
        }
    }

    @Test
    fun editRightAfterASwipeOpensTheNewPreset() {
        rule.onRoot().performTouchInput {
            val from = Offset(width * 0.55f, height * 0.62f)
            swipe(from, from + Offset(0f, 110f * density), durationMillis = 900)
        }
        // Barely any time for the sleeve to land.
        settle(48)
        rule.onNodeWithText("Edit").performClick()
        settle(1500)
        assertEquals(all[1].id, repo.state.value.activePresetId)
        rule.onNodeWithText("Visuals").assertIsDisplayed()
        rule.onNodeWithText(all[1].name).assertIsDisplayed()
    }

    @Test
    fun switchingElsewhereMovesTheRow() {
        repo.update { PresetOps.next(it) }
        settle(2500)
        rule.onNodeWithContentDescription("Preset ${all[1].name}, 2 of ${all.size}").assertIsDisplayed()
        assertEquals(all[1].id, repo.state.value.activePresetId)
    }

    @Test
    fun tappingTheFrontSleeveOpensItsEditor() {
        rule.onRoot().performTouchInput { click(Offset(width * 0.62f, height * 0.62f)) }
        settle(1500)
        rule.onNodeWithText("Visuals").assertIsDisplayed()
    }

    /** The setup card goes away and the row moves down: taps must follow it. */
    @Test
    fun tapsFollowTheRowWhenTheLayoutChanges() {
        val app = rule.activity.application
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        shadowOf(app.getSystemService(NotificationManager::class.java))
            .setNotificationListenerAccessGranted(ComponentName(app, NowPlayingListener::class.java), true)
        repo.update { it.copy(guidesSeen = Guides.all.map { g -> g.key }.toSet()) }
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        settle(1500)
        rule.onNodeWithText("Set up").assertDoesNotExist()
        // Below where the front sleeve used to end.
        rule.onRoot().performTouchInput { click(Offset(width * 0.62f, height * 0.765f)) }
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
