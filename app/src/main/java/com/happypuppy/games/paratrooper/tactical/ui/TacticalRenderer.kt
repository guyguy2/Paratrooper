package com.happypuppy.games.paratrooper.tactical.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.games.paratrooper.tactical.sim.JetPhase
import com.happypuppy.games.paratrooper.tactical.sim.ParachuteState
import com.happypuppy.games.paratrooper.tactical.sim.TacticalEngine
import com.happypuppy.games.paratrooper.tactical.sim.TrooperRole
import com.happypuppy.games.paratrooper.tactical.sim.TurretSide
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Zero-GC tactical night-ops playfield renderer in 540x960 Y-up virtual coordinates,
 * with edge-to-edge sky/ground extension for tall 20:9 displays.
 */
class TacticalRenderer {
    private val scratchColor = Color()

    private class Star(val x: Float, val y: Float, val radius: Float, val phase: Float, val depth: Float)
    private class Building(val x: Float, val w: Float, val h: Float, val seed: Int)

    // Deterministic starfield and distant city skyline (allocated once at init, zero per-frame GC)
    private val stars: Array<Star> = Array(42) { i ->
        val h1 = ((i * 73 + 19) % 97) / 97f
        val h2 = ((i * 41 + 37) % 89) / 89f
        val h3 = ((i * 29 + 11) % 53) / 53f
        Star(
            x = 14f + h1 * (TacticalEngine.WORLD_W - 28f),
            y = TacticalEngine.GROUND_Y + 95f + h2 * (TacticalEngine.PLAY_TOP - TacticalEngine.GROUND_Y - 125f),
            radius = 1.0f + h3 * 1.3f,
            phase = i * 0.73f,
            depth = 0.25f + h3 * 0.75f,
        )
    }

    private val skyline: Array<Building> = arrayOf(
        Building(0f, 44f, 68f, 3),
        Building(40f, 38f, 94f, 7),
        Building(74f, 46f, 56f, 11),
        Building(116f, 36f, 82f, 17),
        Building(148f, 42f, 108f, 23),
        Building(186f, 38f, 64f, 29),
        Building(220f, 36f, 48f, 31),
        Building(288f, 38f, 52f, 37),
        Building(322f, 44f, 92f, 41),
        Building(362f, 36f, 112f, 43),
        Building(394f, 46f, 68f, 47),
        Building(436f, 42f, 88f, 53),
        Building(474f, 38f, 74f, 59),
        Building(508f, 36f, 98f, 61),
    )

    fun drawPlayfield(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        engine: TacticalEngine,
        reducedMotion: Boolean,
        visibleBottomY: Float = 0f,
        visibleTopY: Float = TacticalEngine.WORLD_H,
    ) {
        drawAtmosphereFilled(shapes, engine, reducedMotion, visibleBottomY, visibleTopY)
        drawBackdropAndRadarLines(shapes, engine, reducedMotion)
        drawFilledPlayfield(shapes, engine, reducedMotion, visibleBottomY)
        drawOverlayLines(shapes, engine, reducedMotion)
        drawPlayfieldPopups(batch, font, layout, engine)
    }

    private fun drawAtmosphereFilled(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
        visibleBottomY: Float,
        visibleTopY: Float,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Subtle vertical sky gradient bands (edge-to-edge)
        shapes.setColor(0.035f, 0.055f, 0.114f, 1f)
        shapes.rect(0f, visibleBottomY, TacticalEngine.WORLD_W, visibleTopY - visibleBottomY)
        shapes.setColor(0.055f, 0.086f, 0.176f, 0.45f)
        shapes.rect(0f, TacticalEngine.GROUND_Y, TacticalEngine.WORLD_W, 240f)

        // Parallax twinkling starfield
        for (i in stars.indices) {
            val s = stars[i]
            val px = s.x + (engine.aimAngle - TacticalEngine.DEFAULT_AIM_RAD) * s.depth * 14f
            val alpha = if (reducedMotion) {
                0.38f
            } else {
                0.20f + 0.40f * (0.5f + 0.5f * sin(engine.elapsed * 2.0f + s.phase))
            }
            shapes.setColor(0.75f, 0.90f, 1f, alpha)
            shapes.circle(px, s.y, s.radius, 8)
        }

        // Dual sweeping translucent diagonal searchlight beams (V2 night-ops atmosphere)
        val leftBeamRad = if (reducedMotion) {
            1.18f
        } else {
            1.18f + 0.34f * sin(engine.elapsed * 0.55f)
        }
        val rightBeamRad = if (reducedMotion) {
            1.96f
        } else {
            1.96f + 0.34f * sin(engine.elapsed * 0.47f + 1.8f)
        }
        drawSearchlightCone(shapes, 64f, TacticalEngine.GROUND_Y, leftBeamRad, visibleTopY)
        drawSearchlightCone(shapes, TacticalEngine.WORLD_W - 64f, TacticalEngine.GROUND_Y, rightBeamRad, visibleTopY)

        // Distant silhouette city skyline with faint cyan windows
        for (i in skyline.indices) {
            val b = skyline[i]
            shapes.setColor(0.055f, 0.086f, 0.178f, 0.92f)
            shapes.rect(b.x, TacticalEngine.GROUND_Y, b.w, b.h)
            shapes.setColor(0.133f, 0.827f, 0.933f, 0.11f)
            var wy = TacticalEngine.GROUND_Y + 10f
            var row = 0
            while (wy < TacticalEngine.GROUND_Y + b.h - 10f) {
                var wx = b.x + 5f
                var col = 0
                while (wx < b.x + b.w - 6f) {
                    if (((b.seed + row * 7 + col * 13) and 3) == 0) {
                        shapes.rect(wx, wy, 3f, 4f)
                    }
                    wx += 8f
                    col++
                }
                wy += 11f
                row++
            }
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
        shapes.setColor(0.133f, 0.827f, 0.933f, 0.048f)
        shapes.triangle(originX, originY, x1, y1, x2, y2)

        val innerSpread = 0.055f
        val ix1 = originX + cos(angleRad - innerSpread) * len
        val iy1 = originY + sin(angleRad - innerSpread) * len
        val ix2 = originX + cos(angleRad + innerSpread) * len
        val iy2 = originY + sin(angleRad + innerSpread) * len
        shapes.setColor(0.75f, 0.94f, 1f, 0.036f)
        shapes.triangle(originX, originY, ix1, iy1, ix2, iy2)
    }

    private fun drawBackdropAndRadarLines(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)

        // Concentric radar range arcs centered on turret pivot [10 deg, 170 deg]
        shapes.setColor(0.169f, 0.227f, 0.361f, 0.42f)
        drawRadarArc(shapes, TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 160f)
        drawRadarArc(shapes, TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 300f)
        drawRadarArc(shapes, TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 440f)

        // Radial bearing lines at 30, 60, 90, 120, 150 deg
        shapes.setColor(0.169f, 0.227f, 0.361f, 0.24f)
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
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.28f)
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

    private fun drawFilledPlayfield(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
        visibleBottomY: Float,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Seamless ground slab extending down to visibleBottomY (no letterbox bar!)
        shapes.setColor(0.055f, 0.082f, 0.157f, 1f)
        shapes.rect(0f, visibleBottomY, TacticalEngine.WORLD_W, TacticalEngine.GROUND_Y - visibleBottomY)

        // Multi-pass glowing emerald-cyan horizon barrier
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.20f)
        shapes.rect(0f, TacticalEngine.GROUND_Y - 3f, TacticalEngine.WORLD_W, 8f)
        shapes.setColor(0.204f, 0.827f, 0.600f, 0.72f)
        shapes.rect(0f, TacticalEngine.GROUND_Y - 1f, TacticalEngine.WORLD_W, 3.5f)
        shapes.setColor(0.84f, 0.98f, 0.96f, 0.95f)
        shapes.rect(0f, TacticalEngine.GROUND_Y, TacticalEngine.WORLD_W, 1.5f)

        // Spatial 4L / 4R perimeter breach slots embedded directly into the ground apron
        drawGroundBreachSlots(shapes, engine.leftLandedCount, isLeft = true, engine = engine, reducedMotion = reducedMotion)
        drawGroundBreachSlots(shapes, engine.rightLandedCount, isLeft = false, engine = engine, reducedMotion = reducedMotion)

        // Reinforced Tactical Bunker base (x = 232..308, y = 64..98)
        val bx = TacticalEngine.TURRET_X - 38f
        val by = TacticalEngine.GROUND_Y
        if (engine.bunkerHitFlash > 0f && !reducedMotion) {
            shapes.setColor(0.984f, 0.443f, 0.522f, 0.42f * engine.bunkerHitFlash)
            shapes.rect(bx - 8f, by, 92f, 46f)
        }
        shapes.color = GameUiPalette.SURFACE_ELEVATED
        shapes.rect(bx, by, 76f, 34f)
        // Beveled bunker shoulders
        shapes.triangle(bx - 8f, by, bx, by, bx, by + 22f)
        shapes.triangle(bx + 76f, by, bx + 84f, by, bx + 76f, by + 22f)

        // Top bunker armor trim
        shapes.color = if (engine.bunkerHp <= 1 || engine.isBreachAssaultActive) {
            GameUiPalette.ACCENT_DANGER
        } else {
            GameUiPalette.ACCENT_PRIMARY
        }
        shapes.rect(bx, by + 32f, 76f, 2.5f)

        // 3 horizontal hull-integrity LED segments on bunker face
        for (i in 0 until TacticalEngine.MAX_BUNKER_HP) {
            val pipX = bx + 11f + i * 19f
            val pipY = by + 12f
            if (i < engine.bunkerHp) {
                shapes.color = when (engine.bunkerHp) {
                    3 -> GameUiPalette.ACCENT_SUCCESS
                    2 -> GameUiPalette.ACCENT_WARN
                    else -> GameUiPalette.ACCENT_DANGER
                }
            } else {
                shapes.color = GameUiPalette.BG_CANVAS
            }
            shapes.rect(pipX, pipY, 15f, 8f)
        }

        // Turret dome + twin-rail rotating barrel with crisp recoil
        val recoilOffset = if (reducedMotion) 0f else engine.turretRecoil * 4.5f
        val effectiveLen = TacticalEngine.BARREL_LENGTH - recoilOffset
        val deg = (engine.aimAngle * 180.0 / PI).toFloat()
        val cosA = cos(engine.aimAngle)
        val sinA = sin(engine.aimAngle)
        val perpX = -sinA
        val perpY = cosA

        // Twin autocannon rails
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.rect(
            TacticalEngine.TURRET_X + perpX * 3.5f,
            TacticalEngine.TURRET_Y + perpY * 3.5f - 2.2f,
            0f,
            2.2f,
            effectiveLen,
            4.4f,
            1f,
            1f,
            deg,
        )
        shapes.rect(
            TacticalEngine.TURRET_X - perpX * 3.5f,
            TacticalEngine.TURRET_Y - perpY * 3.5f - 2.2f,
            0f,
            2.2f,
            effectiveLen,
            4.4f,
            1f,
            1f,
            deg,
        )

        // Turret housing dome
        shapes.color = GameUiPalette.SURFACE_ELEVATED
        shapes.circle(TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 16f, 22)
        shapes.setColor(0.133f, 0.827f, 0.933f, 0.25f)
        shapes.circle(TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 13f, 20)
        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.circle(TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 8f, 18)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.circle(TacticalEngine.TURRET_X, TacticalEngine.TURRET_Y, 4.5f, 14)

        // Muzzle tip & firing flash
        val muzzleX = TacticalEngine.TURRET_X + cosA * effectiveLen
        val muzzleY = TacticalEngine.TURRET_Y + sinA * effectiveLen
        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.circle(muzzleX, muzzleY, 4f, 10)
        if (engine.muzzleFlash > 0.05f && !reducedMotion) {
            shapes.setColor(0.133f, 0.827f, 0.933f, 0.45f * engine.muzzleFlash)
            shapes.circle(muzzleX, muzzleY, 13f * engine.muzzleFlash, 14)
            shapes.setColor(0.97f, 0.99f, 1f, 0.90f * engine.muzzleFlash)
            shapes.circle(muzzleX, muzzleY, 6.5f * engine.muzzleFlash, 10)
        }

        // Landed troopers on ground perimeter (uses live lt.y so 4-trooper human-pyramid climb animates!)
        val leftCount = engine.leftLandedCount
        val rightCount = engine.rightLandedCount
        for (i in 0 until engine.landedTroopers.size) {
            val lt = engine.landedTroopers[i]
            val sideCount = if (lt.side == TurretSide.LEFT) leftCount else rightCount
            val footY = lt.y - TacticalEngine.TROOPER_HALF_H
            val isDanger = sideCount >= TacticalEngine.MAX_PER_SIDE - 1 || lt.assaultSlot >= 0
            if (isDanger) {
                shapes.setColor(0.984f, 0.443f, 0.522f, 0.28f)
                shapes.circle(lt.x, footY + 11f, 12f, 12)
            }
            shapes.color = if (isDanger) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
            shapes.rect(lt.x - 4.5f, footY, 9f, 14f)
            shapes.circle(lt.x, footY + 17f, 4f, 10)
            // Visor facing bunker
            val visorOffset = if (lt.side == TurretSide.LEFT) 1.6f else -1.6f
            shapes.color = GameUiPalette.TEXT_PRIMARY
            shapes.circle(lt.x + visorOffset, footY + 17.5f, 1.4f, 6)
        }

        // Ground Sappers (Wave 4+ sprinting at bunker with pulsing demolition pack)
        for (s in engine.sapperPool) {
            if (!s.active) continue
            val footY = TacticalEngine.GROUND_Y
            val pulse = if (reducedMotion) 0.55f else 0.35f + 0.45f * abs(sin(s.runPhase))
            shapes.setColor(0.984f, 0.443f, 0.522f, pulse * 0.45f)
            shapes.circle(s.x, footY + 11f, 15f, 14)
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.rect(s.x - 5f, footY + 3f, 10f, 12f)
            shapes.circle(s.x, footY + 18f, 4.2f, 10)
            // Animated stride legs
            val legSwing = if (reducedMotion) 2f else sin(s.runPhase) * 4f
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.rect(s.x - 3f + legSwing * 0.5f, footY, 2.5f, 4f)
            shapes.rect(s.x + 0.5f - legSwing * 0.5f, footY, 2.5f, 4f)
            // Glowing pack on back
            val packDir = if (s.x < TacticalEngine.TURRET_X) -1f else 1f
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.rect(s.x + packDir * 5f - 2f, footY + 6f, 4f, 7f)
        }

        // Upgraded Angular Military Transport Choppers (2 HP + 2 glowing HP pips)
        for (c in engine.chopperPool) {
            if (!c.active) continue
            drawTransportChopper(shapes, c)
        }

        // Dive Jets (1 HP, glowing swept delta-wing)
        for (j in engine.jetPool) {
            if (!j.active) continue
            val angleRad = if (j.phase == JetPhase.DIVE || j.phase == JetPhase.EXIT) {
                atan2(j.vy, j.vx)
            } else if (j.cruiseDir >= 0f) {
                0f
            } else {
                PI.toFloat()
            }
            val nx = cos(angleRad)
            val ny = sin(angleRad)
            val px = -ny
            val py = nx
            val noseX = j.x + nx * 22f
            val noseY = j.y + ny * 22f
            val wingL_X = j.x - nx * 14f + px * 16f
            val wingL_Y = j.y - ny * 14f + py * 16f
            val wingR_X = j.x - nx * 14f - px * 16f
            val wingR_Y = j.y - ny * 14f - py * 16f

            // Subtle jet glow halo during dive/telegraph
            if (j.phase == JetPhase.TELEGRAPH || j.phase == JetPhase.DIVE) {
                shapes.setColor(0.984f, 0.443f, 0.522f, 0.25f)
                shapes.circle(j.x, j.y, 20f, 14)
            }
            shapes.color = if (j.phase == JetPhase.TELEGRAPH || j.phase == JetPhase.DIVE) {
                GameUiPalette.ACCENT_DANGER
            } else {
                GameUiPalette.TEXT_SECONDARY
            }
            shapes.triangle(noseX, noseY, wingL_X, wingL_Y, wingR_X, wingR_Y)
            // Afterburner glow
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.circle(j.x - nx * 13f, j.y - ny * 13f, 4.5f, 8)
            shapes.color = GameUiPalette.ACCENT_PRIMARY
            shapes.circle(j.x + nx * 6f, j.y + ny * 6f, 3.2f, 8)
        }

        // Airborne Paratroopers + Shield halo + Parachute canopies (Standard & Sapper)
        for (t in engine.trooperPool) {
            if (!t.active) continue
            val isSapper = t.role == TrooperRole.SAPPER
            if (t.hasShield) {
                shapes.setColor(0.133f, 0.827f, 0.933f, 0.22f)
                shapes.circle(t.x, t.y, 16f, 20)
            } else if (isSapper) {
                shapes.setColor(0.984f, 0.443f, 0.522f, 0.20f)
                shapes.circle(t.x, t.y, 14f, 16)
            }
            if (t.parachuteState == ParachuteState.OPEN && t.hasParachute) {
                val cy = t.y + TacticalEngine.PARACHUTE_Y_OFFSET
                shapes.color = when {
                    isSapper -> GameUiPalette.ACCENT_DANGER
                    t.hasShield -> GameUiPalette.ACCENT_PRIMARY
                    else -> GameUiPalette.TEXT_PRIMARY
                }
                shapes.arc(t.x, cy - 2f, 15f, 0f, 180f, 16)
            }
            shapes.color = when {
                t.isFatalFall -> GameUiPalette.ACCENT_DANGER
                isSapper -> GameUiPalette.ACCENT_WARN
                else -> GameUiPalette.ACCENT_SUCCESS
            }
            shapes.rect(t.x - 4.5f, t.y - 8f, 9f, 13f)
            shapes.circle(t.x, t.y + 8f, 3.8f, 10)
        }

        // Bunker Bombs
        for (b in engine.bombPool) {
            if (!b.active) continue
            shapes.setColor(0.984f, 0.443f, 0.522f, 0.28f)
            shapes.circle(b.x, b.y, TacticalEngine.BOMB_RADIUS + 5f, 14)
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.circle(b.x, b.y, TacticalEngine.BOMB_RADIUS, 12)
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.circle(b.x, b.y + 3.5f, 3.5f, 8)
        }

        // Glowing Bullets + Luminous Tracer Streaks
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

        // Expanding Flak Airburst translucent fill
        for (a in engine.airburstPool) {
            if (!a.active) continue
            val t = (a.life / a.maxLife).coerceIn(0f, 1f)
            shapes.setColor(0.961f, 0.620f, 0.043f, 0.24f * t)
            shapes.circle(a.x, a.y, a.currentRadius, 28)
        }

        // Debris & Particles
        for (d in engine.debrisPool) {
            if (!d.active) continue
            val t = (d.life / d.maxLife).coerceIn(0f, 1f)
            shapes.color = GameUiPrimitives.setRgb(scratchColor, d.colorRgb, t)
            shapes.rect(d.x - d.size * 0.5f, d.y - d.size * 0.5f, d.size * 0.5f, d.size * 0.5f, d.size, d.size, 1f, 1f, d.rot)
        }
        for (p in engine.particlePool) {
            if (!p.active) continue
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            shapes.color = GameUiPrimitives.setRgb(scratchColor, p.colorRgb, t)
            shapes.circle(p.x, p.y, p.size * (0.4f + 0.6f * t), 8)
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
            // Fill slots closest to bunker first so breach pressure visibly approaches the center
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

    private fun drawTransportChopper(
        shapes: ShapeRenderer,
        c: com.happypuppy.games.paratrooper.tactical.sim.ChopperEntity,
    ) {
        val dir = if (c.vx >= 0f) 1f else -1f
        val hullColor = if (c.hitFlash > 0f) GameUiPalette.TEXT_PRIMARY else scratchColor.set(0.24f, 0.31f, 0.42f, 1f)

        // Landing skids underneath
        shapes.setColor(0.42f, 0.50f, 0.62f, 0.9f)
        shapes.rect(c.x - 16f, c.y - 13f, 32f, 2f)
        shapes.rect(c.x - 10f, c.y - 11f, 2f, 4f)
        shapes.rect(c.x + 8f, c.y - 11f, 2f, 4f)

        // Tail boom + vertical tail fin + spinning tail rotor
        shapes.setColor(0.20f, 0.26f, 0.36f, 1f)
        shapes.rect(c.x - dir * 34f, c.y + 1f, dir * 18f, 4.5f)
        shapes.triangle(
            c.x - dir * 32f, c.y + 3f,
            c.x - dir * 37f, c.y + 12f,
            c.x - dir * 28f, c.y + 5f,
        )
        val tailSpin = 2.5f + 3.5f * abs(sin(c.rotorPhase * 1.4f))
        shapes.color = GameUiPalette.TEXT_SECONDARY
        shapes.rect(c.x - dir * 35.5f, c.y + 6f - tailSpin, 2f, tailSpin * 2f)

        // Main angular fuselage + tapered nose
        shapes.color = hullColor
        shapes.rect(c.x - 18f, c.y - 7f, 36f, 15f)
        shapes.triangle(
            c.x + dir * 18f, c.y - 7f,
            c.x + dir * 27f, c.y - 4f,
            c.x + dir * 18f, c.y + 7f,
        )
        shapes.triangle(
            c.x - dir * 18f, c.y - 7f,
            c.x - dir * 23f, c.y + 2f,
            c.x - dir * 18f, c.y + 7f,
        )

        // Glowing cyan cockpit windshield
        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.triangle(
            c.x + dir * 8f, c.y - 1f,
            c.x + dir * 22f, c.y - 2f,
            c.x + dir * 14f, c.y + 5f,
        )
        // Side cargo stripe
        shapes.setColor(0.133f, 0.827f, 0.933f, 0.55f)
        shapes.rect(c.x - 12f, c.y - 3f, 16f, 3f)

        // Rotor mast + spinning main rotor blades
        shapes.color = GameUiPalette.TEXT_SECONDARY
        shapes.rect(c.x - 2f, c.y + 8f, 4f, 5f)
        val rotorHalfW = 10f + 24f * abs(cos(c.rotorPhase))
        shapes.setColor(0.82f, 0.90f, 0.98f, 0.92f)
        shapes.rect(c.x - rotorHalfW, c.y + 13f, rotorHalfW * 2f, 2.5f)

        // 2 glowing HP pips above rotor
        for (p in 0 until c.maxHp) {
            val px = c.x - 7f + p * 14f
            val py = c.y + 21f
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

    private fun drawOverlayLines(
        shapes: ShapeRenderer,
        engine: TacticalEngine,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)

        // Shielded & Sapper halos + parachute shroud lines
        for (t in engine.trooperPool) {
            if (!t.active) continue
            if (t.hasShield) {
                shapes.setColor(0.133f, 0.827f, 0.933f, 0.92f)
                shapes.circle(t.x, t.y, 16f, 22)
            } else if (t.role == TrooperRole.SAPPER) {
                val pulse = if (reducedMotion) 0.85f else 0.55f + 0.45f * abs(sin(engine.elapsed * 12f))
                shapes.setColor(0.984f, 0.443f, 0.522f, pulse)
                shapes.circle(t.x, t.y, 14f, 18)
            }
            if (t.parachuteState == ParachuteState.OPEN && t.hasParachute) {
                val cy = t.y + TacticalEngine.PARACHUTE_Y_OFFSET - 2f
                shapes.setColor(0.68f, 0.78f, 0.88f, 0.85f)
                shapes.line(t.x - 14f, cy, t.x - 3f, t.y + 4f)
                shapes.line(t.x, cy, t.x, t.y + 5f)
                shapes.line(t.x + 14f, cy, t.x + 3f, t.y + 4f)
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

        // Expanding Flak Airburst concentric rings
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
}
