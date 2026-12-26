package com.happypuppy.paratrooper.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.paratrooper.sim.GamePhase
import com.happypuppy.paratrooper.sim.TacticalEngine
import com.happypuppy.paratrooper.sim.TacticalUpgrade
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ConfirmAction {
    NONE,
    QUIT_TO_MENU,
    RESTART_RUN,
    RESET_BEST,
}

data class SafeInsetsPx(
    val top: Float = 0f,
    val bottom: Float = 0f,
    val left: Float = 0f,
    val right: Float = 0f,
)

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotion: Boolean,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
    val storeLabel: String = "Play Store",
    val showRateApp: Boolean = true,
)

/**
 * Calm Option A 2-row HUD, pointer-isolated bottom-right FLAK button,
 * and M3-inspired tonal modal cards in 540x960 Y-up virtual coordinates
 * (extending seamlessly edge-to-edge on 20:9 displays).
 */
class TacticalHudAndModals(
    private val buildInfo: AppBuildInfo,
) : Disposable {
    // Dynamic edge-to-edge viewport anchors updated in resize()
    var visibleLeftX: Float = 0f
        private set
    var visibleRightX: Float = TacticalEngine.WORLD_W
        private set
    var visibleBottomY: Float = 0f
        private set
    var visibleTopY: Float = TacticalEngine.WORLD_H
        private set
    var hudBottomY: Float = ParatrooperUiControls.DEFAULT_HUD_BOTTOM_Y
        private set
    var safeTopWorld: Float = 0f
        private set
    var safeBottomWorld: Float = 0f
        private set
    var safeLeftWorld: Float = 0f
        private set
    var safeRightWorld: Float = 0f
        private set
    var hudLeftX: Float = 18f
        private set
    var hudRightX: Float = 524f
        private set
    var splashSkipHintY: Float = 62f
        private set
    var splashBarY: Float = 92f
        private set

    // Top HUD interactive buttons (64x64u >= 48.7dp on 411dp phones, 12u gap >= 8dp on 360dp)
    var soundBtnRect = HitRect(392f, ParatrooperUiControls.DEFAULT_HUD_BOTTOM_Y + 40f, 64f, 64f)
        private set
    var pauseBtnRect = HitRect(468f, ParatrooperUiControls.DEFAULT_HUD_BOTTOM_Y + 40f, 64f, 64f)
        private set

    // Bottom-right FLAK thumb button (diameter 70u visual / 84u hit target, lifts clear of bottom/right safe insets)
    var flakBtnCenterX: Float = ParatrooperUiControls.DEFAULT_FLAK_CENTER_X
        private set
    var flakBtnCenterY: Float = ParatrooperUiControls.DEFAULT_FLAK_CENTER_Y
        private set
    val flakVisualRadius = 35f
    val flakHitRadius = ParatrooperUiControls.FLAK_HIT_RADIUS

    // Modal cards (width 420 <= TacticalUiTokens.CARD_MAX_W; all interactive targets >= 64u with >= 12u gaps)
    val readyCard = HitRect(60f, 208f, 420f, 480f)
    val readyBestPill = HitRect(152f, 404f, 236f, 36f)
    val readyPlayBtn = HitRect(108f, 316f, 324f, 64f)
    val readySettingsBtn = HitRect(108f, 236f, 324f, 64f)

    val pausedCard = HitRect(60f, 180f, 420f, 524f)
    val pauseResumeBtn = HitRect(108f, 446f, 324f, 64f)
    val pauseSettingsBtn = HitRect(108f, 368f, 324f, 64f)
    val pauseRestartBtn = HitRect(108f, 290f, 324f, 64f)
    val pauseMenuBtn = HitRect(108f, 212f, 324f, 64f)

    val confirmCard = HitRect(60f, 276f, 420f, 344f)
    val confirmCancelBtn = HitRect(108f, 384f, 324f, 64f)
    val confirmAcceptBtn = HitRect(108f, 304f, 324f, 64f)

    val levelCompleteCard = HitRect(60f, 168f, 420f, 596f)
    val upgradeCard0 = HitRect(84f, 530f, 372f, 114f)
    val upgradeCard1 = HitRect(84f, 400f, 372f, 114f)
    val upgradeCard2 = HitRect(84f, 270f, 372f, 114f)

    val gameOverCard = HitRect(60f, 190f, 420f, 516f)
    val newBestPill = HitRect(184f, 588f, 172f, 32f)
    val gameOverPlayAgainBtn = HitRect(108f, 304f, 324f, 64f)
    val gameOverSettingsBtn = HitRect(108f, 224f, 154f, 64f)
    val gameOverMenuBtn = HitRect(278f, 224f, 154f, 64f)

    // Option A Settings modal with grouped cards and dedicated Close (X) + Done
    val settingsCard = HitRect(60f, 48f, 420f, 828f)
    val settingsCloseBtn = HitRect(396f, 796f, 64f, 64f)
    val settingsAudioCard = HitRect(80f, 618f, 380f, 128f)
    val settingsSoundRow = HitRect(80f, 682f, 380f, 64f)
    val settingsHapticsRow = HitRect(80f, 618f, 380f, 64f)
    val settingsDisplayCard = HitRect(80f, 456f, 380f, 128f)
    val settingsMotionRow = HitRect(80f, 520f, 380f, 64f)
    val settingsFpsRow = HitRect(80f, 456f, 380f, 64f)
    val settingsAboutCard = HitRect(80f, 148f, 380f, 274f)
    val settingsRateRow = HitRect(80f, 212f, 380f, 64f)
    val settingsResetBestRow = HitRect(80f, 148f, 380f, 64f)
    val settingsDoneBtn = HitRect(108f, 66f, 324f, 64f)

    private val versionPillText = "Version ${buildInfo.versionName} (${buildInfo.versionCode})"
    val versionPillRect = HitRect(98f, 348f, 206f, 30f)
    val trustPillRect = HitRect(96f, 312f, 348f, 30f)
    private val wavePillRect = HitRect(204f, 0f, 112f, 32f)
    private val upgradePillRect = HitRect(204f, 0f, 112f, 24f)

    // Cached HUD & modal strings (dirty-only updates, zero per-frame StringBuilder churn)
    private var lastScore = -1
    private var lastWave = -1
    private var lastFlakPct = -1
    private var lastRapid = -1
    private var lastWide = -1

    private var cachedScoreText = "SCORE 00000"
    private var cachedWaveText = "WAVE 01"
    private var cachedFlakSubText = "0%"
    private var cachedUpgradeText = ""
    private var cachedFpsText = "60 FPS"
    private var fpsAccum = 0f

    private var lastReadyHighScore = -1
    private var cachedReadyBestText = "BEST SCORE  00000"

    private var lastPausedWave = -1
    private var lastPausedScore = -1
    private var lastPausedBest = -1
    private var cachedPausedStatsText = "WAVE 01  |  SCORE 00000  |  BEST 00000"

    private var lastLcWave = -1
    private var lastLcRapid = -1
    private var lastLcWide = -1
    private var lastLcFlakCdTenths = -1
    private var lastLcBunkerHp = -1
    private var lastLcMaxBunkerHp = -1
    private var lastLcLeftLanded = -1
    private var lastLcRightLanded = -1
    private var cachedLcTitle = "WAVE 01 CLEARED"
    private var cachedLcRapidStat = "Lv.0 -> Lv.1"
    private var cachedLcFlakStat = "Lv.0  |  CD 8.0s"
    private var cachedLcRepairStat = "HP 3/3 -> 3/3  |  Breach L:0 R:0"
    private var cachedLcNextWaveHint = "Tap an upgrade card to launch Wave 02"

    private var lastGoScore = -1
    private var lastGoBest = -1
    private var lastGoWavesCleared = -1
    private var cachedGoScoreText = "SCORE 00000  |  BEST 00000"
    private var cachedGoWavesText = "WAVES CLEARED: 00"

    private val scratchSplashBg = Color()
    private val scratchSplashAccent = Color()
    private val scratchSplashSuccess = Color()
    private val scratchSplashTextPrimary = Color()
    private val scratchSplashTextSecondary = Color()
    private val scratchFlakDim = Color(
        GameUiPalette.TEXT_SECONDARY.r,
        GameUiPalette.TEXT_SECONDARY.g,
        GameUiPalette.TEXT_SECONDARY.b,
        0.62f,
    )
    private var happyPuppyLogo: Texture? = null
    private var happyPuppyLogoChecked = false

    fun updateViewportBounds(
        bottomY: Float,
        topY: Float,
        leftX: Float = 0f,
        rightX: Float = TacticalEngine.WORLD_W,
        safeTopWorld: Float = 0f,
        safeBottomWorld: Float = 0f,
        safeLeftWorld: Float = 0f,
        safeRightWorld: Float = 0f,
    ) {
        visibleLeftX = leftX
        visibleRightX = rightX
        visibleBottomY = bottomY
        visibleTopY = topY
        this.safeTopWorld = safeTopWorld.coerceAtLeast(0f)
        this.safeBottomWorld = safeBottomWorld.coerceAtLeast(0f)
        this.safeLeftWorld = safeLeftWorld.coerceAtLeast(0f)
        this.safeRightWorld = safeRightWorld.coerceAtLeast(0f)

        val baseStatusInset = if (topY > TacticalEngine.WORLD_H + 20f) 48f else 28f
        val statusInset = maxOf(baseStatusInset, this.safeTopWorld + 8f)
        val hudContentH = 112f
        val clearTopHudBottomY = topY - (hudContentH + statusInset)
        // Clear deep display cutouts even on compact 16:9 screens rather than pinning buttons into the cutout.
        hudBottomY = clearTopHudBottomY.coerceAtLeast(TacticalEngine.PLAY_TOP - 80f)

        hudLeftX = maxOf(18f, visibleLeftX + this.safeLeftWorld + 10f)
        hudRightX = minOf(524f, visibleRightX - this.safeRightWorld - 10f)

        val btnW = TacticalUiTokens.TOUCH_MIN
        val btnH = TacticalUiTokens.TOUCH_MIN
        val btnGap = TacticalUiTokens.TOUCH_GAP_MIN
        val pauseRight = minOf(532f, visibleRightX - this.safeRightWorld - 8f)
        val pauseX = pauseRight - btnW
        val soundX = pauseX - btnGap - btnW
        val btnY = hudBottomY + 40f
        soundBtnRect = HitRect(soundX, btnY, btnW, btnH)
        pauseBtnRect = HitRect(pauseX, btnY, btnW, btnH)

        flakBtnCenterX = minOf(
            ParatrooperUiControls.DEFAULT_FLAK_CENTER_X,
            visibleRightX - this.safeRightWorld - flakHitRadius - 8f,
        )
        flakBtnCenterY = maxOf(
            ParatrooperUiControls.DEFAULT_FLAK_CENTER_Y,
            visibleBottomY + this.safeBottomWorld + flakHitRadius + 12f,
        )

        val safeFloorY = visibleBottomY + this.safeBottomWorld
        splashSkipHintY = maxOf(visibleBottomY + 62f, safeFloorY + 34f)
        splashBarY = splashSkipHintY + 30f
    }

    fun isInsideFlakButton(x: Float, y: Float): Boolean =
        hypot(x - flakBtnCenterX, y - flakBtnCenterY) <= flakHitRadius

    fun updateThrottledTelemetry(dt: Float, fps: Int) {
        fpsAccum += dt
        if (fpsAccum >= 0.25f) {
            fpsAccum = 0f
            cachedFpsText = "${fps.coerceIn(0, 999)} FPS"
        }
    }

    fun drawHud(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
        soundEnabled: Boolean,
        reducedMotion: Boolean,
        showFps: Boolean,
    ) {
        refreshCachedHudStrings(engine)

        val row1Y = hudBottomY + 72f
        val wavePillY = row1Y - wavePillRect.h * 0.5f
        val upgradePillY = hudBottomY + 12f
        val hasUpgrades = engine.rapidLoaderStacks > 0 || engine.wideFlakStacks > 0

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Edge-to-edge translucent top HUD surface (extends seamlessly up to visibleTopY & full width on iPad)
        val fullW = visibleRightX - visibleLeftX
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(visibleLeftX, hudBottomY, fullW, visibleTopY - hudBottomY)
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.55f)
        shapes.rect(visibleLeftX, hudBottomY, fullW, 2f)

        // Centered WAVE tonal pill with crisp emerald outline
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = wavePillRect.x,
            y = wavePillY,
            w = wavePillRect.w,
            h = wavePillRect.h,
            radius = 16f,
            borderWidth = 1.5f,
            borderColor = GameUiPalette.ACCENT_SUCCESS,
            fillColor = GameUiPalette.SURFACE_CONTAINER_LOW,
        )

        // Optional active-upgrade tonal pill (shown only once player unlocks an upgrade)
        if (hasUpgrades) {
            GameUiPrimitives.drawOutlinedRoundedRect(
                shapes = shapes,
                x = upgradePillRect.x,
                y = upgradePillY,
                w = upgradePillRect.w,
                h = upgradePillRect.h,
                radius = 12f,
                borderWidth = 1f,
                borderColor = GameUiPalette.BORDER_SUBTLE,
                fillColor = GameUiPalette.SURFACE_ELEVATED,
            )
        }

        // Top-right Audio & Pause tactile icon buttons (64x64u hit rects with sleek inset visual chrome)
        val hudVisualPadX = 3f
        val hudVisualPadY = 5f
        val soundVisX = soundBtnRect.x + hudVisualPadX
        val soundVisY = soundBtnRect.y + hudVisualPadY
        val soundVisW = soundBtnRect.w - hudVisualPadX * 2f
        val soundVisH = soundBtnRect.h - hudVisualPadY * 2f
        val pauseVisX = pauseBtnRect.x + hudVisualPadX
        val pauseVisY = pauseBtnRect.y + hudVisualPadY
        val pauseVisW = pauseBtnRect.w - hudVisualPadX * 2f
        val pauseVisH = pauseBtnRect.h - hudVisualPadY * 2f
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = soundVisX,
            y = soundVisY,
            w = soundVisW,
            h = soundVisH,
            radius = 12f,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = pauseVisX,
            y = pauseVisY,
            w = pauseVisW,
            h = pauseVisH,
            radius = 12f,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
        // Bottom accent status bars inside buttons
        shapes.color = if (soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER
        shapes.rect(soundVisX + 11f, soundVisY + 5f, soundVisW - 22f, 3f)
        shapes.color = if (engine.phase == GamePhase.PAUSED) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY
        shapes.rect(pauseVisX + 11f, pauseVisY + 5f, pauseVisW - 22f, 3f)

        // Vector icons inside top-right buttons
        GameUiPrimitives.drawSpeakerIcon(shapes, soundBtnRect.centerX, soundBtnRect.centerY + 2f, soundEnabled)
        GameUiPrimitives.drawPauseIcon(shapes, pauseBtnRect.centerX, pauseBtnRect.centerY + 2f, engine.phase == GamePhase.PAUSED)

        // Row 2 Left: 3 rounded Bunker HP pills
        for (i in 0 until TacticalEngine.MAX_BUNKER_HP) {
            val px = hudLeftX + i * 34f
            val fill = if (i < engine.bunkerHp) {
                when (engine.bunkerHp) {
                    3 -> GameUiPalette.ACCENT_SUCCESS
                    2 -> GameUiPalette.ACCENT_WARN
                    else -> GameUiPalette.ACCENT_DANGER
                }
            } else {
                GameUiPalette.SURFACE_ELEVATED
            }
            GameUiPrimitives.drawRoundedRectFilled(shapes, px, hudBottomY + 12f, 28f, 12f, 4f, fill)
        }

        // Bottom-right FLAK Thumb Button (glow + dark tonal disc)
        if (engine.isFlakReady) {
            val glow = if (reducedMotion) 0.24f else 0.18f + 0.14f * abs(sin(engine.elapsed * 5.5f))
            shapes.setColor(0.961f, 0.620f, 0.043f, glow)
            shapes.circle(flakBtnCenterX, flakBtnCenterY, flakVisualRadius + 7f, 30)
        }
        shapes.setColor(0.067f, 0.094f, 0.173f, 0.94f)
        shapes.circle(flakBtnCenterX, flakBtnCenterY, flakVisualRadius, 30)
        if (engine.isFlakReady) {
            val innerPulse = if (reducedMotion) 0.18f else 0.14f + 0.10f * abs(sin(engine.elapsed * 5.5f))
            shapes.setColor(0.961f, 0.620f, 0.043f, innerPulse)
            shapes.circle(flakBtnCenterX, flakBtnCenterY, flakVisualRadius - 4f, 26)
        }

        // Thick FLAK progress ring drawn with crisp rectLine segments
        drawThickCircleProgressArc(
            shapes = shapes,
            cx = flakBtnCenterX,
            cy = flakBtnCenterY,
            radius = flakVisualRadius - 2.5f,
            thickness = 3.2f,
            fraction = engine.flakCharge,
            color = if (engine.isFlakReady) GameUiPalette.ACCENT_WARN else GameUiPalette.ACCENT_PRIMARY,
        )

        // FLAK airburst vector icon (centered when ready; shifted up and dimmed while charging)
        if (engine.isFlakReady) {
            GameUiPrimitives.drawFlakBurstIcon(
                shapes = shapes,
                cx = flakBtnCenterX,
                cy = flakBtnCenterY,
                color = GameUiPalette.ACCENT_WARN,
                coreColor = GameUiPalette.TEXT_PRIMARY,
                scale = 1.12f,
                showReticle = true,
            )
        } else {
            GameUiPrimitives.drawFlakBurstIcon(
                shapes = shapes,
                cx = flakBtnCenterX,
                cy = flakBtnCenterY + 8f,
                color = scratchFlakDim,
                coreColor = GameUiPalette.BG_CANVAS,
                scale = 0.78f,
                showReticle = false,
            )
        }
        shapes.end()

        // Crisp subtle outer ring for FLAK button
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.circle(flakBtnCenterX, flakBtnCenterY, flakVisualRadius, 30)
        shapes.end()

        // HUD & FLAK text pass
        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, cachedScoreText, hudLeftX, row1Y + 13f, 1.32f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedWaveText, wavePillRect.centerX, row1Y, 1.05f, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.drawLeftText(batch, font, "BUNKER", hudLeftX, hudBottomY + 46f, 0.78f, GameUiPalette.TEXT_SECONDARY)
        if (hasUpgrades) {
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                cachedUpgradeText,
                upgradePillRect.centerX,
                upgradePillY + upgradePillRect.h * 0.5f,
                0.78f,
                GameUiPalette.ACCENT_PRIMARY,
            )
        }
        if (showFps) {
            GameUiPrimitives.drawRightText(batch, font, layout, cachedFpsText, hudRightX, hudBottomY + 29f, 0.85f, GameUiPalette.TEXT_SECONDARY)
        }

        // Compact numeric charge readout shown only while charging
        if (!engine.isFlakReady) {
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                cachedFlakSubText,
                flakBtnCenterX,
                flakBtnCenterY - 14f,
                0.78f,
                GameUiPalette.TEXT_SECONDARY,
            )
        }
        batch.end()
    }

    fun drawActiveModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
        settingsOpen: Boolean,
        confirmAction: ConfirmAction,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        reducedMotionSetting: Boolean,
        showFps: Boolean,
        systemReducedMotion: Boolean = buildInfo.systemReducedMotion,
    ) {
        if (confirmAction != ConfirmAction.NONE) {
            drawConfirmModal(shapes, batch, font, layout, confirmAction)
            return
        }
        if (settingsOpen) {
            drawSettingsModal(
                shapes = shapes,
                batch = batch,
                font = font,
                layout = layout,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                reducedMotionSetting = reducedMotionSetting,
                showFps = showFps,
                systemReducedMotion = systemReducedMotion,
            )
            return
        }
        when (engine.phase) {
            GamePhase.READY -> drawReadyModal(shapes, batch, font, layout, engine)
            GamePhase.PAUSED -> drawPausedModal(shapes, batch, font, layout, engine)
            GamePhase.LEVEL_COMPLETE -> drawLevelCompleteModal(shapes, batch, font, layout, engine)
            GamePhase.GAME_OVER -> drawGameOverModal(shapes, batch, font, layout, engine)
            GamePhase.PLAYING -> Unit
        }
    }

    private fun drawReadyModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
    ) {
        val readySettingsTextW = measureTextWidth(font, layout, "SETTINGS", TacticalUiTokens.MENU_CTA_SECONDARY)
        val readySettingsIconD = 18f
        val readySettingsTotalW = readySettingsIconD + ParatrooperUiControls.ICON_GAP_STANDARD + readySettingsTextW
        val readySettingsStartX = readySettingsBtn.centerX - readySettingsTotalW * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            TacticalEngine.WORLD_W,
            visibleBottomY,
            visibleTopY,
            readyCard,
            GameUiPalette.ACCENT_PRIMARY,
            visibleLeftX,
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes,
            readyBestPill.x,
            readyBestPill.y,
            readyBestPill.w,
            readyBestPill.h,
            readyBestPill.h * 0.5f,
            1f,
            GameUiPalette.BORDER_SUBTLE,
            GameUiPalette.SURFACE_CONTAINER_LOW,
        )
        GameUiPrimitives.drawButtonFilled(shapes, readyPlayBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes,
            readySettingsBtn.x,
            readySettingsBtn.y,
            readySettingsBtn.w,
            readySettingsBtn.h,
            TacticalUiTokens.RADIUS_MD,
            1.2f,
            GameUiPalette.BORDER_SUBTLE,
            GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawSettingsGearIcon(
            shapes = shapes,
            cx = readySettingsStartX + readySettingsIconD * 0.5f,
            cy = readySettingsBtn.centerY,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.76f,
        )
        shapes.end()

        if (engine.highScore != lastReadyHighScore) {
            lastReadyHighScore = engine.highScore
            cachedReadyBestText = "BEST SCORE  ${pad5(lastReadyHighScore)}"
        }

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PARATROOPER", 270f, 640f, TacticalUiTokens.MENU_TITLE_HERO, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TACTICAL COMMAND", 270f, 594f, TacticalUiTokens.MENU_SUBTITLE, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Hold & drag to aim autocannon", 270f, 544f, TacticalUiTokens.MENU_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Tap FLAK when charged for airburst", 270f, 510f, TacticalUiTokens.MENU_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Defend Bunker HP & stop 4-trooper breach", 270f, 476f, TacticalUiTokens.MENU_BODY_COMPACT, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedReadyBestText, readyBestPill.centerX, readyBestPill.centerY, TacticalUiTokens.MENU_PILL, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DEPLOY", readyPlayBtn.centerX, readyPlayBtn.centerY, TacticalUiTokens.MENU_CTA_PRIMARY, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawLeftCenteredText(
            batch = batch,
            font = font,
            layout = layout,
            text = "SETTINGS",
            x = readySettingsStartX + readySettingsIconD + ParatrooperUiControls.ICON_GAP_STANDARD,
            centerY = readySettingsBtn.centerY,
            scale = TacticalUiTokens.MENU_CTA_SECONDARY,
            color = GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun drawPausedModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
    ) {
        val iconD = 18f
        val iconGap = ParatrooperUiControls.ICON_GAP_STANDARD
        val setStartX = pauseSettingsBtn.centerX - (iconD + iconGap + measureTextWidth(font, layout, "SETTINGS", TacticalUiTokens.MENU_CTA_SECONDARY)) * 0.5f
        val resStartX = pauseRestartBtn.centerX - (iconD + iconGap + measureTextWidth(font, layout, "RESTART", TacticalUiTokens.MENU_CTA_SECONDARY)) * 0.5f
        val menuStartX = pauseMenuBtn.centerX - (iconD + iconGap + measureTextWidth(font, layout, "MAIN MENU", TacticalUiTokens.MENU_CTA_SECONDARY_MUTED)) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            TacticalEngine.WORLD_W,
            visibleBottomY,
            visibleTopY,
            pausedCard,
            GameUiPalette.ACCENT_PRIMARY,
            visibleLeftX,
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, pauseResumeBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        drawSecondaryButton(shapes, pauseSettingsBtn)
        drawSecondaryButton(shapes, pauseRestartBtn)
        drawSecondaryButton(shapes, pauseMenuBtn)
        GameUiPrimitives.drawSettingsGearIcon(
            shapes = shapes,
            cx = setStartX + iconD * 0.5f,
            cy = pauseSettingsBtn.centerY,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.76f,
        )
        GameUiPrimitives.drawRestartIcon(
            shapes = shapes,
            cx = resStartX + iconD * 0.5f,
            cy = pauseRestartBtn.centerY,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = 0.78f,
        )
        GameUiPrimitives.drawHomeIcon(
            shapes = shapes,
            cx = menuStartX + iconD * 0.5f,
            cy = pauseMenuBtn.centerY,
            color = GameUiPalette.TEXT_SECONDARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.76f,
        )
        shapes.end()

        if (engine.wave != lastPausedWave || engine.score != lastPausedScore || engine.highScore != lastPausedBest) {
            lastPausedWave = engine.wave
            lastPausedScore = engine.score
            lastPausedBest = engine.highScore
            cachedPausedStatsText = "WAVE ${pad2(lastPausedWave)}  |  SCORE ${pad5(lastPausedScore)}  |  BEST ${pad5(lastPausedBest)}"
        }

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", 270f, 646f, TacticalUiTokens.MENU_TITLE_PAUSED, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch,
            font,
            layout,
            cachedPausedStatsText,
            270f,
            580f,
            TacticalUiTokens.MENU_STAT_COMPACT,
            GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", pauseResumeBtn.centerX, pauseResumeBtn.centerY, TacticalUiTokens.MENU_CTA_PRIMARY_COMPACT, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "SETTINGS", setStartX + iconD + iconGap, pauseSettingsBtn.centerY, TacticalUiTokens.MENU_CTA_SECONDARY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "RESTART", resStartX + iconD + iconGap, pauseRestartBtn.centerY, TacticalUiTokens.MENU_CTA_SECONDARY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "MAIN MENU", menuStartX + iconD + iconGap, pauseMenuBtn.centerY, TacticalUiTokens.MENU_CTA_SECONDARY_MUTED, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun drawConfirmModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        confirmAction: ConfirmAction,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            TacticalEngine.WORLD_W,
            visibleBottomY,
            visibleTopY,
            confirmCard,
            GameUiPalette.ACCENT_DANGER,
            visibleLeftX,
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, confirmCancelBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        GameUiPrimitives.drawButtonFilled(shapes, confirmAcceptBtn, GameUiPalette.ACCENT_DANGER, TacticalUiTokens.RADIUS_MD)
        shapes.end()

        val title: String
        val warning: String
        val acceptLabel: String
        if (confirmAction == ConfirmAction.RESET_BEST) {
            title = "RESET HIGH SCORE?"
            warning = "Saved best score will be cleared to 0."
            acceptLabel = "RESET BEST"
        } else {
            title = "ABANDON CURRENT RUN?"
            warning = "Current wave progress will be lost."
            acceptLabel = "CONFIRM"
        }

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 270f, 562f, TacticalUiTokens.MENU_TITLE_CONFIRM, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, warning, 270f, 510f, TacticalUiTokens.MENU_BODY_CONFIRM, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL (STAY)", confirmCancelBtn.centerX, confirmCancelBtn.centerY, TacticalUiTokens.MENU_CTA_CONFIRM, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawCenteredText(batch, font, layout, acceptLabel, confirmAcceptBtn.centerX, confirmAcceptBtn.centerY, TacticalUiTokens.MENU_CTA_CONFIRM_ACCEPT, GameUiPalette.DARK_INK)
        batch.end()
    }

    private fun drawLevelCompleteModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            TacticalEngine.WORLD_W,
            visibleBottomY,
            visibleTopY,
            levelCompleteCard,
            GameUiPalette.ACCENT_SUCCESS,
            visibleLeftX,
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawUpgradeTile(shapes, upgradeCard0, GameUiPalette.ACCENT_PRIMARY)
        drawUpgradeTile(shapes, upgradeCard1, GameUiPalette.ACCENT_WARN)
        drawUpgradeTile(shapes, upgradeCard2, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawRapidFireIcon(
            shapes = shapes,
            cx = upgradeCard0.x + 36f,
            cy = upgradeCard0.y + 86f,
            color = GameUiPalette.ACCENT_PRIMARY,
            scale = 0.85f,
        )
        GameUiPrimitives.drawFlakBurstIcon(
            shapes = shapes,
            cx = upgradeCard1.x + 36f,
            cy = upgradeCard1.y + 86f,
            color = GameUiPalette.ACCENT_WARN,
            coreColor = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.56f,
            showReticle = false,
        )
        GameUiPrimitives.drawBunkerShieldIcon(
            shapes = shapes,
            cx = upgradeCard2.x + 36f,
            cy = upgradeCard2.y + 86f,
            color = GameUiPalette.ACCENT_SUCCESS,
            cutoutColor = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.85f,
        )
        shapes.end()

        refreshCachedLevelCompleteStrings(engine)

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedLcTitle, 270f, 728f, TacticalUiTokens.MENU_TITLE_WAVE, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOOSE ONE TACTICAL UPGRADE", 270f, 686f, TacticalUiTokens.MENU_SUBTITLE_COMPACT, GameUiPalette.TEXT_SECONDARY)

        // Card 0: RAPID_LOADER
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, TacticalUpgrade.RAPID_LOADER.title, upgradeCard0.x + 54f, upgradeCard0.y + 86f, TacticalUiTokens.MENU_UPGRADE_TITLE, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "+20% Autocannon Fire Rate", upgradeCard0.x + 26f, upgradeCard0.y + 66f, TacticalUiTokens.MENU_UPGRADE_DESC, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, cachedLcRapidStat, upgradeCard0.x + 26f, upgradeCard0.y + 34f, TacticalUiTokens.MENU_UPGRADE_STAT, GameUiPalette.TEXT_SECONDARY)

        // Card 1: WIDE_FLAK
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, TacticalUpgrade.WIDE_FLAK.title, upgradeCard1.x + 54f, upgradeCard1.y + 86f, TacticalUiTokens.MENU_UPGRADE_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, font, "+25% Flak Radius & -1.0s CD (Min 3.0s)", upgradeCard1.x + 26f, upgradeCard1.y + 66f, TacticalUiTokens.MENU_UPGRADE_DESC_LONG, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, cachedLcFlakStat, upgradeCard1.x + 26f, upgradeCard1.y + 34f, TacticalUiTokens.MENU_UPGRADE_STAT, GameUiPalette.TEXT_SECONDARY)

        // Card 2: BUNKER_REPAIR
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, TacticalUpgrade.BUNKER_REPAIR.title, upgradeCard2.x + 54f, upgradeCard2.y + 86f, TacticalUiTokens.MENU_UPGRADE_TITLE, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawLeftText(batch, font, "+1 Bunker HP (Max 3) & -1 Landed / Side", upgradeCard2.x + 26f, upgradeCard2.y + 66f, TacticalUiTokens.MENU_UPGRADE_DESC_LONG, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, cachedLcRepairStat, upgradeCard2.x + 26f, upgradeCard2.y + 34f, TacticalUiTokens.MENU_UPGRADE_STAT_LONG, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedLcNextWaveHint, 270f, 216f, TacticalUiTokens.MENU_HINT, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun drawUpgradeTile(shapes: ShapeRenderer, rect: HitRect, accent: Color) {
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = rect.x,
            y = rect.y,
            w = rect.w,
            h = rect.h,
            radius = TacticalUiTokens.RADIUS_MD,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
        // Concentric inner accent pill bar (respects nested corner radius, zero corner bleed)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes = shapes,
            x = rect.x + 10f,
            y = rect.y + 14f,
            w = 5f,
            h = rect.h - 28f,
            radius = 2.5f,
            color = accent,
        )
    }

    private fun drawGameOverModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
    ) {
        val iconD = 16f
        val iconGap = ParatrooperUiControls.ICON_GAP_COMPACT
        val setStartX = gameOverSettingsBtn.centerX - (iconD + iconGap + measureTextWidth(font, layout, "SETTINGS", TacticalUiTokens.MENU_CTA_COMPACT)) * 0.5f
        val menuStartX = gameOverMenuBtn.centerX - (iconD + iconGap + measureTextWidth(font, layout, "MAIN MENU", TacticalUiTokens.MENU_CTA_COMPACT)) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            TacticalEngine.WORLD_W,
            visibleBottomY,
            visibleTopY,
            gameOverCard,
            GameUiPalette.ACCENT_DANGER,
            visibleLeftX,
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        if (engine.isNewBest) {
            GameUiPrimitives.drawButtonFilled(shapes, newBestPill, GameUiPalette.ACCENT_SUCCESS, newBestPill.h * 0.5f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, gameOverPlayAgainBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        drawSecondaryButton(shapes, gameOverSettingsBtn)
        drawSecondaryButton(shapes, gameOverMenuBtn)
        GameUiPrimitives.drawSettingsGearIcon(
            shapes = shapes,
            cx = setStartX + iconD * 0.5f,
            cy = gameOverSettingsBtn.centerY,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.68f,
        )
        GameUiPrimitives.drawHomeIcon(
            shapes = shapes,
            cx = menuStartX + iconD * 0.5f,
            cy = gameOverMenuBtn.centerY,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.68f,
        )
        shapes.end()

        if (engine.score != lastGoScore || engine.highScore != lastGoBest) {
            lastGoScore = engine.score
            lastGoBest = engine.highScore
            cachedGoScoreText = "SCORE ${pad5(lastGoScore)}  |  BEST ${pad5(lastGoBest)}"
        }
        if (engine.wavesCleared != lastGoWavesCleared) {
            lastGoWavesCleared = engine.wavesCleared
            cachedGoWavesText = "WAVES CLEARED: ${pad2(lastGoWavesCleared)}"
        }

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GAME OVER", 270f, 656f, TacticalUiTokens.MENU_TITLE_LARGE, GameUiPalette.ACCENT_DANGER)
        if (engine.isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW BEST!", newBestPill.centerX, newBestPill.centerY, TacticalUiTokens.MENU_PILL, GameUiPalette.DARK_INK)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedGoScoreText, 270f, 554f, TacticalUiTokens.MENU_STAT_PRIMARY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedGoWavesText, 270f, 516f, TacticalUiTokens.MENU_STAT_SECONDARY, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, engine.endReason.ifEmpty { "SECTOR OVERRUN" }, 270f, 478f, TacticalUiTokens.MENU_STAT_REASON, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", gameOverPlayAgainBtn.centerX, gameOverPlayAgainBtn.centerY, TacticalUiTokens.MENU_CTA_PRIMARY_COMPACT, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "SETTINGS", setStartX + iconD + iconGap, gameOverSettingsBtn.centerY, TacticalUiTokens.MENU_CTA_COMPACT, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "MAIN MENU", menuStartX + iconD + iconGap, gameOverMenuBtn.centerY, TacticalUiTokens.MENU_CTA_COMPACT, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun drawSettingsModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        reducedMotionSetting: Boolean,
        showFps: Boolean,
        systemReducedMotion: Boolean,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            TacticalEngine.WORLD_W,
            visibleBottomY,
            visibleTopY,
            settingsCard,
            GameUiPalette.ACCENT_PRIMARY,
            visibleLeftX,
        )
        val effectiveReduced = reducedMotionSetting || systemReducedMotion

        val iconCx = ParatrooperUiControls.SETTINGS_ICON_CENTER_X
        val labelX = ParatrooperUiControls.SETTINGS_ROW_LABEL_X
        val toggleCx = ParatrooperUiControls.SETTINGS_TOGGLE_CENTER_X

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Top-right Close (X) vector icon button (64x64u hit rect with sleek 52x52u visual chrome)
        val closePad = 6f
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = settingsCloseBtn.x + closePad,
            y = settingsCloseBtn.y + closePad,
            w = settingsCloseBtn.w - closePad * 2f,
            h = settingsCloseBtn.h - closePad * 2f,
            radius = 12f,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawCloseIcon(shapes, settingsCloseBtn.centerX, settingsCloseBtn.centerY, GameUiPalette.TEXT_PRIMARY, scale = 1.0f)

        // Option A grouped tonal cards (surfaceContainerLow + 1.2u border)
        drawGroupedCard(shapes, settingsAudioCard)
        drawGroupedCard(shapes, settingsDisplayCard)
        drawGroupedCard(shapes, settingsAboutCard)

        // Leading category icons with crisp muted/off states inside grouped rows
        GameUiPrimitives.drawSpeakerIcon(
            shapes = shapes,
            cx = iconCx,
            cy = settingsSoundRow.centerY,
            soundEnabled = soundEnabled,
            scale = 0.86f,
            mutedSlashFull = true,
        )
        GameUiPrimitives.drawHapticsIcon(
            shapes = shapes,
            cx = iconCx,
            cy = settingsHapticsRow.centerY,
            color = if (hapticsEnabled) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER,
            bgCutout = GameUiPalette.SURFACE_CONTAINER_LOW,
            muted = !hapticsEnabled,
            scale = 0.90f,
        )
        GameUiPrimitives.drawMotionIcon(
            shapes = shapes,
            cx = iconCx,
            cy = settingsMotionRow.centerY,
            color = if (effectiveReduced) GameUiPalette.TEXT_SECONDARY else GameUiPalette.ACCENT_PRIMARY,
            reduced = effectiveReduced,
            scale = 0.90f,
        )
        GameUiPrimitives.drawFpsGaugeIcon(
            shapes = shapes,
            cx = iconCx,
            cy = settingsFpsRow.centerY,
            color = if (showFps) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            active = showFps,
            scale = 0.86f,
        )

        // Version & Offline-first trust pills inside About card
        GameUiPrimitives.drawRoundedRectFilled(shapes, versionPillRect.x, versionPillRect.y, versionPillRect.w, versionPillRect.h, versionPillRect.h * 0.5f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawRoundedRectFilled(shapes, trustPillRect.x, trustPillRect.y, trustPillRect.w, trustPillRect.h, trustPillRect.h * 0.5f, GameUiPalette.SURFACE_ELEVATED)

        // Inset row dividers
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(96f, 682f, 348f, 1.2f)
        shapes.rect(96f, 520f, 348f, 1.2f)
        if (buildInfo.showRateApp) {
            shapes.rect(96f, 276f, 348f, 1.2f)
        }
        shapes.rect(96f, 212f, 348f, 1.2f)

        // Real tactile pill toggle switches (non-color-only state cues)
        GameUiPrimitives.drawToggleSwitch(shapes, toggleCx, settingsSoundRow.centerY, soundEnabled, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawToggleSwitch(shapes, toggleCx, settingsHapticsRow.centerY, hapticsEnabled, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawToggleSwitch(shapes, toggleCx, settingsMotionRow.centerY, effectiveReduced, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawToggleSwitch(shapes, toggleCx, settingsFpsRow.centerY, showFps, GameUiPalette.ACCENT_PRIMARY)

        // Rate Us star + chevron icons (shown only when a valid store link is configured)
        if (buildInfo.showRateApp) {
            GameUiPrimitives.drawStarIcon(shapes, 412f, settingsRateRow.centerY, 8.5f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawChevronRightIcon(shapes, 434f, settingsRateRow.centerY, GameUiPalette.TEXT_SECONDARY)
        }

        // Bottom DONE primary CTA
        GameUiPrimitives.drawButtonFilled(shapes, settingsDoneBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "SETTINGS", 84f, settingsCloseBtn.centerY, TacticalUiTokens.SETTINGS_HEADER, GameUiPalette.TEXT_PRIMARY)

        // Section 1: AUDIO & FEEDBACK
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "AUDIO & FEEDBACK", 84f, 762f, TacticalUiTokens.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Sound Effects", labelX, settingsSoundRow.centerY, TacticalUiTokens.SETTINGS_ROW_LABEL, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Haptics", labelX, settingsHapticsRow.centerY, TacticalUiTokens.SETTINGS_ROW_LABEL, GameUiPalette.TEXT_PRIMARY)

        // Section 2: ACCESSIBILITY & DISPLAY
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "ACCESSIBILITY & DISPLAY", 84f, 600f, TacticalUiTokens.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)
        val motionLabel = if (systemReducedMotion) "Reduced Motion (OS)" else "Reduced Motion"
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, motionLabel, labelX, settingsMotionRow.centerY, TacticalUiTokens.SETTINGS_ROW_LABEL, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Show FPS Counter", labelX, settingsFpsRow.centerY, TacticalUiTokens.SETTINGS_ROW_LABEL, GameUiPalette.TEXT_PRIMARY)

        // Section 3: ABOUT & DATA
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "ABOUT & DATA", 84f, 438f, TacticalUiTokens.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)
        val aboutLogo = loadHappyPuppyLogoIfAvailable()
        if (aboutLogo != null) {
            val aspect = aboutLogo.width.toFloat() / aboutLogo.height.coerceAtLeast(1).toFloat()
            val logoW = 64f
            val logoH = logoW / aspect
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(aboutLogo, 384f, 362f, logoW, logoH)
        }
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Paratrooper", 98f, 398f, TacticalUiTokens.SETTINGS_APP_TITLE, GameUiPalette.TEXT_PRIMARY)
        val versionMaxW = versionPillRect.w - 16f
        font.data.setScale(TacticalUiTokens.SETTINGS_VERSION_PILL * GameUiPrimitives.fontUnitScale)
        layout.setText(font, versionPillText)
        val versionScale = if (layout.width > versionMaxW && layout.width > 0f) {
            TacticalUiTokens.SETTINGS_VERSION_PILL * (versionMaxW / layout.width)
        } else {
            TacticalUiTokens.SETTINGS_VERSION_PILL
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, versionPillText, versionPillRect.centerX, versionPillRect.centerY, versionScale, GameUiPalette.ACCENT_PRIMARY)
        val trustText = "Offline - Ad-free - No data collected"
        val trustMaxW = trustPillRect.w - 16f
        font.data.setScale(TacticalUiTokens.SETTINGS_TRUST_PILL * GameUiPrimitives.fontUnitScale)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > trustMaxW && layout.width > 0f) {
            TacticalUiTokens.SETTINGS_TRUST_PILL * (trustMaxW / layout.width)
        } else {
            TacticalUiTokens.SETTINGS_TRUST_PILL
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, trustText, trustPillRect.centerX, trustPillRect.centerY, trustScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Happy Puppy Apps", 98f, 294f, TacticalUiTokens.SETTINGS_COLOPHON, GameUiPalette.TEXT_SECONDARY)
        if (buildInfo.showRateApp) {
            GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Rate Us", 98f, settingsRateRow.centerY, TacticalUiTokens.SETTINGS_ROW_LABEL, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawRightCenteredText(batch, font, layout, buildInfo.storeLabel, 394f, settingsRateRow.centerY, TacticalUiTokens.SETTINGS_STORE_LABEL, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawLeftCenteredText(batch, font, layout, "Reset High Score", 98f, settingsResetBestRow.centerY, TacticalUiTokens.SETTINGS_ROW_LABEL, GameUiPalette.ACCENT_DANGER)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", settingsDoneBtn.centerX, settingsDoneBtn.centerY, TacticalUiTokens.SETTINGS_DONE_CTA, GameUiPalette.DARK_INK)
        batch.end()
    }

    private fun drawSecondaryButton(
        shapes: ShapeRenderer,
        rect: HitRect,
        radius: Float = TacticalUiTokens.RADIUS_MD,
    ) {
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = rect.x,
            y = rect.y,
            w = rect.w,
            h = rect.h,
            radius = radius,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
    }

    private fun drawGroupedCard(shapes: ShapeRenderer, rect: HitRect) {
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = rect.x,
            y = rect.y,
            w = rect.w,
            h = rect.h,
            radius = TacticalUiTokens.RADIUS_LG,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_CONTAINER_LOW,
        )
    }

    private fun refreshCachedHudStrings(engine: TacticalEngine) {
        if (engine.score != lastScore) {
            lastScore = engine.score
            cachedScoreText = "SCORE ${pad5(lastScore)}"
        }
        if (engine.wave != lastWave) {
            lastWave = engine.wave
            cachedWaveText = "WAVE ${pad2(lastWave)}"
        }
        val pct = (engine.flakCharge * 100f).roundToInt().coerceIn(0, 100)
        if (pct != lastFlakPct) {
            lastFlakPct = pct
            cachedFlakSubText = "$pct%"
        }
        if (engine.rapidLoaderStacks != lastRapid || engine.wideFlakStacks != lastWide) {
            lastRapid = engine.rapidLoaderStacks
            lastWide = engine.wideFlakStacks
            cachedUpgradeText = when {
                lastRapid > 0 && lastWide > 0 -> "R+$lastRapid  F+$lastWide"
                lastRapid > 0 -> "RAPID +$lastRapid"
                lastWide > 0 -> "FLAK +$lastWide"
                else -> ""
            }
        }
    }

    private fun refreshCachedLevelCompleteStrings(engine: TacticalEngine) {
        if (engine.wave != lastLcWave) {
            lastLcWave = engine.wave
            cachedLcTitle = "WAVE ${pad2(lastLcWave)} CLEARED"
            cachedLcNextWaveHint = if (lastLcWave + 1 == TacticalEngine.SAPPER_START_WAVE) {
                "Wave 04 incoming: Watch for Sapper rushers!"
            } else {
                "Tap an upgrade card to launch Wave ${pad2(lastLcWave + 1)}"
            }
        }
        if (engine.rapidLoaderStacks != lastLcRapid) {
            lastLcRapid = engine.rapidLoaderStacks
            cachedLcRapidStat = "Lv.$lastLcRapid -> Lv.${lastLcRapid + 1}"
        }
        val flakCdTenths = (engine.effectiveFlakCooldown * 10f).roundToInt()
        if (engine.wideFlakStacks != lastLcWide || flakCdTenths != lastLcFlakCdTenths) {
            lastLcWide = engine.wideFlakStacks
            lastLcFlakCdTenths = flakCdTenths
            cachedLcFlakStat = "Lv.$lastLcWide  |  CD ${flakCdTenths / 10}.${flakCdTenths % 10}s"
        }
        if (engine.bunkerHp != lastLcBunkerHp ||
            engine.maxBunkerHp != lastLcMaxBunkerHp ||
            engine.leftLandedCount != lastLcLeftLanded ||
            engine.rightLandedCount != lastLcRightLanded
        ) {
            lastLcBunkerHp = engine.bunkerHp
            lastLcMaxBunkerHp = engine.maxBunkerHp
            lastLcLeftLanded = engine.leftLandedCount
            lastLcRightLanded = engine.rightLandedCount
            val nextHp = minOf(lastLcMaxBunkerHp, lastLcBunkerHp + 1)
            cachedLcRepairStat = "HP $lastLcBunkerHp/$lastLcMaxBunkerHp -> $nextHp/$lastLcMaxBunkerHp  |  Breach L:$lastLcLeftLanded R:$lastLcRightLanded"
        }
    }

    private fun drawThickCircleProgressArc(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        radius: Float,
        thickness: Float,
        fraction: Float,
        color: Color,
    ) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped <= 0.01f) return
        val segments = (32 * clamped).roundToInt().coerceAtLeast(1)
        val startAngle = (PI / 2.0).toFloat()
        val sweep = -(2.0 * PI * clamped).toFloat()
        shapes.color = color
        var prevX = cx + cos(startAngle) * radius
        var prevY = cy + sin(startAngle) * radius
        for (i in 1..segments) {
            val a = startAngle + sweep * (i.toFloat() / segments)
            val nx = cx + cos(a) * radius
            val ny = cy + sin(a) * radius
            shapes.rectLine(prevX, prevY, nx, ny, thickness)
            prevX = nx
            prevY = ny
        }
    }

    fun drawStartupSplash(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        backdropAlpha: Float,
        contentAlpha: Float,
        contentScale: Float,
        progress: Float,
    ) {
        val bgAlpha = backdropAlpha.coerceIn(0f, 1f)
        val fgAlpha = contentAlpha.coerceIn(0f, 1f)
        if (bgAlpha <= 0.001f && fgAlpha <= 0.001f) return

        val worldW = TacticalEngine.WORLD_W
        val cx = worldW * 0.5f
        val cy = (visibleBottomY + visibleTopY) * 0.5f
        val scale = contentScale.coerceIn(0.85f, 1.05f)

        val mascotY = cy + 124f
        val studioTitleY = cy + 14f
        val presentsY = cy - 18f
        val dividerY = cy - 50f
        val emblemY = cy - 110f
        val gameTitleY = cy - 168f
        val subtitleY = cy - 200f
        val barW = 200f
        val barH = 4f
        val barY = splashBarY
        val skipHintY = splashSkipHintY

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Edge-to-edge dark canvas backdrop (stays opaque until foreground clears, then fades cleanly)
        if (bgAlpha > 0.001f) {
            scratchSplashBg.set(GameUiPalette.BG_CANVAS).apply { a = bgAlpha }
            shapes.color = scratchSplashBg
            shapes.rect(visibleLeftX, visibleBottomY, visibleRightX - visibleLeftX, visibleTopY - visibleBottomY)
        }

        if (fgAlpha > 0.001f) {
            // Subtle tactical cyan halos behind the studio mascot
            scratchSplashAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = 0.06f * fgAlpha }
            shapes.color = scratchSplashAccent
            shapes.circle(cx, mascotY, 128f * scale, 36)
            scratchSplashAccent.a = 0.11f * fgAlpha
            shapes.color = scratchSplashAccent
            shapes.circle(cx, mascotY, 88f * scale, 32)

            // Accent divider pill
            scratchSplashAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = 0.72f * fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - 28f,
                y = dividerY - 1.5f,
                w = 56f,
                h = 3f,
                radius = 1.5f,
                color = scratchSplashAccent,
            )

            // Minimal tactical parachute + reticle emblem
            val emblemR = 26f * scale
            scratchSplashBg.set(GameUiPalette.SURFACE_CARD).apply { a = fgAlpha }
            scratchSplashAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = fgAlpha }
            shapes.color = scratchSplashAccent
            shapes.circle(cx, emblemY, emblemR, 28)
            shapes.color = scratchSplashBg
            shapes.circle(cx, emblemY, emblemR - 2.2f, 28)
            // Parachute canopy arc inside reticle
            shapes.color = scratchSplashAccent
            shapes.arc(cx, emblemY + 2f * scale, 13f * scale, 0f, 180f, 16)
            // Suspension cords + trooper dot
            scratchSplashTextPrimary.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
            shapes.color = scratchSplashTextPrimary
            shapes.rectLine(cx - 10f * scale, emblemY + 2f * scale, cx, emblemY - 9f * scale, 1.6f)
            shapes.rectLine(cx + 10f * scale, emblemY + 2f * scale, cx, emblemY - 9f * scale, 1.6f)
            shapes.circle(cx, emblemY - 10f * scale, 2.8f * scale, 12)

            // Sleek bottom progress bar
            scratchSplashBg.set(GameUiPalette.SURFACE_ELEVATED).apply { a = fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - barW * 0.5f,
                y = barY,
                w = barW,
                h = barH,
                radius = barH * 0.5f,
                color = scratchSplashBg,
            )
            val fillW = (barW * progress.coerceIn(0f, 1f)).coerceAtLeast(if (progress > 0f) barH else 0f)
            if (fillW > 0f) {
                scratchSplashAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = fgAlpha }
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes = shapes,
                    x = cx - barW * 0.5f,
                    y = barY,
                    w = fillW,
                    h = barH,
                    radius = barH * 0.5f,
                    color = scratchSplashAccent,
                )
            }
        }
        shapes.end()

        if (fgAlpha <= 0.001f) return

        val logoTexture = loadHappyPuppyLogoIfAvailable()
        scratchSplashTextPrimary.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
        scratchSplashTextSecondary.set(GameUiPalette.TEXT_SECONDARY).apply { a = fgAlpha }
        scratchSplashSuccess.set(GameUiPalette.ACCENT_SUCCESS).apply { a = fgAlpha }

        batch.begin()
        if (logoTexture != null) {
            val aspect = logoTexture.width.toFloat() / logoTexture.height.coerceAtLeast(1).toFloat()
            val drawW = 216f * scale
            val drawH = drawW / aspect
            batch.setColor(1f, 1f, 1f, fgAlpha)
            batch.draw(logoTexture, cx - drawW * 0.5f, mascotY - drawH * 0.5f, drawW, drawH)
            batch.setColor(1f, 1f, 1f, 1f)
        }

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPPY PUPPY APPS", cx, studioTitleY, 1.45f, scratchSplashTextPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PRESENTS", cx, presentsY, 0.88f, scratchSplashTextSecondary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PARATROOPER", cx, gameTitleY, 2.0f, scratchSplashTextPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TACTICAL COMMAND", cx, subtitleY, 1.05f, scratchSplashSuccess,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TAP ANYWHERE TO SKIP", cx, skipHintY, 0.86f, scratchSplashTextSecondary,
        )
        batch.end()

        font.color = Color.WHITE
    }

    private fun loadHappyPuppyLogoIfAvailable(): Texture? {
        if (!happyPuppyLogoChecked) {
            happyPuppyLogoChecked = true
            val file = Gdx.files?.internal("images/happy_puppy_logo.png")
            if (file != null && file.exists()) {
                happyPuppyLogo = Texture(file).apply {
                    setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                }
            }
        }
        return happyPuppyLogo
    }

    override fun dispose() {
        happyPuppyLogo?.dispose()
        happyPuppyLogo = null
        happyPuppyLogoChecked = false
    }

    private fun measureTextWidth(font: BitmapFont, layout: GlyphLayout, text: String, scale: Float): Float {
        font.data.setScale(scale * GameUiPrimitives.fontUnitScale)
        layout.setText(font, text)
        return layout.width
    }

    private fun pad5(value: Int): String = value.coerceIn(0, 99999).toString().padStart(5, '0')
    private fun pad2(value: Int): String = value.coerceIn(0, 99).toString().padStart(2, '0')
}
