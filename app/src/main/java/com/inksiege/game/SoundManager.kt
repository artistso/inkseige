package com.inksiege.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build

class SoundManager(context: Context) {
    
    private val soundPool: SoundPool
    private val soundIds = mutableMapOf<String, Int>()
    private var isMuted = false
    
    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        
        soundPool = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attributes)
                .build()
        } else {
            @Suppress("DEPRECATION")
            SoundPool(8, android.media.Stream.STREAM_MUSIC, 0)
        }
        
        // Load placeholder sounds - in production, load actual sound files
        // soundIds["shoot"] = soundPool.load(context, R.raw.shoot, 1)
        // soundIds["explosion"] = soundPool.load(context, R.raw.explosion, 1)
        // soundIds["powerup"] = soundPool.load(context, R.raw.powerup, 1)
        // soundIds["hit"] = soundPool.load(context, R.raw.hit, 1)
    }
    
    fun playSound(soundName: String, volume: Float = 1.0f, pitch: Float = 1.0f) {
        if (isMuted) return
        soundIds[soundName]?.let { soundId ->
            soundPool.play(soundId, volume, volume, 1, 0, pitch)
        }
    }
    
    fun mute() {
        isMuted = true
        soundPool.autoPause()
    }
    
    fun unmute() {
        isMuted = false
        soundPool.autoResume()
    }
    
    fun release() {
        soundPool.release()
    }
}
