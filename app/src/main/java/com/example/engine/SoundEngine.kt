package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real-time procedural stereo synthwave + hover-turbine audio engine.
 * Adapts musical scale, tempo, percussion, and ambient bed dynamically to the active biome
 * (City / Mountain / Jungle / Desert) and smoothly pitches the hover engine from 150 -> 300 km/h.
 */
class SoundEngine(
    private val settingsRef: AtomicReference<RenderSettings>,
) {
    @Volatile
    private var speedNorm = 0f

    private val running = AtomicBoolean(false)
    private var worker: Thread? = null

    fun updateSpeed(norm: Float) {
        speedNorm = norm.coerceIn(0f, 1f)
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        worker = Thread({ runAudioLoop() }, "SippuAudioEngine").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    fun stop() {
        running.set(false)
        worker?.interrupt()
        worker = null
    }

    private fun runAudioLoop() {
        val sampleRate = 22050
        val chunkFrames = 512
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(chunkFrames * 4 * 2)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBufBytes)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        val pcm = ShortArray(chunkFrames * 2)

        // Biome musical scales (MIDI note offsets)
        val cityBass = intArrayOf(38, 38, 41, 38, 34, 34, 36, 43) // D minor synthwave
        val cityArp = intArrayOf(62, 65, 69, 72, 69, 65, 64, 67)

        val mtnBass = intArrayOf(40, 40, 43, 45, 38, 38, 40, 43) // E minor airy alpine
        val mtnArp = intArrayOf(64, 71, 74, 76, 74, 67, 71, 79)

        val jngBass = intArrayOf(36, 36, 39, 41, 34, 34, 36, 39) // C minor rainforest pulse
        val jngArp = intArrayOf(60, 63, 67, 70, 67, 65, 63, 62)

        val dstBass = intArrayOf(38, 39, 38, 42, 38, 39, 43, 42) // D Phrygian dominant desert
        val dstArp = intArrayOf(62, 63, 66, 69, 70, 69, 66, 63)

        var phaseBass = 0.0
        var phaseArp = 0.0
        var phasePad1 = 0.0
        var phasePad2 = 0.0
        var phaseTurbine1 = 0.0
        var phaseTurbine2 = 0.0
        var noiseState = 1337
        var sampleIndex = 0L
        var envGain = 0f

        try {
            track.play()
            while (running.get()) {
                val s = settingsRef.get()
                val active = s.musicEnabled && s.isPlaying
                val targetGain = if (active) 1f else 0f

                val biome = s.biome
                val bpm = when (biome) {
                    WorldBiome.CITY -> 124.0 + speedNorm * 10.0
                    WorldBiome.MOUNTAIN -> 106.0 + speedNorm * 8.0
                    WorldBiome.JUNGLE -> 114.0 + speedNorm * 10.0
                    WorldBiome.DESERT -> 118.0 + speedNorm * 9.0
                }
                val secPerStep = 60.0 / bpm / 4.0 // 16th-note groove
                val framesPerStep = (secPerStep * sampleRate).coerceAtLeast(100.0)

                val bassScale = when (biome) {
                    WorldBiome.CITY -> cityBass
                    WorldBiome.MOUNTAIN -> mtnBass
                    WorldBiome.JUNGLE -> jngBass
                    WorldBiome.DESERT -> dstBass
                }
                val arpScale = when (biome) {
                    WorldBiome.CITY -> cityArp
                    WorldBiome.MOUNTAIN -> mtnArp
                    WorldBiome.JUNGLE -> jngArp
                    WorldBiome.DESERT -> dstArp
                }

                for (i in 0 until chunkFrames) {
                    envGain += (targetGain - envGain) * 0.0028f
                    if (envGain < 0.001f) {
                        pcm[i * 2] = 0
                        pcm[i * 2 + 1] = 0
                        sampleIndex++
                        continue
                    }

                    val stepF = sampleIndex / framesPerStep
                    val stepIdx = stepF.toInt()
                    val stepPos = (stepF - stepIdx).toFloat()
                    val barPos = stepIdx % 16

                    // Pseudo-random crisp noise for snare/hat/wind/rain textures
                    noiseState = noiseState * 1664525 + 1013904223
                    val white = ((noiseState ushr 16) and 0xFFFF) / 32768f - 1f

                    // 1) Punchy Kick Drum on beats 0, 4, 8, 12 (+ jungle syncopation)
                    val kickHit = (barPos % 4 == 0) ||
                        (biome == WorldBiome.JUNGLE && (barPos == 6 || barPos == 14))
                    val kick = if (kickHit) {
                        val kEnv = exp(-stepPos * 9.5f)
                        val kFreq = 46f + 135f * exp(-stepPos * 18f)
                        sin(stepPos * kFreq * 0.14f) * kEnv * 0.34f
                    } else 0f

                    // 2) Offbeat crisp hi-hat / shaker
                    val hatHit = (barPos % 2 == 1) || (biome == WorldBiome.JUNGLE && barPos % 4 == 2)
                    val hat = if (hatHit) {
                        val hEnv = exp(-stepPos * (if (biome == WorldBiome.CITY) 18f else 12f))
                        white * hEnv * (if (biome == WorldBiome.DESERT) 0.075f else 0.055f)
                    } else 0f

                    // 3) Driving Bassline
                    val bassMidi = bassScale[(stepIdx / 2) % bassScale.size]
                    val bassFreq = midiToFreq(bassMidi)
                    phaseBass = (phaseBass + bassFreq / sampleRate) % 1.0
                    val sawBass = (phaseBass * 2.0 - 1.0).toFloat()
                    val subBass = sin(phaseBass * 2.0 * PI).toFloat()
                    val bassEnv = (0.45f + 0.55f * exp(-stepPos * 4.5f))
                    val bassVol = when (biome) {
                        WorldBiome.CITY -> 0.19f
                        WorldBiome.MOUNTAIN -> 0.13f
                        WorldBiome.JUNGLE -> 0.17f
                        WorldBiome.DESERT -> 0.18f
                    }
                    val bass = (subBass * 0.65f + sawBass * 0.35f) * bassEnv * bassVol

                    // 4) Melodic Arpeggio Lead
                    val arpMidi = arpScale[stepIdx % arpScale.size]
                    val arpFreq = midiToFreq(arpMidi)
                    phaseArp = (phaseArp + arpFreq / sampleRate) % 1.0
                    val arpEnv = exp(-stepPos * (if (biome == WorldBiome.MOUNTAIN) 2.2f else 5.2f))
                    val arpWave = (sin(phaseArp * 2.0 * PI) * 0.72 +
                        sin(phaseArp * 4.0 * PI) * 0.28).toFloat()
                    val arpVol = when (biome) {
                        WorldBiome.CITY -> 0.11f
                        WorldBiome.MOUNTAIN -> 0.12f
                        WorldBiome.JUNGLE -> 0.095f
                        WorldBiome.DESERT -> 0.13f
                    }
                    val arp = arpWave * arpEnv * arpVol

                    // 5) Lush Stereo Ambient Pad Chord
                    val rootMidi = bassScale[(stepIdx / 16) % bassScale.size] + 12
                    val thirdOffset = if (biome == WorldBiome.DESERT) 4 else 3
                    val f1 = midiToFreq(rootMidi)
                    val f2 = midiToFreq(rootMidi + thirdOffset)
                    phasePad1 = (phasePad1 + f1 / sampleRate) % 1.0
                    phasePad2 = (phasePad2 + f2 / sampleRate) % 1.0
                    val padL = sin(phasePad1 * 2.0 * PI).toFloat() * 0.055f
                    val padR = sin(phasePad2 * 2.0 * PI).toFloat() * 0.055f

                    // 6) Biome Ambient Wind / Rain Bed
                    val windAmt = when (biome) {
                        WorldBiome.CITY -> 0.015f
                        WorldBiome.MOUNTAIN -> 0.032f
                        WorldBiome.JUNGLE -> 0.024f
                        WorldBiome.DESERT -> 0.030f
                    }
                    val ambL = white * windAmt * (0.65f + 0.35f * sin(sampleIndex * 0.00025).toFloat())
                    val ambR = white * windAmt * (0.65f + 0.35f * sin(sampleIndex * 0.00021 + 1.4).toFloat())

                    // 7) Futuristic Hover-Car Plasma Turbine Hum (scales smoothly 150 -> 300 km/h!)
                    val turbFreq = 68.0 + speedNorm * 112.0
                    phaseTurbine1 = (phaseTurbine1 + turbFreq / sampleRate) % 1.0
                    phaseTurbine2 = (phaseTurbine2 + (turbFreq * 1.995) / sampleRate) % 1.0
                    val turb = (sin(phaseTurbine1 * 2.0 * PI) * 0.55 +
                        sin(phaseTurbine2 * 2.0 * PI) * 0.45).toFloat() * (0.045f + speedNorm * 0.055f)

                    // Stereo ping-pong panning on arpeggio for cinematic width
                    val pan = 0.5f + 0.42f * sin(stepIdx * 0.9f)
                    val outL = (kick + bass + turb + hat * 0.9f + arp * (1f - pan) * 1.35f + padL + ambL) * envGain
                    val outR = (kick + bass + turb + hat * 1.1f + arp * pan * 1.35f + padR + ambR) * envGain

                    pcm[i * 2] = (outL.coerceIn(-0.96f, 0.96f) * 32767f).toInt().toShort()
                    pcm[i * 2 + 1] = (outR.coerceIn(-0.96f, 0.96f) * 32767f).toInt().toShort()
                    sampleIndex++
                }
                track.write(pcm, 0, pcm.size)
            }
        } catch (_: Throwable) {
            // Clean exit on stop/interrupt
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun midiToFreq(midi: Int): Double {
        return 440.0 * 2.0.pow((midi - 69.0) / 12.0)
    }
}
