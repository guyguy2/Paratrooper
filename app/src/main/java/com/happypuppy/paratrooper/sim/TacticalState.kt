package com.happypuppy.paratrooper.sim

enum class TurretSide { LEFT, RIGHT }

enum class ParachuteState { CLOSED, OPEN, DESTROYED }

enum class JetPhase { CRUISE, TELEGRAPH, DIVE, EXIT }

enum class TrooperRole { STANDARD, SAPPER }

enum class TacticalUpgrade(
    val title: String,
    val description: String,
    val badge: String,
) {
    RAPID_LOADER(
        title = "RAPID LOADER",
        description = "+20% Autocannon Fire Rate",
        badge = "FIRE+",
    ),
    WIDE_FLAK(
        title = "WIDE FLAK",
        description = "+25% Flak Radius & -1.0s CD (Min 3s)",
        badge = "FLAK+",
    ),
    BUNKER_REPAIR(
        title = "BUNKER REPAIR",
        description = "+1 Bunker HP (Max 3) & -1 Landed/Side",
        badge = "REPAIR",
    ),
}

sealed interface TacticalEvent {
    data object ShotFired : TacticalEvent
    data class FlakBurst(val x: Float, val y: Float, val radius: Float) : TacticalEvent
    data class ChutePopped(val x: Float = 0f, val y: Float = 0f) : TacticalEvent
    data class ShieldBroken(val x: Float = 0f, val y: Float = 0f) : TacticalEvent
    data class EnemyDestroyed(val isHeavy: Boolean, val x: Float = 0f, val y: Float = 0f) : TacticalEvent
    data object DiveTelegraph : TacticalEvent
    data object BombDropped : TacticalEvent
    data object SapperLanded : TacticalEvent
    data class BreachAssaultStarted(val side: TurretSide) : TacticalEvent
    data class BunkerHit(
        val remainingHp: Int,
        val x: Float = TacticalEngine.TURRET_X,
        val y: Float = TacticalEngine.TURRET_Y,
    ) : TacticalEvent
    data class WaveCleared(val clearedWave: Int) : TacticalEvent
    data object GameOver : TacticalEvent
}

class BulletEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    val trailX = FloatArray(TRAIL_CAPACITY)
    val trailY = FloatArray(TRAIL_CAPACITY)
    var trailCount: Int = 0

    fun reset(nx: Float, ny: Float, nvx: Float, nvy: Float) {
        active = true
        x = nx
        y = ny
        vx = nvx
        vy = nvy
        trailCount = 1
        trailX[0] = nx
        trailY[0] = ny
    }

    fun recordTrail() {
        val limit = minOf(trailCount, TRAIL_CAPACITY - 1)
        for (i in limit downTo 1) {
            trailX[i] = trailX[i - 1]
            trailY[i] = trailY[i - 1]
        }
        trailX[0] = x
        trailY[0] = y
        if (trailCount < TRAIL_CAPACITY) trailCount++
    }

    companion object {
        const val TRAIL_CAPACITY = 6
    }
}

class ChopperEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var hp: Int = 2
    var maxHp: Int = 2
    var hitFlash: Float = 0f
    var rotorPhase: Float = 0f
    val dropTargets = FloatArray(3)
    var dropTargetCount: Int = 0
    var nextDropIndex: Int = 0
}

class DiveJetEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var hp: Int = 1
    var maxHp: Int = 1
    var phase: JetPhase = JetPhase.CRUISE
    var diveTriggerX: Float = 270f
    var telegraphTimer: Float = 0f
    var targetX: Float = 270f
    var targetY: Float = 84f
    var bombDropped: Boolean = false
    var cruiseDir: Float = 1f
}

class TrooperEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var role: TrooperRole = TrooperRole.STANDARD
    var hasShield: Boolean = false
    var shieldFlash: Float = 0f
    var hasParachute: Boolean = true
    var parachuteState: ParachuteState = ParachuteState.CLOSED
    var isFatalFall: Boolean = false
}

class LandedTrooper(
    var x: Float = 0f,
    var y: Float = 0f,
    var side: TurretSide = TurretSide.LEFT,
    var startX: Float = x,
    var assaultSlot: Int = -1,
)

class GroundSapperEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var side: TurretSide = TurretSide.LEFT
    var runPhase: Float = 0f
}

class BunkerBombEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var rotation: Float = 0f
}

class FlakAirburstEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var currentRadius: Float = 14f
    var maxRadius: Float = 75f
    var life: Float = 0f
    var maxLife: Float = 0.38f
}

class DebrisEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var rot: Float = 0f
    var rotSpeed: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 1.6f
    var colorRgb: Int = 0x94A3B8
    var size: Float = 8f
}

class ParticleEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var size: Float = 3f
    var life: Float = 0f
    var maxLife: Float = 0.45f
    var colorRgb: Int = 0x22D3EE
}

class PopupEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vy: Float = 38f
    var life: Float = 0f
    var maxLife: Float = 0.85f
    var text: String = ""
    var colorRgb: Int = 0xF8FAFC
}
