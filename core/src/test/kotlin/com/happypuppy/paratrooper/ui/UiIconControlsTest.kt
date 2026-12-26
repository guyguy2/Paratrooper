package com.happypuppy.paratrooper.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure JVM tests verifying Paratrooper icon controls against Section 2.4 of
 * games/common_ui/STANDARDS.md:
 * - Zero Android / libGDX imports in ParatrooperUiControls.kt
 * - Unique IDs and non-blank contentDescriptions
 * - Touch targets >= 48x48 virtual units and gaps >= 8 virtual units between distinct buttons
 * - No raw font "X" close button violation in TacticalHudAndModals.kt
 */
class UiIconControlsTest {

    @Test
    fun allControlsHaveUniqueIdsAndContentDescriptions() {
        val controls = ParatrooperUiControls.allControls
        assertTrue("Expected at least 10 registered icon controls", controls.size >= 10)
        val ids = controls.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        for (c in controls) {
            assertTrue("${c.id} must have a non-blank contentDescription", c.contentDescription.isNotBlank())
        }
    }

    @Test
    fun allControlsMeet48UnitTouchFloorAndStayInsideWorld() {
        for (c in ParatrooperUiControls.allControls) {
            assertTrue("${c.id} width ${c.w} < ${TacticalUiTokens.TOUCH_MIN}", c.w >= TacticalUiTokens.TOUCH_MIN)
            assertTrue("${c.id} height ${c.h} < ${TacticalUiTokens.TOUCH_MIN}", c.h >= TacticalUiTokens.TOUCH_MIN)
            assertTrue("${c.id} left ${c.x} < 0", c.x >= 0f)
            assertTrue("${c.id} right ${c.right} > 540", c.right <= 540f)
            assertTrue("${c.id} bottom ${c.y} < 0", c.y >= 0f)
            assertTrue("${c.id} top ${c.top} > 960", c.top <= 960f)
        }
    }

    @Test
    fun adjacentDistinctControlsDoNotOverlapAndRespectGapFloor() {
        val buttonGroups = listOf("hud", "ready", "paused", "level_complete", "game_over")
        for (group in buttonGroups) {
            val controls = ParatrooperUiControls.controlsInGroup(group)
            for (i in controls.indices) {
                for (j in i + 1 until controls.size) {
                    val a = controls[i]
                    val b = controls[j]
                    assertFalse("$group: ${a.id} overlaps ${b.id}", a.overlaps(b))
                    val gap = a.minGapTo(b)
                    assertTrue(
                        "$group: gap between ${a.id} and ${b.id} is $gap < ${TacticalUiTokens.TOUCH_GAP_MIN}",
                        gap >= TacticalUiTokens.TOUCH_GAP_MIN,
                    )
                }
            }
        }

        // Settings close button must not overlap grouped setting rows
        val close = ParatrooperUiControls.controlsInGroup("settings").first { it.id == "settings_close" }
        val rows = ParatrooperUiControls.controlsInGroup("settings").filter { it.id != "settings_close" }
        for (row in rows) {
            assertFalse("settings_close overlaps ${row.id}", close.overlaps(row))
            assertTrue("settings_close gap to ${row.id} < 8", close.minGapTo(row) >= TacticalUiTokens.TOUCH_GAP_MIN)
        }
    }

    @Test
    fun registryStaysPureKotlinAndHudReplacesRawCloseText() {
        val coreUiDir = findCoreUiDir()
        val registrySource = File(coreUiDir, "ParatrooperUiControls.kt").readText()
        assertFalse("ParatrooperUiControls.kt must not import android.*", registrySource.contains("import android."))
        assertFalse("ParatrooperUiControls.kt must not import com.badlogic.gdx.*", registrySource.contains("import com.badlogic.gdx."))

        val hudSource = File(coreUiDir, "TacticalHudAndModals.kt").readText()
        assertFalse(
            "settingsCloseBtn must not render raw font \"X\"",
            hudSource.contains("\"X\", settingsCloseBtn.centerX"),
        )
        assertTrue(
            "settingsCloseBtn must draw vector close icon",
            hudSource.contains("drawCloseIcon("),
        )
        assertTrue("Settings must draw haptics icon", hudSource.contains("drawHapticsIcon("))
        assertTrue("Settings must draw motion icon", hudSource.contains("drawMotionIcon("))
        assertTrue("Buttons must draw gear icon", hudSource.contains("drawSettingsGearIcon("))
        assertTrue("Buttons must draw restart icon", hudSource.contains("drawRestartIcon("))
        assertTrue("Buttons must draw home icon", hudSource.contains("drawHomeIcon("))
        assertTrue("FLAK button must draw vector flak burst icon", hudSource.contains("drawFlakBurstIcon("))
        assertFalse("FLAK button must not render raw \"FLAK\" word", hudSource.contains("\"FLAK\","))
        assertFalse("FLAK button must not render raw \"RDY\" word", hudSource.contains("\"RDY\""))
        assertTrue("Upgrade cards must draw rapid fire icon", hudSource.contains("drawRapidFireIcon("))
        assertTrue("Upgrade cards must draw bunker shield icon", hudSource.contains("drawBunkerShieldIcon("))

        val flakControl = ParatrooperUiControls.controlsInGroup("hud").firstOrNull { it.id == "gameplay_flak" }
        assertTrue("gameplay_flak must be registered in hud group", flakControl != null)
        assertEquals("gameplay_flak must be ICON_ONLY tier", ControlTier.ICON_ONLY, flakControl!!.tier)
        assertEquals("gameplay_flak must use FLAK_BURST glyph", IconGlyph.FLAK_BURST, flakControl.glyph)

        val primitivesSource = File(coreUiDir, "GameUiPrimitives.kt").readText()
        val flakHelperStart = primitivesSource.indexOf("fun drawFlakBurstIcon(")
        assertTrue("GameUiPrimitives.kt must define drawFlakBurstIcon", flakHelperStart >= 0)
        val flakHelperEnd = primitivesSource.indexOf("fun drawRapidFireIcon(", flakHelperStart)
        val flakHelperBody = primitivesSource.substring(flakHelperStart, flakHelperEnd)
        assertFalse("drawFlakBurstIcon must not call cos() per frame", flakHelperBody.contains("cos("))
        assertFalse("drawFlakBurstIcon must not call sin() per frame", flakHelperBody.contains("sin("))
    }

    private fun findCoreUiDir(): File {
        var dir = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        repeat(4) {
            val candidate = File(dir, "core/src/main/kotlin/com/happypuppy/paratrooper/ui")
            if (candidate.exists()) return candidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate core/src/main/kotlin/com/happypuppy/paratrooper/ui from ${System.getProperty("user.dir")}")
    }
}
