package com.happypuppy.paratrooper

import com.happypuppy.paratrooper.sim.GamePhase
import com.happypuppy.paratrooper.sim.TacticalEvent
import com.happypuppy.paratrooper.ui.ConfirmAction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ParatrooperGamePolicyTest {

    @Test
    fun activeScoringEventsDoNotTriggerDiskPersistenceUntilPhaseBoundary() {
        val scoringEvents = listOf(
            TacticalEvent.ShotFired,
            TacticalEvent.FlakBurst(270f, 400f, 80f),
            TacticalEvent.ChutePopped(200f, 500f),
            TacticalEvent.ShieldBroken(200f, 500f),
            TacticalEvent.EnemyDestroyed(isHeavy = false, x = 200f, y = 500f),
            TacticalEvent.EnemyDestroyed(isHeavy = true, x = 200f, y = 500f),
            TacticalEvent.DiveTelegraph,
            TacticalEvent.BombDropped,
            TacticalEvent.SapperLanded,
            TacticalEvent.BunkerHit(remainingHp = 2, x = 270f, y = 110f),
        )

        for (event in scoringEvents) {
            assertFalse(
                "Active gameplay event $event must not flush preferences",
                ParatrooperTacticalGdxGame.shouldPersistOnSimEvent(
                    event = event,
                    currentHighScore = 500,
                    savedBestScore = 0,
                ),
            )
        }

        // WaveCleared persists only when high score improved.
        assertFalse(
            ParatrooperTacticalGdxGame.shouldPersistOnSimEvent(
                event = TacticalEvent.WaveCleared(1),
                currentHighScore = 500,
                savedBestScore = 500,
            ),
        )
        assertTrue(
            ParatrooperTacticalGdxGame.shouldPersistOnSimEvent(
                event = TacticalEvent.WaveCleared(1),
                currentHighScore = 650,
                savedBestScore = 500,
            ),
        )

        // GameOver always persists.
        assertTrue(
            ParatrooperTacticalGdxGame.shouldPersistOnSimEvent(
                event = TacticalEvent.GameOver,
                currentHighScore = 100,
                savedBestScore = 500,
            ),
        )
    }

    @Test
    fun cameraShakeFreezesWhilePausedOrModalOverlayOpen() {
        assertTrue(
            ParatrooperTacticalGdxGame.shouldStepCameraShake(
                phase = GamePhase.PLAYING,
                settingsOpen = false,
                confirmAction = ConfirmAction.NONE,
            ),
        )
        assertTrue(
            ParatrooperTacticalGdxGame.shouldStepCameraShake(
                phase = GamePhase.GAME_OVER,
                settingsOpen = false,
                confirmAction = ConfirmAction.NONE,
            ),
        )
        assertFalse(
            ParatrooperTacticalGdxGame.shouldStepCameraShake(
                phase = GamePhase.PAUSED,
                settingsOpen = false,
                confirmAction = ConfirmAction.NONE,
            ),
        )
        assertFalse(
            ParatrooperTacticalGdxGame.shouldStepCameraShake(
                phase = GamePhase.PLAYING,
                settingsOpen = true,
                confirmAction = ConfirmAction.NONE,
            ),
        )
        assertFalse(
            ParatrooperTacticalGdxGame.shouldStepCameraShake(
                phase = GamePhase.PLAYING,
                settingsOpen = false,
                confirmAction = ConfirmAction.RESTART_RUN,
            ),
        )
    }

    @Test
    fun renderLoopAvoidsPerScoreFlushAndCapturingEventLambda() {
        val gameSource = findCoreFile("ParatrooperTacticalGdxGame.kt").readText()
        val renderStart = gameSource.indexOf("override fun render()")
        val renderEnd = gameSource.indexOf("private fun handleSimEvent(")
        assertTrue("Could not locate render() in ParatrooperTacticalGdxGame.kt", renderStart in 0 until renderEnd)
        val renderBody = gameSource.substring(renderStart, renderEnd)

        assertFalse(
            "render() must not call savePreferences() directly",
            renderBody.contains("savePreferences()"),
        )
        assertFalse(
            "render() must not allocate a capturing lambda in consumeEvents { ... }",
            renderBody.contains("consumeEvents {"),
        )
        assertTrue(
            "render() should pass cached simEventConsumer to consumeEvents()",
            renderBody.contains("consumeEvents(simEventConsumer)"),
        )
    }

    private fun findCoreFile(relativePath: String): File {
        var dir = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        repeat(4) {
            val candidate = File(dir, "core/src/main/kotlin/com/happypuppy/paratrooper/$relativePath")
            if (candidate.exists()) return candidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate $relativePath from ${System.getProperty("user.dir")}")
    }
}
