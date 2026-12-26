package com.happypuppy.paratrooper.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * HappyPuppyApps Option A dark-first UI primitives for libGDX (Y-up world coords).
 * Uses non-overlapping quarter-arc rounded rects (zero translucent corner blemishes),
 * restores GL_BLEND after SpriteBatch passes, and maps logical font scales cleanly
 * to the baked 36px hi-res BMFont atlas.
 */
object GameUiPalette {
    val BG_CANVAS: Color = colorFromHex(TacticalUiTokens.BG_CANVAS_HEX, 1f)
    val SURFACE_HUD: Color = colorFromHex(TacticalUiTokens.SURFACE_HUD_HEX, 0.96f)
    val SURFACE_CARD: Color = colorFromHex(TacticalUiTokens.SURFACE_CARD_HEX, 1f)
    val SURFACE_CONTAINER_LOW: Color = colorFromHex(TacticalUiTokens.SURFACE_CONTAINER_LOW_HEX, 1f)
    val SURFACE_ELEVATED: Color = colorFromHex(TacticalUiTokens.SURFACE_ELEVATED_HEX, 1f)
    val BORDER_SUBTLE: Color = colorFromHex(TacticalUiTokens.BORDER_SUBTLE_HEX, 1f)
    val SCRIM_MODAL: Color = Color(0.024f, 0.039f, 0.078f, 0.76f)

    val TEXT_PRIMARY: Color = colorFromHex(TacticalUiTokens.TEXT_PRIMARY_HEX, 1f)
    val TEXT_SECONDARY: Color = colorFromHex(TacticalUiTokens.TEXT_SECONDARY_HEX, 1f)

    val ACCENT_PRIMARY: Color = colorFromHex(TacticalUiTokens.ACCENT_PRIMARY_HEX, 1f)
    val ACCENT_WARN: Color = colorFromHex(TacticalUiTokens.ACCENT_WARN_HEX, 1f)
    val ACCENT_DANGER: Color = colorFromHex(TacticalUiTokens.ACCENT_DANGER_HEX, 1f)
    val ACCENT_SUCCESS: Color = colorFromHex(TacticalUiTokens.ACCENT_SUCCESS_HEX, 1f)
    val DARK_INK: Color = colorFromHex(TacticalUiTokens.DARK_INK_HEX, 1f)

    private fun colorFromHex(hex: Int, alpha: Float): Color = Color(
        ((hex shr 16) and 0xFF) / 255f,
        ((hex shr 8) and 0xFF) / 255f,
        (hex and 0xFF) / 255f,
        alpha,
    )
}

data class HitRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h
}

object GameUiPrimitives {
    /**
     * Scales logical text sizes (1.0 = body ~15.5u) onto the baked 36px BMFont atlas
     * so every size downsamples crisply with zero upscaling blur.
     */
    var fontUnitScale: Float = 0.43f

    /**
     * Always call before ShapeRenderer passes that use translucent colors,
     * because SpriteBatch.end() disables GL_BLEND.
     */
    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun setRgb(out: Color, rgb: Int, alpha: Float = 1f): Color {
        out.set(
            ((rgb shr 16) and 0xFF) / 255f,
            ((rgb shr 8) and 0xFF) / 255f,
            (rgb and 0xFF) / 255f,
            alpha,
        )
        return out
    }

    /**
     * Draws a rounded rectangle with strictly non-overlapping center/edge quads and
     * 4 quarter-arc corner fans so translucent colors never double-blend at corners.
     */
    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        val r = radius.coerceIn(0f, minOf(w, h) * 0.5f)
        shapes.color = color
        if (r <= 0.5f) {
            shapes.rect(x, y, w, h)
            return
        }
        // Non-overlapping interior strips: center tall rect + left/right side bands
        shapes.rect(x + r, y, w - 2f * r, h)
        shapes.rect(x, y + r, r, h - 2f * r)
        shapes.rect(x + w - r, y + r, r, h - 2f * r)

        // 4 non-overlapping quarter-circle corner fans
        shapes.arc(x + r, y + r, r, 180f, 90f, 12)
        shapes.arc(x + w - r, y + r, r, 270f, 90f, 12)
        shapes.arc(x + w - r, y + h - r, r, 0f, 90f, 12)
        shapes.arc(x + r, y + h - r, r, 90f, 90f, 12)
    }

    /**
     * Draws a crisp rounded-rectangle border using two concentric filled passes
     * (caller must be in ShapeType.Filled).
     */
    fun drawOutlinedRoundedRect(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        borderWidth: Float,
        borderColor: Color,
        fillColor: Color,
    ) {
        drawRoundedRectFilled(shapes, x, y, w, h, radius, borderColor)
        val innerR = (radius - borderWidth).coerceAtLeast(0f)
        drawRoundedRectFilled(
            shapes,
            x + borderWidth,
            y + borderWidth,
            w - 2f * borderWidth,
            h - 2f * borderWidth,
            innerR,
            fillColor,
        )
    }

    fun drawModalBackdropAndCard(
        shapes: ShapeRenderer,
        worldW: Float,
        visibleBottomY: Float,
        visibleTopY: Float,
        card: HitRect,
        accentBorder: Color = GameUiPalette.ACCENT_PRIMARY,
        visibleLeftX: Float = 0f,
    ) {
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(visibleLeftX, visibleBottomY, worldW - visibleLeftX * 2f, visibleTopY - visibleBottomY)
        drawOutlinedRoundedRect(
            shapes = shapes,
            x = card.x - 1.5f,
            y = card.y - 1.5f,
            w = card.w + 3f,
            h = card.h + 3f,
            radius = TacticalUiTokens.RADIUS_LG + 1.5f,
            borderWidth = 1.5f,
            borderColor = accentBorder,
            fillColor = GameUiPalette.SURFACE_CARD,
        )
        shapes.end()
    }

    fun drawButtonFilled(
        shapes: ShapeRenderer,
        rect: HitRect,
        bg: Color,
        radius: Float = TacticalUiTokens.RADIUS_MD,
    ) {
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, bg)
    }

    /**
     * Tactile pill toggle switch (non-color-only state cue: thumb slides left/right + track fills).
     */
    fun drawToggleSwitch(
        shapes: ShapeRenderer,
        centerX: Float,
        centerY: Float,
        enabled: Boolean,
        accent: Color = GameUiPalette.ACCENT_SUCCESS,
    ) {
        val w = 48f
        val h = 26f
        val x = centerX - w * 0.5f
        val y = centerY - h * 0.5f
        val trackFill = if (enabled) accent else GameUiPalette.BG_CANVAS
        val trackBorder = if (enabled) accent else GameUiPalette.BORDER_SUBTLE
        drawOutlinedRoundedRect(shapes, x, y, w, h, h * 0.5f, 1.5f, trackBorder, trackFill)

        val thumbX = if (enabled) x + w - h * 0.5f else x + h * 0.5f
        val thumbR = if (enabled) 9.5f else 8f
        shapes.color = if (enabled) GameUiPalette.DARK_INK else GameUiPalette.TEXT_SECONDARY
        shapes.circle(thumbX, centerY, thumbR, 16)
    }

    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed 8-tooth gear / flak-ray unit vectors (zero per-frame trig)
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    // Precomputed 4-quadrant broken reticle arc vectors (4 arcs x 5 vertices, zero per-frame trig)
    private const val FLAK_ARC_STEPS = 4
    private const val FLAK_ARC_VERTS = FLAK_ARC_STEPS + 1
    private val FLAK_ARC_COS = FloatArray(4 * FLAK_ARC_VERTS) { idx ->
        val quad = idx / FLAK_ARC_VERTS
        val step = idx % FLAK_ARC_VERTS
        val deg = quad * 90.0 + 18.0 + step * (54.0 / FLAK_ARC_STEPS)
        cos(deg * PI / 180.0).toFloat()
    }
    private val FLAK_ARC_SIN = FloatArray(4 * FLAK_ARC_VERTS) { idx ->
        val quad = idx / FLAK_ARC_VERTS
        val step = idx % FLAK_ARC_VERTS
        val deg = quad * 90.0 + 18.0 + step * (54.0 / FLAK_ARC_STEPS)
        sin(deg * PI / 180.0).toFloat()
    }

    /**
     * Clean vector speaker icon for HUD and Settings Audio rows (ShapeType.Filled).
     */
    fun drawSpeakerIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        soundEnabled: Boolean,
        scale: Float = 1f,
        mutedSlashFull: Boolean = false,
    ) {
        val iconColor = if (soundEnabled) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ACCENT_DANGER
        shapes.color = iconColor
        // Speaker body + cone
        shapes.rect(cx - 10f * scale, cy - 4f * scale, 5f * scale, 8f * scale)
        shapes.triangle(
            cx - 5f * scale, cy - 4f * scale,
            cx + 2f * scale, cy - 9f * scale,
            cx + 2f * scale, cy + 9f * scale,
        )
        shapes.triangle(
            cx - 5f * scale, cy - 4f * scale,
            cx + 2f * scale, cy + 9f * scale,
            cx - 5f * scale, cy + 4f * scale,
        )

        if (soundEnabled) {
            shapes.color = GameUiPalette.ACCENT_PRIMARY
            drawMiniWaveArc(shapes, cx + 3f * scale, cy, 5.5f * scale, 2f * scale)
            drawMiniWaveArc(shapes, cx + 3f * scale, cy, 9.5f * scale, 1.8f * scale)
        } else {
            shapes.color = GameUiPalette.ACCENT_DANGER
            if (mutedSlashFull) {
                drawThickLine(shapes, cx - 10f * scale, cy - 9f * scale, cx + 11f * scale, cy + 9f * scale, 2.4f * scale)
            } else {
                drawThickLine(shapes, cx + 5f * scale, cy - 5f * scale, cx + 12f * scale, cy + 5f * scale, 2.2f * scale)
                drawThickLine(shapes, cx + 5f * scale, cy + 5f * scale, cx + 12f * scale, cy - 5f * scale, 2.2f * scale)
            }
        }
    }

    private fun drawMiniWaveArc(shapes: ShapeRenderer, cx: Float, cy: Float, r: Float, width: Float) {
        val steps = 6
        val start = (-48.0 * PI / 180.0).toFloat()
        val end = (48.0 * PI / 180.0).toFloat()
        var px = cx + cos(start) * r
        var py = cy + sin(start) * r
        for (i in 1..steps) {
            val a = start + (end - start) * (i.toFloat() / steps)
            val nx = cx + cos(a) * r
            val ny = cy + sin(a) * r
            drawThickLine(shapes, px, py, nx, ny, width)
            px = nx
            py = ny
        }
    }

    fun drawCloseIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val d = 7.6f * scale
        val thick = 3.0f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawSettingsGearIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val innerR = 7.2f * scale
        val outerR = 12.2f * scale
        val halfW = 2.3f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 8.9f * scale, 20)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.1f * scale, 16)
    }

    fun drawRestartIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val rMid = 9.8f * scale
        val halfThick = 2.0f * scale
        shapes.color = color
        drawArcStroke(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = -20f, endDeg = -310f, segments = 20)
        drawClockwiseArrowhead(
            shapes = shapes,
            cx = cx,
            cy = cy,
            rMid = rMid,
            angleDeg = 50f,
            tipLen = 6.6f * scale,
            backLen = 1.6f * scale,
            barbHalfW = 5.4f * scale,
        )
    }

    fun drawHomeIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.triangle(
            cx - 12.8f * scale, cy + 0.6f * scale,
            cx + 12.8f * scale, cy + 0.6f * scale,
            cx, cy + 11.4f * scale,
        )
        drawRoundedRectFilled(
            shapes,
            cx - 9.0f * scale,
            cy - 10.6f * scale,
            18.0f * scale,
            12.2f * scale,
            1.8f * scale,
            color,
        )
        drawRoundedRectFilled(
            shapes,
            cx - 3.0f * scale,
            cy - 10.8f * scale,
            6.0f * scale,
            7.4f * scale,
            1.2f * scale,
            bgCutout,
        )
    }

    fun drawHapticsIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        shapes.color = color
        if (!muted) {
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            drawThickLine(shapes, cx - 9.2f * scale, cy - 8.0f * scale, cx + 9.2f * scale, cy + 8.0f * scale, 2.3f * scale)
        }
    }

    fun drawMotionIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        reduced: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
            drawThickLine(shapes, cx - 9.0f * scale, cy - 7.8f * scale, cx + 9.0f * scale, cy + 7.8f * scale, 2.2f * scale)
        }
    }

    fun drawFpsGaugeIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        active: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        drawArcStroke(shapes, cx, cy - 2.4f * scale, 6.8f * scale, 9.2f * scale, startDeg = 180f, endDeg = 0f, segments = 14)
        // Needle pointing high-right when active, low-left when off
        val tipX = if (active) cx + 5.2f * scale else cx - 4.8f * scale
        val tipY = if (active) cy + 3.2f * scale else cy + 2.8f * scale
        drawThickLine(shapes, cx, cy - 2.4f * scale, tipX, tipY, 2.2f * scale)
        shapes.circle(cx, cy - 2.4f * scale, 2.1f * scale, 10)
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        var prevRad = startDeg * DEG_TO_RAD
        var prevCos = cos(prevRad)
        var prevSin = sin(prevRad)
        for (i in 1..segments) {
            val nextRad = (startDeg + step * i) * DEG_TO_RAD
            val nextCos = cos(nextRad)
            val nextSin = sin(nextRad)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }

    /**
     * Clean vector Pause (||) or Resume (play triangle) icon (ShapeType.Filled).
     */
    fun drawPauseIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        isPaused: Boolean,
    ) {
        if (isPaused) {
            shapes.color = GameUiPalette.ACCENT_SUCCESS
            shapes.triangle(cx - 6f, cy - 8f, cx - 6f, cy + 8f, cx + 8f, cy)
        } else {
            shapes.color = GameUiPalette.TEXT_PRIMARY
            shapes.rect(cx - 6.5f, cy - 8f, 4.5f, 16f)
            shapes.rect(cx + 2f, cy - 8f, 4.5f, 16f)
        }
    }

    fun drawChevronRightIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color) {
        shapes.color = color
        shapes.triangle(
            cx + 5f, cy,
            cx - 4f, cy + 7f,
            cx - 4f, cy - 7f,
        )
    }

    fun drawStarIcon(shapes: ShapeRenderer, cx: Float, cy: Float, outerRadius: Float, color: Color) {
        shapes.color = color
        val innerRadius = outerRadius * 0.44f
        val step = (PI / 5.0).toFloat()
        val startAngle = (PI / 2.0).toFloat()
        for (i in 0 until 5) {
            val outerAngle = startAngle + i * 2f * step
            val leftInnerAngle = outerAngle - step
            val rightInnerAngle = outerAngle + step
            val ox = cx + cos(outerAngle) * outerRadius
            val oy = cy + sin(outerAngle) * outerRadius
            val lx = cx + cos(leftInnerAngle) * innerRadius
            val ly = cy + sin(leftInnerAngle) * innerRadius
            val rx = cx + cos(rightInnerAngle) * innerRadius
            val ry = cy + sin(rightInnerAngle) * innerRadius
            shapes.triangle(cx, cy, lx, ly, ox, oy)
            shapes.triangle(cx, cy, ox, oy, rx, ry)
        }
    }

    /**
     * Zero-allocation flak airburst / starburst-reticle vector icon (ShapeType.Filled).
     * Uses precomputed trig tables only (zero per-frame cos/sin or heap allocations).
     */
    fun drawFlakBurstIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        coreColor: Color,
        scale: Float = 1f,
        showReticle: Boolean = true,
    ) {
        shapes.color = color
        val innerR = 3.8f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val isCardinal = (i and 1) == 0
            val outerR = (if (isCardinal) 16.0f else 12.2f) * scale
            val halfW = (if (isCardinal) 2.9f else 2.3f) * scale
            val bx = cx + ux * innerR
            val by = cy + uy * innerR
            val px = -uy * halfW
            val py = ux * halfW
            shapes.triangle(
                bx - px, by - py,
                bx + px, by + py,
                cx + ux * outerR, cy + uy * outerR,
            )
        }

        if (showReticle) {
            val rIn = 18.2f * scale
            val rOut = 20.2f * scale
            for (quad in 0 until 4) {
                val base = quad * FLAK_ARC_VERTS
                for (step in 0 until FLAK_ARC_STEPS) {
                    val i0 = base + step
                    val i1 = i0 + 1
                    drawQuad(
                        shapes,
                        cx + FLAK_ARC_COS[i0] * rIn, cy + FLAK_ARC_SIN[i0] * rIn,
                        cx + FLAK_ARC_COS[i0] * rOut, cy + FLAK_ARC_SIN[i0] * rOut,
                        cx + FLAK_ARC_COS[i1] * rOut, cy + FLAK_ARC_SIN[i1] * rOut,
                        cx + FLAK_ARC_COS[i1] * rIn, cy + FLAK_ARC_SIN[i1] * rIn,
                    )
                }
            }
        }

        shapes.circle(cx, cy, 6.0f * scale, 16)
        shapes.color = coreColor
        shapes.circle(cx, cy, 2.5f * scale, 12)
    }

    /**
     * Zero-allocation double-chevron rapid-fire vector icon (ShapeType.Filled).
     */
    fun drawRapidFireIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val thick = 2.6f * scale
        val halfH = 6.8f * scale
        val tipDx = 5.4f * scale
        // Left chevron
        val lx = cx - 5.2f * scale
        drawThickLine(shapes, lx - tipDx * 0.4f, cy + halfH, lx + tipDx * 0.6f, cy, thick)
        drawThickLine(shapes, lx - tipDx * 0.4f, cy - halfH, lx + tipDx * 0.6f, cy, thick)
        // Right chevron
        val rx = cx + 2.8f * scale
        drawThickLine(shapes, rx - tipDx * 0.4f, cy + halfH, rx + tipDx * 0.6f, cy, thick)
        drawThickLine(shapes, rx - tipDx * 0.4f, cy - halfH, rx + tipDx * 0.6f, cy, thick)
    }

    /**
     * Zero-allocation tactical bunker shield + repair cross icon (ShapeType.Filled).
     */
    fun drawBunkerShieldIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        cutoutColor: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val halfW = 8.4f * scale
        // Shield upper body + pointed base
        drawRoundedRectFilled(shapes, cx - halfW, cy - 1.2f * scale, halfW * 2f, 10.6f * scale, 2.0f * scale, color)
        shapes.triangle(
            cx - halfW, cy - 0.6f * scale,
            cx + halfW, cy - 0.6f * scale,
            cx, cy - 10.2f * scale,
        )
        // Repair cross cutout
        shapes.color = cutoutColor
        val barT = 2.8f * scale
        val barL = 9.0f * scale
        val crossCy = cy + 0.8f * scale
        shapes.rect(cx - barL * 0.5f, crossCy - barT * 0.5f, barL, barT)
        shapes.rect(cx - barT * 0.5f, crossCy - barL * 0.5f, barT, barL)
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale * fontUnitScale)
        font.color = color
        layout.setText(font, text)
        // Compensate for the ascent headroom above capital letters inside the 36px BMFont cell
        val capAscentLift = 4.2f * scale
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f + capAscentLift)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        x: Float,
        y: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale * fontUnitScale)
        font.color = color
        font.draw(batch, text, x, y)
    }

    fun drawLeftCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        x: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale * fontUnitScale)
        font.color = color
        layout.setText(font, text)
        val capAscentLift = 4.2f * scale
        font.draw(batch, layout, x, centerY + layout.height * 0.5f + capAscentLift)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        y: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale * fontUnitScale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, rightX - layout.width, y)
    }

    fun drawRightCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale * fontUnitScale)
        font.color = color
        layout.setText(font, text)
        val capAscentLift = 4.2f * scale
        font.draw(batch, layout, rightX - layout.width, centerY + layout.height * 0.5f + capAscentLift)
    }
}
