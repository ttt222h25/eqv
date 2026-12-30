package com.eqv.visualizer.ui

import android.Manifest
import android.media.AudioManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eqv.visualizer.RuntimeState
import com.eqv.visualizer.ServiceMode
import com.eqv.visualizer.ServiceStatus
import com.eqv.visualizer.settings.AudioSourceMode
import com.eqv.visualizer.settings.Behavior
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.Craft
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
        repo.update { PresetOps.apply(it.copy(presetEdits = emptyMap()), all[0].id).copy(onboardingDone = false, enabled = false, userPresets = emptyList(), presetEdits = emptyMap(), behavior = Behavior(), draftFrom = null) }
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
            val from = Offset(width * 0.55f, height * 0.62f)
            swipe(from, from + Offset(0f, 110f * density), durationMillis = 900)
        }
        settle(2500)
    }

    private fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    private val now get() = repo.state.value

    /** From the start to the first question about the look. */
    private fun toStart() {
        tap("Start")
        if (rule.onAllNodesWithText("Not now").fetchSemanticsNodes().isNotEmpty()) tap("Not now") else tap("Next")
        see("What should it listen to?")
        tap("Next")
        see("Pick a starting look")
    }

    @Test
    fun youMakeYourFirstEqv() {
        see("Make your first EQV")
        tap("Start")
        see("Two things to allow")
        allowAll()
        // Allowed already? Then the step says so instead of disappearing.
        see("Both allowed")
        tap("Next")
        see("What should it listen to?")
        for (choice in listOf("Automatic", "Phone media", "Microphone", "Both", "None")) rule.onNodeWithText(choice).assertExists()
        tap("Both")
        assertEquals(AudioSourceMode.BOTH, now.behavior.audioSource)
        tap("Automatic")
        tap("Next")
        see("Pick a starting look")
        assertTrue("silence: a demo beat moves the preview", RuntimeState.demoOverride.value)
        tap("Minimal")
        tap("Next")
        see("Which shapes?")
        tap("Bars")
        assertTrue(now.look.bars.enabled)
        tap("Edge glow")
        assertFalse(now.look.edge.enabled)
        // The last shape can't be removed, and Beat ring alone would show nothing between beats.
        tap("Bars")
        assertTrue(now.look.bars.enabled)
        tap("Beat ring")
        tap("Bars")
        assertTrue(now.look.bars.enabled)
        tap("Beat ring")
        assertFalse(now.look.pulse.enabled)
        tap("Next")
        see("Which colors?")
        tap("Ocean")
        tap("Next")
        see("How should it move?")
        tap("Dreamy")
        tap("Next")
        see("Give it a name")
        assertTrue("nothing is saved before the end", now.userPresets.isEmpty())
        rule.onNode(hasSetTextAction()).performTextInput("Bedroom")
        settle()
        tap("Save my EQV")
        see("Now switch it on")
        assertFalse(RuntimeState.demoOverride.value)

        val mine = now.userPresets.single()
        assertEquals("Bedroom", mine.name)
        assertEquals(mine.id, now.activePresetId)
        assertEquals("Ocean", Craft.paletteOf(mine.look)?.name)
        assertEquals("Dreamy", Craft.feelOf(mine.look.motion)?.name)
        assertTrue("built-in looks stay as they were", now.presetEdits.isEmpty())

        power()
        assertTrue(now.enabled)
        assertTrue(RuntimeState.demoOverride.value)
        see("Bedroom is on")
        assertFalse(now.onboardingDone)
        tap("Finish")
        assertFalse("the demo beat ends with the tour", RuntimeState.demoOverride.value)
        assertTrue(now.onboardingDone)
        assertTrue("the tour leaves EQV on", now.enabled)
        see("Bedroom")
        see("1 of ${all.size + 1}")
    }

    @Test
    fun skippingIsRemembered() {
        tap("Skip tour")
        gone("Make your first EQV")
        assertTrue(now.onboardingDone)
        rule.activityRule.scenario.recreate()
        settle()
        gone("Make your first EQV")
    }

    @Test
    fun skippingHalfwayLeavesNoTrace() {
        repo.update { PresetOps.apply(it, all[3].id) }
        settle()
        val before = now
        toStart()
        tap("Minimal")
        tap("Next")
        tap("Next")
        tap("Ocean")
        tap("Skip tour")
        assertEquals(before.copy(onboardingDone = true), now)
        see(all[3].name)
    }

    /** Dark mode switching on, or a new text size, rebuilds the app's screen. */
    @Test
    fun aRebuiltScreenKeepsYourWork() {
        toStart()
        tap("Minimal")
        tap("Next")
        tap("Next")
        tap("Ocean")
        rule.activityRule.scenario.recreate()
        settle()
        see("Which colors?")
        assertEquals(Craft.DRAFT_ID, now.activePresetId)
        assertEquals("Ocean", Craft.paletteOf(now.look)?.name)
    }

    @Test
    fun theNotificationCannotSwitchWhatYouAreMaking() {
        toStart()
        tap("Minimal")
        val draft = now
        repo.update { PresetOps.next(it) }
        assertEquals(draft, now)
    }

    @Test
    fun backGoesOneStepBackAndNothingIsMadeTwice() {
        tap("Start")
        back()
        see("Make your first EQV")
        toStart()
        tap("Next")
        see("Which shapes?")
        back()
        see("Pick a starting look")
        for (i in 1..4) tap("Next")
        tap("Save my EQV")
        see("One thing is missing")
        assertEquals("My first EQV", now.userPresets.single().name)
        back()
        assertTrue(now.onboardingDone)
        assertEquals(1, now.userPresets.size)
        see("My first EQV")
    }

    @Test
    fun refusingEverythingStillGetsYouThrough() {
        toStart()
        for (i in 1..4) tap("Next")
        tap("Save my EQV")
        see("One thing is missing")
        power()
        assertFalse(now.enabled)
        tap("Not now")
        assertTrue(now.onboardingDone)
        assertEquals(1, now.userPresets.size)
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

    private fun toTheEnd(source: String) {
        allowAll()
        tap("Start")
        tap("Next")
        tap(source)
        for (i in 1..5) tap("Next")
        tap("Save my EQV")
    }

    @Test
    fun aMicrophoneIsNotReplacedByTheDemoAtTheEnd() {
        toTheEnd("Microphone")
        power()
        assertTrue(now.enabled)
        assertFalse(RuntimeState.demoOverride.value)
        see("My first EQV is on")
        rule.onNodeWithText("listening to the room", substring = true).assertIsDisplayed()
    }

    @Test
    fun noneMovesByItself() {
        toTheEnd("None")
        power()
        assertFalse(RuntimeState.demoOverride.value)
        rule.onNodeWithText("It moves by itself", substring = true).assertIsDisplayed()
    }

    @Test
    fun alreadyOnStaysOn() {
        repo.update { it.copy(enabled = true) }
        RuntimeState.service.value = ServiceStatus(ServiceMode.ARMED)
        toTheEnd("Phone media")
        gone("Now switch it on")
        see("My first EQV is on")
        assertFalse("nobody asked for the demo here", RuntimeState.demoOverride.value)
        tap("Play a demo beat")
        assertTrue(RuntimeState.demoOverride.value)
        tap("Finish")
        assertFalse(RuntimeState.demoOverride.value)
        assertTrue(now.enabled)
    }

    @Test
    fun realMusicIsNotReplacedByTheDemo() {
        shadowOf(rule.activity.getSystemService(AudioManager::class.java)).setIsMusicActive(true)
        toTheEnd("Automatic")
        assertFalse(RuntimeState.demoOverride.value)
        power()
        assertFalse(RuntimeState.demoOverride.value)
        rule.onNodeWithText("moving with your music", substring = true).assertIsDisplayed()
    }

    @Test
    fun aPauseIsExplained() {
        repo.update { it.copy(enabled = true) }
        RuntimeState.service.value = ServiceStatus(ServiceMode.ARMED, pausedReason = "battery 9%")
        toTheEnd("Automatic")
        see("What's keeping it away right now: battery 9%.")
    }

    @Test
    fun theRestIsAsleep() {
        rule.onRoot().performTouchInput { click(Offset(width * 0.62f, height * 0.45f)) }
        settle()
        // Where the power button is.
        rule.onRoot().performTouchInput { click(Offset(width - 44f * density, 60f * density)) }
        settle()
        see("Make your first EQV")
        assertFalse(now.enabled)
    }

    @Test
    fun itCanBeTakenAgain() {
        tap("Skip tour")
        repo.update { PresetOps.saveAsNew(it, "My EQV") }
        settle()
        tap("Settings")
        tap("Guides")
        tap("Take the tour again")
        see("Make a new EQV")
        toStart()
        for (i in 1..4) tap("Next")
        tap("Save my EQV")
        assertEquals(listOf("My EQV", "My EQV 2"), now.userPresets.map { it.name })
        assertEquals("My EQV 2", PresetOps.allPresets(now).first().name)
    }
}
