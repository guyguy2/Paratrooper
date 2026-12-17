package com.happypuppy.paratrooper

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.paratrooper.audio.AudioAndJuice
import com.happypuppy.paratrooper.audio.GamePreferencesStore
import com.happypuppy.paratrooper.sim.GamePhase
import com.happypuppy.paratrooper.sim.GameSettingsSnapshot
import com.happypuppy.paratrooper.sim.TacticalEngine
import com.happypuppy.paratrooper.sim.TacticalEvent
import com.happypuppy.paratrooper.sim.TacticalUpgrade
import com.happypuppy.paratrooper.ui.AppBuildInfo
import com.happypuppy.paratrooper.ui.ConfirmAction
import com.happypuppy.paratrooper.ui.GameUiPrimitives
import com.happypuppy.paratrooper.ui.ParatrooperSprites
import com.happypuppy.paratrooper.ui.StartupSplashController
import com.happypuppy.paratrooper.ui.TacticalHudAndModals
import com.happypuppy.paratrooper.ui.TacticalRenderer

class ParatrooperTacticalGdxGame(
    private val buildInfo: AppBuildInfo,
    private val onRateApp: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
    private val safeInsetsPxProvider: () -> Pair<Float, Float> = { 0f to 0f },
    private val onHapticTap: ((Int) -> Unit)? = null,
) : ApplicationAdapter() {

    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var shapes: ShapeRenderer
    private lateinit var batch: SpriteBatch
    private lateinit var font: BitmapFont
    private lateinit var layout: GlyphLayout

    private lateinit var prefsStore: GamePreferencesStore
    private lateinit var audioJuice: AudioAndJuice
    private lateinit var sprites: ParatrooperSprites
    private lateinit var renderer: TacticalRenderer
    private lateinit var hudAndModals: TacticalHudAndModals

    private val engine = TacticalEngine()
    private val startupSplash = StartupSplashController()
    private val scratchVec = Vector2()

    private var visibleLeftX = 0f
    private var visibleRightX = TacticalEngine.WORLD_W
    private var visibleBottomY = 0f
    private var visibleTopY = TacticalEngine.WORLD_H
    private var baseCameraY = TacticalEngine.WORLD_H * 0.5f

    private var settingsOpen = false
    private var confirmAction = ConfirmAction.NONE
    private var userReducedMotion = false
    private var showFps = false
    private var systemReducedMotion = buildInfo.systemReducedMotion
    private var savedBestScore = 0
    private var firstFrameNotified = false

    private var aimPointer = -1
    private var flakPointer = -1

    override fun create() {
        camera = OrthographicCamera()
        viewport = ExtendViewport(TacticalEngine.WORLD_W, TacticalEngine.WORLD_H, camera)

        shapes = ShapeRenderer()
        batch = SpriteBatch()
        val fontFile = Gdx.files.internal("fonts/tactical_ui.fnt")
        font = if (fontFile.exists()) {
            GameUiPrimitives.fontUnitScale = 0.43f
            BitmapFont(fontFile).apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setFixedWidthGlyphs("0123456789")
            }
        } else {
            GameUiPrimitives.fontUnitScale = 1.0f
            BitmapFont().apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setFixedWidthGlyphs("0123456789")
            }
        }
        layout = GlyphLayout()

        systemReducedMotion = buildInfo.systemReducedMotionProvider()
        prefsStore = GamePreferencesStore("paratrooper_prefs")
        val saved = prefsStore.load()
        savedBestScore = saved.highScore
        engine.loadHighScore(savedBestScore)
        userReducedMotion = saved.reducedMotion
        showFps = saved.showFps

        audioJuice = AudioAndJuice(minRepeatMs = 45L, onHapticTap = onHapticTap).apply {
            soundEnabled = saved.soundEnabled
            musicEnabled = saved.musicEnabled
            hapticsEnabled = saved.hapticsEnabled
            reducedMotion = userReducedMotion || systemReducedMotion
            registerSound("shot", "sfx/shot.ogg")
            registerSound("chute_pop", "sfx/chute_pop.ogg")
            registerSound("heli_explosion", "sfx/heli_explosion.ogg")
            registerSound("bomb_whistle", "sfx/bomb_whistle.ogg")
            registerSound("flak_burst", "sfx/flak_burst.ogg")
            registerSound("game_over", "sfx/game_over.ogg")
        }

        sprites = ParatrooperSprites()
        renderer = TacticalRenderer(sprites)
        hudAndModals = TacticalHudAndModals(buildInfo)
        applyEdgeToEdgeViewport(Gdx.graphics.width, Gdx.graphics.height)

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = createInputProcessor()
    }

    private fun applyEdgeToEdgeViewport(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        viewport.update(width, height, false)
        val extraW = (viewport.worldWidth - TacticalEngine.WORLD_W).coerceAtLeast(0f)
        visibleLeftX = -extraW * 0.5f
        visibleRightX = TacticalEngine.WORLD_W + extraW * 0.5f
        val extraH = (viewport.worldHeight - TacticalEngine.WORLD_H).coerceAtLeast(0f)
        visibleBottomY = -extraH * 0.35f
        visibleTopY = TacticalEngine.WORLD_H + extraH * 0.65f
        baseCameraY = visibleBottomY + viewport.worldHeight * 0.5f
        camera.position.set(TacticalEngine.WORLD_W * 0.5f, baseCameraY, 0f)
        camera.update()
        val (providerTopPx, _) = safeInsetsPxProvider()
        val topPx = maxOf(providerTopPx, Gdx.graphics.safeInsetTop.toFloat())
        val scaleY = viewport.worldHeight / Gdx.graphics.height.coerceAtLeast(1).toFloat()
        val safeTopWorld = topPx * scaleY
        hudAndModals.updateViewportBounds(
            bottomY = visibleBottomY,
            topY = visibleTopY,
            leftX = visibleLeftX,
            rightX = visibleRightX,
            safeTopWorld = safeTopWorld,
        )
    }

    private fun createInputProcessor(): InputAdapter = object : InputAdapter() {
        override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            if (startupSplash.isActive) {
                if (startupSplash.skip()) {
                    audioJuice.hapticTap(10)
                }
                return true
            }
            camera.position.set(TacticalEngine.WORLD_W * 0.5f, baseCameraY, 0f)
            camera.update()
            viewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
            val x = scratchVec.x
            val y = scratchVec.y

            if (!settingsOpen && confirmAction == ConfirmAction.NONE) {
                if (hudAndModals.soundBtnRect.contains(x, y)) {
                    audioJuice.soundEnabled = !audioJuice.soundEnabled
                    if (!audioJuice.soundEnabled) audioJuice.stopLoop()
                    savePreferences()
                    return true
                }
                if (hudAndModals.pauseBtnRect.contains(x, y)) {
                    if (engine.phase == GamePhase.PLAYING || engine.phase == GamePhase.PAUSED) {
                        engine.togglePause()
                        if (engine.phase == GamePhase.PAUSED) audioJuice.stopLoop()
                        resetPointers()
                    }
                    return true
                }
            }

            if (isModalActive()) {
                handleModalTouchDown(x, y)
                return true
            }

            if (engine.isBreachAssaultActive) {
                return true
            }

            if (flakPointer == -1 && hudAndModals.isInsideFlakButton(x, y)) {
                flakPointer = pointer
                engine.triggerFlakBurst()
                return true
            }

            if (y < hudAndModals.hudBottomY && aimPointer == -1) {
                aimPointer = pointer
                engine.setAimTarget(x, y)
                engine.setFiring(true)
            }
            return true
        }

        override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
            if (startupSplash.isActive || isModalActive() || engine.isBreachAssaultActive) return true
            if (pointer == aimPointer) {
                camera.position.set(TacticalEngine.WORLD_W * 0.5f, baseCameraY, 0f)
                camera.update()
                viewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
                val clampedY = scratchVec.y.coerceAtMost(hudAndModals.hudBottomY)
                engine.setAimTarget(scratchVec.x, clampedY)
            }
            return true
        }

        override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            if (startupSplash.isActive) return true
            releasePointer(pointer)
            return true
        }

        override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            if (startupSplash.isActive) return true
            releasePointer(pointer)
            return true
        }

        override fun keyDown(keycode: Int): Boolean {
            if (startupSplash.isActive &&
                (keycode == Input.Keys.ENTER || keycode == Input.Keys.SPACE)
            ) {
                startupSplash.skip()
                return true
            }
            if (keycode != Input.Keys.BACK) return false
            when {
                startupSplash.isActive -> Gdx.app.exit()
                confirmAction != ConfirmAction.NONE -> confirmAction = ConfirmAction.NONE
                settingsOpen -> settingsOpen = false
                engine.phase == GamePhase.PLAYING -> {
                    engine.pauseIfPlaying()
                    audioJuice.stopLoop()
                    resetPointers()
                }
                engine.phase == GamePhase.PAUSED -> {
                    engine.togglePause()
                    resetPointers()
                }
                engine.phase == GamePhase.GAME_OVER -> {
                    engine.resetGame(startImmediately = false)
                    renderer.resetVfx()
                    resetPointers()
                }
                engine.phase == GamePhase.LEVEL_COMPLETE -> Unit
                else -> Gdx.app.exit()
            }
            return true
        }
    }

    private fun releasePointer(pointer: Int) {
        if (pointer == aimPointer) {
            aimPointer = -1
            engine.setFiring(false)
        }
        if (pointer == flakPointer) {
            flakPointer = -1
        }
    }

    private fun resetPointers() {
        aimPointer = -1
        flakPointer = -1
        engine.setFiring(false)
    }

    private fun isModalActive(): Boolean =
        settingsOpen || confirmAction != ConfirmAction.NONE || engine.phase != GamePhase.PLAYING

    private fun handleModalTouchDown(x: Float, y: Float) {
        if (confirmAction != ConfirmAction.NONE) {
            if (hudAndModals.confirmCancelBtn.contains(x, y)) {
                confirmAction = ConfirmAction.NONE
            } else if (hudAndModals.confirmAcceptBtn.contains(x, y)) {
                val action = confirmAction
                confirmAction = ConfirmAction.NONE
                when (action) {
                    ConfirmAction.QUIT_TO_MENU -> {
                        engine.resetGame(startImmediately = false)
                        renderer.resetVfx()
                        resetPointers()
                    }
                    ConfirmAction.RESTART_RUN -> {
                        engine.resetGame(startImmediately = true)
                        renderer.resetVfx()
                        resetPointers()
                    }
                    ConfirmAction.RESET_BEST -> {
                        savedBestScore = 0
                        engine.clearHighScore()
                        savePreferences()
                    }
                    ConfirmAction.NONE -> Unit
                }
            }
            return
        }

        if (settingsOpen) {
            when {
                hudAndModals.settingsCloseBtn.contains(x, y) || hudAndModals.settingsDoneBtn.contains(x, y) -> {
                    settingsOpen = false
                }
                hudAndModals.settingsSoundRow.contains(x, y) -> {
                    audioJuice.soundEnabled = !audioJuice.soundEnabled
                    if (!audioJuice.soundEnabled) audioJuice.stopLoop()
                    savePreferences()
                }
                hudAndModals.settingsHapticsRow.contains(x, y) -> {
                    audioJuice.hapticsEnabled = !audioJuice.hapticsEnabled
                    if (audioJuice.hapticsEnabled) audioJuice.hapticTap(16)
                    savePreferences()
                }
                hudAndModals.settingsMotionRow.contains(x, y) -> {
                    if (!systemReducedMotion) {
                        userReducedMotion = !userReducedMotion
                        audioJuice.reducedMotion = userReducedMotion || systemReducedMotion
                        savePreferences()
                    }
                }
                hudAndModals.settingsFpsRow.contains(x, y) -> {
                    showFps = !showFps
                    savePreferences()
                }
                hudAndModals.settingsRateRow.contains(x, y) -> {
                    audioJuice.hapticTap(12)
                    onRateApp()
                }
                hudAndModals.settingsResetBestRow.contains(x, y) -> {
                    confirmAction = ConfirmAction.RESET_BEST
                }
            }
            return
        }

        when (engine.phase) {
            GamePhase.READY -> {
                if (hudAndModals.readyPlayBtn.contains(x, y)) {
                    engine.startPlay()
                    resetPointers()
                } else if (hudAndModals.readySettingsBtn.contains(x, y)) {
                    settingsOpen = true
                }
            }
            GamePhase.PAUSED -> {
                when {
                    hudAndModals.pauseResumeBtn.contains(x, y) -> {
                        engine.togglePause()
                        resetPointers()
                    }
                    hudAndModals.pauseSettingsBtn.contains(x, y) -> {
                        settingsOpen = true
                    }
                    hudAndModals.pauseRestartBtn.contains(x, y) -> {
                        if (engine.score > 0 || engine.wave > 1) {
                            confirmAction = ConfirmAction.RESTART_RUN
                        } else {
                            engine.resetGame(startImmediately = true)
                            renderer.resetVfx()
                            resetPointers()
                        }
                    }
                    hudAndModals.pauseMenuBtn.contains(x, y) -> {
                        if (engine.score > 0 || engine.wave > 1) {
                            confirmAction = ConfirmAction.QUIT_TO_MENU
                        } else {
                            engine.resetGame(startImmediately = false)
                            renderer.resetVfx()
                            resetPointers()
                        }
                    }
                }
            }
            GamePhase.LEVEL_COMPLETE -> {
                when {
                    hudAndModals.upgradeCard0.contains(x, y) -> {
                        engine.pickUpgrade(TacticalUpgrade.RAPID_LOADER)
                        audioJuice.hapticTap(20)
                        resetPointers()
                    }
                    hudAndModals.upgradeCard1.contains(x, y) -> {
                        engine.pickUpgrade(TacticalUpgrade.WIDE_FLAK)
                        audioJuice.hapticTap(20)
                        resetPointers()
                    }
                    hudAndModals.upgradeCard2.contains(x, y) -> {
                        engine.pickUpgrade(TacticalUpgrade.BUNKER_REPAIR)
                        audioJuice.hapticTap(20)
                        resetPointers()
                    }
                }
            }
            GamePhase.GAME_OVER -> {
                when {
                    hudAndModals.gameOverPlayAgainBtn.contains(x, y) -> {
                        engine.resetGame(startImmediately = true)
                        renderer.resetVfx()
                        resetPointers()
                    }
                    hudAndModals.gameOverSettingsBtn.contains(x, y) -> {
                        settingsOpen = true
                    }
                    hudAndModals.gameOverMenuBtn.contains(x, y) -> {
                        engine.resetGame(startImmediately = false)
                        renderer.resetVfx()
                        resetPointers()
                    }
                }
            }
            GamePhase.PLAYING -> Unit
        }
    }

    override fun resize(width: Int, height: Int) {
        applyEdgeToEdgeViewport(width, height)
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime
        val prevPhase = engine.phase

        if (startupSplash.isActive) {
            startupSplash.step(dt, audioJuice.reducedMotion)
        } else if (!settingsOpen && confirmAction == ConfirmAction.NONE) {
            if (engine.phase != GamePhase.PAUSED) {
                renderer.updateVfx(dt)
            }
            engine.stepFrame(dt)
        }

        if (engine.phase != prevPhase && engine.phase != GamePhase.PLAYING) {
            resetPointers()
        }

        engine.consumeEvents { event ->
            handleSimEvent(event)
            renderer.onSimEvent(event, audioJuice.reducedMotion)
        }

        if (engine.highScore > savedBestScore) {
            savedBestScore = engine.highScore
            savePreferences()
        }

        hudAndModals.updateThrottledTelemetry(dt, Gdx.graphics.framesPerSecond)

        Gdx.gl.glClearColor(0.043f, 0.063f, 0.125f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        if (!startupSplash.isActive || startupSplash.isRevealingUnderlying) {
            val shake = audioJuice.stepShake(dt, maxOffset = 11f)
            camera.position.set(
                TacticalEngine.WORLD_W * 0.5f + shake.first,
                baseCameraY + shake.second,
                0f,
            )
            camera.update()

            shapes.projectionMatrix = camera.combined
            batch.projectionMatrix = camera.combined

            renderer.drawPlayfield(
                shapes = shapes,
                batch = batch,
                font = font,
                layout = layout,
                engine = engine,
                reducedMotion = audioJuice.reducedMotion,
                visibleBottomY = visibleBottomY,
                visibleTopY = visibleTopY,
                visibleLeftX = visibleLeftX,
                visibleRightX = visibleRightX,
            )

            // Reset camera for crisp unshaken HUD and modal overlays
            camera.position.set(TacticalEngine.WORLD_W * 0.5f, baseCameraY, 0f)
            camera.update()
            shapes.projectionMatrix = camera.combined
            batch.projectionMatrix = camera.combined

            hudAndModals.drawHud(
                shapes = shapes,
                batch = batch,
                font = font,
                layout = layout,
                engine = engine,
                soundEnabled = audioJuice.soundEnabled,
                reducedMotion = audioJuice.reducedMotion,
                showFps = showFps,
            )

            if (isModalActive()) {
                hudAndModals.drawActiveModal(
                    shapes = shapes,
                    batch = batch,
                    font = font,
                    layout = layout,
                    engine = engine,
                    settingsOpen = settingsOpen,
                    confirmAction = confirmAction,
                    soundEnabled = audioJuice.soundEnabled,
                    hapticsEnabled = audioJuice.hapticsEnabled,
                    reducedMotionSetting = userReducedMotion,
                    showFps = showFps,
                    systemReducedMotion = systemReducedMotion,
                )
            }
        }

        if (startupSplash.isActive) {
            camera.position.set(TacticalEngine.WORLD_W * 0.5f, baseCameraY, 0f)
            camera.update()
            shapes.projectionMatrix = camera.combined
            batch.projectionMatrix = camera.combined

            hudAndModals.drawStartupSplash(
                shapes = shapes,
                batch = batch,
                font = font,
                layout = layout,
                backdropAlpha = startupSplash.backdropAlpha,
                contentAlpha = startupSplash.contentAlpha,
                contentScale = startupSplash.contentScale,
                progress = startupSplash.progress,
            )
        }

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    private fun handleSimEvent(event: TacticalEvent) {
        when (event) {
            TacticalEvent.ShotFired -> audioJuice.playSfx("shot", volume = 0.72f, pitchJitter = 0.08f)
            is TacticalEvent.FlakBurst -> {
                audioJuice.playSfx("flak_burst", volume = 0.95f, pitchJitter = 0.04f)
                audioJuice.hapticTap(28)
                audioJuice.addTrauma(0.55f)
            }
            is TacticalEvent.ChutePopped -> {
                audioJuice.playSfx("chute_pop", volume = 0.85f, pitchJitter = 0.08f)
            }
            is TacticalEvent.ShieldBroken -> {
                audioJuice.playSfx("chute_pop", volume = 0.8f, pitchJitter = 0.1f)
                audioJuice.hapticTap(14)
            }
            is TacticalEvent.EnemyDestroyed -> {
                if (event.isHeavy) {
                    audioJuice.playSfx("heli_explosion", volume = 0.9f, pitchJitter = 0.06f)
                    audioJuice.hapticTap(24)
                    audioJuice.addTrauma(0.45f)
                } else {
                    audioJuice.playSfx("chute_pop", volume = 0.7f, pitchJitter = 0.1f)
                }
            }
            TacticalEvent.DiveTelegraph -> {
                audioJuice.playSfx("bomb_whistle", volume = 0.68f, pitchJitter = 0.05f)
            }
            TacticalEvent.BombDropped -> {
                audioJuice.playSfx("bomb_whistle", volume = 0.85f, pitchJitter = 0.03f)
            }
            TacticalEvent.SapperLanded -> {
                audioJuice.playSfx("bomb_whistle", volume = 0.75f, pitchJitter = 0.12f)
                audioJuice.hapticTap(18)
            }
            is TacticalEvent.BreachAssaultStarted -> {
                audioJuice.playSfx("bomb_whistle", volume = 0.95f, pitchJitter = 0f)
                audioJuice.hapticTap(35)
                audioJuice.addTrauma(0.5f)
            }
            is TacticalEvent.BunkerHit -> {
                audioJuice.playSfx("heli_explosion", volume = 1.0f, pitchJitter = 0.02f)
                audioJuice.hapticTap(45)
                audioJuice.addTrauma(0.85f)
            }
            is TacticalEvent.WaveCleared -> {
                audioJuice.hapticTap(22)
            }
            TacticalEvent.GameOver -> {
                audioJuice.playSfx("game_over", volume = 1.0f, pitchJitter = 0f)
                audioJuice.hapticTap(60)
                audioJuice.addTrauma(0.9f)
                savePreferences()
            }
        }
    }

    private fun savePreferences() {
        prefsStore.save(
            GameSettingsSnapshot(
                highScore = maxOf(savedBestScore, engine.highScore),
                soundEnabled = audioJuice.soundEnabled,
                musicEnabled = audioJuice.musicEnabled,
                hapticsEnabled = audioJuice.hapticsEnabled,
                reducedMotion = userReducedMotion,
                showFps = showFps,
                difficulty = "normal",
            )
        )
    }

    override fun resume() {
        systemReducedMotion = buildInfo.systemReducedMotionProvider()
        audioJuice.reducedMotion = userReducedMotion || systemReducedMotion
    }

    override fun pause() {
        engine.pauseIfPlaying()
        audioJuice.stopLoop()
        audioJuice.syncMusicPlayback(false)
        resetPointers()
        savePreferences()
    }

    override fun dispose() {
        hudAndModals.dispose()
        sprites.dispose()
        shapes.dispose()
        batch.dispose()
        font.dispose()
        audioJuice.dispose()
    }

    companion object {
        fun playStoreMarketUri(packageName: String): String =
            "market://details?id=$packageName"

        fun playStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName"
    }
}
