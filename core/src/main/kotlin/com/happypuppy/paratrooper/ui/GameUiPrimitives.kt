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

    /**
     * Clean vector speaker icon for the top-right Audio button (ShapeType.Filled).
     */
    fun drawSpeakerIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        soundEnabled: Boolean,
    ) {
        val iconColor = if (soundEnabled) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ACCENT_DANGER
        shapes.color = iconColor
        // Speaker body + cone
        shapes.rect(cx - 10f, cy - 4f, 5f, 8f)
        shapes.triangle(cx - 5f, cy - 4f, cx + 2f, cy - 9f, cx + 2f, cy + 9f)
        shapes.triangle(cx - 5f, cy - 4f, cx + 2f, cy + 9f, cx - 5f, cy + 4f)

        if (soundEnabled) {
            // 2 sound wave arcs (drawn as crisp short segments)
            shapes.color = GameUiPalette.ACCENT_PRIMARY
            drawMiniWaveArc(shapes, cx + 3f, cy, 5.5f, 2f)
            drawMiniWaveArc(shapes, cx + 3f, cy, 9.5f, 1.8f)
        } else {
            // Diagonal mute cross
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.rectLine(cx + 5f, cy - 5f, cx + 12f, cy + 5f, 2.2f)
            shapes.rectLine(cx + 5f, cy + 5f, cx + 12f, cy - 5f, 2.2f)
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
            shapes.rectLine(px, py, nx, ny, width)
            px = nx
            py = ny
        }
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
