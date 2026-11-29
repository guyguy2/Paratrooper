package com.happypuppy.games.paratrooper.tactical.sim

import kotlin.math.min

/**
 * Pure Kotlin simulation lifecycle contract (zero Android or libGDX imports).
 * Runs deterministically on the JVM under `./gradlew :app:testDebugUnitTest`.
 */
enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    LEVEL_COMPLETE,
    GAME_OVER,
}

data class GameSettingsSnapshot(
    val highScore: Int = 0,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val showFps: Boolean = false,
    val difficulty: String = "normal",
)

/**
 * Fixed-timestep accumulator ensuring identical arcade physics on 60 Hz, 90 Hz,
 * and 120 Hz Android displays while preventing tunneling after app pauses.
 */
class FixedTimestepDriver(
    private val stepSeconds: Float = 1f / 60f,
    private val maxFrameDelta: Float = 0.05f,
    private val maxSubStepsPerFrame: Int = 4,
) {
    private var accumulator: Float = 0f

    fun advance(rawDeltaSeconds: Float, onFixedStep: (dt: Float) -> Unit) {
        if (!rawDeltaSeconds.isFinite() || rawDeltaSeconds <= 0f) return
        val clamped = min(rawDeltaSeconds, maxFrameDelta)
        accumulator += clamped
        var steps = 0
        while (accumulator >= stepSeconds && steps < maxSubStepsPerFrame) {
            onFixedStep(stepSeconds)
            accumulator -= stepSeconds
            steps++
        }
        if (steps == maxSubStepsPerFrame) {
            accumulator = 0f
        }
    }

    fun reset() {
        accumulator = 0f
    }
}

/**
 * Minimal pure-Kotlin base for arcade game engines. Subclass and implement
 * [onFixedStep] and [onResetWorld].
 */
abstract class BaseGameSimulation {
    var phase: GamePhase = GamePhase.READY
        protected set
    var score: Int = 0
        protected set
    var highScore: Int = 0
        protected set
    var wave: Int = 1
        protected set

    private val driver = FixedTimestepDriver()

    fun loadHighScore(savedBest: Int) {
        if (savedBest > highScore) highScore = savedBest
    }

    fun clearHighScore() {
        highScore = 0
    }

    fun startPlay() {
        if (phase == GamePhase.READY || phase == GamePhase.GAME_OVER) {
            resetGame(startImmediately = true)
        } else if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun pauseIfPlaying() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
            driver.reset()
            onPaused()
        }
    }

    fun togglePause() {
        when (phase) {
            GamePhase.PLAYING -> pauseIfPlaying()
            GamePhase.PAUSED -> phase = GamePhase.PLAYING
            else -> Unit
        }
    }

    fun resetGame(startImmediately: Boolean) {
        score = 0
        wave = 1
        driver.reset()
        onResetWorld()
        phase = if (startImmediately) GamePhase.PLAYING else GamePhase.READY
    }

    fun stepFrame(rawDeltaSeconds: Float) {
        if (phase != GamePhase.PLAYING) return
        driver.advance(rawDeltaSeconds) { dt ->
            if (phase == GamePhase.PLAYING) {
                onFixedStep(dt)
            }
        }
    }

    protected fun addScore(points: Int): Boolean {
        score += points
        if (score > highScore) {
            highScore = score
            return true
        }
        return false
    }

    protected fun triggerLevelComplete() {
        phase = GamePhase.LEVEL_COMPLETE
        driver.reset()
    }

    protected fun resumeNextWaveFromLevelComplete() {
        wave += 1
        driver.reset()
        phase = GamePhase.PLAYING
    }

    protected fun triggerGameOver() {
        phase = GamePhase.GAME_OVER
        driver.reset()
    }

    protected open fun onPaused() {}
    protected abstract fun onResetWorld()
    protected abstract fun onFixedStep(dt: Float)
}
