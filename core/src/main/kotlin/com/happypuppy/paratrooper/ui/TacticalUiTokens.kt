package com.happypuppy.paratrooper.ui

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
    // 64u >= 48.7dp on 411dp phones (Pixel_10); 12u gap >= 8.0dp on 360dp phones
    const val TOUCH_MIN: Float = 64f
    const val TOUCH_GAP_MIN: Float = 12f
    const val CARD_MAX_W: Float = 420f

    // Menu typography scale tokens (logical scale multiplied by GameUiPrimitives.fontUnitScale)
    const val MENU_TITLE_HERO: Float = 2.02f
    const val MENU_TITLE_LARGE: Float = 2.00f
    const val MENU_TITLE_PAUSED: Float = 1.96f
    const val MENU_TITLE_WAVE: Float = 1.74f
    const val MENU_TITLE_CONFIRM: Float = 1.44f
    const val MENU_SUBTITLE: Float = 1.20f
    const val MENU_SUBTITLE_COMPACT: Float = 1.08f
    const val MENU_BODY: Float = 1.06f
    const val MENU_BODY_COMPACT: Float = 1.02f
    const val MENU_BODY_CONFIRM: Float = 1.08f
    const val MENU_STAT_PRIMARY: Float = 1.20f
    const val MENU_STAT_SECONDARY: Float = 1.14f
    const val MENU_STAT_REASON: Float = 1.10f
    const val MENU_STAT_COMPACT: Float = 1.00f
    const val MENU_PILL: Float = 1.10f
    const val MENU_CTA_PRIMARY: Float = 1.40f
    const val MENU_CTA_PRIMARY_COMPACT: Float = 1.38f
    const val MENU_CTA_CONFIRM: Float = 1.28f
    const val MENU_CTA_CONFIRM_ACCEPT: Float = 1.22f
    const val MENU_CTA_SECONDARY: Float = 1.20f
    const val MENU_CTA_SECONDARY_MUTED: Float = 1.16f
    const val MENU_CTA_COMPACT: Float = 1.14f
    const val MENU_UPGRADE_TITLE: Float = 1.24f
    const val MENU_UPGRADE_DESC: Float = 1.04f
    const val MENU_UPGRADE_DESC_LONG: Float = 0.98f
    const val MENU_UPGRADE_STAT: Float = 0.96f
    const val MENU_UPGRADE_STAT_LONG: Float = 0.94f
    const val MENU_HINT: Float = 1.00f

    // Settings screen typography scale tokens (larger bump for improved readability)
    const val SETTINGS_HEADER: Float = 1.70f
    const val SETTINGS_CLOSE_ICON: Float = 1.32f
    const val SETTINGS_SECTION_HEADER: Float = 1.06f
    const val SETTINGS_ROW_LABEL: Float = 1.24f
    const val SETTINGS_APP_TITLE: Float = 1.32f
    const val SETTINGS_VERSION_PILL: Float = 1.02f
    const val SETTINGS_TRUST_PILL: Float = 0.98f
    const val SETTINGS_COLOPHON: Float = 1.08f
    const val SETTINGS_STORE_LABEL: Float = 1.06f
    const val SETTINGS_DONE_CTA: Float = 1.42f
}
