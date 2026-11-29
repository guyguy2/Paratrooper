package com.happypuppy.games.paratrooper.tactical.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.games.paratrooper.tactical.sim.GameSettingsSnapshot
import kotlin.random.Random

/**
 * Cooldown-throttled SFX, music playback, Preferences persistence, haptics,
 * and reduced-motion camera shake.
 */
class GamePreferencesStore(prefName: String = "paratrooper_v3_tactical_prefs") {
    private val prefs: Preferences = Gdx.app.getPreferences(prefName)

    fun load(): GameSettingsSnapshot = GameSettingsSnapshot(
        highScore = prefs.getInteger("high_score", 0),
        soundEnabled = prefs.getBoolean("sound_enabled", true),
        musicEnabled = prefs.getBoolean("music_enabled", true),
        hapticsEnabled = prefs.getBoolean("haptics_enabled", true),
        reducedMotion = prefs.getBoolean("reduced_motion", false),
        showFps = prefs.getBoolean("show_fps", false),
        difficulty = prefs.getString("difficulty", "normal"),
    )

    fun save(snapshot: GameSettingsSnapshot) {
        prefs.putInteger("high_score", snapshot.highScore)
        prefs.putBoolean("sound_enabled", snapshot.soundEnabled)
        prefs.putBoolean("music_enabled", snapshot.musicEnabled)
        prefs.putBoolean("haptics_enabled", snapshot.hapticsEnabled)
        prefs.putBoolean("reduced_motion", snapshot.reducedMotion)
        prefs.putBoolean("show_fps", snapshot.showFps)
        prefs.putString("difficulty", snapshot.difficulty)
        prefs.flush()
    }
}

class AudioAndJuice(
    private val minRepeatMs: Long = 45L,
) : Disposable {
    var soundEnabled: Boolean = true
    var musicEnabled: Boolean = true
    var hapticsEnabled: Boolean = true
    var reducedMotion: Boolean = false

    private val sounds = mutableMapOf<String, Sound>()
    private val lastPlayedMs = mutableMapOf<String, Long>()
    private var music: Music? = null

    private var loopSoundKey: String? = null
    private var loopStreamId: Long = -1L

    private var trauma: Float = 0f

    fun registerSound(key: String, internalPath: String) {
        if (Gdx.files.internal(internalPath).exists()) {
            sounds[key] = Gdx.audio.newSound(Gdx.files.internal(internalPath))
        }
    }

    fun registerMusic(internalPath: String) {
        if (Gdx.files.internal(internalPath).exists()) {
            music?.dispose()
            music = Gdx.audio.newMusic(Gdx.files.internal(internalPath)).apply {
                isLooping = true
                volume = 0.45f
            }
        }
    }

    fun playSfx(key: String, volume: Float = 1f, pitchJitter: Float = 0f) {
        if (!soundEnabled) return
        val sfx = sounds[key] ?: return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[key] ?: 0L
        if (now - prev < minRepeatMs) return
        lastPlayedMs[key] = now

        val pitch = if (pitchJitter > 0f) 1f + (Random.nextFloat() * 2f - 1f) * pitchJitter else 1f
        sfx.play(volume, pitch.coerceIn(0.5f, 2f), 0f)
    }

    fun setLoopActive(key: String, active: Boolean, volume: Float = 0.65f, pitch: Float = 1f) {
        if (!active || !soundEnabled) {
            stopLoop()
            return
        }
        val sfx = sounds[key] ?: return
        if (loopSoundKey == key && loopStreamId != -1L) {
            sfx.setPitch(loopStreamId, pitch.coerceIn(0.5f, 2f))
            sfx.setVolume(loopStreamId, volume)
            return
        }
        stopLoop()
        loopSoundKey = key
        loopStreamId = sfx.loop(volume, pitch.coerceIn(0.5f, 2f), 0f)
    }

    fun stopLoop() {
        val key = loopSoundKey
        if (key != null && loopStreamId != -1L) {
            sounds[key]?.stop(loopStreamId)
        }
        loopSoundKey = null
        loopStreamId = -1L
    }

    fun syncMusicPlayback(shouldPlay: Boolean) {
        val track = music ?: return
        if (musicEnabled && shouldPlay) {
            if (!track.isPlaying) track.play()
        } else if (track.isPlaying) {
            track.pause()
        }
    }

    fun hapticTap(durationMs: Int = 18) {
        if (hapticsEnabled) {
            runCatching { Gdx.input.vibrate(durationMs) }
        }
    }

    fun addTrauma(amount: Float) {
        if (reducedMotion) return
        trauma = (trauma + amount).coerceIn(0f, 1f)
    }

    fun stepShake(dt: Float, maxOffset: Float = 12f): Pair<Float, Float> {
        if (reducedMotion || trauma <= 0f) {
            trauma = 0f
            return 0f to 0f
        }
        trauma = (trauma - 2.6f * dt.coerceAtMost(0.05f)).coerceAtLeast(0f)
        val mag = trauma * trauma * maxOffset
        return ((Random.nextFloat() * 2f - 1f) * mag) to ((Random.nextFloat() * 2f - 1f) * mag)
    }

    override fun dispose() {
        stopLoop()
        sounds.values.forEach { it.dispose() }
        sounds.clear()
        music?.dispose()
        music = null
    }
}
