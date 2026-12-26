package com.happypuppy.paratrooper.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.paratrooper.sim.JetPhase
import com.happypuppy.paratrooper.sim.ParachuteState
import com.happypuppy.paratrooper.sim.TacticalEngine
import com.happypuppy.paratrooper.sim.TacticalEvent
import com.happypuppy.paratrooper.sim.TrooperRole
import com.happypuppy.paratrooper.sim.TurretSide
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private const val SHAKE_OVERSCAN = 14f

/**
 * Zero-GC 16-bit SNES/Neo-Geo sprite & animation renderer in 540x960 Y-up virtual
 * coordinates, with edge-to-edge sky/ground extension for tall 20:9 displays.
 */
class TacticalRenderer(
    private val sprites: ParatrooperSprites,
) {
    private enum class BurstKind {
        EXPLOSION_HEAVY,
        EXPLOSION_LIGHT,
        FLAK,
        CHUTE_POP,
        SHIELD_SHATTER,
    }

    private class SpriteBurst {
        var active = false
        var kind = BurstKind.EXPLOSION_LIGHT
        var x = 0f
        var y = 0f
        var size = 48f
        var elapsed = 0f
        var duration = 0.36f
        var rotation = 0f
    }

    private class Star(val x: Float, val y: Float, val radius: Float, val phase: Float, val depth: Float)

    private val scratchColor = Color()
    private val bursts = Array(32) { SpriteBurst() }
    private var animClock = 0f

    // Deterministic upper-sky parallax starfield (allocated once at init, zero per-frame GC)
    private val stars: Array<Star> = Array(34) { i ->
        val h1 = ((i * 73 + 19) % 97) / 97f
        val h2 = ((i * 41 + 37) % 89) / 89f
        val h3 = ((i * 29 + 11) % 53) / 53f
        Star(
            x = 14f + h1 * (TacticalEngine.WORLD_W - 28f),
            y = TacticalEngine.GROUND_Y + 145f + h2 * (TacticalEngine.PLAY_TOP - TacticalEngine.GROUND_Y - 175f),
            radius = 0.9f + h3 * 1.1f,
            phase = i * 0.73f,
            depth = 0.25f + h3 * 0.75f,
        )
    }

    fun updateVfx(dt: Float) {
        val clamped = dt.coerceIn(0f, 0.05f)
        animClock += clamped
        for (i in bursts.indices) {
            val b = bursts[i]
            if (!b.active) continue
            b.elapsed += clamped
            if (b.elapsed >= b.duration) {
                b.active = false
            }
        }
    }

    fun resetVfx() {
        animClock = 0f
        for (i in bursts.indices) {
            bursts[i].active = false
        }
    }

    fun onSimEvent(event: TacticalEvent, reducedMotion: Boolean) {
        when (event) {
            is TacticalEvent.EnemyDestroyed -> {
                val kind = if (event.isHeavy) BurstKind.EXPLOSION_HEAVY else BurstKind.EXPLOSION_LIGHT
                val size = if (event.isHeavy) 68f else 42f
                val duration = if (reducedMotion) 0.14f else (sprites.explosionAnim?.animationDuration ?: 0.39f)
                spawnBurst(kind, event.x, event.y, size, duration, rot = (animClock * 97f) % 360f)
            }
            is TacticalEvent.FlakBurst -> {
                val duration = if (reducedMotion) 0.16f else (sprites.flakAnim?.animationDuration ?: 0.36f)
                spawnBurst(BurstKind.FLAK, event.x, event.y, event.radius * 2.15f, duration, rot = 0f)
            }
            is TacticalEvent.ChutePopped -> {
                if (!reducedMotion) {
                    val duration = sprites.chutePopAnim?.animationDuration ?: 0.26f
                    spawnBurst(BurstKind.CHUTE_POP, event.x, event.y, 44f, duration, rot = 0f)
                }
            }
            is TacticalEvent.ShieldBroken -> {
                if (!reducedMotion) {
                    spawnBurst(BurstKind.SHIELD_SHATTER, event.x, event.y, 40f, 0.24f, rot = 0f)
                }
            }
            is TacticalEvent.BunkerHit -> {
                val duration = if (reducedMotion) 0.16f else (sprites.explosionAnim?.animationDuration ?: 0.39f)
                spawnBurst(BurstKind.EXPLOSION_HEAVY, event.x, event.y, 58f, duration, rot = 0f)
            }
            else -> Unit
        }
    }

    private fun spawnBurst(
        kind: BurstKind,
        x: Float,
        y: Float,
        size: Float,
        duration: Float,
        rot: Float,
    ) {
        for (i in bursts.indices) {
            val b = bursts[i]
            if (!b.active) {
                b.active = true
                b.kind = kind
                b.x = x
                b.y = y
                b.size = size
                b.elapsed = 0f
                b.duration = duration.coerceAtLeast(0.05f)
                b.rotation = rot
                return
            }
        }
    }

    fun drawPlayfield(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
        reducedMotion: Boolean,
        visibleBottomY: Float = 0f,
        visibleTopY: Float = TacticalEngine.WORLD_H,
        visibleLeftX: Float = 0f,
        visibleRightX: Float = TacticalEngine.WORLD_W,
    ) {
        // 1. 16-bit night-city backdrop (cover-scaled from GROUND_Y to visibleTopY across full width)
        drawBackdrop(shapes, batch, visibleBottomY, visibleTopY, visibleLeftX, visibleRightX)

        // 2. Night-ops atmosphere (parallax stars, searchlights, radar grid & ground apron)
        drawAtmosphereAndGround(shapes, engine, reducedMotion, visibleBottomY, visibleTopY, visibleLeftX, visibleRightX)
        drawRadarAndAimLines(shapes, engine, reducedMotion)

        // 3. Single batched 16-bit sprite & animation pass
        drawSpritesAndAnimations(batch, engine, reducedMotion)

        // 4. Tactical vector overlays (HP pips, shroud lines, tracers, flak rings, particles)
        drawVectorFilledOverlays(shapes, engine, reducedMotion)
        drawVectorLineOverlays(shapes, engine, reducedMotion)

        // 5. Floating score popups
        drawPlayfieldPopups(batch, font, layout, engine)
    }

    private fun drawBackdrop(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        visibleBottomY: Float,
        visibleTopY: Float,
        visibleLeftX: Float,
        visibleRightX: Float,
    ) {
        val visibleW = visibleRightX - visibleLeftX
        val overscanLeft = visibleLeftX - SHAKE_OVERSCAN
        val overscanBottom = visibleBottomY - SHAKE_OVERSCAN
        val overscanW = visibleW + 2f * SHAKE_OVERSCAN
        val tex = sprites.bgNightCity
        if (tex == null) {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.color = GameUiPalette.BG_CANVAS
            shapes.rect(overscanLeft, overscanBottom, overscanW, (visibleTopY - visibleBottomY) + 2f * SHAKE_OVERSCAN)
            shapes.end()
            return
        }

        val skyH = (visibleTopY - TacticalEngine.GROUND_Y + SHAKE_OVERSCAN)
            .coerceAtLeast(TacticalEngine.WORLD_H - TacticalEngine.GROUND_Y + SHAKE_OVERSCAN)
        val scale = max(overscanW / tex.width.toFloat(), skyH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        val drawX = (TacticalEngine.WORLD_W - drawW) * 0.5f
        val drawY = TacticalEngine.GROUND_Y

        batch.begin()
        batch.setColor(0.90f, 0.92f, 0.96f, 1f)
        batch.draw(tex, drawX, drawY, drawW, drawH)
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()
    }

    private fun drawAtmosphereAndGround(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
        visibleBottomY: Float,
        visibleTopY: Float,
        visibleLeftX: Float,
        visibleRightX: Float,
    ) {
        val visibleW = visibleRightX - visibleLeftX
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Subtle upper-sky parallax twinkling stars
        for (i in stars.indices) {
            val s = stars[i]
            val px = s.x + (engine.aimAngle - TacticalEngine.DEFAULT_AIM_RAD) * s.depth * 14f
            val alpha = if (reducedMotion) {
                0.32f
            } else {
                0.18f + 0.34f * (0.5f + 0.5f * sin(engine.elapsed * 2.0f + s.phase))
            }
            shapes.setColor(0.75f, 0.90f, 1f, alpha)
            shapes.circle(px, s.y, s.radius, 6)
        }

        // Dual sweeping translucent diagonal searchlight cones
        val leftBeamRad = if (reducedMotion) 1.18f else 1.18f + 0.34f * sin(engine.elapsed * 0.55f)
        val rightBeamRad = if (reducedMotion) 1.96f else 1.96f + 0.34f * sin(engine.elapsed * 0.47f + 1.8f)
        drawSearchlightCone(shapes, 64f, TacticalEngine.GROUND_Y, leftBeamRad, visibleTopY)
        drawSearchlightCone(shapes, TacticalEngine.WORLD_W - 64f, TacticalEngine.GROUND_Y, rightBeamRad, visibleTopY)

        // Seamless dark steel ground deck extending down to visibleBottomY (with camera-shake overscan)
        val overscanLeft = visibleLeftX - SHAKE_OVERSCAN
        val overscanBottom = visibleBottomY - SHAKE_OVERSCAN
        val overscanW = visibleW + 2f * SHAKE_OVERSCAN
        shapes.setColor(0.055f, 0.082f, 0.157f, 1f)
        shapes.rect(overscanLeft, overscanBottom, overscanW, TacticalEngine.GROUND_Y - overscanBottom)
        shapes.setColor(0.082f, 0.118f, 0.212f, 0.65f)
        shapes.rect(overscanLeft, TacticalEngine.GROUND_Y - 10f, overscanW, 10f)

        // Multi-pass glowing emerald-cyan horizon barrier
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.20f)
        shapes.rect(overscanLeft, TacticalEngine.GROUND_Y - 3f, overscanW, 8f)
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.72f)
        shapes.rect(overscanLeft, TacticalEngine.GROUND_Y - 1f, overscanW, 3.5f)
        shapes.setColor(0.84f, 0.98f, 0.96f, 0.95f)
        shapes.rect(overscanLeft, TacticalEngine.GROUND_Y, overscanW, 1.5f)

        // Spatial 4L / 4R perimeter breach slots embedded into ground deck
        drawGroundBreachSlots(shapes, engine.leftLandedCount, isLeft = true, engine = engine, reducedMotion = reducedMotion)
        drawGroundBreachSlots(shapes, engine.rightLandedCount, isLeft = false, engine = engine, reducedMotion = reducedMotion)

        // Bunker hit aura behind bunker sprite
        if (engine.bunkerHitFlash > 0f && !reducedMotion) {
            shapes.setColor(0.984f, 0.443f, 0.522f, 0.42f * engine.bunkerHitFlash)
            shapes.rect(TacticalEngine.TURRET_X - 48f, TacticalEngine.GROUND_Y, 96f, 48f)
        }

        shapes.end()
    }

    private fun drawSearchlightCone(
        shapes: ShapeRenderer,
        originX: Float,
        originY: Float,
        angleRad: Float,
        topY: Float,
    ) {
        val len = (topY - originY) + 120f
        val halfSpread = 0.125f
        val x1 = originX + cos(angleRad - halfSpread) * len
        val y1 = originY + sin(angleRad - halfSpread) * len
        val x2 = originX + cos(angleRad + halfSpread) * len
        val y2 = originY + sin(angleRad + halfSpread) * len
        shapes.setColor(0.133f, 0.827f, 0.933f, 0.042f)
        shapes.triangle(originX, originY, x1, y1, x2, y2)

        val innerSpread = 0.055f
        val ix1 = originX + cos(angleRad - innerSpread) * len
        val iy1 = originY + sin(angleRad - innerSpread) * len
        val ix2 = originX + cos(angleRad + innerSpread) * len
        val iy2 = originY + sin(angleRad + innerSpread) * len
        shapes.setColor(0.75f, 0.94f, 1f, 0.030f)
        shapes.triangle(originX, originY, ix1, iy1, ix2, iy2)
    }

    private fun drawRadarAndAimLines(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)

        // Concentric radar range arcs centered on turret pivot [10 deg, 170 deg]
        shapes.setColor(0.169f, 0.227f, 0.361f, 0.38f)
        drawRadarArc(shapes, TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 160f)
        drawRadarArc(shapes, TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 300f)
        drawRadarArc(shapes, TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 440f)

        // Radial bearing lines at 30, 60, 90, 120, 150 deg
        shapes.setColor(0.169f, 0.227f, 0.361f, 0.22f)
        var deg = 30
        while (deg <= 150) {
            val rad = (deg * PI / 180.0).toFloat()
            shapes.line(
                TacticalEngine.TURRET_X,
                TacticalEngine.TURRET_Y,
                TacticalEngine.TURRET_X + cos(rad) * 440f,
                TacticalEngine.TURRET_Y + sin(rad) * 440f,
            )
            deg += 30
        }

        // Rotating tactical radar sweep line
        val sweepRad = if (reducedMotion) {
            TacticalEngine.DEFAULT_AIM_RAD
        } else {
            val pingPong = 0.5f + 0.5f * sin(engine.elapsed * 0.85f)
            TacticalEngine.MIN_AIM_ANGLE + (TacticalEngine.MAX_AIM_ANGLE - TacticalEngine.MIN_AIM_ANGLE) * pingPong
        }
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.26f)
        shapes.line(
            TacticalEngine.TURRET_X,
            TacticalEngine.TURRET_Y,
            TacticalEngine.TURRET_X + cos(sweepRad) * 440f,
            TacticalEngine.TURRET_Y + sin(sweepRad) * 440f,
        )

        // Aim sightline when firing
        if (engine.isFiring) {
            shapes.setColor(0.133f, 0.827f, 0.933f, 0.35f)
            val startX = TacticalEngine.TURRET_X + cos(engine.aimAngle) * TacticalEngine.BARREL_LENGTH
            val startY = TacticalEngine.TURRET_Y + sin(engine.aimAngle) * TacticalEngine.BARREL_LENGTH
            shapes.line(
                startX,
                startY,
                startX + cos(engine.aimAngle) * 140f,
                startY + sin(engine.aimAngle) * 140f,
            )
        }

        shapes.end()
    }

    private fun drawRadarArc(shapes: ShapeRenderer, cx: Float, cy: Float, radius: Float) {
        val steps = 32
        val start = TacticalEngine.MIN_AIM_ANGLE
        val span = TacticalEngine.MAX_AIM_ANGLE - TacticalEngine.MIN_AIM_ANGLE
        var prevX = cx + cos(start) * radius
        var prevY = cy + sin(start) * radius
        for (i in 1..steps) {
            val a = start + span * (i.toFloat() / steps)
            val nx = cx + cos(a) * radius
            val ny = cy + sin(a) * radius
            shapes.line(prevX, prevY, nx, ny)
            prevX = nx
            prevY = ny
        }
    }

    private fun drawSpritesAndAnimations(
        batch: SpriteBatch,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)

        // 1. Bunker base flush on GROUND_Y
        val bunkerTex = sprites.bunkerBase
        if (bunkerTex != null) {
            val bh = 38f
            val bw = bh * (bunkerTex.width.toFloat() / bunkerTex.height.toFloat())
            if (engine.bunkerHitFlash > 0f && !reducedMotion) {
                batch.setColor(1f, 0.55f, 0.60f, 1f)
            } else if (engine.bunkerHp <= 1) {
                batch.setColor(1f, 0.82f, 0.84f, 1f)
            }
            batch.draw(bunkerTex, TacticalEngine.TURRET_X - bw * 0.5f, TacticalEngine.GROUND_Y, bw, bh)
            batch.setColor(1f, 1f, 1f, 1f)
        }

        // 2. Rotating twin-barrel turret cannon + animated muzzle flash
        val aimDeg = (engine.aimAngle * 180.0 / PI).toFloat() - 90f
        val cosA = cos(engine.aimAngle)
        val sinA = sin(engine.aimAngle)
        val recoilOffset = if (reducedMotion) 0f else engine.turretRecoil * 4.5f
        val turretTex = sprites.turretCannon
        if (turretTex != null) {
            val th = 48f
            val tw = th * (turretTex.width.toFloat() / turretTex.height.toFloat())
            val pivotX = tw * 0.5f
            val pivotY = th * TURRET_DOME_PIVOT_FRAC
            val drawX = TacticalEngine.TURRET_X - pivotX - cosA * recoilOffset
            val drawY = TacticalEngine.TURRET_Y - pivotY - sinA * recoilOffset
            drawSprite(batch, turretTex, drawX, drawY, pivotX, pivotY, tw, th, aimDeg, flipX = false, flipY = false)
        }
        if (engine.muzzleFlash > 0.05f && !reducedMotion) {
            val muzzleAnim = sprites.muzzleAnim
            if (muzzleAnim != null) {
                val effectiveLen = TacticalEngine.BARREL_LENGTH - recoilOffset
                val mx = TacticalEngine.TURRET_X + cosA * effectiveLen
                val my = TacticalEngine.TURRET_Y + sinA * effectiveLen
                val progress = (1f - engine.muzzleFlash).coerceIn(0f, 0.99f) * muzzleAnim.animationDuration
                val region = muzzleAnim.getKeyFrame(progress, false)
                val mw = 26f
                val mh = 26f
                val mPivotY = mh * 0.18f
                batch.setColor(1f, 1f, 1f, engine.muzzleFlash.coerceIn(0.35f, 1f))
                drawRegion(batch, region, mx - mw * 0.5f, my - mPivotY, mw * 0.5f, mPivotY, mw, mh, aimDeg)
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // 3. Landed troopers on ground perimeter (includes 4-trooper human-pyramid climb)
        val leftCount = engine.leftLandedCount
        val rightCount = engine.rightLandedCount
        val landedTex = sprites.trooperLanded
        if (landedTex != null) {
            val lh = 28f
            val lw = lh * (landedTex.width.toFloat() / landedTex.height.toFloat())
            for (i in 0 until engine.landedTroopers.size) {
                val lt = engine.landedTroopers[i]
                val sideCount = if (lt.side == TurretSide.LEFT) leftCount else rightCount
                val isDanger = sideCount >= TacticalEngine.MAX_PER_SIDE - 1 || lt.assaultSlot >= 0
                val marching = engine.isBreachAssaultActive && lt.assaultSlot >= 0 && !reducedMotion
                val marchBob = if (marching) abs(sin(animClock * 16f + lt.assaultSlot)) * 2.8f else 0f
                val marchTilt = if (marching) {
                    val dir = if (lt.side == TurretSide.LEFT) 1f else -1f
                    -5f * dir * sin(animClock * 16f + lt.assaultSlot)
                } else {
                    0f
                }
                if (isDanger) {
                    val pulse = if (reducedMotion) 0.85f else 0.72f + 0.28f * abs(sin(animClock * 8f))
                    batch.setColor(1f, 0.55f * pulse + 0.35f, 0.58f * pulse + 0.30f, 1f)
                }
                val footY = lt.y - TacticalEngine.TROOPER_HALF_H + marchBob
                drawSprite(
                    batch = batch,
                    tex = landedTex,
                    x = lt.x - lw * 0.5f,
                    y = footY,
                    originX = lw * 0.5f,
                    originY = lh * 0.5f,
                    w = lw,
                    h = lh,
                    deg = marchTilt,
                    flipX = lt.side == TurretSide.RIGHT,
                    flipY = false,
                )
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // 4. Ground Sappers sprinting at the bunker
        val sapperTex = sprites.trooperSapper
        if (sapperTex != null) {
            val sh = 30f
            val sw = sh * (sapperTex.width.toFloat() / sapperTex.height.toFloat())
            for (s in engine.sapperPool) {
                if (!s.active) continue
                val facingLeft = s.x > TacticalEngine.TURRET_X
                val strideBob = if (reducedMotion) 0f else abs(sin(s.runPhase)) * 3.5f
                val sprintLean = if (reducedMotion) 0f else (if (facingLeft) 7f else -7f)
                drawSprite(
                    batch = batch,
                    tex = sapperTex,
                    x = s.x - sw * 0.5f,
                    y = TacticalEngine.GROUND_Y + strideBob,
                    originX = sw * 0.5f,
                    originY = sh * 0.5f,
                    w = sw,
                    h = sh,
                    deg = sprintLean,
                    flipX = facingLeft,
                    flipY = false,
                )
            }
        }

        // 5. Transport Choppers + spinning 4-frame rotor glint
        val chopperTex = sprites.chopperHull
        val rotorAnim = sprites.rotorAnim
        if (chopperTex != null) {
            val ch = 32f
            val cw = ch * (chopperTex.width.toFloat() / chopperTex.height.toFloat())
            for (c in engine.chopperPool) {
                if (!c.active) continue
                val facingLeft = c.vx < 0f
                val dir = if (facingLeft) -1f else 1f
                val hoverBob = if (reducedMotion) 0f else sin(c.rotorPhase * 0.14f) * 2.0f
                val tiltDeg = -4.0f * dir
                when {
                    c.hitFlash > 0f -> batch.setColor(1f, 1f, 1f, 1f)
                    c.hp == 1 -> batch.setColor(1f, 0.78f, 0.64f, 1f)
                    else -> batch.setColor(1f, 1f, 1f, 1f)
                }
                drawSprite(
                    batch = batch,
                    tex = chopperTex,
                    x = c.x - cw * 0.5f,
                    y = c.y - ch * 0.5f + hoverBob,
                    originX = cw * 0.5f,
                    originY = ch * 0.5f,
                    w = cw,
                    h = ch,
                    deg = tiltDeg,
                    flipX = facingLeft,
                    flipY = false,
                )
                batch.setColor(1f, 1f, 1f, 1f)
                if (rotorAnim != null && !reducedMotion) {
                    val rotorRegion = rotorAnim.getKeyFrame(animClock + c.rotorPhase * 0.018f, true)
                    val rw = cw * CHOPPER_ROTOR_WIDTH_FRAC
                    val rh = 6f
                    val rx = c.x + dir * cw * CHOPPER_ROTOR_X_FRAC - rw * 0.5f
                    val ry = c.y + hoverBob + ch * CHOPPER_ROTOR_Y_FRAC - rh * 0.5f
                    drawRegion(batch, rotorRegion, rx, ry, rw * 0.5f, rh * 0.5f, rw, rh, tiltDeg)
                }
            }
        }

        // 6. Dive Jets + flickering pixel afterburner flame
        val jetTex = sprites.diveJet
        val burnerAnim = sprites.afterburnerAnim
        if (jetTex != null) {
            val jh = 26f
            val jw = jh * (jetTex.width.toFloat() / jetTex.height.toFloat())
            for (j in engine.jetPool) {
                if (!j.active) continue
                val angleRad = if (j.phase == JetPhase.DIVE || j.phase == JetPhase.EXIT) {
                    atan2(j.vy, j.vx)
                } else if (j.cruiseDir >= 0f) {
                    0f
                } else {
                    PI.toFloat()
                }
                val cosJ = cos(angleRad)
                val sinJ = sin(angleRad)
                val flipY = cosJ < 0f
                val angleDeg = (angleRad * 180.0 / PI).toFloat()

                if (burnerAnim != null) {
                    val flameScale = if (j.phase == JetPhase.DIVE) 1.35f else 1.0f
                    val fw = 18f * flameScale
                    val fh = 12f * flameScale
                    val localX = -jw * 0.48f - fw * 0.42f
                    val localY = (if (flipY) -1f else 1f) * jh * JET_NOZZLE_Y_FRAC
                    val worldFx = j.x + cosJ * localX - sinJ * localY
                    val worldFy = j.y + sinJ * localX + cosJ * localY
                    val flameRegion = burnerAnim.getKeyFrame(animClock + j.diveTriggerX * 0.01f, true)
                    drawRegion(batch, flameRegion, worldFx - fw * 0.5f, worldFy - fh * 0.5f, fw * 0.5f, fh * 0.5f, fw, fh, angleDeg)
                }

                if (j.phase == JetPhase.TELEGRAPH || j.phase == JetPhase.DIVE) {
                    batch.setColor(1f, 0.72f, 0.66f, 1f)
                }
                drawSprite(
                    batch = batch,
                    tex = jetTex,
                    x = j.x - jw * 0.5f,
                    y = j.y - jh * 0.5f,
                    originX = jw * 0.5f,
                    originY = jh * 0.5f,
                    w = jw,
                    h = jh,
                    deg = angleDeg,
                    flipX = false,
                    flipY = flipY,
                )
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // 7. Airborne Paratroopers, Parachutes & Shield Bubble Animation
        val shieldAnim = sprites.shieldAnim
        for (t in engine.trooperPool) {
            if (!t.active) continue
            val isSapper = t.role == TrooperRole.SAPPER
            val swayDeg = if (t.parachuteState == ParachuteState.OPEN && !reducedMotion) {
                sin(animClock * 3.2f + t.x * 0.05f) * 6f
            } else {
                0f
            }

            // Open canopy
            if (t.parachuteState == ParachuteState.OPEN && t.hasParachute) {
                val chuteTex = if (isSapper) sprites.chuteSapper else sprites.chuteStandard
                if (chuteTex != null) {
                    val ch = 24f
                    val cw = ch * (chuteTex.width.toFloat() / chuteTex.height.toFloat())
                    if (t.hasShield && !isSapper) {
                        batch.setColor(0.75f, 0.96f, 1f, 1f)
                    }
                    drawSprite(
                        batch = batch,
                        tex = chuteTex,
                        x = t.x - cw * 0.5f,
                        y = (t.y + TacticalEngine.PARACHUTE_Y_OFFSET) - ch * 0.42f,
                        originX = cw * 0.5f,
                        originY = 0f,
                        w = cw,
                        h = ch,
                        deg = swayDeg,
                        flipX = false,
                        flipY = false,
                    )
                    batch.setColor(1f, 1f, 1f, 1f)
                }
            }

            // Trooper body (tumbling freefall vs descending sapper/standard)
            val bodyTex = when {
                t.parachuteState != ParachuteState.OPEN -> sprites.trooperFalling
                isSapper -> sprites.trooperSapper
                else -> sprites.trooperStandard
            }
            if (bodyTex != null) {
                val th = if (t.parachuteState != ParachuteState.OPEN) 24f else 26f
                val tw = th * (bodyTex.width.toFloat() / bodyTex.height.toFloat())
                val flipBodyX = isSapper && t.parachuteState == ParachuteState.OPEN && t.x > TacticalEngine.TURRET_X
                val bodyRot = when {
                    t.isFatalFall && !reducedMotion -> (animClock * 380f + t.x) % 360f
                    t.parachuteState == ParachuteState.OPEN -> swayDeg * 0.6f
                    else -> 0f
                }
                if (t.isFatalFall) {
                    batch.setColor(1f, 0.62f, 0.66f, 1f)
                }
                drawSprite(
                    batch = batch,
                    tex = bodyTex,
                    x = t.x - tw * 0.5f,
                    y = t.y - th * 0.5f,
                    originX = tw * 0.5f,
                    originY = th * 0.5f,
                    w = tw,
                    h = th,
                    deg = bodyRot,
                    flipX = flipBodyX,
                    flipY = false,
                )
                batch.setColor(1f, 1f, 1f, 1f)
            }

            // Shielded trooper animated energy barrier
            if (t.hasShield && shieldAnim != null) {
                val shieldRegion = shieldAnim.getKeyFrame(animClock, true)
                val sw = 36f
                batch.setColor(1f, 1f, 1f, 0.88f)
                drawRegion(batch, shieldRegion, t.x - sw * 0.5f, t.y - sw * 0.5f, sw * 0.5f, sw * 0.5f, sw, sw, 0f)
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // 8. Bunker Bombs oriented along dive trajectory
        val bombTex = sprites.bunkerBomb
        if (bombTex != null) {
            val bh = 24f
            val bw = bh * (bombTex.width.toFloat() / bombTex.height.toFloat())
            for (b in engine.bombPool) {
                if (!b.active) continue
                val bombDeg = (atan2(b.vy, b.vx) * 180.0 / PI).toFloat() + 90f
                drawSprite(
                    batch = batch,
                    tex = bombTex,
                    x = b.x - bw * 0.5f,
                    y = b.y - bh * 0.5f,
                    originX = bw * 0.5f,
                    originY = bh * 0.5f,
                    w = bw,
                    h = bh,
                    deg = bombDeg,
                    flipX = false,
                    flipY = false,
                )
            }
        }

        // 9. Pooled 16-bit animated FX bursts (explosions, flak, chute pops, shield shatters)
        for (i in bursts.indices) {
            val b = bursts[i]
            if (!b.active) continue
            val frac = (b.elapsed / b.duration).coerceIn(0f, 1f)
            val region: TextureRegion? = when (b.kind) {
                BurstKind.EXPLOSION_HEAVY, BurstKind.EXPLOSION_LIGHT -> {
                    val anim = sprites.explosionAnim
                    anim?.getKeyFrame((frac * anim.animationDuration).coerceAtMost(anim.animationDuration - 0.001f), false)
                }
                BurstKind.FLAK -> {
                    val anim = sprites.flakAnim
                    anim?.getKeyFrame((frac * anim.animationDuration).coerceAtMost(anim.animationDuration - 0.001f), false)
                }
                BurstKind.CHUTE_POP -> {
                    val anim = sprites.chutePopAnim
                    anim?.getKeyFrame((frac * anim.animationDuration).coerceAtMost(anim.animationDuration - 0.001f), false)
                }
                BurstKind.SHIELD_SHATTER -> {
                    sprites.shieldAnim?.getKeyFrame(b.elapsed, true)
                }
            }
            if (region != null) {
                val scale = if (b.kind == BurstKind.SHIELD_SHATTER) 1f + frac * 0.55f else 1f
                val alpha = if (b.kind == BurstKind.SHIELD_SHATTER) 1f - frac else (1f - (frac - 0.70f).coerceAtLeast(0f) / 0.30f)
                val sz = b.size * scale
                batch.setColor(1f, 1f, 1f, alpha.coerceIn(0f, 1f))
                drawRegion(batch, region, b.x - sz * 0.5f, b.y - sz * 0.5f, sz * 0.5f, sz * 0.5f, sz, sz, b.rotation)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()
    }

    private fun drawVectorFilledOverlays(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // 1. Live 3-segment Bunker HP LED bar across recessed bunker front panel
        val bx = TacticalEngine.TURRET_X - 38f
        val by = TacticalEngine.GROUND_Y
        for (i in 0 until TacticalEngine.MAX_BUNKER_HP) {
            val pipX = bx + 11f + i * 19f
            val pipY = by + 10f
            if (i < engine.bunkerHp) {
                shapes.color = when (engine.bunkerHp) {
                    3 -> GameUiPalette.ACCENT_SUCCESS
                    2 -> GameUiPalette.ACCENT_WARN
                    else -> GameUiPalette.ACCENT_DANGER
                }
            } else {
                shapes.color = GameUiPalette.BG_CANVAS
            }
            shapes.rect(pipX, pipY, 15f, 7f)
        }

        // 2. Chopper 2-HP glowing pips above rotor
        for (c in engine.chopperPool) {
            if (!c.active) continue
            val hoverBob = if (reducedMotion) 0f else sin(c.rotorPhase * 0.14f) * 2.0f
            for (p in 0 until c.maxHp) {
                val px = c.x - 7f + p * 14f
                val py = c.y + 24f + hoverBob
                if (p < c.hp) {
                    val pipColor = if (c.hp >= 2) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_WARN
                    shapes.setColor(pipColor.r, pipColor.g, pipColor.b, 0.35f)
                    shapes.circle(px, py, 6f, 10)
                    shapes.color = pipColor
                    shapes.circle(px, py, 3.6f, 10)
                } else {
                    shapes.color = GameUiPalette.SURFACE_ELEVATED
                    shapes.circle(px, py, 3.2f, 10)
                }
            }
        }

        // 3. Glowing Bullets + Luminous Tracer Streaks
        for (b in engine.bulletPool) {
            if (!b.active) continue
            for (i in 0 until b.trailCount) {
                val frac = 1f - i.toFloat() / b.trailCount.coerceAtLeast(1)
                shapes.setColor(0.133f, 0.827f, 0.933f, frac * 0.50f)
                shapes.circle(b.trailX[i], b.trailY[i], 3.8f * frac, 8)
                if (i + 1 < b.trailCount) {
                    shapes.setColor(0.133f, 0.827f, 0.933f, frac * 0.34f)
                    shapes.rectLine(b.trailX[i], b.trailY[i], b.trailX[i + 1], b.trailY[i + 1], 4.2f * frac)
                }
            }
            shapes.setColor(0.133f, 0.827f, 0.933f, 0.35f)
            shapes.circle(b.x, b.y, TacticalEngine.BULLET_RADIUS + 3.5f, 10)
            shapes.color = GameUiPalette.TEXT_PRIMARY
            shapes.circle(b.x, b.y, TacticalEngine.BULLET_RADIUS, 10)
        }

        // 4. Expanding Flak Airburst translucent fill
        for (a in engine.airburstPool) {
            if (!a.active) continue
            val t = (a.life / a.maxLife).coerceIn(0f, 1f)
            shapes.setColor(0.961f, 0.620f, 0.043f, 0.18f * t)
            shapes.circle(a.x, a.y, a.currentRadius, 28)
        }

        // 5. Debris & Spark Particles
        for (d in engine.debrisPool) {
            if (!d.active) continue
            val t = (d.life / d.maxLife).coerceIn(0f, 1f)
            shapes.color = GameUiPrimitives.setRgb(scratchColor, d.colorRgb, t)
            shapes.rect(
                d.x - d.size * 0.5f,
                d.y - d.size * 0.5f,
                d.size * 0.5f,
                d.size * 0.5f,
                d.size,
                d.size,
                1f,
                1f,
                d.rot,
            )
        }
        for (p in engine.particlePool) {
            if (!p.active) continue
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            shapes.color = GameUiPrimitives.setRgb(scratchColor, p.colorRgb, t)
            shapes.circle(p.x, p.y, p.size * (0.4f + 0.6f * t), 8)
        }

        shapes.end()
    }

    private fun drawVectorLineOverlays(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)

        // Parachute shroud lines connecting canopy rim to trooper harness
        for (t in engine.trooperPool) {
            if (!t.active) continue
            if (t.parachuteState == ParachuteState.OPEN && t.hasParachute) {
                val swayRad = if (reducedMotion) 0f else sin(animClock * 3.2f + t.x * 0.05f) * (6f * PI.toFloat() / 180f)
                val sinS = sin(swayRad)
                val cosS = cos(swayRad)
                val rimY = t.y + TacticalEngine.PARACHUTE_Y_OFFSET - 8f
                val lx = t.x - 14f * cosS
                val ly = rimY - 14f * sinS
                val rx = t.x + 14f * cosS
                val ry = rimY + 14f * sinS
                shapes.setColor(0.75f, 0.84f, 0.94f, 0.80f)
                shapes.line(lx, ly, t.x - 3f, t.y + 6f)
                shapes.line(t.x, rimY + 1f, t.x, t.y + 7f)
                shapes.line(rx, ry, t.x + 3f, t.y + 6f)
            }
        }

        // Dive Jet dashed amber telegraph vector + bunker target reticle
        for (j in engine.jetPool) {
            if (!j.active) continue
            if (j.phase == JetPhase.TELEGRAPH) {
                val pulse = if (reducedMotion) 0.85f else 0.45f + 0.50f * abs(sin(engine.elapsed * 16f))
                shapes.setColor(0.961f, 0.620f, 0.043f, pulse)
                val dx = j.targetX - j.x
                val dy = j.targetY - j.y
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val ux = dx / dist
                val uy = dy / dist
                var s = 0f
                while (s < dist) {
                    val segEnd = minOf(dist, s + 12f)
                    shapes.line(j.x + ux * s, j.y + uy * s, j.x + ux * segEnd, j.y + uy * segEnd)
                    s += 20f
                }
                shapes.circle(j.targetX, j.targetY, 16f, 16)
                shapes.circle(j.targetX, j.targetY, 8f, 12)
            }
        }

        // Expanding Flak Airburst concentric tactical rings
        for (a in engine.airburstPool) {
            if (!a.active) continue
            val t = (a.life / a.maxLife).coerceIn(0f, 1f)
            shapes.setColor(0.961f, 0.620f, 0.043f, t)
            shapes.circle(a.x, a.y, a.currentRadius, 28)
            shapes.setColor(0.133f, 0.827f, 0.933f, t * 0.85f)
            shapes.circle(a.x, a.y, a.currentRadius * 0.65f, 24)
        }

        shapes.end()
    }

    private fun drawGroundBreachSlots(
        shapes: ShapeRenderer,
        count: Int,
        isLeft: Boolean,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        val slotW = 28f
        val slotH = 10f
        val gap = 10f
        val y = TacticalEngine.GROUND_Y - 30f
        val startX = if (isLeft) 24f else TacticalEngine.WORLD_W - 24f - (slotW * 4f + gap * 3f)
        val danger = count >= TacticalEngine.MAX_PER_SIDE - 1
        val pulse = if (reducedMotion || !danger) 1f else 0.65f + 0.35f * abs(sin(engine.elapsed * 7f))

        for (slot in 0 until TacticalEngine.MAX_PER_SIDE) {
            val filled = if (isLeft) {
                slot >= TacticalEngine.MAX_PER_SIDE - count
            } else {
                slot < count
            }
            val sx = startX + slot * (slotW + gap)
            if (filled) {
                val baseColor = if (danger) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
                shapes.setColor(baseColor.r, baseColor.g, baseColor.b, 0.28f * pulse)
                shapes.rect(sx - 3f, y - 3f, slotW + 6f, slotH + 6f)
                shapes.setColor(baseColor.r, baseColor.g, baseColor.b, 0.95f * pulse)
                shapes.rect(sx, y, slotW, slotH)
            } else {
                shapes.setColor(0.118f, 0.165f, 0.278f, 0.85f)
                shapes.rect(sx, y, slotW, slotH)
            }
        }
    }

    private fun drawPlayfieldPopups(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
    ) {
        batch.begin()
        for (pop in engine.popupPool) {
            if (!pop.active) continue
            val t = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            GameUiPrimitives.setRgb(scratchColor, pop.colorRgb, t)
            GameUiPrimitives.drawCenteredText(batch, font, layout, pop.text, pop.x, pop.y, 0.92f, scratchColor)
        }
        batch.end()
    }

    private fun drawSprite(
        batch: SpriteBatch,
        tex: Texture,
        x: Float,
        y: Float,
        originX: Float,
        originY: Float,
        w: Float,
        h: Float,
        deg: Float,
        flipX: Boolean,
        flipY: Boolean,
    ) {
        batch.draw(
            tex,
            x,
            y,
            originX,
            originY,
            w,
            h,
            1f,
            1f,
            deg,
            0,
            0,
            tex.width,
            tex.height,
            flipX,
            flipY,
        )
    }

    private fun drawRegion(
        batch: SpriteBatch,
        region: TextureRegion,
        x: Float,
        y: Float,
        originX: Float,
        originY: Float,
        w: Float,
        h: Float,
        deg: Float,
    ) {
        batch.draw(region, x, y, originX, originY, w, h, 1f, 1f, deg)
    }

    companion object {
        private const val TURRET_DOME_PIVOT_FRAC = 0.229f
        private const val CHOPPER_ROTOR_X_FRAC = 0.089f
        private const val CHOPPER_ROTOR_Y_FRAC = 0.452f
        private const val CHOPPER_ROTOR_WIDTH_FRAC = 0.862f
        private const val JET_NOZZLE_Y_FRAC = 0.080f
    }
}
