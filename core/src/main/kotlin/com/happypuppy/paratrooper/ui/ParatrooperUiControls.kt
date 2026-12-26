package com.happypuppy.paratrooper.ui

import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin presentation tier for icon-first UI controls per Section 2.4 of
 * games/common_ui/STANDARDS.md. Zero android.* or com.badlogic.gdx.* imports.
 */
enum class ControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class IconGlyph {
    SPEAKER,
    PAUSE,
    CLOSE,
    SETTINGS_GEAR,
    RESTART,
    HOME,
    HAPTICS,
    MOTION,
    FPS_GAUGE,
    FLAK_BURST,
    RAPID_FIRE,
    BUNKER_SHIELD,
}

data class UiIconControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: ControlTier,
    val glyph: IconGlyph,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val screenGroup: String,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun overlaps(other: UiIconControlSpec): Boolean =
        x < other.right && right > other.x && y < other.top && top > other.y

    fun minGapTo(other: UiIconControlSpec): Float {
        val dx = max(0f, max(other.x - right, x - other.right))
        val dy = max(0f, max(other.y - top, y - other.top))
        return if (dx > 0f && dy > 0f) min(dx, dy) else max(dx, dy)
    }
}

/**
 * Canonical registry of all Tier 1 (icon-only) and Tier 2 (icon + label) controls
 * rendered in TacticalHudAndModals (540x960 Y-up virtual world units).
 */
object ParatrooperUiControls {
    const val SETTINGS_ICON_CENTER_X: Float = 104f
    const val SETTINGS_ROW_LABEL_X: Float = 128f
    const val SETTINGS_TOGGLE_CENTER_X: Float = 418f
    const val SETTINGS_TOGGLE_HALF_W: Float = 24f

    const val ICON_GAP_STANDARD: Float = 8f
    const val ICON_GAP_COMPACT: Float = 6f

    // HUD top-right utility controls (positioned relative to hudBottomY = 820f default)
    const val DEFAULT_HUD_BOTTOM_Y: Float = 820f

    // Bottom-right circular FLAK thumb button default bounds (540x960 Y-up virtual world units)
    const val DEFAULT_FLAK_CENTER_X: Float = 474f
    const val DEFAULT_FLAK_CENTER_Y: Float = 128f
    const val FLAK_HIT_RADIUS: Float = 42f

    val allControls: List<UiIconControlSpec> = listOf(
        // Top HUD (Tier 1 icon-only, 64x64u hit targets with 12u gap)
        UiIconControlSpec(
            id = "hud_sound_toggle",
            contentDescription = "Toggle sound effects",
            tier = ControlTier.ICON_ONLY,
            glyph = IconGlyph.SPEAKER,
            x = 392f,
            y = DEFAULT_HUD_BOTTOM_Y + 40f,
            w = 64f,
            h = 64f,
            screenGroup = "hud",
        ),
        UiIconControlSpec(
            id = "hud_pause_toggle",
            contentDescription = "Pause or resume game",
            tier = ControlTier.ICON_ONLY,
            glyph = IconGlyph.PAUSE,
            x = 468f,
            y = DEFAULT_HUD_BOTTOM_Y + 40f,
            w = 64f,
            h = 64f,
            screenGroup = "hud",
        ),
        // Bottom-right circular FLAK airburst button (Tier 1 icon-only; numeric charge % only while charging)
        UiIconControlSpec(
            id = "gameplay_flak",
            contentDescription = "Fire flak airburst",
            tier = ControlTier.ICON_ONLY,
            glyph = IconGlyph.FLAK_BURST,
            x = DEFAULT_FLAK_CENTER_X - FLAK_HIT_RADIUS,
            y = DEFAULT_FLAK_CENTER_Y - FLAK_HIT_RADIUS,
            w = FLAK_HIT_RADIUS * 2f,
            h = FLAK_HIT_RADIUS * 2f,
            screenGroup = "hud",
        ),

        // Ready modal (Tier 2 icon + label)
        UiIconControlSpec(
            id = "ready_settings",
            contentDescription = "Open settings",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.SETTINGS_GEAR,
            x = 108f,
            y = 236f,
            w = 324f,
            h = 64f,
            screenGroup = "ready",
        ),

        // Paused modal (Tier 2 icon + label)
        UiIconControlSpec(
            id = "pause_settings",
            contentDescription = "Open settings",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.SETTINGS_GEAR,
            x = 108f,
            y = 368f,
            w = 324f,
            h = 64f,
            screenGroup = "paused",
        ),
        UiIconControlSpec(
            id = "pause_restart",
            contentDescription = "Restart current run",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.RESTART,
            x = 108f,
            y = 290f,
            w = 324f,
            h = 64f,
            screenGroup = "paused",
        ),
        UiIconControlSpec(
            id = "pause_main_menu",
            contentDescription = "Return to main menu",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.HOME,
            x = 108f,
            y = 212f,
            w = 324f,
            h = 64f,
            screenGroup = "paused",
        ),

        // Level Complete modal (Tier 2 icon + label upgrade cards)
        UiIconControlSpec(
            id = "upgrade_rapid_loader",
            contentDescription = "Rapid Loader upgrade: faster autocannon fire rate",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.RAPID_FIRE,
            x = 84f,
            y = 530f,
            w = 372f,
            h = 114f,
            screenGroup = "level_complete",
        ),
        UiIconControlSpec(
            id = "upgrade_wide_flak",
            contentDescription = "Wide Flak upgrade: larger burst radius and shorter cooldown",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.FLAK_BURST,
            x = 84f,
            y = 400f,
            w = 372f,
            h = 114f,
            screenGroup = "level_complete",
        ),
        UiIconControlSpec(
            id = "upgrade_bunker_repair",
            contentDescription = "Bunker Repair upgrade: restore bunker HP and clear landed troopers",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.BUNKER_SHIELD,
            x = 84f,
            y = 270f,
            w = 372f,
            h = 114f,
            screenGroup = "level_complete",
        ),

        // Game Over modal (Tier 2 icon + label)
        UiIconControlSpec(
            id = "game_over_settings",
            contentDescription = "Open settings",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.SETTINGS_GEAR,
            x = 108f,
            y = 224f,
            w = 154f,
            h = 64f,
            screenGroup = "game_over",
        ),
        UiIconControlSpec(
            id = "game_over_main_menu",
            contentDescription = "Return to main menu",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.HOME,
            x = 278f,
            y = 224f,
            w = 154f,
            h = 64f,
            screenGroup = "game_over",
        ),

        // Settings modal (Tier 1 close X + Tier 2 toggle rows)
        UiIconControlSpec(
            id = "settings_close",
            contentDescription = "Close settings",
            tier = ControlTier.ICON_ONLY,
            glyph = IconGlyph.CLOSE,
            x = 396f,
            y = 796f,
            w = 64f,
            h = 64f,
            screenGroup = "settings",
        ),
        UiIconControlSpec(
            id = "settings_sound_row",
            contentDescription = "Toggle sound effects",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.SPEAKER,
            x = 80f,
            y = 682f,
            w = 380f,
            h = 64f,
            screenGroup = "settings",
        ),
        UiIconControlSpec(
            id = "settings_haptics_row",
            contentDescription = "Toggle haptic feedback",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.HAPTICS,
            x = 80f,
            y = 618f,
            w = 380f,
            h = 64f,
            screenGroup = "settings",
        ),
        UiIconControlSpec(
            id = "settings_motion_row",
            contentDescription = "Toggle reduced motion",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.MOTION,
            x = 80f,
            y = 520f,
            w = 380f,
            h = 64f,
            screenGroup = "settings",
        ),
        UiIconControlSpec(
            id = "settings_fps_row",
            contentDescription = "Toggle FPS counter",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = IconGlyph.FPS_GAUGE,
            x = 80f,
            y = 456f,
            w = 380f,
            h = 64f,
            screenGroup = "settings",
        ),
    )

    fun controlsInGroup(group: String): List<UiIconControlSpec> =
        allControls.filter { it.screenGroup == group }
}
