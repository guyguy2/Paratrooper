package com.happypuppy.paratrooper.ui

import com.happypuppy.paratrooper.ParatrooperTacticalGdxGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Fast JVM UX & Visual Design Guard Tests aligned with android-ux-design Section 7:
 * 1. WCAG 2.1 Contrast Matrix across all dark-first tonal surfaces and accents.
 * 2. Touch-target floor (>= 48 virtual units) and minimum separation (>= 8) across HUD & modals.
 * 3. Splash/window background parity with BG_CANVAS (#0B1020) and cutout shortEdges mode.
 * 4. Pure-Kotlin sim/ package isolation (zero Android or libGDX imports).
 */
class TacticalUxGuardTest {

    @Test
    fun `wcagContrastMatrixMeetsAaFloorsAcrossAllUiRoles`() {
        val bodyPairs = listOf(
            "TEXT_PRIMARY on BG_CANVAS" to (TacticalUiTokens.TEXT_PRIMARY_HEX to TacticalUiTokens.BG_CANVAS_HEX),
            "TEXT_PRIMARY on SURFACE_HUD" to (TacticalUiTokens.TEXT_PRIMARY_HEX to TacticalUiTokens.SURFACE_HUD_HEX),
            "TEXT_PRIMARY on SURFACE_CARD" to (TacticalUiTokens.TEXT_PRIMARY_HEX to TacticalUiTokens.SURFACE_CARD_HEX),
            "TEXT_PRIMARY on SURFACE_CONTAINER_LOW" to (TacticalUiTokens.TEXT_PRIMARY_HEX to TacticalUiTokens.SURFACE_CONTAINER_LOW_HEX),
            "TEXT_PRIMARY on SURFACE_ELEVATED" to (TacticalUiTokens.TEXT_PRIMARY_HEX to TacticalUiTokens.SURFACE_ELEVATED_HEX),
            "TEXT_SECONDARY on SURFACE_HUD" to (TacticalUiTokens.TEXT_SECONDARY_HEX to TacticalUiTokens.SURFACE_HUD_HEX),
            "TEXT_SECONDARY on SURFACE_CARD" to (TacticalUiTokens.TEXT_SECONDARY_HEX to TacticalUiTokens.SURFACE_CARD_HEX),
            "TEXT_SECONDARY on SURFACE_CONTAINER_LOW" to (TacticalUiTokens.TEXT_SECONDARY_HEX to TacticalUiTokens.SURFACE_CONTAINER_LOW_HEX),
            "TEXT_SECONDARY on SURFACE_ELEVATED" to (TacticalUiTokens.TEXT_SECONDARY_HEX to TacticalUiTokens.SURFACE_ELEVATED_HEX),
            "DARK_INK on ACCENT_PRIMARY (Primary CTA)" to (TacticalUiTokens.DARK_INK_HEX to TacticalUiTokens.ACCENT_PRIMARY_HEX),
            "DARK_INK on ACCENT_DANGER (Destructive CTA)" to (TacticalUiTokens.DARK_INK_HEX to TacticalUiTokens.ACCENT_DANGER_HEX),
            "DARK_INK on ACCENT_SUCCESS (Badge)" to (TacticalUiTokens.DARK_INK_HEX to TacticalUiTokens.ACCENT_SUCCESS_HEX),
            "ACCENT_PRIMARY on SURFACE_CARD" to (TacticalUiTokens.ACCENT_PRIMARY_HEX to TacticalUiTokens.SURFACE_CARD_HEX),
            "ACCENT_SUCCESS on SURFACE_CARD" to (TacticalUiTokens.ACCENT_SUCCESS_HEX to TacticalUiTokens.SURFACE_CARD_HEX),
            "ACCENT_WARN on SURFACE_CARD" to (TacticalUiTokens.ACCENT_WARN_HEX to TacticalUiTokens.SURFACE_CARD_HEX),
            "ACCENT_DANGER on SURFACE_CONTAINER_LOW" to (TacticalUiTokens.ACCENT_DANGER_HEX to TacticalUiTokens.SURFACE_CONTAINER_LOW_HEX),
        )

        for ((label, pair) in bodyPairs) {
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue(
                "WCAG AA body contrast failed for $label: %.2f:1 (expected >= 4.5:1)".format(ratio),
                ratio >= 4.5,
            )
        }
    }

    @Test
    fun `allInteractiveTouchTargetsMeet48UnitFloorAndMinimumSpacing`() {
        val hud = TacticalHudAndModals(AppBuildInfo("1.0.0", 1L, false))
        // Test tall 20:9 Pixel_10 bounds (411dp width)
        hud.updateViewportBounds(-88f, 1124f)

        val allButtons = listOf(
            "soundBtnRect" to hud.soundBtnRect,
            "pauseBtnRect" to hud.pauseBtnRect,
            "readyPlayBtn" to hud.readyPlayBtn,
            "readySettingsBtn" to hud.readySettingsBtn,
            "pauseResumeBtn" to hud.pauseResumeBtn,
            "pauseSettingsBtn" to hud.pauseSettingsBtn,
            "pauseRestartBtn" to hud.pauseRestartBtn,
            "pauseMenuBtn" to hud.pauseMenuBtn,
            "confirmCancelBtn" to hud.confirmCancelBtn,
            "confirmAcceptBtn" to hud.confirmAcceptBtn,
            "upgradeCard0" to hud.upgradeCard0,
            "upgradeCard1" to hud.upgradeCard1,
            "upgradeCard2" to hud.upgradeCard2,
            "gameOverPlayAgainBtn" to hud.gameOverPlayAgainBtn,
            "gameOverSettingsBtn" to hud.gameOverSettingsBtn,
            "gameOverMenuBtn" to hud.gameOverMenuBtn,
            "settingsCloseBtn" to hud.settingsCloseBtn,
            "settingsSoundRow" to hud.settingsSoundRow,
            "settingsHapticsRow" to hud.settingsHapticsRow,
            "settingsMotionRow" to hud.settingsMotionRow,
            "settingsFpsRow" to hud.settingsFpsRow,
            "settingsRateRow" to hud.settingsRateRow,
            "settingsResetBestRow" to hud.settingsResetBestRow,
            "settingsDoneBtn" to hud.settingsDoneBtn,
        )

        val dpPerUnit411 = 411f / 540f
        val dpPerUnit360 = 360f / 540f

        for ((name, rect) in allButtons) {
            assertTrue("$name width ${rect.w} < ${TacticalUiTokens.TOUCH_MIN}", rect.w >= TacticalUiTokens.TOUCH_MIN)
            assertTrue("$name height ${rect.h} < ${TacticalUiTokens.TOUCH_MIN}", rect.h >= TacticalUiTokens.TOUCH_MIN)
            assertTrue(
                "$name physical width ${"%.1f".format(rect.w * dpPerUnit411)}dp < 48dp on 411dp phone",
                rect.w * dpPerUnit411 >= 48f,
            )
            assertTrue(
                "$name physical height ${"%.1f".format(rect.h * dpPerUnit411)}dp < 48dp on 411dp phone",
                rect.h * dpPerUnit411 >= 48f,
            )
            assertTrue(
                "$name compact width ${"%.1f".format(rect.w * dpPerUnit360)}dp < 42dp on 360dp phone",
                rect.w * dpPerUnit360 >= 42f,
            )
            assertTrue(
                "$name compact height ${"%.1f".format(rect.h * dpPerUnit360)}dp < 42dp on 360dp phone",
                rect.h * dpPerUnit360 >= 42f,
            )
        }

        // FLAK circular touch target diameter >= 48dp even on 360dp phones
        assertTrue("FLAK hit diameter < 48dp on 411dp", hud.flakHitRadius * 2f * dpPerUnit411 >= 48f)
        assertTrue("FLAK hit diameter < 48dp on 360dp", hud.flakHitRadius * 2f * dpPerUnit360 >= 48f)

        // Adjacent button separation >= 8dp on both 411dp and 360dp (>= 12u)
        val horizontalPairs = listOf(
            "HUD sound/pause" to (hud.soundBtnRect to hud.pauseBtnRect),
            "GameOver settings/menu" to (hud.gameOverSettingsBtn to hud.gameOverMenuBtn),
        )
        for ((label, pair) in horizontalPairs) {
            val (left, right) = pair
            val gap = right.x - (left.x + left.w)
            assertTrue("$label horizontal gap ${"%.1f".format(gap)}u < ${TacticalUiTokens.TOUCH_GAP_MIN}u", gap >= TacticalUiTokens.TOUCH_GAP_MIN)
            assertTrue("$label horizontal gap ${"%.1f".format(gap * dpPerUnit360)}dp < 8dp on 360dp", gap * dpPerUnit360 >= 8f)
        }

        val verticalPairs = listOf(
            "Ready Play/Settings" to (hud.readySettingsBtn to hud.readyPlayBtn),
            "Paused Menu/Restart" to (hud.pauseMenuBtn to hud.pauseRestartBtn),
            "Paused Restart/Settings" to (hud.pauseRestartBtn to hud.pauseSettingsBtn),
            "Paused Settings/Resume" to (hud.pauseSettingsBtn to hud.pauseResumeBtn),
            "Confirm Accept/Cancel" to (hud.confirmAcceptBtn to hud.confirmCancelBtn),
            "Upgrade 2/1" to (hud.upgradeCard2 to hud.upgradeCard1),
            "Upgrade 1/0" to (hud.upgradeCard1 to hud.upgradeCard0),
            "GameOver Settings/PlayAgain" to (hud.gameOverSettingsBtn to hud.gameOverPlayAgainBtn),
            "GameOver Menu/PlayAgain" to (hud.gameOverMenuBtn to hud.gameOverPlayAgainBtn),
            "Settings Done/ResetBest" to (hud.settingsDoneBtn to hud.settingsResetBestRow),
            "Settings Sound/Close" to (hud.settingsSoundRow to hud.settingsCloseBtn),
        )
        for ((label, pair) in verticalPairs) {
            val (lower, upper) = pair
            val gap = upper.y - (lower.y + lower.h)
            assertTrue("$label vertical gap ${"%.1f".format(gap)}u < ${TacticalUiTokens.TOUCH_GAP_MIN}u", gap >= TacticalUiTokens.TOUCH_GAP_MIN)
            assertTrue("$label vertical gap ${"%.1f".format(gap * dpPerUnit360)}dp < 8dp on 360dp", gap * dpPerUnit360 >= 8f)
        }

        // Modal cards never exceed CARD_MAX_W (420u)
        val cards = listOf(hud.readyCard, hud.pausedCard, hud.confirmCard, hud.levelCompleteCard, hud.gameOverCard, hud.settingsCard)
        for (card in cards) {
            assertTrue("Modal card width ${card.w} exceeds ${TacticalUiTokens.CARD_MAX_W}", card.w <= TacticalUiTokens.CARD_MAX_W)
        }

        // Settings Rate Us row sits cleanly above Reset High Score inside About card
        assertTrue(
            "settingsRateRow must sit inside settingsAboutCard",
            hud.settingsRateRow.y >= hud.settingsAboutCard.y &&
                hud.settingsRateRow.y + hud.settingsRateRow.h <= hud.settingsAboutCard.y + hud.settingsAboutCard.h,
        )
        assertTrue(
            "settingsRateRow must not overlap settingsResetBestRow",
            hud.settingsRateRow.y >= hud.settingsResetBestRow.y + hud.settingsResetBestRow.h,
        )
    }

    @Test
    fun `safeAreaInsetsKeepHudFlakAndSplashClearAcrossDisplayProfiles`() {
        val hud = TacticalHudAndModals(AppBuildInfo("1.0.0", 1L, false))

        // 1. Compact 16:9 screen with deep 56u top display cutout and 48u bottom nav bar
        hud.updateViewportBounds(
            bottomY = 0f,
            topY = 960f,
            leftX = 0f,
            rightX = 540f,
            safeTopWorld = 56f,
            safeBottomWorld = 48f,
        )
        assertTrue(
            "16:9 soundBtn top (${hud.soundBtnRect.y + hud.soundBtnRect.h}) intrudes into 56u top cutout (904)",
            hud.soundBtnRect.y + hud.soundBtnRect.h <= 960f - 56f,
        )
        assertTrue(
            "16:9 pauseBtn top (${hud.pauseBtnRect.y + hud.pauseBtnRect.h}) intrudes into 56u top cutout (904)",
            hud.pauseBtnRect.y + hud.pauseBtnRect.h <= 960f - 56f,
        )
        assertTrue(
            "16:9 FLAK bottom (${hud.flakBtnCenterY - hud.flakHitRadius}) intrudes into 48u bottom inset",
            hud.flakBtnCenterY - hud.flakHitRadius >= 48f,
        )
        assertTrue(
            "16:9 splash skip hint (${hud.splashSkipHintY}) intrudes into 48u bottom inset",
            hud.splashSkipHintY >= 48f + 24f,
        )

        // 2. 4:3 iPad wide viewport
        hud.updateViewportBounds(
            bottomY = 0f,
            topY = 960f,
            leftX = -90f,
            rightX = 630f,
            safeTopWorld = 24f,
            safeBottomWorld = 20f,
        )
        assertTrue(
            "4:3 iPad pauseBtn top (${hud.pauseBtnRect.y + hud.pauseBtnRect.h}) intrudes into top safe inset",
            hud.pauseBtnRect.y + hud.pauseBtnRect.h <= 960f - 24f,
        )

        // 3. Tall 20:9 Dynamic Island / Pixel_10 profile (82u top, 48u bottom)
        hud.updateViewportBounds(
            bottomY = -88f,
            topY = 1124f,
            leftX = 0f,
            rightX = 540f,
            safeTopWorld = 82f,
            safeBottomWorld = 48f,
        )
        assertTrue(
            "20:9 soundBtn top (${hud.soundBtnRect.y + hud.soundBtnRect.h}) intrudes into 82u Dynamic Island (${1124f - 82f})",
            hud.soundBtnRect.y + hud.soundBtnRect.h <= 1124f - 82f,
        )
        assertTrue(
            "20:9 pauseBtn top (${hud.pauseBtnRect.y + hud.pauseBtnRect.h}) intrudes into 82u Dynamic Island (${1124f - 82f})",
            hud.pauseBtnRect.y + hud.pauseBtnRect.h <= 1124f - 82f,
        )
        assertTrue(
            "20:9 FLAK bottom (${hud.flakBtnCenterY - hud.flakHitRadius}) intrudes into bottom safe inset (${-88f + 48f})",
            hud.flakBtnCenterY - hud.flakHitRadius >= -88f + 48f,
        )
        assertTrue(
            "20:9 splash skip hint (${hud.splashSkipHintY}) intrudes into bottom safe inset",
            hud.splashSkipHintY >= -88f + 48f + 24f,
        )

        // 4. Compact 16:9 with unusually tall 100u bottom navigation bar lifts FLAK cleanly above it
        hud.updateViewportBounds(
            bottomY = 0f,
            topY = 960f,
            leftX = 0f,
            rightX = 540f,
            safeTopWorld = 32f,
            safeBottomWorld = 100f,
        )
        assertTrue(
            "16:9 FLAK bottom (${hud.flakBtnCenterY - hud.flakHitRadius}) must lift above 100u bottom inset",
            hud.flakBtnCenterY - hud.flakHitRadius >= 100f,
        )
    }

    @Test
    fun `menuAndSettingsTypographyScalesMeetReadabilityFloorsAndFitContainers`() {
        val hud = TacticalHudAndModals(AppBuildInfo("1.0.0", 1L, false))
        val fntFile = File(resolveAppDir(), "src/main/assets/fonts/tactical_ui.fnt")
        assertTrue("tactical_ui.fnt must exist", fntFile.exists())

        val charAdvance = mutableMapOf<Int, Int>()
        val charRegex = Regex("""char id=(\d+).*?xadvance=(-?\d+)""")
        for (line in fntFile.readLines()) {
            val match = charRegex.find(line) ?: continue
            charAdvance[match.groupValues[1].toInt()] = match.groupValues[2].toInt()
        }
        val fixedDigitAdvance = ('0'..'9').maxOf { charAdvance[it.code] ?: 20 }
        val spaceAdvance = charAdvance[' '.code] ?: 10
        val unitScale = GameUiPrimitives.fontUnitScale

        fun measureWidth(text: String, scale: Float): Float {
            var adv = 0
            for (ch in text) {
                adv += if (ch in '0'..'9') fixedDigitAdvance else (charAdvance[ch.code] ?: spaceAdvance)
            }
            return adv * scale * unitScale
        }

        // Verify readability floors across all menus and focused sizing on Settings
        assertTrue("Ready hero title scale must be >= 2.0", TacticalUiTokens.MENU_TITLE_HERO >= 2.0f)
        assertTrue("Menu body scale must be >= 1.0", TacticalUiTokens.MENU_BODY >= 1.0f)
        assertTrue("Menu secondary CTA scale must be >= 1.16", TacticalUiTokens.MENU_CTA_SECONDARY >= 1.16f)
        assertTrue("Settings header scale must be >= 1.65", TacticalUiTokens.SETTINGS_HEADER >= 1.65f)
        assertTrue("Settings section header scale must be >= 1.04", TacticalUiTokens.SETTINGS_SECTION_HEADER >= 1.04f)
        assertTrue("Settings row label scale must be >= 1.20", TacticalUiTokens.SETTINGS_ROW_LABEL >= 1.20f)
        assertTrue("Settings version pill scale must be >= 1.0", TacticalUiTokens.SETTINGS_VERSION_PILL >= 1.0f)
        assertTrue("Settings trust pill scale must be >= 0.96", TacticalUiTokens.SETTINGS_TRUST_PILL >= 0.96f)
        assertTrue("Settings colophon scale must be >= 1.05", TacticalUiTokens.SETTINGS_COLOPHON >= 1.05f)
        assertTrue("Settings Done CTA scale must be >= 1.40", TacticalUiTokens.SETTINGS_DONE_CTA >= 1.40f)
        // Settings row labels must be noticeably larger than general menu body copy
        assertTrue(
            "Settings row labels should be larger than general menu body copy",
            TacticalUiTokens.SETTINGS_ROW_LABEL > TacticalUiTokens.MENU_BODY + 0.14f,
        )

        // All scales stay strictly downsampled (<= 1.0) on the 36px BMFont atlas
        val allMenuScales = listOf(
            TacticalUiTokens.MENU_TITLE_HERO,
            TacticalUiTokens.MENU_TITLE_LARGE,
            TacticalUiTokens.MENU_TITLE_PAUSED,
            TacticalUiTokens.MENU_TITLE_WAVE,
            TacticalUiTokens.MENU_TITLE_CONFIRM,
            TacticalUiTokens.MENU_SUBTITLE,
            TacticalUiTokens.MENU_BODY,
            TacticalUiTokens.MENU_CTA_PRIMARY,
            TacticalUiTokens.SETTINGS_HEADER,
            TacticalUiTokens.SETTINGS_ROW_LABEL,
            TacticalUiTokens.SETTINGS_DONE_CTA,
        )
        for (scale in allMenuScales) {
            assertTrue(
                "Scale $scale * $unitScale exceeds 1.0 native BMFont atlas size",
                scale * unitScale <= 1.0f,
            )
        }

        // Verify worst-case strings fit inside their containers with horizontal padding
        val cardInnerW = TacticalUiTokens.CARD_MAX_W - 32f
        val upgradeInnerW = hud.upgradeCard0.w - 38f
        val settingsToggleLeftX = ParatrooperUiControls.SETTINGS_TOGGLE_CENTER_X - ParatrooperUiControls.SETTINGS_TOGGLE_HALF_W
        val settingsRowMaxLabelW = settingsToggleLeftX - ParatrooperUiControls.SETTINGS_ROW_LABEL_X - 12f
        val cases = listOf(
            Triple("Ready title", "PARATROOPER" to TacticalUiTokens.MENU_TITLE_HERO, cardInnerW),
            Triple("Ready instruction 3", "Defend Bunker HP & stop 4-trooper breach" to TacticalUiTokens.MENU_BODY_COMPACT, cardInnerW),
            Triple("Ready best pill", "BEST SCORE  99999" to TacticalUiTokens.MENU_PILL, hud.readyBestPill.w - 16f),
            Triple("Paused stats", "WAVE 99  |  SCORE 99999  |  BEST 99999" to TacticalUiTokens.MENU_STAT_COMPACT, cardInnerW),
            Triple("Confirm title", "ABANDON CURRENT RUN?" to TacticalUiTokens.MENU_TITLE_CONFIRM, cardInnerW),
            Triple("Confirm warning", "Saved best score will be cleared to 0." to TacticalUiTokens.MENU_BODY_CONFIRM, cardInnerW),
            Triple("Upgrade Flak desc", "+25% Flak Radius & -1.0s CD (Min 3.0s)" to TacticalUiTokens.MENU_UPGRADE_DESC_LONG, upgradeInnerW),
            Triple("Upgrade Repair desc", "+1 Bunker HP (Max 3) & -1 Landed / Side" to TacticalUiTokens.MENU_UPGRADE_DESC_LONG, upgradeInnerW),
            Triple("Upgrade Repair stats", "HP 3/3 -> 3/3  |  Breach L:3 R:3" to TacticalUiTokens.MENU_UPGRADE_STAT_LONG, upgradeInnerW),
            Triple("Level complete hint", "Wave 04 incoming: Watch for Sapper rushers!" to TacticalUiTokens.MENU_HINT, cardInnerW),
            Triple("Game over new best", "NEW BEST!" to TacticalUiTokens.MENU_PILL, hud.newBestPill.w - 16f),
            Triple("Game over Main Menu btn", "MAIN MENU" to TacticalUiTokens.MENU_CTA_COMPACT, hud.gameOverMenuBtn.w - 16f),
            Triple("Settings header", "SETTINGS" to TacticalUiTokens.SETTINGS_HEADER, hud.settingsCloseBtn.x - 84f - 12f),
            Triple("Settings section", "ACCESSIBILITY & DISPLAY" to TacticalUiTokens.SETTINGS_SECTION_HEADER, hud.settingsDisplayCard.w - 16f),
            Triple("Settings motion row", "Reduced Motion (OS)" to TacticalUiTokens.SETTINGS_ROW_LABEL, settingsRowMaxLabelW),
            Triple("Settings version pill", "Version 10.20.30 (999)" to TacticalUiTokens.SETTINGS_VERSION_PILL, hud.versionPillRect.w - 16f),
            Triple("Settings trust pill", "Offline - Ad-free - No data collected" to TacticalUiTokens.SETTINGS_TRUST_PILL, hud.trustPillRect.w - 16f),
            Triple("Settings colophon", "Happy Puppy Apps" to TacticalUiTokens.SETTINGS_COLOPHON, 384f - 98f - 12f),
            Triple("Settings Done CTA", "DONE" to TacticalUiTokens.SETTINGS_DONE_CTA, hud.settingsDoneBtn.w - 24f),
        )
        for ((label, textAndScale, maxW) in cases) {
            val (text, scale) = textAndScale
            val width = measureWidth(text, scale)
            assertTrue(
                "$label ('$text' at $scale) width ${"%.1f".format(width)} exceeds max ${"%.1f".format(maxW)}",
                width <= maxW,
            )
        }

        // Settings Rate Us label + store badge must not collide horizontally
        val rateUsEndX = 98f + measureWidth("Rate Us", TacticalUiTokens.SETTINGS_ROW_LABEL)
        val storeStartX = 394f - measureWidth("Play Store", TacticalUiTokens.SETTINGS_STORE_LABEL)
        assertTrue(
            "Rate Us label (ends %.1f) overlaps store label (starts %.1f)".format(rateUsEndX, storeStartX),
            storeStartX - rateUsEndX >= 24f,
        )

        // Settings version & trust pills stay inside settingsAboutCard without overlapping
        assertTrue(
            "versionPillRect must sit inside settingsAboutCard and clear of studio logo",
            hud.versionPillRect.x >= hud.settingsAboutCard.x &&
                hud.versionPillRect.x + hud.versionPillRect.w <= 384f - 8f &&
                hud.versionPillRect.y + hud.versionPillRect.h <= hud.settingsAboutCard.y + hud.settingsAboutCard.h,
        )
        assertTrue(
            "trustPillRect must sit inside settingsAboutCard below versionPillRect",
            hud.trustPillRect.x >= hud.settingsAboutCard.x &&
                hud.trustPillRect.x + hud.trustPillRect.w <= hud.settingsAboutCard.x + hud.settingsAboutCard.w &&
                hud.trustPillRect.y + hud.trustPillRect.h + 4f <= hud.versionPillRect.y,
        )
    }

    @Test
    fun `playStoreLinksUseExpectedPackageFormat`() {
        assertEquals(
            "market://details?id=com.happypuppy.paratrooper",
            ParatrooperTacticalGdxGame.playStoreMarketUri("com.happypuppy.paratrooper"),
        )
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.happypuppy.paratrooper",
            ParatrooperTacticalGdxGame.playStoreWebUrl("com.happypuppy.paratrooper"),
        )
    }

    @Test
    fun `themeResourcesMatchCanvasBackgroundAndCutoutContract`() {
        val projectRoot = resolveAppDir()
        val colorsXml = File(projectRoot, "src/main/res/values/colors.xml").readText()
        val stylesXml = File(projectRoot, "src/main/res/values/styles.xml").readText()
        val stylesV28Xml = File(projectRoot, "src/main/res/values-v28/styles.xml").readText()
        val stylesV31File = File(projectRoot, "src/main/res/values-v31/styles.xml")
        val stylesV35File = File(projectRoot, "src/main/res/values-v35/styles.xml")
        val manifestXml = File(projectRoot, "src/main/AndroidManifest.xml").readText()
        val splashIcon = File(projectRoot, "src/main/res/drawable/ic_splash.xml")
        val splashBranding = File(projectRoot, "src/main/res/drawable-xxxhdpi/splash_branding_happy_puppy.webp")
        val studioLogo = File(projectRoot, "src/main/assets/images/happy_puppy_logo.png")

        assertTrue("colors.xml must pin #0B1020", colorsXml.contains("#0B1020", ignoreCase = true))
        assertTrue("styles.xml must set windowBackground", stylesXml.contains("android:windowBackground"))
        assertTrue("styles.xml must define ParatrooperTheme.Starting", stylesXml.contains("ParatrooperTheme.Starting"))
        assertTrue("styles.xml must inherit Theme.SplashScreen", stylesXml.contains("Theme.SplashScreen"))
        assertTrue("styles.xml must set windowSplashScreenBackground", stylesXml.contains("windowSplashScreenBackground"))
        assertTrue("styles.xml must set windowSplashScreenAnimatedIcon", stylesXml.contains("windowSplashScreenAnimatedIcon"))
        assertTrue("styles.xml must set postSplashScreenTheme", stylesXml.contains("postSplashScreenTheme"))
        assertTrue("styles-v28.xml must set shortEdges cutout mode", stylesV28Xml.contains("shortEdges"))
        assertTrue("values-v31/styles.xml must exist", stylesV31File.exists())
        val stylesV31Xml = stylesV31File.readText()
        assertTrue("values-v31/styles.xml must define ParatrooperTheme.Starting", stylesV31Xml.contains("ParatrooperTheme.Starting"))
        assertTrue("values-v31/styles.xml must set windowSplashScreenBrandingImage", stylesV31Xml.contains("windowSplashScreenBrandingImage"))
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()
        assertTrue("values-v35/styles.xml must override ParatrooperTheme.Base", stylesV35Xml.contains("ParatrooperTheme.Base"))
        assertTrue("values-v35/styles.xml must set windowBackground", stylesV35Xml.contains("android:windowBackground"))
        assertTrue("values-v35/styles.xml must set always cutout mode", stylesV35Xml.contains("always"))
        assertTrue("values-v35/styles.xml must omit deprecated statusBarColor", !stylesV35Xml.contains("android:statusBarColor"))
        assertTrue("values-v35/styles.xml must omit deprecated navigationBarColor", !stylesV35Xml.contains("android:navigationBarColor"))
        assertTrue("AndroidManifest.xml must apply ParatrooperTheme.Starting", manifestXml.contains("@style/ParatrooperTheme.Starting"))
        assertTrue("res/drawable/ic_splash.xml must exist", splashIcon.exists())
        assertTrue("res/drawable-xxxhdpi/splash_branding_happy_puppy.webp must exist", splashBranding.exists() && splashBranding.length() > 0L)
        assertTrue("assets/images/happy_puppy_logo.png must exist", studioLogo.exists() && studioLogo.length() > 0L)
    }

    @Test
    fun `proguardRulesAvoidBlanketLibgdxKeepWildcards`() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun `simPackageContainsZeroAndroidOrLibgdxImports`() {
        val simDir = File(resolveAppDir().parentFile, "core/src/main/kotlin/com/happypuppy/paratrooper/sim")
        val ktFiles = simDir.listFiles { f -> f.extension == "kt" }?.toList().orEmpty()
        assertTrue("Expected pure-Kotlin files in sim/", ktFiles.isNotEmpty())
        for (file in ktFiles) {
            val text = file.readText()
            assertTrue("${file.name} must not import android.*", !text.contains("import android."))
            assertTrue("${file.name} must not import com.badlogic.gdx.*", !text.contains("import com.badlogic.gdx."))
        }
    }

    @Test
    fun `all16BitSpriteAssetsExistAndAreValidPngs`() {
        val assetsDir = File(resolveAppDir(), "src/main/assets")
        val pngSignature = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
        )
        for (relPath in ParatrooperSprites.REQUIRED_ASSETS) {
            val file = File(assetsDir, relPath)
            assertTrue("Missing 16-bit asset: $relPath", file.exists())
            assertTrue("Empty 16-bit asset: $relPath", file.length() > pngSignature.size)
            val header = file.inputStream().use { stream ->
                val buf = ByteArray(8)
                val read = stream.read(buf)
                if (read == 8) buf else ByteArray(0)
            }
            assertTrue(
                "Invalid PNG header in $relPath",
                header.contentEquals(pngSignature),
            )
        }
    }

    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/res").exists()) cwd else File(cwd, "app")
    }

    private fun contrastRatio(fgHex: Int, bgHex: Int): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(hex: Int): Double {
        val r = linearize(((hex shr 16) and 0xFF) / 255.0)
        val g = linearize(((hex shr 8) and 0xFF) / 255.0)
        val b = linearize((hex and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
