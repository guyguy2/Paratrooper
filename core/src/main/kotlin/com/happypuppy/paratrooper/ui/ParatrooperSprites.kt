package com.happypuppy.paratrooper.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable

/**
 * Loads and owns all 16-bit SNES/Neo-Geo textures and horizontal sprite-strip
 * animations under assets/sprites/.
 */
class ParatrooperSprites : Disposable {
    private val ownedTextures = ArrayList<Texture>(24)

    val bgNightCity: Texture? = loadLinear("sprites/bg_night_city.png")
    val bunkerBase: Texture? = loadLinear("sprites/bunker_base.png")
    val turretCannon: Texture? = loadLinear("sprites/turret_cannon.png")
    val chopperHull: Texture? = loadLinear("sprites/chopper_hull.png")
    val diveJet: Texture? = loadLinear("sprites/dive_jet.png")
    val trooperStandard: Texture? = loadLinear("sprites/trooper_standard.png")
    val trooperFalling: Texture? = loadLinear("sprites/trooper_falling.png")
    val trooperLanded: Texture? = loadLinear("sprites/trooper_landed.png")
    val trooperSapper: Texture? = loadLinear("sprites/trooper_sapper.png")
    val chuteStandard: Texture? = loadLinear("sprites/chute_standard.png")
    val chuteSapper: Texture? = loadLinear("sprites/chute_sapper.png")
    val bunkerBomb: Texture? = loadLinear("sprites/bunker_bomb.png")

    val explosionAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_explosion_strip.png",
        frameW = 48,
        frameH = 48,
        frameDuration = 0.065f,
        playMode = Animation.PlayMode.NORMAL,
    )
    val flakAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_flak_strip.png",
        frameW = 64,
        frameH = 64,
        frameDuration = 0.072f,
        playMode = Animation.PlayMode.NORMAL,
    )
    val muzzleAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_muzzle_strip.png",
        frameW = 32,
        frameH = 32,
        frameDuration = 0.045f,
        playMode = Animation.PlayMode.NORMAL,
    )
    val chutePopAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_chute_pop_strip.png",
        frameW = 40,
        frameH = 40,
        frameDuration = 0.065f,
        playMode = Animation.PlayMode.NORMAL,
    )
    val afterburnerAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_afterburner_strip.png",
        frameW = 24,
        frameH = 16,
        frameDuration = 0.055f,
        playMode = Animation.PlayMode.LOOP,
    )
    val shieldAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_shield_strip.png",
        frameW = 40,
        frameH = 40,
        frameDuration = 0.12f,
        playMode = Animation.PlayMode.LOOP,
    )
    val rotorAnim: Animation<TextureRegion>? = loadStrip(
        path = "sprites/fx_rotor_strip.png",
        frameW = 64,
        frameH = 12,
        frameDuration = 0.035f,
        playMode = Animation.PlayMode.LOOP,
    )

    private fun loadLinear(path: String): Texture? {
        val file = Gdx.files.internal(path)
        if (!file.exists()) return null
        return Texture(file).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            ownedTextures.add(this)
        }
    }

    private fun loadStrip(
        path: String,
        frameW: Int,
        frameH: Int,
        frameDuration: Float,
        playMode: Animation.PlayMode,
    ): Animation<TextureRegion>? {
        val file = Gdx.files.internal(path)
        if (!file.exists()) return null
        val tex = Texture(file).apply {
            setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
            ownedTextures.add(this)
        }
        val grid = TextureRegion.split(tex, frameW, frameH)
        if (grid.isEmpty() || grid[0].isEmpty()) return null
        val frames = com.badlogic.gdx.utils.Array<TextureRegion>(grid[0].size)
        for (region in grid[0]) {
            frames.add(region)
        }
        return Animation(frameDuration, frames, playMode)
    }

    override fun dispose() {
        for (i in 0 until ownedTextures.size) {
            ownedTextures[i].dispose()
        }
        ownedTextures.clear()
    }

    companion object {
        val REQUIRED_ASSETS = listOf(
            "sprites/bg_night_city.png",
            "sprites/bunker_base.png",
            "sprites/turret_cannon.png",
            "sprites/chopper_hull.png",
            "sprites/dive_jet.png",
            "sprites/trooper_standard.png",
            "sprites/trooper_falling.png",
            "sprites/trooper_landed.png",
            "sprites/trooper_sapper.png",
            "sprites/chute_standard.png",
            "sprites/chute_sapper.png",
            "sprites/bunker_bomb.png",
            "sprites/fx_explosion_strip.png",
            "sprites/fx_flak_strip.png",
            "sprites/fx_muzzle_strip.png",
            "sprites/fx_chute_pop_strip.png",
            "sprites/fx_afterburner_strip.png",
            "sprites/fx_shield_strip.png",
            "sprites/fx_rotor_strip.png",
        )
    }
}
