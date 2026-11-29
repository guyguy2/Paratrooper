package com.happypuppy.games.paratrooper.tactical.ui

/**
 * Pure-Kotlin UI design tokens (zero libGDX/Android imports) so fast JVM
 * UX guard tests can verify WCAG 2.1 contrast ratios, touch-target floors,
 * and nested corner radii without initializing OpenGL.
 */
object TacticalUiTokens {
    // M3-inspired dark-first tonal surface hierarchy
    const val BG_CANVAS_HEX: Int = 0x0B1020
    const val SURFACE_HUD_HEX: Int = 0x11182C
    const val SURFACE_CARD_HEX: Int = 0x11182C
    const val SURFACE_CONTAINER_LOW_HEX: Int = 0x151E35
    const val SURFACE_ELEVATED_HEX: Int = 0x1B2746
    const val BORDER_SUBTLE_HEX: Int = 0x2B3A5C

    // Typography & semantic accents
    const val TEXT_PRIMARY_HEX: Int = 0xF8FAFC
    const val TEXT_SECONDARY_HEX: Int = 0x94A3B8
    const val DARK_INK_HEX: Int = 0x0B1020

    const val ACCENT_PRIMARY_HEX: Int = 0x22D3EE
    const val ACCENT_WARN_HEX: Int = 0xF59E0B
    const val ACCENT_DANGER_HEX: Int = 0xFB7185
    const val ACCENT_SUCCESS_HEX: Int = 0x34D399

    // Structural spacing & shape scale (virtual units matching 8dp grid)
    const val SPACE_XS: Float = 4f
    const val SPACE_SM: Float = 8f
    const val SPACE_MD: Float = 12f
    const val SPACE_LG: Float = 16f
    const val SPACE_XL: Float = 24f

    const val RADIUS_SM: Float = 8f
    const val RADIUS_MD: Float = 12f
    const val RADIUS_LG: Float = 16f
    const val TOUCH_MIN: Float = 48f
    const val TOUCH_GAP_MIN: Float = 8f
    const val CARD_MAX_W: Float = 420f
}
