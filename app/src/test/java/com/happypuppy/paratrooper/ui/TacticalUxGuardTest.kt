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
        // Test both 16:9 default and tall 20:9 Pixel_10 bounds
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

        for ((name, rect) in allButtons) {
            assertTrue("$name width ${rect.w} < ${TacticalUiTokens.TOUCH_MIN}", rect.w >= TacticalUiTokens.TOUCH_MIN)
            assertTrue("$name height ${rect.h} < ${TacticalUiTokens.TOUCH_MIN}", rect.h >= TacticalUiTokens.TOUCH_MIN)
        }

        // FLAK circular touch target diameter >= 48
        assertTrue("FLAK hit diameter < 48", hud.flakHitRadius * 2f >= TacticalUiTokens.TOUCH_MIN)

        // Adjacent button separation >= 8u
        assertTrue("HUD sound/pause horizontal gap < 8u", hud.pauseBtnRect.x - (hud.soundBtnRect.x + hud.soundBtnRect.w) >= TacticalUiTokens.TOUCH_GAP_MIN)
        assertTrue("Ready CTA gap < 8u", hud.readyPlayBtn.y - (hud.readySettingsBtn.y + hud.readySettingsBtn.h) >= TacticalUiTokens.TOUCH_GAP_MIN)
        assertTrue("Confirm CTA gap < 8u", hud.confirmCancelBtn.y - (hud.confirmAcceptBtn.y + hud.confirmAcceptBtn.h) >= TacticalUiTokens.TOUCH_GAP_MIN)
        assertTrue("GameOver side-by-side gap < 8u", hud.gameOverMenuBtn.x - (hud.gameOverSettingsBtn.x + hud.gameOverSettingsBtn.w) >= TacticalUiTokens.TOUCH_GAP_MIN)
        assertTrue("Upgrade card 0-1 gap < 8u", hud.upgradeCard0.y - (hud.upgradeCard1.y + hud.upgradeCard1.h) >= TacticalUiTokens.TOUCH_GAP_MIN)
        assertTrue("Upgrade card 1-2 gap < 8u", hud.upgradeCard1.y - (hud.upgradeCard2.y + hud.upgradeCard2.h) >= TacticalUiTokens.TOUCH_GAP_MIN)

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
