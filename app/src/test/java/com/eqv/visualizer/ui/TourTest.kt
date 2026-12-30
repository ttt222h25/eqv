package com.eqv.visualizer.ui

import android.Manifest
import android.media.AudioManager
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
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.shots.ShotApp
import org.junit.After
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

/** The first-run tour, by hand: every step, every way out. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ShotApp::class, qualifiers = "w412dp-h915dp-xhdpi")
class TourTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val repo get() = SettingsRepository.get(rule.activity)
    private val all = BuiltInPresets.all

    @Before
    fun start() {
        rule.mainClock.autoAdvance = false
        ShadowSettings.setCanDrawOverlays(false)
        repo.update { PresetOps.apply(it, all[0].id).copy(onboardingDone = false, enabled = false) }
        settle()
    }

    @After
    fun stop() {
        RuntimeState.stopTests()
        RuntimeState.service.value = ServiceStatus()
    }

    private fun settle(ms: Long = 1500) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        settle()
    }

    private fun see(text: String) = rule.onNodeWithText(text).assertIsDisplayed()
    private fun gone(text: String) = rule.onNodeWithText(text).assertDoesNotExist()

    /** Away to the phone's settings and back. */
    private fun allowAll() {
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(rule.activity.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        settle()
    }

    private fun power() {
        rule.onNodeWithContentDescription("Visualizer").performClick()
        settle()
    }

    private fun swipeDown() {
        rule.onRoot().performTouchInput {
            val from = Offset(width * 0.55f, height * 0.5f)
            swipe(from, from + Offset(0f, 110f * density), durationMillis = 900)
        }
        settle(2500)
    }

    @Test
    fun theWholeTour() {
        see("Your music, on top of everything")
        tap("Start")
        see("Two things to allow")
        allowAll()
        tap("Next")
        see("Pick your look")
        swipeDown()
        assertEquals(all[1].id, repo.state.value.activePresetId)
        see("${all[1].name} it is")
        tap("Next")
        see("Switch it on")
        power()
        assertTrue(repo.state.value.enabled)
        assertTrue("silence: the demo beat shows it moving", RuntimeState.demoOverride.value)
        see("It's on")
        tap("Next")
        assertFalse("the demo beat ends with its step", RuntimeState.demoOverride.value)
        see("Make it yours")
        rule.onRoot().performTouchInput { click(Offset(width * 0.62f, height * 0.58f)) }
        settle()
        see("Visuals")
        see("Change anything")
        gone("New here?")
        tap("Done")
        see("You're all set")
        assertFalse(repo.state.value.onboardingDone)
        tap("Finish")
        gone("You're all set")
        assertTrue(repo.state.value.onboardingDone)
        assertTrue("the tour leaves EQV on", repo.state.value.enabled)
        see("Edit")
    }

    @Test
    fun skippingIsRemembered() {
        tap("Skip tour")
        gone("Your music, on top of everything")
        assertTrue(repo.state.value.onboardingDone)
        rule.activityRule.scenario.recreate()
        settle()
        gone("Your music, on top of everything")
    }

    @Test
    fun refusingEverythingStillGetsYouThrough() {
        tap("Start")
        tap("Not now")
        tap("Next")
        see("One thing is missing")
        power()
        assertFalse(repo.state.value.enabled)
        see("One thing is missing")
        tap("Not now")
        tap("Next")
        tap("Finish")
        assertTrue(repo.state.value.onboardingDone)
    }

    @Test
    fun helpWithARefusalComesBackToTheSameStep() {
        tap("Start")
        tap("Android says no?")
        see("Open app info")
        rule.onNodeWithContentDescription("Back").performClick()
        settle()
        see("Two things to allow")
    }

    @Test
    fun alreadyOnStaysOn() {
        allowAll()
        repo.update { it.copy(enabled = true) }
        RuntimeState.service.value = ServiceStatus(ServiceMode.ARMED)
        settle()
        tap("Start")
        // Everything is allowed: straight to the looks.
        see("Pick your look")
        tap("Next")
        gone("Switch it on")
        see("It's on")
        assertFalse("nobody asked for the demo yet", RuntimeState.demoOverride.value)
        tap("Play a demo beat")
        assertTrue(RuntimeState.demoOverride.value)
        tap("Skip tour")
        assertFalse(RuntimeState.demoOverride.value)
        assertTrue(repo.state.value.enabled)
    }

    @Test
    fun realMusicIsNotReplacedByTheDemo() {
        allowAll()
        shadowOf(rule.activity.getSystemService(AudioManager::class.java)).setIsMusicActive(true)
        tap("Start")
        tap("Next")
        power()
        assertTrue(repo.state.value.enabled)
        assertFalse(RuntimeState.demoOverride.value)
        see("EQV is moving with your music. It stays on when you switch apps.")
    }

    @Test
    fun aPauseIsExplained() {
        allowAll()
        repo.update { it.copy(enabled = true) }
        RuntimeState.service.value = ServiceStatus(ServiceMode.ARMED, pausedReason = "battery 9%")
        tap("Start")
        tap("Next")
        see("What's keeping it away right now: battery 9%.")
    }

    @Test
    fun theRestIsAsleep() {
        see("Your music, on top of everything")
        rule.onRoot().performTouchInput { click(Offset(width * 0.62f, height * 0.45f)) }
        settle()
        see("Your music, on top of everything")
        // Where the power button is.
        rule.onRoot().performTouchInput { click(Offset(width - 44f * density, 60f * density)) }
        settle()
        see("Your music, on top of everything")
        assertFalse(repo.state.value.enabled)
    }

    @Test
    fun backGoesOneStepBack() {
        tap("Start")
        tap("Not now")
        see("Pick your look")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        see("Two things to allow")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        see("Your music, on top of everything")
    }

    @Test
    fun itCanBeTakenAgain() {
        tap("Skip tour")
        tap("Settings")
        tap("Guides")
        tap("Take the tour again")
        see("Your music, on top of everything")
    }
}
