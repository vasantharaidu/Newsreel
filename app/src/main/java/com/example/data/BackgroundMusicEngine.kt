package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates royalty-free procedural newsroom background music beds as real PCM/WAV audio
 * so creators can preview and mix music directly inside the app and into exported MP4s.
 */
object BackgroundMusicEngine {
    const val SAMPLE_RATE = 44100

    fun synthesizePcm(track: MusicTrack, durationMs: Long, volume: Float = 0.25f): ShortArray {
        if (track == MusicTrack.NONE || durationMs <= 0L || volume <= 0f) {
            return ShortArray(0)
        }
        val totalSamples = ((durationMs.coerceAtMost(90_000L) / 1000.0) * SAMPLE_RATE).toInt()
        val out = ShortArray(totalSamples)
        val beatSec = 60.0 / track.bpm.coerceAtLeast(80)
        val clampedVol = volume.coerceIn(0f, 1f)

        val chords = when (track) {
            MusicTrack.BREAKING_PULSE -> listOf(
                doubleArrayOf(110.0, 164.81, 220.0), // Am
                doubleArrayOf(87.31, 130.81, 174.61) // F
            )
            MusicTrack.TECH_AMBIENT -> listOf(
                doubleArrayOf(130.81, 196.0, 246.94), // Cmaj7
                doubleArrayOf(146.83, 220.0, 261.63)  // Dm7
            )
            MusicTrack.CINEMATIC_RISE -> listOf(
                doubleArrayOf(98.0, 146.83, 196.0),  // G
                doubleArrayOf(82.41, 123.47, 164.81) // Em
            )
            MusicTrack.ENERGETIC_BEAT -> listOf(
                doubleArrayOf(123.47, 185.0, 246.94), // Bm
                doubleArrayOf(110.0, 164.81, 220.0)   // A
            )
            MusicTrack.NONE -> emptyList()
        }

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val chordIndex = ((t / (beatSec * 4)).toInt()) % chords.size
            val chord = chords[chordIndex]
            val beatPos = t % beatSec
            val subBeatPos = t % (beatSec / 2.0)

            var pad = 0.0
            for (freq in chord) {
                pad += sin(2.0 * PI * freq * t)
            }
            pad /= chord.size

            val pulse = when (track) {
                MusicTrack.BREAKING_PULSE -> {
                    val kick = exp(-beatPos * 14.0) * sin(2.0 * PI * (58.0 + 40.0 * exp(-beatPos * 20.0)) * beatPos)
                    val tick = exp(-subBeatPos * 45.0) * sin(2.0 * PI * 880.0 * subBeatPos) * 0.22
                    kick * 0.55 + tick + pad * 0.28
                }
                MusicTrack.TECH_AMBIENT -> {
                    val arpFreq = chord[((t / (beatSec / 2.0)).toInt()) % chord.size] * 2.0
                    val arp = exp(-subBeatPos * 6.0) * sin(2.0 * PI * arpFreq * t) * 0.30
                    val shimmer = sin(2.0 * PI * (chord[2] * 4.0) * t) * 0.05
                    pad * 0.45 + arp + shimmer
                }
                MusicTrack.CINEMATIC_RISE -> {
                    val swell = 0.6 + 0.4 * sin(2.0 * PI * t / (beatSec * 8))
                    val sub = sin(2.0 * PI * (chord[0] / 2.0) * t) * 0.35
                    (pad * 0.42 + sub) * swell
                }
                MusicTrack.ENERGETIC_BEAT -> {
                    val kick = exp(-beatPos * 18.0) * sin(2.0 * PI * 68.0 * beatPos) * 0.6
                    val bass = sin(2.0 * PI * chord[0] * t) * (0.28 + 0.12 * sin(2.0 * PI * t * 4.0))
                    val snare = if ((t / beatSec).toInt() % 2 == 1) {
                        exp(-beatPos * 28.0) * sin(2.0 * PI * 240.0 * beatPos) * 0.25
                    } else 0.0
                    kick + bass + snare + pad * 0.22
                }
                MusicTrack.NONE -> 0.0
            }

            // Smooth 1s fade-in and 1.2s fade-out
            val fadeIn = (t / 1.0).coerceIn(0.0, 1.0)
            val remaining = (totalSamples - i).toDouble() / SAMPLE_RATE
            val fadeOut = (remaining / 1.2).coerceIn(0.0, 1.0)

            val sample = (pulse * clampedVol * fadeIn * fadeOut * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            out[i] = sample
        }
        return out
    }

    fun writeWavFile(outputFile: File, pcm: ShortArray, sampleRate: Int = SAMPLE_RATE) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // PCM format
            putShort(1.toShort()) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2.toShort()) // Block align
            putShort(16.toShort()) // Bits per sample
            put("data".toByteArray())
            putInt(dataSize)
        }
        RandomAccessFile(outputFile, "rw").use { raf ->
            raf.setLength(0L)
            raf.write(header.array())
            val byteBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) byteBuf.putShort(s)
            raf.write(byteBuf.array())
        }
    }

    suspend fun streamPreview(track: MusicTrack, volume: Float, durationMs: Long = 10_000L) =
        withContext(Dispatchers.IO) {
            if (track == MusicTrack.NONE) return@withContext
            val pcm = synthesizePcm(track, durationMs, volume)
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            try {
                audioTrack.play()
                val chunkSize = 2048
                var offset = 0
                while (offset < pcm.size && currentCoroutineContext().isActive) {
                    val count = minOf(chunkSize, pcm.size - offset)
                    audioTrack.write(pcm, offset, count)
                    offset += count
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                try {
                    audioTrack.stop()
                    audioTrack.release()
                } catch (_: Exception) {
                }
            }
        }
}
