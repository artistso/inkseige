package com.inksiege.game

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Procedural sound synthesizer - generates sounds without audio files
 */
object SynthAudio {
    
    private var audioTrack: AudioTrack? = null
    private val sampleRate = 44100
    
    fun init() {
        val bufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_GAME)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }
    
    fun playShoot() {
        Thread {
            audioTrack?.play()
            val duration = 0.1f
            val samples = (sampleRate * duration).toInt()
            val data = ShortArray(samples)
            
            for (i in 0 until samples) {
                val t = i.toFloat() / sampleRate
                val envelope = 1.0f - (i.toFloat() / samples)
                val frequency = 800f - (t * 2000f)
                val sample = (sin(2 * PI * frequency * t) * envelope * 0.3f).toShort()
                data[i] = sample
            }
            
            audioTrack?.write(data, 0, data.size)
            Thread.sleep((duration * 1000).toLong())
        }.start()
    }
    
    fun playExplosion() {
        Thread {
            audioTrack?.play()
            val duration = 0.5f
            val samples = (sampleRate * duration).toInt()
            val data = ShortArray(samples)
            
            for (i in 0 until samples) {
                val t = i.toFloat() / sampleRate
                val envelope = 1.0f - (i.toFloat() / samples)
                val noise = (Math.random() * 2 - 1).toFloat()
                val lowFreq = sin(2 * PI * 80f * t) * 0.5f
                val sample = ((noise * 0.5f + lowFreq) * envelope * 0.6f).toShort()
                data[i] = sample
            }
            
            audioTrack?.write(data, 0, data.size)
            Thread.sleep((duration * 1000).toLong())
        }.start()
    }
    
    fun playPowerUp() {
        Thread {
            audioTrack?.play()
            val duration = 0.3f
            val samples = (sampleRate * duration).toInt()
            val data = ShortArray(samples)
            
            for (i in 0 until samples) {
                val t = i.toFloat() / sampleRate
                val envelope = 1.0f - (i.toFloat() / samples)
                val frequency = 400f + (t * 800f)
                val sample = (sin(2 * PI * frequency * t) * envelope * 0.4f).toShort()
                data[i] = sample
            }
            
            audioTrack?.write(data, 0, data.size)
            Thread.sleep((duration * 1000).toLong())
        }.start()
    }
    
    fun playHit() {
        Thread {
            audioTrack?.play()
            val duration = 0.15f
            val samples = (sampleRate * duration).toInt()
            val data = ShortArray(samples)
            
            for (i in 0 until samples) {
                val t = i.toFloat() / sampleRate
                val envelope = 1.0f - (i.toFloat() / samples)
                val frequency = 300f - (t * 100f)
                val sample = (sin(2 * PI * frequency * t) * envelope * 0.4f).toShort()
                data[i] = sample
            }
            
            audioTrack?.write(data, 0, data.size)
            Thread.sleep((duration * 1000).toLong())
        }.start()
    }
    
    fun release() {
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
    }
}
