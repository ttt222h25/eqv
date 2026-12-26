package com.eqv.visualizer.ui

import com.eqv.visualizer.settings.AppSettings
import com.eqv.visualizer.settings.BuiltInPresets
import com.eqv.visualizer.settings.PresetOps
import com.eqv.visualizer.settings.SettingsJson
import com.eqv.visualizer.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SleeveArtTest {
    @Test
    fun neighborsNeverShareAColor() {
        val row = SleeveArt.forPresets(BuiltInPresets.all)
        assertEquals(BuiltInPresets.all.size, row.size)
        for (i in 1 until row.size) assertNotEquals(BuiltInPresets.all[i].name, row[i - 1].hue, row[i].hue)
    }

    @Test
    fun colorsMapToTheClosestGlass() {
        assertEquals(SleeveHue.RED, SleeveArt.hueOf(0xFFD71921.toInt()))
        assertEquals(SleeveHue.PINK, SleeveArt.hueOf(0xFFFF1488.toInt()))
        assertEquals(SleeveHue.BLUE, SleeveArt.hueOf(0xFF1E6BFF.toInt()))
        assertEquals(SleeveHue.GREEN, SleeveArt.hueOf(0xFF39FF6A.toInt()))
        assertEquals(SleeveHue.CLEAR, SleeveArt.hueOf(0xFFFFFFFF.toInt()))
        assertEquals(SleeveHue.CLEAR, SleeveArt.hueOf(0xFF000000.toInt()))
    }

    @Test
    fun everySleeveHasItsOwnPictureInBothThemes() {
        val ids = listOf(true, false).flatMap { dark ->
            SleeveKind.entries.flatMap { k -> SleeveHue.entries.map { h -> SleeveArt.resource(Sleeve(k, h), dark) } }
        }
        assertEquals(SleeveKind.entries.size * SleeveHue.entries.size * 2, ids.toSet().size)
    }

    /** Settings written before the glass look keep the preset, its saved colors and any edits. */
    @Test
    fun oldSettingsSurviveTheNewLook() {
        val old = """{"enabled":true,"activePresetId":"builtin.nothing","userPresets":[{"id":"user.1","name":"Mine","look":{"edge":{"color":{"mode":"SOLID"}}}}],
            "presetEdits":{"builtin.glyph":{"bars":{"height":0.3}}}}"""
        val s = PresetOps.refreshActive(SettingsJson.decodeFromString(AppSettings.serializer(), old))
        assertEquals(ThemeMode.AUTO, s.theme)
        assertEquals("Glass", PresetOps.find(s, s.activePresetId)?.name)
        assertEquals(BuiltInPresets.defaultLook, s.look)
        assertFalse(PresetOps.isEdited(s, s.activePresetId))
        // A color left out of the file still means the original red.
        assertEquals(0xFFD71921.toInt(), s.userPresets.single().look.edge.color.primary)
        assertEquals(0.3f, PresetOps.find(s, "builtin.glyph")!!.look.bars.height)
    }

    @Test
    fun freshInstallIsNotEdited() {
        val s = AppSettings()
        assertEquals(s, PresetOps.syncActive(s))
        assertEquals(s, PresetOps.refreshActive(s))
    }
}
