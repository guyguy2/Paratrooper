package com.happypuppy.paratrooper.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.random.Random

/**
 * Pure JVM JUnit 4 unit tests for [TacticalEngine].
 * Zero Android or libGDX dependencies.
 */
class TacticalEngineTest {

    private val eps = 1e-3f

    private fun newPlayingEngine(seed: Int = 42, disableAutoSpawns: Boolean = true): TacticalEngine {
        return TacticalEngine(Random(seed)).apply {
            startPlay()
            if (disableAutoSpawns) {
                freezeWaveSpawnsForTest()
            }
        }
    }

    @Test
    fun `initialStateIsReadyWithFullBunkerAndReadyFlak`() {
        val engine = TacticalEngine(Random(1))
        assertEquals(GamePhase.READY, engine.phase)
        assertEquals(3, engine.bunkerHp)
        assertEquals(3, engine.maxBunkerHp)
        assertEquals(1.0f, engine.flakCharge, eps)
        assertTrue(engine.isFlakReady)
        assertEquals(1, engine.wave)
        assertEquals(0, engine.score)
        assertEquals(0, engine.wavesCleared)
        assertEquals("", engine.endReason)
    }

    @Test
    fun `stepFrameIsNoOpOutsidePlayingPhase`() {
        val engine = TacticalEngine(Random(1))
        engine.spawnBulletForTest(270f, 300f, 0f, 500f)
        engine.stepFrame(0.5f)
        assertEquals(GamePhase.READY, engine.phase)
        assertEquals(300f, engine.bulletPool[0].y, eps)

        engine.startPlay()
        engine.setWaveSpawnFinishedForTest()
        engine.pauseIfPlaying()
        val pausedBullet = engine.spawnBulletForTest(270f, 350f, 0f, 500f)!!
        engine.stepFrame(0.5f)
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertEquals(350f, pausedBullet.y, eps)
    }

    @Test
    fun `fixedTimestepClampsLargeDeltaAndCapsSubsteps`() {
        val engine = newPlayingEngine()
        val b = engine.spawnBulletForTest(270f, 200f, 0f, 600f)!!
        // rawDt = 1.0f -> clamped to 0.05f -> at most 4 substeps * (1/60s)
        // Wait: 0.05f is 3 * (1/60s), so 3 steps * (600 * 1/60) = 30f units, not 600f!
        engine.stepFrame(1.0f)
        assertTrue("Bullet should advance by <= 4 substeps (40u), got ${b.y - 200f}", b.y - 200f <= 40.5f)
        assertTrue("Bullet should advance by at least 2 substeps (20u), got ${b.y - 200f}", b.y - 200f >= 20f)
    }

    @Test
    fun `pauseIfPlayingAndTogglePausePreserveWorldStateAndStopFiring`() {
        val engine = newPlayingEngine()
        engine.setFiring(true)
        assertTrue(engine.isFiring)

        engine.pauseIfPlaying()
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertFalse(engine.isFiring)

        engine.togglePause()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertFalse(engine.isFiring)
    }

    @Test
    fun `aimAngleStraightUpIs90Degrees`() {
        val engine = TacticalEngine(Random(1))
        engine.setAimTarget(TacticalEngine.TURRET_X, 600f)
        assertEquals((PI / 2.0).toFloat(), engine.aimAngle, eps)
    }

    @Test
    fun `aimAngleClampsRightAndLeftTo10And170Degrees`() {
        val engine = TacticalEngine(Random(1))
        engine.setAimTarget(540f, TacticalEngine.TURRET_Y + 0.1f)
        assertEquals(TacticalEngine.MIN_AIM_ANGLE, engine.aimAngle, eps)

        engine.setAimTarget(0f, TacticalEngine.TURRET_Y + 0.1f)
        assertEquals(TacticalEngine.MAX_AIM_ANGLE, engine.aimAngle, eps)
    }

    @Test
    fun `aimAngleBelowHorizonClampsToNearestSideNotOpposite`() {
        val engine = TacticalEngine(Random(1))
        engine.setAimTarget(40f, 20f)
        assertEquals(TacticalEngine.MAX_AIM_ANGLE, engine.aimAngle, eps)

        engine.setAimTarget(500f, 20f)
        assertEquals(TacticalEngine.MIN_AIM_ANGLE, engine.aimAngle, eps)
    }

    @Test
    fun `baseFireRateMatches2Point5ShotsPerSecond`() {
        val engine = newPlayingEngine()
        assertEquals(0.4f, engine.effectiveFireInterval, eps)
        var shotsFired = 0
        engine.setFiring(true)
        repeat(60) {
            engine.stepFrame(1f / 60f)
            engine.consumeEvents { ev ->
                if (ev is TacticalEvent.ShotFired) shotsFired++
            }
        }
        assertEquals(3, shotsFired)
        repeat(60) {
            engine.stepFrame(1f / 60f)
            engine.consumeEvents { ev ->
                if (ev is TacticalEvent.ShotFired) shotsFired++
            }
        }
        // Inclusive of t=0s and t=2.0s: 1 + floor(2.0 * 2.5) = 6 shots (5 intervals of 0.4s)
        assertEquals(6, shotsFired)
        assertEquals(0, engine.score)
    }

    @Test
    fun `rapidLoaderUpgradeIncreasesFireRateBy20PercentPerStack`() {
        val engine = newPlayingEngine()
        val baseInterval = engine.effectiveFireInterval
        engine.setWaveSpawnFinishedForTest()
        // Trigger wave clear to enter LEVEL_COMPLETE
        engine.stepFrame(1f / 60f)
        assertEquals(GamePhase.LEVEL_COMPLETE, engine.phase)

        assertTrue(engine.pickUpgrade(TacticalUpgrade.RAPID_LOADER))
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(1, engine.rapidLoaderStacks)
        assertEquals(1.20f, engine.fireRateMultiplier, eps)
        assertEquals(baseInterval / 1.20f, engine.effectiveFireInterval, eps)

        engine.freezeWaveSpawnsForTest()
        var shots = 0
        engine.setFiring(true)
        repeat(120) {
            engine.stepFrame(1f / 60f)
            engine.consumeEvents { if (it is TacticalEvent.ShotFired) shots++ }
        }
        // Inclusive of t=0s and t=2.0s: 1 + floor(2.0 * 3.0) = 7 shots (6 intervals of 1/3s)
        assertEquals("Rapid loader should fire 7 shots over 2s (3.0 shots/sec), got $shots", 7, shots)
    }

    @Test
    fun `flakChargeRechargesOver8SecondsBaseCooldown`() {
        val engine = newPlayingEngine()
        engine.setFlakChargeForTest(0f)
        assertFalse(engine.isFlakReady)
        assertFalse(engine.triggerFlakBurst(270f, 400f))

        repeat(240) { engine.stepFrame(1f / 60f) } // 4.0s
        assertEquals(0.50f, engine.flakCharge, 0.02f)
        assertFalse(engine.triggerFlakBurst(270f, 400f))

        repeat(240) { engine.stepFrame(1f / 60f) } // +4.0s = 8.0s
        assertEquals(1.0f, engine.flakCharge, eps)
        assertTrue(engine.isFlakReady)
        assertTrue(engine.triggerFlakBurst(270f, 400f))
        assertEquals(0f, engine.flakCharge, eps)
    }

    @Test
    fun `killChargeBonusAcceleratesFlakRecharge`() {
        val engine = newPlayingEngine()
        engine.setFlakChargeForTest(0f)
        engine.spawnTrooperForTest(270f, 300f, hasShield = false, parachuteState = ParachuteState.CLOSED)
        engine.spawnBulletForTest(270f, 300f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        val expectedMin = TacticalEngine.FLAK_KILL_BONUS_LIGHT
        assertTrue(engine.flakCharge >= expectedMin)
    }

    @Test
    fun `flakBurstDestroysOpenChutesUnshieldedTroopersAndBombsInRadius`() {
        val engine = newPlayingEngine()
        // Inside 75f radius of (270, 400)
        val bombIn = engine.spawnBombForTest(290f, 410f, 0f, 0f)!!
        val trooperIn = engine.spawnTrooperForTest(250f, 390f, hasShield = false, parachuteState = ParachuteState.OPEN)!!
        val chuteTrooperIn = engine.spawnTrooperForTest(270f, 378f, hasShield = true, parachuteState = ParachuteState.OPEN)!! // canopy at 400
        // Outside 75f radius + entity radius
        val bombOut = engine.spawnBombForTest(400f, 400f, 0f, 0f)!!
        val trooperOut = engine.spawnTrooperForTest(120f, 400f, hasShield = false, parachuteState = ParachuteState.OPEN)!!

        var burstEventCount = 0
        assertTrue(engine.triggerFlakBurst(270f, 400f))
        engine.consumeEvents { if (it is TacticalEvent.FlakBurst) burstEventCount++ }

        assertEquals(1, burstEventCount)
        assertEquals(1, engine.activeAirburstCount())
        assertFalse(bombIn.active)
        assertFalse(trooperIn.active)
        assertEquals(ParachuteState.DESTROYED, chuteTrooperIn.parachuteState)
        assertTrue(chuteTrooperIn.isFatalFall)
        assertTrue(bombOut.active)
        assertTrue(trooperOut.active)
    }

    @Test
    fun `flakBurstStripsShieldOnShieldedTrooperWithoutKilling`() {
        val engine = newPlayingEngine()
        val shielded = engine.spawnTrooperForTest(270f, 400f, hasShield = true, parachuteState = ParachuteState.CLOSED)!!

        var shieldBrokenEvents = 0
        assertTrue(engine.triggerFlakBurst(270f, 400f))
        engine.consumeEvents { if (it is TacticalEvent.ShieldBroken) shieldBrokenEvents++ }

        assertEquals(1, shieldBrokenEvents)
        assertTrue("Shielded trooper survives first flak hit", shielded.active)
        assertFalse("Shield is stripped", shielded.hasShield)
    }

    @Test
    fun `wideFlakUpgradeIncreasesRadius25PercentAndReducesCooldown1Second`() {
        val engine = newPlayingEngine()
        assertEquals(75f, engine.effectiveFlakRadius, eps)
        assertEquals(8.0f, engine.effectiveFlakCooldown, eps)

        // Pick 6 times to test +25% radius stacking and 3.0s cooldown floor
        val expectedCooldowns = listOf(7.0f, 6.0f, 5.0f, 4.0f, 3.0f, 3.0f)
        for (i in expectedCooldowns.indices) {
            engine.setWaveSpawnFinishedForTest()
            engine.stepFrame(1f / 60f)
            assertEquals(GamePhase.LEVEL_COMPLETE, engine.phase)
            assertTrue(engine.pickUpgrade(TacticalUpgrade.WIDE_FLAK))
            assertEquals(expectedCooldowns[i], engine.effectiveFlakCooldown, eps)
        }
        assertEquals(75f * (1f + 0.25f * 6), engine.effectiveFlakRadius, eps)
    }

    @Test
    fun `transportChopperHas2HpAndDrops2To3Troopers`() {
        val engine = newPlayingEngine()
        val chopper = engine.spawnChopperForTest(x = 20f, y = 700f, vx = 180f, drops = 3)!!
        assertEquals(2, chopper.hp)

        // Advance until chopper crosses the screen to drop its 3 troopers
        repeat(160) { engine.stepFrame(1f / 60f) }
        assertTrue("Expected 3 troopers dropped across screen, got ${engine.activeTrooperCount()}", engine.activeTrooperCount() == 3)

        // Now test 2-HP kill
        val chopper2 = engine.spawnChopperForTest(x = 270f, y = 700f, vx = 0f, drops = 0)!!
        engine.spawnBulletForTest(270f, 700f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        assertTrue(chopper2.active)
        assertEquals(1, chopper2.hp)

        engine.spawnBulletForTest(270f, 700f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        assertFalse(chopper2.active)
        assertEquals(3, engine.activeDebrisCount())
        assertTrue(engine.score >= TacticalEngine.SCORE_CHOPPER)
    }

    @Test
    fun `diveJetTransitionsCruiseTelegraphDiveBombAndExit`() {
        val engine = newPlayingEngine()
        val jet = engine.spawnJetForTest(
            x = 180f,
            y = 700f,
            vx = TacticalEngine.JET_CRUISE_SPEED,
            cruiseDir = 1f,
            diveTriggerX = 200f,
        )!!
        assertEquals(JetPhase.CRUISE, jet.phase)

        var sawTelegraph = false
        var sawBombDropped = false
        var sawDive = false
        var sawExit = false

        repeat(240) {
            engine.stepFrame(1f / 60f)
            if (jet.phase == JetPhase.TELEGRAPH) sawTelegraph = true
            if (jet.phase == JetPhase.DIVE) sawDive = true
            if (jet.phase == JetPhase.EXIT) sawExit = true
            engine.consumeEvents { ev ->
                if (ev is TacticalEvent.BombDropped) sawBombDropped = true
            }
        }
        assertTrue(sawTelegraph)
        assertTrue(sawDive)
        assertTrue(sawBombDropped)
        assertTrue(sawExit)
    }

    @Test
    fun `bunkerBombHitReducesBunkerHpAndZeroHpTriggersGameOver`() {
        val engine = newPlayingEngine()
        // 1. Mid-air bomb intercept spares bunker HP
        val interceptedBomb = engine.spawnBombForTest(270f, 350f, 0f, 0f)!!
        engine.spawnBulletForTest(270f, 350f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        assertFalse(interceptedBomb.active)
        assertEquals(3, engine.bunkerHp)
        assertEquals(TacticalEngine.SCORE_BOMB, engine.score)

        // 2. Three direct bunker hits bring HP 3 -> 2 -> 1 -> 0 -> GAME_OVER
        repeat(3) { idx ->
            engine.spawnBombForTest(TacticalEngine.TURRET_X, TacticalEngine.GROUND_Y + 35f, 0f, -300f)
            engine.stepFrame(1f / 60f)
            assertEquals(2 - idx, engine.bunkerHp)
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals("BUNKER DESTROYED", engine.endReason)
    }

    @Test
    fun `shieldedTrooperRequiresTwoBulletHits`() {
        val engine = newPlayingEngine()
        val trooper = engine.spawnTrooperForTest(270f, 400f, hasShield = true, parachuteState = ParachuteState.CLOSED)!!

        var shieldBroken = false
        engine.spawnBulletForTest(270f, 400f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        engine.consumeEvents { if (it is TacticalEvent.ShieldBroken) shieldBroken = true }

        assertTrue(shieldBroken)
        assertTrue(trooper.active)
        assertFalse(trooper.hasShield)
        assertEquals(TacticalEngine.SCORE_SHIELD_BREAK, engine.score)

        engine.spawnBulletForTest(270f, trooper.y, 0f, 0f)
        engine.stepFrame(1f / 60f)
        assertFalse(trooper.active)
        assertEquals(TacticalEngine.SCORE_SHIELD_BREAK + TacticalEngine.SCORE_TROOPER, engine.score)
    }

    @Test
    fun `parachuteOpensBelowThresholdAndSlowsDescent`() {
        val engine = newPlayingEngine()
        val high = engine.spawnTrooperForTest(160f, 650f, parachuteState = ParachuteState.CLOSED)!!
        engine.stepFrame(1f / 60f)
        assertEquals(ParachuteState.CLOSED, high.parachuteState)
        assertEquals(650f - TacticalEngine.FAST_FALL_SPEED * (1f / 60f), high.y, eps)

        val threshold = engine.spawnTrooperForTest(200f, TacticalEngine.PARACHUTE_OPEN_Y - 1f, parachuteState = ParachuteState.CLOSED)!!
        val startY = threshold.y
        engine.stepFrame(1f / 60f)
        assertEquals(ParachuteState.OPEN, threshold.parachuteState)
        assertEquals(startY - TacticalEngine.SLOW_FALL_SPEED * (1f / 60f), threshold.y, eps)
    }

    @Test
    fun `shotChuteCausesFatalFallAndSplatNotSafeLanding`() {
        val engine = newPlayingEngine()
        val trooper = engine.spawnTrooperForTest(150f, 150f, parachuteState = ParachuteState.OPEN)!!
        // Hit open canopy at (150, 150 + 22 = 172)
        engine.spawnBulletForTest(150f, 150f + TacticalEngine.PARACHUTE_Y_OFFSET, 0f, 0f)
        engine.stepFrame(1f / 60f)

        assertFalse(trooper.hasParachute)
        assertEquals(ParachuteState.DESTROYED, trooper.parachuteState)
        assertTrue(trooper.isFatalFall)

        // Advance until trooper hits ground
        repeat(90) { engine.stepFrame(1f / 60f) }
        assertFalse(trooper.active)
        assertEquals(0, engine.leftLandedCount)
        assertEquals(0, engine.rightLandedCount)
        assertEquals(TacticalEngine.SCORE_CHUTE_POP + TacticalEngine.SCORE_SPLAT, engine.score)
    }

    @Test
    fun `threeLeftAndThreeRightLandedStaysPlaying`() {
        val engine = newPlayingEngine()
        repeat(3) { i ->
            engine.addLandedTrooperForTest(80f + i * 30f)
            engine.addLandedTrooperForTest(360f + i * 30f)
        }
        engine.spawnTrooperForTest(200f, 400f, parachuteState = ParachuteState.OPEN) // keep wave alive
        engine.stepFrame(1f / 60f)

        assertEquals(3, engine.leftLandedCount)
        assertEquals(3, engine.rightLandedCount)
        assertEquals(GamePhase.PLAYING, engine.phase)
    }

    @Test
    fun `fourLandedOnLeftTriggersBreachAssaultCutsceneThenGameOver`() {
        val engine = newPlayingEngine()
        repeat(3) { engine.addLandedTrooperForTest(100f + it * 20f) }
        engine.spawnTrooperForTest(120f, TacticalEngine.GROUND_Y + TacticalEngine.TROOPER_HALF_H, parachuteState = ParachuteState.OPEN)
        engine.stepFrame(1f / 60f)

        assertEquals(4, engine.leftLandedCount)
        assertTrue("4th trooper should start breach assault cutscene", engine.isBreachAssaultActive)
        assertEquals(TurretSide.LEFT, engine.breachAssaultSide)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertFalse("Controls locked during breach assault", engine.triggerFlakBurst(270f, 300f))

        // Mid-cutscene: troopers march inward and climb up the bunker wall
        repeat(72) { engine.stepFrame(1f / 60f) }
        val maxTrooperY = engine.landedTroopers.maxOf { it.y }
        assertTrue("Breach troopers should climb above ground level, got y=$maxTrooperY", maxTrooperY > TacticalEngine.GROUND_Y + 20f)

        // Complete the 1.5s breach assault cutscene -> bunker detonates -> GAME_OVER
        repeat(30) { engine.stepFrame(1f / 60f) }
        assertFalse(engine.isBreachAssaultActive)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals("PERIMETER BREACHED", engine.endReason)
    }

    @Test
    fun `fourLandedOnRightIncludingCenterTieTriggersBreachAssaultThenGameOver`() {
        val engine = newPlayingEngine()
        repeat(3) { engine.addLandedTrooperForTest(380f + it * 20f) }
        // Exact center tie x == TURRET_X lands on RIGHT per GameLogicTest convention
        engine.spawnTrooperForTest(TacticalEngine.TURRET_X, TacticalEngine.GROUND_Y + TacticalEngine.TROOPER_HALF_H, parachuteState = ParachuteState.OPEN)
        engine.stepFrame(1f / 60f)

        assertEquals(4, engine.rightLandedCount)
        assertTrue(engine.isBreachAssaultActive)
        assertEquals(TurretSide.RIGHT, engine.breachAssaultSide)

        repeat(95) { engine.stepFrame(1f / 60f) }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals("PERIMETER BREACHED", engine.endReason)
    }

    @Test
    fun `sapperTrooperSprintsAtBunkerOnLandingAndDeals1HpDamage`() {
        val engine = newPlayingEngine()
        engine.setWaveForTest(TacticalEngine.SAPPER_START_WAVE)
        engine.freezeWaveSpawnsForTest()

        var sapperLandedEvent = false
        engine.spawnTrooperForTest(
            x = 180f,
            y = TacticalEngine.GROUND_Y + TacticalEngine.TROOPER_HALF_H,
            parachuteState = ParachuteState.OPEN,
            role = TrooperRole.SAPPER,
        )
        engine.stepFrame(1f / 60f)
        engine.consumeEvents { if (it is TacticalEvent.SapperLanded) sapperLandedEvent = true }

        assertTrue(sapperLandedEvent)
        assertEquals(0, engine.leftLandedCount)
        assertEquals(1, engine.activeSapperCount())

        // Let sapper sprint to the bunker -> deals 1 HP (not instant game over)
        repeat(90) { engine.stepFrame(1f / 60f) }
        assertEquals(0, engine.activeSapperCount())
        assertEquals(2, engine.bunkerHp)
        assertEquals(GamePhase.PLAYING, engine.phase)
    }

    @Test
    fun `flakBurstClearsSprintingGroundSapper`() {
        val engine = newPlayingEngine()
        val sapper = engine.spawnGroundSapperForTest(170f)!!
        assertEquals(1, engine.activeSapperCount())

        assertTrue(engine.triggerFlakBurst(170f, TacticalEngine.GROUND_Y + 12f))
        assertFalse(sapper.active)
        assertEquals(0, engine.activeSapperCount())
        assertEquals(TacticalEngine.SCORE_SAPPER, engine.score)
    }

    @Test
    fun `fatalFallingTrooperCrushesLandedTrooperUnderneath`() {
        val engine = newPlayingEngine()
        engine.addLandedTrooperForTest(150f)
        assertEquals(1, engine.leftLandedCount)

        // Falling trooper with destroyed chute lands on x=155 (within CRUSH_RADIUS=24)
        engine.spawnTrooperForTest(
            x = 155f,
            y = TacticalEngine.GROUND_Y + TacticalEngine.TROOPER_HALF_H,
            parachuteState = ParachuteState.DESTROYED,
            hasParachute = false,
        )
        engine.stepFrame(1f / 60f)

        assertEquals("Falling trooper should crush grounded trooper", 0, engine.leftLandedCount)
        assertEquals(TacticalEngine.SCORE_CRUSH, engine.score)
    }

    @Test
    fun `waveClearTransitionsToLevelCompleteOnlyWhenAllSpawnsAndThreatsCleared`() {
        val engine = newPlayingEngine()
        engine.setWaveSpawnFinishedForTest()
        val bomb = engine.spawnBombForTest(100f, 300f, 0f, 0f)!!
        engine.stepFrame(1f / 60f)
        assertEquals("Active bomb must keep wave in PLAYING", GamePhase.PLAYING, engine.phase)

        bomb.active = false
        var clearedWave = 0
        engine.stepFrame(1f / 60f)
        engine.consumeEvents { if (it is TacticalEvent.WaveCleared) clearedWave = it.clearedWave }

        assertEquals(GamePhase.LEVEL_COMPLETE, engine.phase)
        assertEquals(1, clearedWave)
        assertEquals(1, engine.wavesCleared)
        assertEquals(100, engine.score)
    }

    @Test
    fun `bunkerRepairRestores1HpCappedAtMaxAndClears1TrooperPerSide`() {
        val engine = newPlayingEngine()
        // Damage bunker once (3 -> 2) and land 2 LEFT + 1 RIGHT
        engine.spawnBombForTest(TacticalEngine.TURRET_X, TacticalEngine.GROUND_Y + 35f, 0f, -300f)
        engine.stepFrame(1f / 60f)
        assertEquals(2, engine.bunkerHp)

        engine.addLandedTrooperForTest(100f)
        engine.addLandedTrooperForTest(140f)
        engine.addLandedTrooperForTest(400f)
        assertEquals(2, engine.leftLandedCount)
        assertEquals(1, engine.rightLandedCount)

        // Clear wave -> pick BUNKER_REPAIR
        engine.setWaveSpawnFinishedForTest()
        engine.stepFrame(1f / 60f)
        assertEquals(GamePhase.LEVEL_COMPLETE, engine.phase)
        assertTrue(engine.pickUpgrade(TacticalUpgrade.BUNKER_REPAIR))

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(2, engine.wave)
        assertEquals(3, engine.bunkerHp)
        assertEquals(1, engine.leftLandedCount)
        assertEquals(0, engine.rightLandedCount)

        // Second BUNKER_REPAIR when already at maxBunkerHp = 3 stays capped at 3
        engine.setWaveSpawnFinishedForTest()
        engine.stepFrame(1f / 60f)
        assertEquals(GamePhase.LEVEL_COMPLETE, engine.phase)
        assertTrue(engine.pickUpgrade(TacticalUpgrade.BUNKER_REPAIR))
        assertEquals(3, engine.bunkerHp)
        assertEquals(0, engine.leftLandedCount)
    }

    @Test
    fun `determinismWithSeededRandom`() {
        val e1 = TacticalEngine(Random(999)).apply { startPlay() }
        val e2 = TacticalEngine(Random(999)).apply { startPlay() }

        for (step in 0 until 360) {
            if (step % 45 == 0) {
                val tx = 120f + (step % 300)
                e1.setAimTarget(tx, 520f)
                e2.setAimTarget(tx, 520f)
            }
            e1.setFiring(step % 90 < 30)
            e2.setFiring(step % 90 < 30)
            if (step == 180) {
                e1.triggerFlakBurst()
                e2.triggerFlakBurst()
            }
            e1.stepFrame(1f / 60f)
            e2.stepFrame(1f / 60f)
        }

        assertEquals(e1.score, e2.score)
        assertEquals(e1.wave, e2.wave)
        assertEquals(e1.bunkerHp, e2.bunkerHp)
        assertEquals(e1.flakCharge, e2.flakCharge, eps)
        assertEquals(e1.phase, e2.phase)
        assertEquals(e1.leftLandedCount, e2.leftLandedCount)
        assertEquals(e1.rightLandedCount, e2.rightLandedCount)
    }

    @Test
    fun `clearHighScoreResetsHighScoreToZero`() {
        val engine = TacticalEngine(Random(1))
        engine.loadHighScore(500)
        assertEquals(500, engine.highScore)
        engine.clearHighScore()
        assertEquals(0, engine.highScore)
    }

    @Test
    fun `triggerFlakBurstIsNoOpOutsidePlayingPhase`() {
        val engine = TacticalEngine(Random(1))
        assertEquals(GamePhase.READY, engine.phase)
        assertFalse(engine.triggerFlakBurst(270f, 400f))
        assertEquals(1.0f, engine.flakCharge, eps)
        assertEquals(0, engine.activeAirburstCount())

        engine.startPlay()
        engine.freezeWaveSpawnsForTest()
        engine.pauseIfPlaying()
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertFalse(engine.triggerFlakBurst(270f, 400f))
        assertEquals(1.0f, engine.flakCharge, eps)
        assertEquals(0, engine.activeAirburstCount())

        engine.togglePause()
        engine.setWaveSpawnFinishedForTest()
        engine.stepFrame(1f / 60f)
        assertEquals(GamePhase.LEVEL_COMPLETE, engine.phase)
        assertFalse(engine.triggerFlakBurst(270f, 400f))
        assertEquals(1.0f, engine.flakCharge, eps)

        engine.pickUpgrade(TacticalUpgrade.RAPID_LOADER)
        engine.freezeWaveSpawnsForTest()
        repeat(3) {
            engine.spawnBombForTest(TacticalEngine.TURRET_X, TacticalEngine.GROUND_Y + 35f, 0f, -300f)
            engine.stepFrame(1f / 60f)
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertFalse(engine.triggerFlakBurst(270f, 400f))
        assertEquals(0, engine.activeAirburstCount())
    }

    @Test
    fun `pickUpgradeIsNoOpOutsideLevelCompletePhase`() {
        val engine = TacticalEngine(Random(1))
        assertEquals(GamePhase.READY, engine.phase)
        assertFalse(engine.pickUpgrade(TacticalUpgrade.RAPID_LOADER))
        assertEquals(0, engine.rapidLoaderStacks)
        assertEquals(1, engine.wave)

        engine.startPlay()
        engine.freezeWaveSpawnsForTest()
        assertFalse(engine.pickUpgrade(TacticalUpgrade.WIDE_FLAK))
        assertEquals(0, engine.wideFlakStacks)
        assertEquals(GamePhase.PLAYING, engine.phase)

        engine.pauseIfPlaying()
        assertFalse(engine.pickUpgrade(TacticalUpgrade.BUNKER_REPAIR))
        assertEquals(GamePhase.PAUSED, engine.phase)

        engine.togglePause()
        repeat(3) {
            engine.spawnBombForTest(TacticalEngine.TURRET_X, TacticalEngine.GROUND_Y + 35f, 0f, -300f)
            engine.stepFrame(1f / 60f)
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertFalse(engine.pickUpgrade(TacticalUpgrade.RAPID_LOADER))
        assertEquals(0, engine.rapidLoaderStacks)
    }

    @Test
    fun `resetGameFalseResetsUpgradesFlakBunkerHpAndLandedTroopersWhilePreservingHighScore`() {
        val engine = newPlayingEngine()
        // Pick RAPID_LOADER and WIDE_FLAK across waves
        engine.setWaveSpawnFinishedForTest()
        engine.stepFrame(1f / 60f)
        assertTrue(engine.pickUpgrade(TacticalUpgrade.RAPID_LOADER))

        engine.freezeWaveSpawnsForTest()
        engine.setWaveSpawnFinishedForTest()
        engine.stepFrame(1f / 60f)
        assertTrue(engine.pickUpgrade(TacticalUpgrade.WIDE_FLAK))
        engine.freezeWaveSpawnsForTest()

        // Spend flak, damage bunker, land troopers, raise score
        assertTrue(engine.triggerFlakBurst(270f, 400f))
        assertEquals(0f, engine.flakCharge, eps)
        engine.spawnBombForTest(TacticalEngine.TURRET_X, TacticalEngine.GROUND_Y + 35f, 0f, -300f)
        engine.stepFrame(1f / 60f)
        engine.addLandedTrooperForTest(100f)
        engine.addLandedTrooperForTest(400f)
        val savedBest = engine.highScore
        assertTrue(savedBest > 0)

        engine.resetGame(startImmediately = false)

        assertEquals(GamePhase.READY, engine.phase)
        assertEquals(0, engine.score)
        assertEquals(savedBest, engine.highScore)
        assertEquals(1, engine.wave)
        assertEquals(0, engine.wavesCleared)
        assertEquals(0, engine.rapidLoaderStacks)
        assertEquals(0, engine.wideFlakStacks)
        assertEquals(1.0f, engine.fireRateMultiplier, eps)
        assertEquals(1.0f, engine.flakRadiusMultiplier, eps)
        assertEquals(0f, engine.flakCooldownReduction, eps)
        assertEquals(1.0f, engine.flakCharge, eps)
        assertTrue(engine.isFlakReady)
        assertEquals(TacticalEngine.MAX_BUNKER_HP, engine.bunkerHp)
        assertEquals(0, engine.leftLandedCount)
        assertEquals(0, engine.rightLandedCount)
        assertEquals("", engine.endReason)
        assertFalse(engine.isNewBest)
    }

    @Test
    fun `nonFiniteDeltaDoesNotPoisonFixedTimestepDriverOrAim`() {
        val driver = FixedTimestepDriver()
        var steps = 0
        driver.advance(Float.NaN) { steps++ }
        driver.advance(Float.POSITIVE_INFINITY) { steps++ }
        driver.advance(Float.NEGATIVE_INFINITY) { steps++ }
        driver.advance(-0.1f) { steps++ }
        assertEquals(0, steps)
        driver.advance(1f / 60f) { steps++ }
        assertEquals(1, steps)

        val engine = newPlayingEngine()
        engine.stepFrame(Float.NaN)
        engine.stepFrame(Float.POSITIVE_INFINITY)
        engine.stepFrame(Float.NEGATIVE_INFINITY)
        assertEquals(0f, engine.elapsed, 1e-6f)
        engine.stepFrame(1f / 60f)
        assertEquals(1f / 60f, engine.elapsed, 1e-5f)

        assertEquals(TacticalEngine.DEFAULT_AIM_RAD, TacticalEngine.computeClampedAimAngle(Float.NaN, 500f), eps)
        assertEquals(TacticalEngine.DEFAULT_AIM_RAD, TacticalEngine.computeClampedAimAngle(270f, Float.NaN), eps)
        assertEquals(TacticalEngine.DEFAULT_AIM_RAD, TacticalEngine.computeClampedAimAngle(Float.POSITIVE_INFINITY, 500f), eps)
        assertEquals(TacticalEngine.DEFAULT_AIM_RAD, TacticalEngine.computeClampedAimAngle(270f, Float.NEGATIVE_INFINITY), eps)

        engine.setAimTarget(420f, 500f)
        val priorAngle = engine.aimAngle
        engine.setAimTarget(Float.NaN, 500f)
        engine.setAimTarget(270f, Float.POSITIVE_INFINITY)
        assertEquals(priorAngle, engine.aimAngle, eps)
    }

    @Test
    fun `tacticalEventsCarryWorldCoordinatesForSpriteAnimations`() {
        val engine = newPlayingEngine()

        // 1. ChutePopped carries canopy (x, y)
        engine.spawnTrooperForTest(160f, 200f, parachuteState = ParachuteState.OPEN)
        engine.spawnBulletForTest(160f, 200f + TacticalEngine.PARACHUTE_Y_OFFSET, 0f, 0f)
        engine.stepFrame(1f / 60f)
        var chuteEv: TacticalEvent.ChutePopped? = null
        engine.consumeEvents { if (it is TacticalEvent.ChutePopped) chuteEv = it }
        assertTrue(chuteEv != null)
        assertEquals(160f, chuteEv!!.x, 2f)
        assertEquals(200f + TacticalEngine.PARACHUTE_Y_OFFSET, chuteEv!!.y, 4f)

        // 2. ShieldBroken carries trooper (x, y)
        engine.spawnTrooperForTest(220f, 320f, hasShield = true, parachuteState = ParachuteState.CLOSED)
        engine.spawnBulletForTest(220f, 320f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        var shieldEv: TacticalEvent.ShieldBroken? = null
        engine.consumeEvents { if (it is TacticalEvent.ShieldBroken) shieldEv = it }
        assertTrue(shieldEv != null)
        assertEquals(220f, shieldEv!!.x, 2f)
        assertEquals(320f, shieldEv!!.y, 5f)

        // 3. EnemyDestroyed carries chopper (x, y)
        val chopper = engine.spawnChopperForTest(310f, 640f, vx = 0f, drops = 0)!!
        chopper.hp = 1
        engine.spawnBulletForTest(310f, 640f, 0f, 0f)
        engine.stepFrame(1f / 60f)
        var destroyedEv: TacticalEvent.EnemyDestroyed? = null
        engine.consumeEvents { if (it is TacticalEvent.EnemyDestroyed) destroyedEv = it }
        assertTrue(destroyedEv != null)
        assertTrue(destroyedEv!!.isHeavy)
        assertEquals(310f, destroyedEv!!.x, 2f)
        assertEquals(640f, destroyedEv!!.y, 2f)

        // 4. BunkerHit carries impact (x, y)
        engine.spawnBombForTest(TacticalEngine.TURRET_X + 12f, TacticalEngine.GROUND_Y + 32f, 0f, -300f)
        engine.stepFrame(1f / 60f)
        var hitEv: TacticalEvent.BunkerHit? = null
        engine.consumeEvents { if (it is TacticalEvent.BunkerHit) hitEv = it }
        assertTrue(hitEv != null)
        assertEquals(TacticalEngine.TURRET_X + 12f, hitEv!!.x, 2f)
        assertTrue(hitEv!!.y >= TacticalEngine.GROUND_Y + 12f)
    }
}
