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

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotion: Boolean,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
    val storeLabel: String = "Play Store",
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
    var hudBottomY: Float = TacticalEngine.PLAY_TOP
        private set

    // Top HUD interactive buttons (>= 48x48, 10u separation, anchored dynamically inside HUD)
    var soundBtnRect = HitRect(414f, TacticalEngine.PLAY_TOP + 48f, 50f, 48f)
        private set
    var pauseBtnRect = HitRect(474f, TacticalEngine.PLAY_TOP + 48f, 50f, 48f)
        private set

    // Bottom-right FLAK thumb button (diameter 70u visual / 84u hit target)
    val flakBtnCenterX = 474f
    val flakBtnCenterY = 128f
    val flakVisualRadius = 35f
    val flakHitRadius = 42f

    // Modal cards (width 420 <= TacticalUiTokens.CARD_MAX_W)
    val readyCard = HitRect(60f, 232f, 420f, 448f)
    val readyPlayBtn = HitRect(108f, 338f, 324f, 54f)
    val readySettingsBtn = HitRect(108f, 268f, 324f, 50f)

    val pausedCard = HitRect(60f, 214f, 420f, 464f)
    val pauseResumeBtn = HitRect(108f, 494f, 324f, 54f)
    val pauseSettingsBtn = HitRect(108f, 428f, 324f, 50f)
    val pauseRestartBtn = HitRect(108f, 362f, 324f, 50f)
    val pauseMenuBtn = HitRect(108f, 296f, 324f, 50f)

    val confirmCard = HitRect(60f, 296f, 420f, 308f)
    val confirmCancelBtn = HitRect(108f, 408f, 324f, 52f)
    val confirmAcceptBtn = HitRect(108f, 336f, 324f, 50f)

    val levelCompleteCard = HitRect(60f, 168f, 420f, 596f)
    val upgradeCard0 = HitRect(84f, 530f, 372f, 114f)
    val upgradeCard1 = HitRect(84f, 400f, 372f, 114f)
    val upgradeCard2 = HitRect(84f, 270f, 372f, 114f)

    val gameOverCard = HitRect(60f, 210f, 420f, 480f)
    val newBestPill = HitRect(195f, 594f, 150f, 28f)
    val gameOverPlayAgainBtn = HitRect(108f, 358f, 324f, 54f)
    val gameOverSettingsBtn = HitRect(108f, 288f, 154f, 50f)
    val gameOverMenuBtn = HitRect(278f, 288f, 154f, 50f)

    // Option A Settings modal with grouped cards and dedicated Close (X) + Done
    val settingsCard = HitRect(60f, 86f, 420f, 770f)
    val settingsCloseBtn = HitRect(414f, 792f, 48f, 48f)
    val settingsAudioCard = HitRect(80f, 642f, 380f, 112f)
    val settingsSoundRow = HitRect(80f, 698f, 380f, 56f)
    val settingsHapticsRow = HitRect(80f, 642f, 380f, 56f)
    val settingsDisplayCard = HitRect(80f, 490f, 380f, 112f)
    val settingsMotionRow = HitRect(80f, 546f, 380f, 56f)
    val settingsFpsRow = HitRect(80f, 490f, 380f, 56f)
    val settingsAboutCard = HitRect(80f, 186f, 380f, 264f)
    val settingsRateRow = HitRect(80f, 242f, 380f, 56f)
    val settingsResetBestRow = HitRect(80f, 186f, 380f, 56f)
    val settingsDoneBtn = HitRect(108f, 108f, 324f, 52f)

    private val versionPillText = "Version ${buildInfo.versionName} (${buildInfo.versionCode})"
    private val versionPillRect = HitRect(98f, 378f, 174f, 26f)
    private val trustPillRect = HitRect(98f, 342f, 344f, 26f)
    private val wavePillRect = HitRect(204f, 0f, 112f, 32f)
    private val upgradePillRect = HitRect(204f, 0f, 112f, 24f)

    // Cached HUD strings (dirty-only updates, zero per-frame StringBuilder churn)
    private var lastScore = -1
    private var lastWave = -1
    private var lastFlakPct = -1
    private var lastRapid = -1
    private var lastWide = -1

    private var cachedScoreText = "SCORE 00000"
    private var cachedWaveText = "WAVE 01"
    private var cachedFlakSubText = "RDY"
    private var cachedUpgradeText = ""
    private var cachedFpsText = "60 FPS"
    private var fpsAccum = 0f

    private val scratchSplashBg = Color()
    private val scratchSplashAccent = Color()
    private val scratchSplashSuccess = Color()
    private val scratchSplashTextPrimary = Color()
    private val scratchSplashTextSecondary = Color()
    private var happyPuppyLogo: Texture? = null
    private var happyPuppyLogoChecked = false

    fun updateViewportBounds(
        bottomY: Float,
        topY: Float,
        leftX: Float = 0f,
        rightX: Float = TacticalEngine.WORLD_W,
        safeTopWorld: Float = 0f,
    ) {
        visibleLeftX = leftX
        visibleRightX = rightX
        visibleBottomY = bottomY
        visibleTopY = topY
        val baseStatusInset = if (topY > TacticalEngine.WORLD_H + 20f) 48f else 28f
        val statusInset = maxOf(baseStatusInset, safeTopWorld + 8f)
        val hudContentH = 104f
        hudBottomY = maxOf(TacticalEngine.PLAY_TOP, topY - (hudContentH + statusInset))
        soundBtnRect = HitRect(414f, hudBottomY + 46f, 50f, 48f)
        pauseBtnRect = HitRect(474f, hudBottomY + 46f, 50f, 48f)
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

        // Top-right Audio & Pause tactile icon buttons (>= 48x48, 10u gap)
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = soundBtnRect.x,
            y = soundBtnRect.y,
            w = soundBtnRect.w,
            h = soundBtnRect.h,
            radius = 12f,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawOutlinedRoundedRect(
            shapes = shapes,
            x = pauseBtnRect.x,
            y = pauseBtnRect.y,
            w = pauseBtnRect.w,
            h = pauseBtnRect.h,
            radius = 12f,
            borderWidth = 1.2f,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            fillColor = GameUiPalette.SURFACE_ELEVATED,
        )
        // Bottom accent status bars inside buttons
        shapes.color = if (soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER
        shapes.rect(soundBtnRect.x + 11f, soundBtnRect.y + 5f, soundBtnRect.w - 22f, 3f)
        shapes.color = if (engine.phase == GamePhase.PAUSED) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY
        shapes.rect(pauseBtnRect.x + 11f, pauseBtnRect.y + 5f, pauseBtnRect.w - 22f, 3f)

        // Vector icons inside top-right buttons
        GameUiPrimitives.drawSpeakerIcon(shapes, soundBtnRect.centerX, soundBtnRect.centerY + 2f, soundEnabled)
        GameUiPrimitives.drawPauseIcon(shapes, pauseBtnRect.centerX, pauseBtnRect.centerY + 2f, engine.phase == GamePhase.PAUSED)

        // Row 2 Left: 3 rounded Bunker HP pills
        for (i in 0 until TacticalEngine.MAX_BUNKER_HP) {
            val px = 18f + i * 34f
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
        shapes.end()

        // Crisp subtle outer ring for FLAK button
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.circle(flakBtnCenterX, flakBtnCenterY, flakVisualRadius, 30)
        shapes.end()

        // HUD & FLAK text pass
        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, cachedScoreText, 18f, row1Y + 13f, 1.32f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, cachedWaveText, wavePillRect.centerX, row1Y, 1.05f, GameUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.drawLeftText(batch, font, "BUNKER", 18f, hudBottomY + 46f, 0.78f, GameUiPalette.TEXT_SECONDARY)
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
            GameUiPrimitives.drawRightText(batch, font, layout, cachedFpsText, 524f, hudBottomY + 29f, 0.85f, GameUiPalette.TEXT_SECONDARY)
        }

        // FLAK button text
        GameUiPrimitives.drawCenteredText(
            batch,
            font,
            layout,
            "FLAK",
            flakBtnCenterX,
            flakBtnCenterY + 8f,
            1.02f,
            if (engine.isFlakReady) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            font,
            layout,
            cachedFlakSubText,
            flakBtnCenterX,
            flakBtnCenterY - 11f,
            0.78f,
            if (engine.isFlakReady) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY,
        )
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
            shapes, 168f, 424f, 204f, 32f, 16f, 1f, GameUiPalette.BORDER_SUBTLE, GameUiPalette.SURFACE_CONTAINER_LOW,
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
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PARATROOPER", 270f, 642f, 1.85f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TACTICAL COMMAND", 270f, 602f, 1.08f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Hold & drag to aim autocannon", 270f, 554f, 0.96f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Tap FLAK when charged for airburst", 270f, 524f, 0.96f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Defend Bunker HP & stop 4-trooper breach", 270f, 494f, 0.92f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST SCORE  ${pad5(engine.highScore)}", 270f, 440f, 0.98f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DEPLOY", readyPlayBtn.centerX, readyPlayBtn.centerY, 1.28f, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", readySettingsBtn.centerX, readySettingsBtn.centerY, 1.08f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun drawPausedModal(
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
            pausedCard,
            GameUiPalette.ACCENT_PRIMARY,
            visibleLeftX,
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, pauseResumeBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        drawSecondaryButton(shapes, pauseSettingsBtn)
        drawSecondaryButton(shapes, pauseRestartBtn)
        drawSecondaryButton(shapes, pauseMenuBtn)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", 270f, 642f, 1.78f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch,
            font,
            layout,
            "WAVE ${pad2(engine.wave)}  |  SCORE ${pad5(engine.score)}  |  BEST ${pad5(engine.highScore)}",
            270f,
            592f,
            0.90f,
            GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", pauseResumeBtn.centerX, pauseResumeBtn.centerY, 1.25f, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", pauseSettingsBtn.centerX, pauseSettingsBtn.centerY, 1.08f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESTART", pauseRestartBtn.centerX, pauseRestartBtn.centerY, 1.08f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", pauseMenuBtn.centerX, pauseMenuBtn.centerY, 1.04f, GameUiPalette.TEXT_SECONDARY)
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
        GameUiPrimitives.drawCenteredText(batch, font, layout, title, 270f, 560f, 1.30f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, warning, 270f, 514f, 0.96f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL (STAY)", confirmCancelBtn.centerX, confirmCancelBtn.centerY, 1.15f, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawCenteredText(batch, font, layout, acceptLabel, confirmAcceptBtn.centerX, confirmAcceptBtn.centerY, 1.10f, GameUiPalette.DARK_INK)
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
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "WAVE ${pad2(engine.wave)} CLEARED", 270f, 728f, 1.58f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOOSE ONE TACTICAL UPGRADE", 270f, 688f, 0.96f, GameUiPalette.TEXT_SECONDARY)

        // Card 0: RAPID_LOADER
        GameUiPrimitives.drawLeftText(batch, font, TacticalUpgrade.RAPID_LOADER.title, upgradeCard0.x + 26f, upgradeCard0.y + 92f, 1.12f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "+20% Autocannon Fire Rate", upgradeCard0.x + 26f, upgradeCard0.y + 60f, 0.94f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "Lv.${engine.rapidLoaderStacks} -> Lv.${engine.rapidLoaderStacks + 1}", upgradeCard0.x + 26f, upgradeCard0.y + 30f, 0.86f, GameUiPalette.TEXT_SECONDARY)

        // Card 1: WIDE_FLAK
        GameUiPrimitives.drawLeftText(batch, font, TacticalUpgrade.WIDE_FLAK.title, upgradeCard1.x + 26f, upgradeCard1.y + 92f, 1.12f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, font, "+25% Flak Radius & -1.0s CD (Min 3.0s)", upgradeCard1.x + 26f, upgradeCard1.y + 60f, 0.88f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "Lv.${engine.wideFlakStacks}  |  CD ${formatTenths(engine.effectiveFlakCooldown)}s", upgradeCard1.x + 26f, upgradeCard1.y + 30f, 0.86f, GameUiPalette.TEXT_SECONDARY)

        // Card 2: BUNKER_REPAIR
        val nextHp = minOf(engine.maxBunkerHp, engine.bunkerHp + 1)
        GameUiPrimitives.drawLeftText(batch, font, TacticalUpgrade.BUNKER_REPAIR.title, upgradeCard2.x + 26f, upgradeCard2.y + 92f, 1.12f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawLeftText(batch, font, "+1 Bunker HP (Max 3) & -1 Landed / Side", upgradeCard2.x + 26f, upgradeCard2.y + 60f, 0.88f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "HP ${engine.bunkerHp}/${engine.maxBunkerHp} -> $nextHp/${engine.maxBunkerHp}  |  Breach L:${engine.leftLandedCount} R:${engine.rightLandedCount}", upgradeCard2.x + 26f, upgradeCard2.y + 30f, 0.82f, GameUiPalette.TEXT_SECONDARY)

        val nextWaveHint = if (engine.wave + 1 == TacticalEngine.SAPPER_START_WAVE) {
            "Wave 04 incoming: Watch for Sapper rushers!"
        } else {
            "Tap an upgrade card to launch Wave ${pad2(engine.wave + 1)}"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, nextWaveHint, 270f, 214f, 0.90f, GameUiPalette.TEXT_SECONDARY)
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
            GameUiPrimitives.drawButtonFilled(shapes, newBestPill, GameUiPalette.ACCENT_SUCCESS, 14f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, gameOverPlayAgainBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        drawSecondaryButton(shapes, gameOverSettingsBtn)
        drawSecondaryButton(shapes, gameOverMenuBtn)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GAME OVER", 270f, 652f, 1.82f, GameUiPalette.ACCENT_DANGER)
        if (engine.isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW BEST!", newBestPill.centerX, newBestPill.centerY, 0.98f, GameUiPalette.DARK_INK)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE ${pad5(engine.score)}  |  BEST ${pad5(engine.highScore)}", 270f, 558f, 1.08f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "WAVES CLEARED: ${pad2(engine.wavesCleared)}", 270f, 522f, 1.02f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, engine.endReason.ifEmpty { "SECTOR OVERRUN" }, 270f, 486f, 0.98f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", gameOverPlayAgainBtn.centerX, gameOverPlayAgainBtn.centerY, 1.24f, GameUiPalette.DARK_INK)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", gameOverSettingsBtn.centerX, gameOverSettingsBtn.centerY, 1.02f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", gameOverMenuBtn.centerX, gameOverMenuBtn.centerY, 1.02f, GameUiPalette.TEXT_PRIMARY)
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

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Top-right Close (X) icon button
        drawSecondaryButton(shapes, settingsCloseBtn, radius = 12f)

        // Option A grouped tonal cards (surfaceContainerLow + 1.2u border)
        drawGroupedCard(shapes, settingsAudioCard)
        drawGroupedCard(shapes, settingsDisplayCard)
        drawGroupedCard(shapes, settingsAboutCard)

        // Version & Offline-first trust pills inside About card
        GameUiPrimitives.drawRoundedRectFilled(shapes, versionPillRect.x, versionPillRect.y, versionPillRect.w, versionPillRect.h, 13f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawRoundedRectFilled(shapes, trustPillRect.x, trustPillRect.y, trustPillRect.w, trustPillRect.h, 13f, GameUiPalette.SURFACE_ELEVATED)

        // Inset row dividers
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(96f, 698f, 348f, 1.2f)
        shapes.rect(96f, 546f, 348f, 1.2f)
        shapes.rect(96f, 298f, 348f, 1.2f)
        shapes.rect(96f, 242f, 348f, 1.2f)

        // Real tactile pill toggle switches (non-color-only state cues)
        GameUiPrimitives.drawToggleSwitch(shapes, 418f, settingsSoundRow.centerY, soundEnabled, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawToggleSwitch(shapes, 418f, settingsHapticsRow.centerY, hapticsEnabled, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawToggleSwitch(shapes, 418f, settingsMotionRow.centerY, effectiveReduced, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawToggleSwitch(shapes, 418f, settingsFpsRow.centerY, showFps, GameUiPalette.ACCENT_PRIMARY)

        // Rate Us star + chevron icons
        GameUiPrimitives.drawStarIcon(shapes, 412f, settingsRateRow.centerY, 8.5f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawChevronRightIcon(shapes, 434f, settingsRateRow.centerY, GameUiPalette.TEXT_SECONDARY)

        // Bottom DONE primary CTA
        GameUiPrimitives.drawButtonFilled(shapes, settingsDoneBtn, GameUiPalette.ACCENT_PRIMARY, TacticalUiTokens.RADIUS_MD)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, "SETTINGS", 84f, 830f, 1.42f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "X", settingsCloseBtn.centerX, settingsCloseBtn.centerY, 1.15f, GameUiPalette.TEXT_PRIMARY)

        // Section 1: AUDIO & FEEDBACK
        GameUiPrimitives.drawLeftText(batch, font, "AUDIO & FEEDBACK", 84f, 778f, 0.86f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "Sound Effects", 98f, settingsSoundRow.centerY + 11f, 1.04f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "Haptics", 98f, settingsHapticsRow.centerY + 11f, 1.04f, GameUiPalette.TEXT_PRIMARY)

        // Section 2: ACCESSIBILITY & DISPLAY
        GameUiPrimitives.drawLeftText(batch, font, "ACCESSIBILITY & DISPLAY", 84f, 626f, 0.86f, GameUiPalette.ACCENT_PRIMARY)
        val motionLabel = if (systemReducedMotion) "Reduced Motion (OS)" else "Reduced Motion"
        GameUiPrimitives.drawLeftText(batch, font, motionLabel, 98f, settingsMotionRow.centerY + 11f, 1.02f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, "Show FPS Counter", 98f, settingsFpsRow.centerY + 11f, 1.02f, GameUiPalette.TEXT_PRIMARY)

        // Section 3: ABOUT & DATA
        GameUiPrimitives.drawLeftText(batch, font, "ABOUT & DATA", 84f, 474f, 0.86f, GameUiPalette.ACCENT_PRIMARY)
        val aboutLogo = loadHappyPuppyLogoIfAvailable()
        if (aboutLogo != null) {
            val aspect = aboutLogo.width.toFloat() / aboutLogo.height.coerceAtLeast(1).toFloat()
            val logoW = 64f
            val logoH = logoW / aspect
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(aboutLogo, 384f, 386f, logoW, logoH)
        }
        GameUiPrimitives.drawLeftText(batch, font, "Paratrooper", 98f, 436f, 1.08f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, versionPillText, versionPillRect.centerX, versionPillRect.centerY, 0.82f, GameUiPalette.ACCENT_PRIMARY)
        val trustText = "Offline - Ad-free - No data collected"
        val trustMaxW = trustPillRect.w - 16f
        font.data.setScale(0.78f * GameUiPrimitives.fontUnitScale)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > trustMaxW && layout.width > 0f) 0.78f * (trustMaxW / layout.width) else 0.78f
        GameUiPrimitives.drawCenteredText(batch, font, layout, trustText, trustPillRect.centerX, trustPillRect.centerY, trustScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawLeftText(batch, font, "Happy Puppy Apps", 98f, 328f, 0.88f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, "Rate Us", 98f, settingsRateRow.centerY + 11f, 1.02f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawRightText(batch, font, layout, buildInfo.storeLabel, 394f, settingsRateRow.centerY + 10f, 0.86f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, "Reset High Score", 98f, settingsResetBestRow.centerY + 11f, 1.02f, GameUiPalette.ACCENT_DANGER)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", settingsDoneBtn.centerX, settingsDoneBtn.centerY, 1.22f, GameUiPalette.DARK_INK)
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
            cachedFlakSubText = if (engine.isFlakReady) "RDY" else "$pct%"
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
        val barY = visibleBottomY + 92f
        val skipHintY = visibleBottomY + 62f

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

    private fun pad5(value: Int): String = value.coerceIn(0, 99999).toString().padStart(5, '0')
    private fun pad2(value: Int): String = value.coerceIn(0, 99).toString().padStart(2, '0')
    private fun formatTenths(value: Float): String {
        val tenths = (value * 10f).roundToInt()
        return "${tenths / 10}.${tenths % 10}"
    }
}
