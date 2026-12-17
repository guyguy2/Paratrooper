package com.happypuppy.paratrooper.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% pure-Kotlin simulation engine for Paratrooper V3 Tactical.
 * Zero Android or libGDX imports; deterministic under seeded [Random].
 */
class TacticalEngine(
    private val rng: Random = Random.Default,
) : BaseGameSimulation() {

    val bulletPool = Array(48) { BulletEntity() }
    val chopperPool = Array(12) { ChopperEntity() }
    val jetPool = Array(8) { DiveJetEntity() }
    val trooperPool = Array(32) { TrooperEntity() }
    val bombPool = Array(16) { BunkerBombEntity() }
    val airburstPool = Array(6) { FlakAirburstEntity() }
    val debrisPool = Array(36) { DebrisEntity() }
    val particlePool = Array(160) { ParticleEntity() }
    val popupPool = Array(24) { PopupEntity() }
    val sapperPool = Array(8) { GroundSapperEntity() }
    val landedTroopers = ArrayList<LandedTrooper>(16)

    private val pendingEvents = ArrayList<TacticalEvent>(32)

    var bunkerHp: Int = MAX_BUNKER_HP
        private set
    var maxBunkerHp: Int = MAX_BUNKER_HP
        private set
    var bunkerHitFlash: Float = 0f
        private set
    var muzzleFlash: Float = 0f
        private set
    var turretRecoil: Float = 0f
        private set

    var isBreachAssaultActive: Boolean = false
        private set
    var breachAssaultSide: TurretSide = TurretSide.LEFT
        private set
    var breachAssaultTimer: Float = 0f
        private set

    var fireRateMultiplier: Float = 1.0f
        private set
    var rapidLoaderStacks: Int = 0
        private set
    var flakRadiusMultiplier: Float = 1.0f
        private set
    var flakCooldownReduction: Float = 0.0f
        private set
    var wideFlakStacks: Int = 0
        private set

    var flakCharge: Float = 1.0f
        private set
    var aimAngle: Float = DEFAULT_AIM_RAD
        private set
    var isFiring: Boolean = false
        private set
    var fireCooldown: Float = 0f
        private set

    var elapsed: Float = 0f
        private set
    var wavesCleared: Int = 0
        private set
    var endReason: String = ""
        private set
    var isNewBest: Boolean = false
        private set

    var waveQuota: Int = 7
        private set
    var spawnedThisWave: Int = 0
        private set
    private var spawnTimer: Float = 0f
    private var spawnInterval: Float = 2.4f
    private var shieldProbability: Float = 0.25f
    private var sapperProbability: Float = 0.0f

    val effectiveFireInterval: Float
        get() = (1f / BASE_FIRE_RATE) / fireRateMultiplier

    val effectiveFlakCooldown: Float
        get() = (BASE_FLAK_COOLDOWN - flakCooldownReduction).coerceAtLeast(MIN_FLAK_COOLDOWN)

    val effectiveFlakRadius: Float
        get() = BASE_FLAK_RADIUS * flakRadiusMultiplier

    val isFlakReady: Boolean
        get() = flakCharge >= 1f - 1e-4f

    val leftLandedCount: Int
        get() {
            var count = 0
            for (i in 0 until landedTroopers.size) {
                if (landedTroopers[i].side == TurretSide.LEFT) count++
            }
            return count
        }

    val rightLandedCount: Int
        get() {
            var count = 0
            for (i in 0 until landedTroopers.size) {
                if (landedTroopers[i].side == TurretSide.RIGHT) count++
            }
            return count
        }

    init {
        onResetWorld()
    }

    fun setAimTarget(worldX: Float, worldY: Float) {
        if (!worldX.isFinite() || !worldY.isFinite()) return
        if (isBreachAssaultActive) return
        if (phase == GamePhase.PLAYING || phase == GamePhase.READY) {
            aimAngle = computeClampedAimAngle(worldX, worldY)
        }
    }

    fun setFiring(active: Boolean) {
        if (phase == GamePhase.PLAYING && !isBreachAssaultActive) {
            isFiring = active
        } else if (!active || isBreachAssaultActive) {
            isFiring = false
        }
    }

    fun defaultFlakX(): Float =
        (TURRET_X + cos(aimAngle) * FLAK_DEFAULT_DIST).coerceIn(48f, WORLD_W - 48f)

    fun defaultFlakY(): Float =
        (TURRET_Y + sin(aimAngle) * FLAK_DEFAULT_DIST).coerceAtLeast(GROUND_Y + 24f).coerceAtMost(PLAY_TOP - 40f)

    fun triggerFlakBurst(
        targetX: Float = defaultFlakX(),
        targetY: Float = defaultFlakY(),
    ): Boolean {
        if (phase != GamePhase.PLAYING || !isFlakReady || isBreachAssaultActive) return false

        flakCharge = 0f
        val radius = effectiveFlakRadius

        val burst = acquireAirburstSlot()
        if (burst != null) {
            burst.active = true
            burst.x = targetX
            burst.y = targetY
            burst.currentRadius = 14f
            burst.maxRadius = radius
            burst.life = 0.38f
            burst.maxLife = 0.38f
        }
        spawnParticles(targetX, targetY, 18, 0xF59E0B, 175f)
        spawnParticles(targetX, targetY, 10, 0x22D3EE, 120f)
        pendingEvents.add(TacticalEvent.FlakBurst(targetX, targetY, radius))

        // Bombs in AoE
        for (b in bombPool) {
            if (!b.active) continue
            if (hypot(b.x - targetX, b.y - targetY) <= radius + BOMB_RADIUS) {
                b.active = false
                recordScore(SCORE_BOMB)
                spawnParticles(b.x, b.y, 10, 0xFB7185, 130f)
                spawnPopup(b.x, b.y, "+$SCORE_BOMB", 0xF59E0B)
                pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = b.x, y = b.y))
            }
        }

        // Troopers & open parachutes in AoE
        for (t in trooperPool) {
            if (!t.active) continue
            if (t.hasParachute && t.parachuteState == ParachuteState.OPEN) {
                val canopyY = t.y + PARACHUTE_Y_OFFSET
                if (hypot(t.x - targetX, canopyY - targetY) <= radius + PARACHUTE_RADIUS) {
                    t.hasParachute = false
                    t.parachuteState = ParachuteState.DESTROYED
                    t.isFatalFall = true
                    recordScore(SCORE_CHUTE_POP)
                    spawnParticles(t.x, canopyY, 8, 0xF8FAFC, 90f)
                    spawnPopup(t.x, canopyY, "CHUTE +$SCORE_CHUTE_POP", 0xF8FAFC)
                    pendingEvents.add(TacticalEvent.ChutePopped(t.x, canopyY))
                }
            }
            if (hypot(t.x - targetX, t.y - targetY) <= radius + TROOPER_RADIUS) {
                if (t.hasShield) {
                    t.hasShield = false
                    t.shieldFlash = 1.0f
                    recordScore(SCORE_SHIELD_BREAK)
                    spawnParticles(t.x, t.y, 10, 0x22D3EE, 110f)
                    spawnPopup(t.x, t.y + 14f, "SHIELD!", 0x22D3EE)
                    pendingEvents.add(TacticalEvent.ShieldBroken(t.x, t.y))
                } else {
                    t.active = false
                    recordScore(SCORE_TROOPER)
                    spawnParticles(t.x, t.y, 10, 0x34D399, 120f)
                    spawnPopup(t.x, t.y, "+$SCORE_TROOPER", 0x34D399)
                    pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = t.x, y = t.y))
                }
            }
        }

        // Choppers in AoE
        for (c in chopperPool) {
            if (!c.active) continue
            if (hypot(c.x - targetX, c.y - targetY) <= radius + CHOPPER_RADIUS) {
                damageChopper(c, grantFlakCharge = false)
            }
        }

        // Dive Jets in AoE
        for (j in jetPool) {
            if (!j.active) continue
            if (hypot(j.x - targetX, j.y - targetY) <= radius + JET_RADIUS) {
                destroyJet(j, grantFlakCharge = false)
            }
        }

        // Ground Sappers in AoE (tactical counterplay near bunker)
        for (s in sapperPool) {
            if (!s.active) continue
            if (hypot(s.x - targetX, s.y - targetY) <= radius + SAPPER_RADIUS) {
                s.active = false
                recordScore(SCORE_SAPPER)
                spawnParticles(s.x, s.y + 6f, 14, 0xF59E0B, 145f)
                spawnPopup(s.x, s.y + 18f, "SAPPER +$SCORE_SAPPER", 0xF59E0B)
                pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = s.x, y = s.y + 6f))
            }
        }

        return true
    }

    fun pickUpgrade(upgrade: TacticalUpgrade): Boolean {
        if (phase != GamePhase.LEVEL_COMPLETE) return false
        when (upgrade) {
            TacticalUpgrade.RAPID_LOADER -> {
                rapidLoaderStacks += 1
                fireRateMultiplier += 0.20f
            }
            TacticalUpgrade.WIDE_FLAK -> {
                wideFlakStacks += 1
                flakRadiusMultiplier += 0.25f
                flakCooldownReduction += 1.0f
            }
            TacticalUpgrade.BUNKER_REPAIR -> {
                bunkerHp = min(maxBunkerHp, bunkerHp + 1)
                removeOneLandedTrooper(TurretSide.LEFT)
                removeOneLandedTrooper(TurretSide.RIGHT)
            }
        }
        resumeNextWaveFromLevelComplete()
        initWave(wave)
        flakCharge = 1.0f
        fireCooldown = 0f
        isFiring = false
        return true
    }

    fun consumeEvents(onEvent: (TacticalEvent) -> Unit) {
        for (i in 0 until pendingEvents.size) {
            onEvent(pendingEvents[i])
        }
        pendingEvents.clear()
    }

    override fun onPaused() {
        isFiring = false
    }

    override fun onResetWorld() {
        for (b in bulletPool) b.active = false
        for (c in chopperPool) c.active = false
        for (j in jetPool) j.active = false
        for (t in trooperPool) t.active = false
        for (b in bombPool) b.active = false
        for (a in airburstPool) a.active = false
        for (d in debrisPool) d.active = false
        for (p in particlePool) p.active = false
        for (p in popupPool) p.active = false
        for (s in sapperPool) s.active = false
        landedTroopers.clear()
        pendingEvents.clear()

        bunkerHp = MAX_BUNKER_HP
        maxBunkerHp = MAX_BUNKER_HP
        bunkerHitFlash = 0f
        muzzleFlash = 0f
        turretRecoil = 0f
        isBreachAssaultActive = false
        breachAssaultSide = TurretSide.LEFT
        breachAssaultTimer = 0f
        fireRateMultiplier = 1.0f
        rapidLoaderStacks = 0
        flakRadiusMultiplier = 1.0f
        flakCooldownReduction = 0.0f
        wideFlakStacks = 0
        flakCharge = 1.0f
        aimAngle = DEFAULT_AIM_RAD
        isFiring = false
        fireCooldown = 0f
        elapsed = 0f
        wavesCleared = 0
        endReason = ""
        isNewBest = false

        initWave(1)
    }

    private fun initWave(waveNum: Int) {
        waveQuota = 5 + waveNum * 2
        spawnedThisWave = 0
        spawnInterval = (2.4f - (waveNum - 1) * 0.16f).coerceAtLeast(1.05f)
        spawnTimer = 0.55f
        shieldProbability = (0.25f + (waveNum - 1) * 0.10f).coerceAtMost(0.65f)
        sapperProbability = if (waveNum >= SAPPER_START_WAVE) {
            (0.22f + (waveNum - SAPPER_START_WAVE) * 0.06f).coerceAtMost(0.46f)
        } else {
            0f
        }
    }

    override fun onFixedStep(dt: Float) {
        elapsed += dt
        if (bunkerHitFlash > 0f) bunkerHitFlash = max(0f, bunkerHitFlash - dt * 3.5f)
        if (muzzleFlash > 0f) muzzleFlash = max(0f, muzzleFlash - dt * 14f)
        if (turretRecoil > 0f) turretRecoil = max(0f, turretRecoil - dt * 10f)

        // If 4-trooper breach assault cutscene is running, animate squad march + human pyramid + blast
        if (isBreachAssaultActive) {
            stepBreachAssault(dt)
            advanceVfx(dt)
            return
        }

        flakCharge = min(1.0f, flakCharge + dt / effectiveFlakCooldown)

        // 1. Rapid-fire autocannon (sub-frame accumulator prevents 60 Hz quantization drift)
        if (isFiring) {
            fireCooldown -= dt
            while (fireCooldown <= 0f) {
                fireBullet()
                fireCooldown += effectiveFireInterval
            }
        } else if (fireCooldown > 0f) {
            fireCooldown = max(0f, fireCooldown - dt)
        }

        // 2. Advance bullets
        for (b in bulletPool) {
            if (!b.active) continue
            b.recordTrail()
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.x < -16f || b.x > WORLD_W + 16f || b.y < GROUND_Y - 10f || b.y > PLAY_TOP + 16f) {
                b.active = false
            }
        }

        // 3. Wave aircraft spawning
        if (spawnedThisWave < waveQuota) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                spawnNextWaveAircraft()
                spawnedThisWave += 1
                spawnTimer = spawnInterval
            }
        }

        // 4. Advance Transport Choppers
        for (c in chopperPool) {
            if (!c.active) continue
            c.x += c.vx * dt
            c.rotorPhase += dt * 26f
            if (c.hitFlash > 0f) c.hitFlash = max(0f, c.hitFlash - dt * 5f)

            while (c.nextDropIndex < c.dropTargetCount) {
                val targetDropX = c.dropTargets[c.nextDropIndex]
                val reached = if (c.vx >= 0f) c.x >= targetDropX else c.x <= targetDropX
                if (reached) {
                    val isSapper = sapperProbability > 0f && rng.nextFloat() < sapperProbability
                    val shielded = !isSapper && rng.nextFloat() < shieldProbability
                    spawnTrooperInternal(
                        x = c.x.coerceIn(36f, WORLD_W - 36f),
                        y = c.y - 18f,
                        vx = c.vx * 0.16f,
                        hasShield = shielded,
                        role = if (isSapper) TrooperRole.SAPPER else TrooperRole.STANDARD,
                    )
                    c.nextDropIndex += 1
                } else {
                    break
                }
            }

            if ((c.vx > 0f && c.x > WORLD_W + 70f) || (c.vx < 0f && c.x < -70f)) {
                c.active = false
            }
        }

        // 5. Advance Dive Jets
        for (j in jetPool) {
            if (!j.active) continue
            when (j.phase) {
                JetPhase.CRUISE -> {
                    j.x += j.vx * dt
                    val crossedTrigger = if (j.cruiseDir > 0f) j.x >= j.diveTriggerX else j.x <= j.diveTriggerX
                    if (crossedTrigger) {
                        j.phase = JetPhase.TELEGRAPH
                        j.telegraphTimer = JET_TELEGRAPH_SEC
                        j.vx *= 0.25f
                        pendingEvents.add(TacticalEvent.DiveTelegraph)
                    }
                }
                JetPhase.TELEGRAPH -> {
                    j.x += j.vx * dt
                    j.telegraphTimer -= dt
                    if (j.telegraphTimer <= 0f) {
                        j.phase = JetPhase.DIVE
                        val dx = j.targetX - j.x
                        val dy = j.targetY - j.y
                        val dist = hypot(dx, dy).coerceAtLeast(1f)
                        j.vx = (dx / dist) * JET_DIVE_SPEED
                        j.vy = (dy / dist) * JET_DIVE_SPEED
                    }
                }
                JetPhase.DIVE -> {
                    j.x += j.vx * dt
                    j.y += j.vy * dt
                    if (!j.bombDropped && j.y <= JET_RELEASE_Y) {
                        j.bombDropped = true
                        spawnBombAimedAtBunker(j.x, j.y - 10f)
                        j.phase = JetPhase.EXIT
                        val exitDir = if (j.x >= TURRET_X) 1f else -1f
                        j.vx = exitDir * JET_CRUISE_SPEED * 1.35f
                        j.vy = 165f
                    }
                }
                JetPhase.EXIT -> {
                    j.x += j.vx * dt
                    j.y += j.vy * dt
                }
            }

            if (j.x < -90f || j.x > WORLD_W + 90f || j.y > PLAY_TOP + 90f || j.y < GROUND_Y) {
                j.active = false
            }
        }

        // 6. Advance Troopers
        for (t in trooperPool) {
            if (!t.active) continue
            if (t.shieldFlash > 0f) t.shieldFlash = max(0f, t.shieldFlash - dt * 4f)

            if (t.hasParachute && t.parachuteState == ParachuteState.CLOSED && t.y <= PARACHUTE_OPEN_Y) {
                t.parachuteState = ParachuteState.OPEN
                t.vx *= 0.25f
            }

            val fallSpeed = if (t.parachuteState == ParachuteState.OPEN) SLOW_FALL_SPEED else FAST_FALL_SPEED
            t.y -= fallSpeed * dt
            t.x = (t.x + t.vx * dt).coerceIn(22f, WORLD_W - 22f)
            if (t.parachuteState == ParachuteState.OPEN) {
                t.vx *= 0.96f
            }

            // Feet check in Y-up coords
            if (t.y - TROOPER_HALF_H <= GROUND_Y) {
                t.active = false
                if (t.isFatalFall || t.parachuteState == ParachuteState.DESTROYED || t.parachuteState == ParachuteState.CLOSED) {
                    // Fatal splat does NOT increment landed perimeter breach count;
                    // classic trick: a falling body crushes a landed trooper or ground sapper underneath.
                    val crushed = resolveFatalFallCrush(t.x)
                    if (!crushed) {
                        recordScore(SCORE_SPLAT)
                        spawnParticles(t.x, GROUND_Y + 4f, 10, 0xFB7185, 110f)
                        spawnPopup(t.x, GROUND_Y + 20f, "SPLAT +$SCORE_SPLAT", 0xFB7185)
                    }
                } else if (t.role == TrooperRole.SAPPER) {
                    val side = landingSide(t.x)
                    spawnGroundSapperInternal(t.x, side)
                    spawnPopup(t.x, GROUND_Y + 28f, "SAPPER!", 0xFB7185)
                    pendingEvents.add(TacticalEvent.SapperLanded)
                } else {
                    val side = landingSide(t.x)
                    landedTroopers.add(LandedTrooper(t.x, GROUND_Y + TROOPER_HALF_H, side, startX = t.x))
                    spawnPopup(t.x, GROUND_Y + 28f, "LANDED!", 0xF59E0B)
                }
            }
        }

        // 6b. Advance Ground Sappers (Wave 4+ rushers sprinting at bunker for 1 HP)
        for (s in sapperPool) {
            if (!s.active) continue
            val dir = if (s.x < TURRET_X) 1f else -1f
            s.x += dir * SAPPER_RUN_SPEED * dt
            s.runPhase += dt * 14f
            if (abs(s.x - TURRET_X) <= BUNKER_HIT_HALF_W + 8f) {
                s.active = false
                bunkerHp = max(0, bunkerHp - 1)
                bunkerHitFlash = 1.0f
                spawnParticles(s.x, GROUND_Y + 14f, 22, 0xFB7185, 185f)
                spawnPopup(TURRET_X, TURRET_Y + 34f, "SAPPER -1 HP", 0xFB7185)
                pendingEvents.add(TacticalEvent.BunkerHit(bunkerHp, s.x, GROUND_Y + 14f))
            }
        }

        // 7. Advance Bunker Bombs
        for (b in bombPool) {
            if (!b.active) continue
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.rotation += dt * 4f

            val hitsBunker = b.y <= GROUND_Y + 40f && abs(b.x - TURRET_X) <= BUNKER_HIT_HALF_W + BOMB_RADIUS
            val hitsGround = b.y <= GROUND_Y
            if (hitsBunker || hitsGround) {
                b.active = false
                if (hitsBunker) {
                    bunkerHp = max(0, bunkerHp - 1)
                    bunkerHitFlash = 1.0f
                    spawnParticles(b.x, max(GROUND_Y + 12f, b.y), 20, 0xFB7185, 190f)
                    spawnPopup(TURRET_X, TURRET_Y + 34f, "-1 HULL", 0xFB7185)
                    pendingEvents.add(TacticalEvent.BunkerHit(bunkerHp, b.x, max(GROUND_Y + 12f, b.y)))
                } else {
                    spawnParticles(b.x, GROUND_Y + 4f, 10, 0xF59E0B, 110f)
                }
            }
        }

        // 8. Resolve Bullet Collisions (each bullet hits at most 1 target)
        resolveBulletCollisions()

        // 9. Advance VFX
        advanceVfx(dt)

        // 10. Game Over & 4-Trooper Breach Assault Check
        if (bunkerHp <= 0) {
            endReason = "BUNKER DESTROYED"
            isFiring = false
            pendingEvents.add(TacticalEvent.GameOver)
            triggerGameOver()
            return
        }
        if (leftLandedCount >= MAX_PER_SIDE || rightLandedCount >= MAX_PER_SIDE) {
            val side = if (leftLandedCount >= MAX_PER_SIDE) TurretSide.LEFT else TurretSide.RIGHT
            beginBreachAssault(side)
            return
        }

        // 11. Wave Clear Check
        if (spawnedThisWave >= waveQuota &&
            activeChopperCount() == 0 &&
            activeJetCount() == 0 &&
            activeTrooperCount() == 0 &&
            activeBombCount() == 0 &&
            activeSapperCount() == 0
        ) {
            val waveBonus = 100 * wave
            recordScore(waveBonus)
            wavesCleared += 1
            isFiring = false
            pendingEvents.add(TacticalEvent.WaveCleared(wave))
            triggerLevelComplete()
        }
    }

    private fun resolveFatalFallCrush(impactX: Float): Boolean {
        for (i in landedTroopers.lastIndex downTo 0) {
            if (abs(landedTroopers[i].x - impactX) <= CRUSH_RADIUS) {
                val tx = landedTroopers[i].x
                landedTroopers.removeAt(i)
                recordScore(SCORE_CRUSH)
                spawnParticles(tx, GROUND_Y + 8f, 16, 0xF59E0B, 140f)
                spawnPopup(tx, GROUND_Y + 28f, "CRUSH +$SCORE_CRUSH", 0xF59E0B)
                pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = tx, y = GROUND_Y + 10f))
                return true
            }
        }
        for (s in sapperPool) {
            if (!s.active) continue
            if (abs(s.x - impactX) <= CRUSH_RADIUS) {
                s.active = false
                recordScore(SCORE_CRUSH)
                spawnParticles(s.x, GROUND_Y + 8f, 16, 0xF59E0B, 140f)
                spawnPopup(s.x, GROUND_Y + 28f, "CRUSH +$SCORE_CRUSH", 0xF59E0B)
                pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = s.x, y = GROUND_Y + 10f))
                return true
            }
        }
        return false
    }

    private fun beginBreachAssault(side: TurretSide) {
        isBreachAssaultActive = true
        breachAssaultSide = side
        breachAssaultTimer = 0f
        isFiring = false

        var slot = 0
        for (i in 0 until landedTroopers.size) {
            val lt = landedTroopers[i]
            if (lt.side == side && slot < MAX_PER_SIDE) {
                lt.startX = lt.x
                lt.assaultSlot = slot
                slot += 1
            } else {
                lt.assaultSlot = -1
            }
        }
        spawnPopup(TURRET_X, TURRET_Y + 46f, "BREACH ASSAULT!", 0xFB7185)
        pendingEvents.add(TacticalEvent.BreachAssaultStarted(side))
    }

    private fun stepBreachAssault(dt: Float) {
        breachAssaultTimer += dt
        val dir = if (breachAssaultSide == TurretSide.LEFT) -1f else 1f
        val wallX = TURRET_X + dir * (BUNKER_HIT_HALF_W + 7f)

        val marchFrac = (breachAssaultTimer / 0.85f).coerceIn(0f, 1f)
        val climbFrac = ((breachAssaultTimer - 0.85f) / 0.55f).coerceIn(0f, 1f)

        for (i in 0 until landedTroopers.size) {
            val lt = landedTroopers[i]
            if (lt.assaultSlot < 0) continue

            val s = lt.assaultSlot
            // Classic 1982 human-pyramid formation against the bunker flank:
            // slot 0 & 1 form the base row; slot 2 climbs onto shoulders; slot 3 tops the turret wall.
            val marchTargetX = wallX + dir * (s * 14f)
            if (climbFrac <= 0f) {
                lt.x = lt.startX + (marchTargetX - lt.startX) * marchFrac
                lt.y = GROUND_Y + TROOPER_HALF_H
            } else {
                val climbTargetX = when (s) {
                    0 -> wallX
                    1 -> wallX + dir * 13f
                    2 -> wallX + dir * 5f
                    else -> TURRET_X + dir * (BUNKER_HIT_HALF_W - 6f)
                }
                val climbTargetY = when (s) {
                    0 -> GROUND_Y + TROOPER_HALF_H
                    1 -> GROUND_Y + TROOPER_HALF_H
                    2 -> GROUND_Y + TROOPER_HALF_H + 19f
                    else -> TURRET_Y + 4f
                }
                lt.x = marchTargetX + (climbTargetX - marchTargetX) * climbFrac
                lt.y = (GROUND_Y + TROOPER_HALF_H) + (climbTargetY - (GROUND_Y + TROOPER_HALF_H)) * climbFrac
            }
        }

        if (breachAssaultTimer >= BREACH_ASSAULT_DURATION) {
            isBreachAssaultActive = false
            bunkerHitFlash = 1.0f
            spawnDebrisBurst(TURRET_X, TURRET_Y, 6, 0xFB7185)
            spawnParticles(TURRET_X, TURRET_Y, 32, 0xF59E0B, 220f)
            spawnParticles(TURRET_X, TURRET_Y, 20, 0xFB7185, 190f)
            endReason = "PERIMETER BREACHED"
            pendingEvents.add(TacticalEvent.BunkerHit(0, TURRET_X, TURRET_Y))
            pendingEvents.add(TacticalEvent.GameOver)
            triggerGameOver()
        }
    }

    private fun fireBullet() {
        val b = acquireBulletSlot() ?: return
        val bx = TURRET_X + cos(aimAngle) * BARREL_LENGTH
        val by = TURRET_Y + sin(aimAngle) * BARREL_LENGTH
        b.reset(bx, by, cos(aimAngle) * BULLET_SPEED, sin(aimAngle) * BULLET_SPEED)
        muzzleFlash = 1.0f
        turretRecoil = 1.0f
        pendingEvents.add(TacticalEvent.ShotFired)
    }

    private fun spawnNextWaveAircraft() {
        val index = spawnedThisWave
        val spawnJet = (index % 3 == 2) || (wave >= 3 && index % 4 == 1)
        if (spawnJet) {
            val fromLeft = rng.nextBoolean()
            val startX = if (fromLeft) -36f else WORLD_W + 36f
            val y = 690f + rng.nextFloat() * 88f
            val dir = if (fromLeft) 1f else -1f
            val triggerX = if (fromLeft) 110f + rng.nextFloat() * 110f else WORLD_W - (110f + rng.nextFloat() * 110f)
            spawnJetInternal(startX, y, dir * JET_CRUISE_SPEED, dir, triggerX)
        } else {
            val fromLeft = rng.nextBoolean()
            val startX = if (fromLeft) -48f else WORLD_W + 48f
            val y = 610f + rng.nextFloat() * 150f
            val speed = (82f + (wave - 1) * 8f).coerceAtMost(145f)
            val vx = if (fromLeft) speed else -speed
            val drops = if (wave == 1) 2 else 2 + rng.nextInt(2)
            spawnChopperInternal(startX, y, vx, drops)
        }
    }

    private fun resolveBulletCollisions() {
        for (bullet in bulletPool) {
            if (!bullet.active) continue
            var consumed = false

            // Choppers
            for (c in chopperPool) {
                if (!c.active) continue
                if (hypot(bullet.x - c.x, bullet.y - c.y) <= BULLET_RADIUS + CHOPPER_RADIUS) {
                    bullet.active = false
                    consumed = true
                    damageChopper(c, grantFlakCharge = true)
                    break
                }
            }
            if (consumed) continue

            // Dive Jets
            for (j in jetPool) {
                if (!j.active) continue
                if (hypot(bullet.x - j.x, bullet.y - j.y) <= BULLET_RADIUS + JET_RADIUS) {
                    bullet.active = false
                    consumed = true
                    destroyJet(j, grantFlakCharge = true)
                    break
                }
            }
            if (consumed) continue

            // Bunker Bombs
            for (bomb in bombPool) {
                if (!bomb.active) continue
                if (hypot(bullet.x - bomb.x, bullet.y - bomb.y) <= BULLET_RADIUS + BOMB_RADIUS) {
                    bullet.active = false
                    bomb.active = false
                    consumed = true
                    recordScore(SCORE_BOMB)
                    addFlakCharge(FLAK_KILL_BONUS_LIGHT)
                    spawnParticles(bomb.x, bomb.y, 10, 0xF59E0B, 140f)
                    spawnPopup(bomb.x, bomb.y, "+$SCORE_BOMB", 0xF59E0B)
                    pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = bomb.x, y = bomb.y))
                    break
                }
            }
            if (consumed) continue

            // Troopers: check open parachute first, then body
            for (t in trooperPool) {
                if (!t.active) continue
                if (t.hasParachute && t.parachuteState == ParachuteState.OPEN) {
                    val canopyY = t.y + PARACHUTE_Y_OFFSET
                    if (hypot(bullet.x - t.x, bullet.y - canopyY) <= BULLET_RADIUS + PARACHUTE_RADIUS) {
                        bullet.active = false
                        consumed = true
                        t.hasParachute = false
                        t.parachuteState = ParachuteState.DESTROYED
                        t.isFatalFall = true
                        recordScore(SCORE_CHUTE_POP)
                        addFlakCharge(FLAK_KILL_BONUS_LIGHT)
                        spawnParticles(t.x, canopyY, 8, 0xF8FAFC, 90f)
                        spawnPopup(t.x, canopyY, "CHUTE +$SCORE_CHUTE_POP", 0xF8FAFC)
                        pendingEvents.add(TacticalEvent.ChutePopped(t.x, canopyY))
                        break
                    }
                }
                if (hypot(bullet.x - t.x, bullet.y - t.y) <= BULLET_RADIUS + TROOPER_RADIUS) {
                    bullet.active = false
                    consumed = true
                    if (t.hasShield) {
                        t.hasShield = false
                        t.shieldFlash = 1.0f
                        recordScore(SCORE_SHIELD_BREAK)
                        spawnParticles(t.x, t.y, 10, 0x22D3EE, 115f)
                        spawnPopup(t.x, t.y + 14f, "SHIELD!", 0x22D3EE)
                        pendingEvents.add(TacticalEvent.ShieldBroken(t.x, t.y))
                    } else {
                        t.active = false
                        val pts = if (t.role == TrooperRole.SAPPER) SCORE_SAPPER else SCORE_TROOPER
                        val fxColor = if (t.role == TrooperRole.SAPPER) 0xF59E0B else 0x34D399
                        recordScore(pts)
                        addFlakCharge(FLAK_KILL_BONUS_LIGHT)
                        spawnParticles(t.x, t.y, 12, fxColor, 130f)
                        spawnPopup(t.x, t.y, if (t.role == TrooperRole.SAPPER) "SAPPER +$pts" else "+$pts", fxColor)
                        pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = false, x = t.x, y = t.y))
                    }
                    break
                }
            }
        }
    }

    private fun damageChopper(c: ChopperEntity, grantFlakCharge: Boolean) {
        c.hp -= 1
        c.hitFlash = 1.0f
        if (c.hp <= 0) {
            c.active = false
            recordScore(SCORE_CHOPPER)
            if (grantFlakCharge) addFlakCharge(FLAK_KILL_BONUS_HEAVY)
            spawnDebrisBurst(c.x, c.y, 3, 0x94A3B8)
            spawnParticles(c.x, c.y, 20, 0xF59E0B, 175f)
            spawnPopup(c.x, c.y, "+$SCORE_CHOPPER", 0xF59E0B)
            pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = true, x = c.x, y = c.y))
        } else {
            spawnParticles(c.x, c.y, 7, 0x22D3EE, 95f)
        }
    }

    private fun destroyJet(j: DiveJetEntity, grantFlakCharge: Boolean) {
        j.hp = 0
        j.active = false
        recordScore(SCORE_JET)
        if (grantFlakCharge) addFlakCharge(FLAK_KILL_BONUS_HEAVY)
        spawnDebrisBurst(j.x, j.y, 2, 0xFB7185)
        spawnParticles(j.x, j.y, 18, 0xFB7185, 190f)
        spawnPopup(j.x, j.y, "+$SCORE_JET", 0xFB7185)
        pendingEvents.add(TacticalEvent.EnemyDestroyed(isHeavy = true, x = j.x, y = j.y))
    }

    private fun advanceVfx(dt: Float) {
        for (a in airburstPool) {
            if (!a.active) continue
            a.life -= dt
            if (a.life <= 0f) {
                a.active = false
            } else {
                val progress = 1f - (a.life / a.maxLife)
                a.currentRadius = 14f + (a.maxRadius - 14f) * progress
            }
        }
        for (d in debrisPool) {
            if (!d.active) continue
            d.life -= dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.vy -= 260f * dt
            d.rot += d.rotSpeed * dt
            if (d.life <= 0f || d.y < GROUND_Y - 20f) {
                d.active = false
            }
        }
        for (p in particlePool) {
            if (!p.active) continue
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= 0.94f
            p.vy *= 0.94f
            if (p.life <= 0f) p.active = false
        }
        for (pop in popupPool) {
            if (!pop.active) continue
            pop.life -= dt
            pop.y += pop.vy * dt
            if (pop.life <= 0f) pop.active = false
        }
    }

    private fun recordScore(points: Int) {
        if (addScore(points) && score > 0) {
            isNewBest = true
        }
    }

    private fun addFlakCharge(amount: Float) {
        flakCharge = min(1.0f, flakCharge + amount)
    }

    private fun removeOneLandedTrooper(side: TurretSide) {
        for (i in landedTroopers.lastIndex downTo 0) {
            if (landedTroopers[i].side == side) {
                landedTroopers.removeAt(i)
                return
            }
        }
    }

    private fun spawnChopperInternal(x: Float, y: Float, vx: Float, drops: Int): ChopperEntity? {
        val c = acquireChopperSlot() ?: return null
        c.active = true
        c.x = x
        c.y = y
        c.vx = vx
        c.hp = CHOPPER_HP
        c.maxHp = CHOPPER_HP
        c.hitFlash = 0f
        c.rotorPhase = rng.nextFloat() * 6.28f
        val count = drops.coerceIn(0, 3)
        c.dropTargetCount = count
        c.nextDropIndex = 0
        if (count == 2) {
            val d0 = 95f + rng.nextFloat() * 140f
            val d1 = 305f + rng.nextFloat() * 140f
            if (vx >= 0f) {
                c.dropTargets[0] = d0
                c.dropTargets[1] = d1
            } else {
                c.dropTargets[0] = d1
                c.dropTargets[1] = d0
            }
        } else if (count == 3) {
            val d0 = 76f + rng.nextFloat() * 90f
            val d1 = 225f + rng.nextFloat() * 90f
            val d2 = 374f + rng.nextFloat() * 90f
            if (vx >= 0f) {
                c.dropTargets[0] = d0
                c.dropTargets[1] = d1
                c.dropTargets[2] = d2
            } else {
                c.dropTargets[0] = d2
                c.dropTargets[1] = d1
                c.dropTargets[2] = d0
            }
        } else if (count == 1) {
            c.dropTargets[0] = 120f + rng.nextFloat() * 300f
        }
        return c
    }

    private fun spawnJetInternal(
        x: Float,
        y: Float,
        vx: Float,
        cruiseDir: Float,
        diveTriggerX: Float,
    ): DiveJetEntity? {
        val j = acquireJetSlot() ?: return null
        j.active = true
        j.x = x
        j.y = y
        j.vx = vx
        j.vy = 0f
        j.hp = JET_HP
        j.maxHp = JET_HP
        j.phase = JetPhase.CRUISE
        j.cruiseDir = cruiseDir
        j.diveTriggerX = diveTriggerX
        j.telegraphTimer = 0f
        j.targetX = TURRET_X
        j.targetY = GROUND_Y + 20f
        j.bombDropped = false
        return j
    }

    private fun spawnTrooperInternal(
        x: Float,
        y: Float,
        vx: Float,
        hasShield: Boolean,
        role: TrooperRole = TrooperRole.STANDARD,
    ): TrooperEntity? {
        val t = acquireTrooperSlot() ?: return null
        t.active = true
        t.x = x
        t.y = y
        t.vx = vx
        t.vy = 0f
        t.role = role
        t.hasShield = hasShield
        t.shieldFlash = 0f
        t.hasParachute = true
        t.parachuteState = ParachuteState.CLOSED
        t.isFatalFall = false
        return t
    }

    private fun spawnGroundSapperInternal(x: Float, side: TurretSide): GroundSapperEntity? {
        val s = acquireSapperSlot() ?: return null
        s.active = true
        s.x = x
        s.y = GROUND_Y + TROOPER_HALF_H
        s.side = side
        s.runPhase = 0f
        return s
    }

    private fun spawnBombAimedAtBunker(x: Float, y: Float): BunkerBombEntity? {
        val b = acquireBombSlot() ?: return null
        val dx = TURRET_X - x
        val dy = (GROUND_Y + 20f) - y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        b.active = true
        b.x = x
        b.y = y
        b.vx = (dx / dist) * BOMB_SPEED
        b.vy = (dy / dist) * BOMB_SPEED
        b.rotation = 0f
        pendingEvents.add(TacticalEvent.BombDropped)
        return b
    }

    private fun spawnDebrisBurst(x: Float, y: Float, count: Int, colorRgb: Int) {
        repeat(count) {
            val d = acquireDebrisSlot() ?: return
            d.active = true
            d.x = x
            d.y = y
            d.vx = (rng.nextFloat() * 2f - 1f) * 140f
            d.vy = 40f + rng.nextFloat() * 120f
            d.rot = rng.nextFloat() * 360f
            d.rotSpeed = (rng.nextFloat() * 2f - 1f) * 260f
            d.life = 1.6f
            d.maxLife = 1.6f
            d.colorRgb = colorRgb
            d.size = 7f + rng.nextFloat() * 5f
        }
    }

    private fun spawnParticles(x: Float, y: Float, count: Int, colorRgb: Int, maxSpeed: Float) {
        repeat(count) {
            val p = acquireParticleSlot() ?: return
            val angle = rng.nextFloat() * 6.2831855f
            val speed = (0.25f + rng.nextFloat() * 0.75f) * maxSpeed
            p.active = true
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed
            p.size = 2.4f + rng.nextFloat() * 2.8f
            p.life = 0.28f + rng.nextFloat() * 0.25f
            p.maxLife = p.life
            p.colorRgb = colorRgb
        }
    }

    private fun spawnPopup(x: Float, y: Float, text: String, colorRgb: Int) {
        val pop = acquirePopupSlot() ?: return
        pop.active = true
        pop.x = x.coerceIn(48f, WORLD_W - 48f)
        pop.y = y
        pop.vy = 38f
        pop.life = 0.8f
        pop.maxLife = 0.8f
        pop.text = text
        pop.colorRgb = colorRgb
    }

    // --- Pool slots (zero allocation) ---
    private fun acquireBulletSlot(): BulletEntity? {
        for (item in bulletPool) if (!item.active) return item
        return null
    }

    private fun acquireChopperSlot(): ChopperEntity? {
        for (item in chopperPool) if (!item.active) return item
        return null
    }

    private fun acquireJetSlot(): DiveJetEntity? {
        for (item in jetPool) if (!item.active) return item
        return null
    }

    private fun acquireTrooperSlot(): TrooperEntity? {
        for (item in trooperPool) if (!item.active) return item
        return null
    }

    private fun acquireBombSlot(): BunkerBombEntity? {
        for (item in bombPool) if (!item.active) return item
        return null
    }

    private fun acquireAirburstSlot(): FlakAirburstEntity? {
        for (item in airburstPool) if (!item.active) return item
        return null
    }

    private fun acquireDebrisSlot(): DebrisEntity? {
        for (item in debrisPool) if (!item.active) return item
        return null
    }

    private fun acquireParticleSlot(): ParticleEntity? {
        for (item in particlePool) if (!item.active) return item
        return null
    }

    private fun acquirePopupSlot(): PopupEntity? {
        for (item in popupPool) if (!item.active) return item
        return null
    }

    private fun acquireSapperSlot(): GroundSapperEntity? {
        for (item in sapperPool) if (!item.active) return item
        return null
    }

    // --- Counts & Test Helpers ---
    fun activeBulletCount(): Int {
        var n = 0
        for (b in bulletPool) if (b.active) n++
        return n
    }

    fun activeChopperCount(): Int {
        var n = 0
        for (c in chopperPool) if (c.active) n++
        return n
    }

    fun activeJetCount(): Int {
        var n = 0
        for (j in jetPool) if (j.active) n++
        return n
    }

    fun activeTrooperCount(): Int {
        var n = 0
        for (t in trooperPool) if (t.active) n++
        return n
    }

    fun activeBombCount(): Int {
        var n = 0
        for (b in bombPool) if (b.active) n++
        return n
    }

    fun activeDebrisCount(): Int {
        var n = 0
        for (d in debrisPool) if (d.active) n++
        return n
    }

    fun activeAirburstCount(): Int {
        var n = 0
        for (a in airburstPool) if (a.active) n++
        return n
    }

    fun activeSapperCount(): Int {
        var n = 0
        for (s in sapperPool) if (s.active) n++
        return n
    }

    fun fxCount(): Int {
        var n = 0
        for (p in particlePool) if (p.active) n++
        for (a in airburstPool) if (a.active) n++
        for (d in debrisPool) if (d.active) n++
        return n
    }

    fun setWaveSpawnFinishedForTest() {
        spawnedThisWave = waveQuota
    }

    fun freezeWaveSpawnsForTest() {
        spawnTimer = 999_999f
    }

    fun setFlakChargeForTest(value: Float) {
        flakCharge = value.coerceIn(0f, 1f)
    }

    fun spawnChopperForTest(x: Float, y: Float, vx: Float, drops: Int = 0): ChopperEntity? =
        spawnChopperInternal(x, y, vx, drops)

    fun spawnJetForTest(
        x: Float,
        y: Float,
        vx: Float = JET_CRUISE_SPEED,
        cruiseDir: Float = 1f,
        diveTriggerX: Float = 200f,
    ): DiveJetEntity? = spawnJetInternal(x, y, vx, cruiseDir, diveTriggerX)

    fun spawnTrooperForTest(
        x: Float,
        y: Float,
        vx: Float = 0f,
        hasShield: Boolean = false,
        parachuteState: ParachuteState = ParachuteState.CLOSED,
        hasParachute: Boolean = true,
        role: TrooperRole = TrooperRole.STANDARD,
    ): TrooperEntity? {
        val t = spawnTrooperInternal(x, y, vx, hasShield, role) ?: return null
        t.parachuteState = parachuteState
        t.hasParachute = hasParachute
        return t
    }

    fun spawnGroundSapperForTest(x: Float): GroundSapperEntity? =
        spawnGroundSapperInternal(x, landingSide(x))

    fun setWaveForTest(waveNum: Int) {
        wave = waveNum.coerceAtLeast(1)
        initWave(wave)
    }

    fun spawnBombForTest(x: Float, y: Float, vx: Float = 0f, vy: Float = -BOMB_SPEED): BunkerBombEntity? {
        val b = acquireBombSlot() ?: return null
        b.active = true
        b.x = x
        b.y = y
        b.vx = vx
        b.vy = vy
        b.rotation = 0f
        return b
    }

    fun spawnBulletForTest(x: Float, y: Float, vx: Float = 0f, vy: Float = BULLET_SPEED): BulletEntity? {
        val b = acquireBulletSlot() ?: return null
        b.reset(x, y, vx, vy)
        return b
    }

    fun addLandedTrooperForTest(x: Float) {
        landedTroopers.add(LandedTrooper(x, GROUND_Y + TROOPER_HALF_H, landingSide(x), startX = x))
    }

    companion object {
        const val WORLD_W = 540f
        const val WORLD_H = 960f
        const val GROUND_Y = 64f
        const val PLAY_LEFT = 0f
        const val PLAY_RIGHT = 540f
        const val PLAY_TOP = 828f

        const val TURRET_X = 270f
        const val TURRET_Y = 104f
        const val BARREL_LENGTH = 36f

        const val MIN_AIM_DEG = 10f
        const val MAX_AIM_DEG = 170f
        const val MIN_AIM_ANGLE = (MIN_AIM_DEG * PI / 180.0).toFloat()
        const val MAX_AIM_ANGLE = (MAX_AIM_DEG * PI / 180.0).toFloat()
        const val DEFAULT_AIM_RAD = (PI / 2.0).toFloat()

        const val BASE_FIRE_RATE = 2.5f
        const val BULLET_SPEED = 760f
        const val BULLET_RADIUS = 4.5f
        const val AMMO_COST = 0

        const val BASE_FLAK_COOLDOWN = 8.0f
        const val MIN_FLAK_COOLDOWN = 3.0f
        const val BASE_FLAK_RADIUS = 75f
        const val FLAK_DEFAULT_DIST = 340f
        const val FLAK_KILL_BONUS_HEAVY = 0.08f
        const val FLAK_KILL_BONUS_LIGHT = 0.04f

        const val CHOPPER_HP = 2
        const val CHOPPER_RADIUS = 24f
        const val JET_HP = 1
        const val JET_RADIUS = 18f
        const val JET_TELEGRAPH_SEC = 0.65f
        const val JET_CRUISE_SPEED = 195f
        const val JET_DIVE_SPEED = 295f
        const val JET_RELEASE_Y = 340f

        const val BOMB_RADIUS = 7f
        const val BOMB_SPEED = 265f

        const val TROOPER_RADIUS = 9f
        const val TROOPER_HALF_H = 10f
        const val PARACHUTE_OPEN_Y = 560f
        const val PARACHUTE_Y_OFFSET = 22f
        const val PARACHUTE_RADIUS = 14f
        const val SLOW_FALL_SPEED = 58f
        const val FAST_FALL_SPEED = 175f

        const val MAX_BUNKER_HP = 3
        const val BUNKER_HIT_HALF_W = 38f
        const val MAX_PER_SIDE = 4
        const val BREACH_ASSAULT_DURATION = 1.5f

        const val SAPPER_START_WAVE = 4
        const val SAPPER_RUN_SPEED = 78f
        const val SAPPER_RADIUS = 10f
        const val CRUSH_RADIUS = 24f

        const val SCORE_CHOPPER = 25
        const val SCORE_JET = 40
        const val SCORE_SHIELD_BREAK = 5
        const val SCORE_TROOPER = 15
        const val SCORE_SAPPER = 25
        const val SCORE_CRUSH = 20
        const val SCORE_CHUTE_POP = 10
        const val SCORE_SPLAT = 5
        const val SCORE_BOMB = 15

        fun landingSide(paratrooperX: Float): TurretSide =
            if (paratrooperX < TURRET_X) TurretSide.LEFT else TurretSide.RIGHT

        fun computeClampedAimAngle(targetX: Float, targetY: Float): Float {
            if (!targetX.isFinite() || !targetY.isFinite()) return DEFAULT_AIM_RAD
            val dx = targetX - TURRET_X
            val dy = targetY - TURRET_Y
            if (dy <= 0f) {
                if (dx == 0f && dy == 0f) return DEFAULT_AIM_RAD
                return if (dx < 0f) MAX_AIM_ANGLE else MIN_AIM_ANGLE
            }
            return atan2(dy, dx).coerceIn(MIN_AIM_ANGLE, MAX_AIM_ANGLE)
        }
    }
}
