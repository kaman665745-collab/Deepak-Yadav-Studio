package com.example.media

import android.content.Context
import android.net.Uri
import com.example.data.model.AudioClip
import com.example.data.model.AudioTrackType
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class BuiltinAudioItem(
    val id: String,
    val title: String,
    val artistOrCategory: String,
    val trackType: AudioTrackType,
    val durationMs: Long,
    val bpm: Int,
    val baseFreqHz: Double,
    val secondaryFreqHz: Double
)

object BuiltinAudioSynth {
    val catalog: List<BuiltinAudioItem> = listOf(
        BuiltinAudioItem(
            id = "cyber_pulse_128",
            title = "Cyber Pulse 128 BPM",
            artistOrCategory = "Electronic • 128 BPM",
            trackType = AudioTrackType.MUSIC,
            durationMs = 12_000L,
            bpm = 128,
            baseFreqHz = 110.0,
            secondaryFreqHz = 220.0
        ),
        BuiltinAudioItem(
            id = "lofi_sunset",
            title = "Lo-Fi Sunset Horizon",
            artistOrCategory = "Chill Beats • 86 BPM",
            trackType = AudioTrackType.MUSIC,
            durationMs = 14_000L,
            bpm = 86,
            baseFreqHz = 196.0,
            secondaryFreqHz = 293.66
        ),
        BuiltinAudioItem(
            id = "cinematic_swell",
            title = "Cinematic Swell",
            artistOrCategory = "Trailer Score • 84 BPM",
            trackType = AudioTrackType.MUSIC,
            durationMs = 12_000L,
            bpm = 84,
            baseFreqHz = 130.81,
            secondaryFreqHz = 196.0
        ),
        BuiltinAudioItem(
            id = "pop_upbeat",
            title = "Pop Upbeat Spark",
            artistOrCategory = "Reels Energy • 120 BPM",
            trackType = AudioTrackType.MUSIC,
            durationMs = 10_000L,
            bpm = 120,
            baseFreqHz = 261.63,
            secondaryFreqHz = 329.63
        ),
        BuiltinAudioItem(
            id = "future_bass",
            title = "Future Bass Clean",
            artistOrCategory = "Tech & Business • 112 BPM",
            trackType = AudioTrackType.MUSIC,
            durationMs = 10_000L,
            bpm = 112,
            baseFreqHz = 146.83,
            secondaryFreqHz = 220.0
        ),
        BuiltinAudioItem(
            id = "sfx_whoosh",
            title = "Whoosh Transition",
            artistOrCategory = "SFX • Transition",
            trackType = AudioTrackType.SFX,
            durationMs = 1_500L,
            bpm = 0,
            baseFreqHz = 360.0,
            secondaryFreqHz = 120.0
        ),
        BuiltinAudioItem(
            id = "sfx_bass_drop",
            title = "Bass Impact Drop",
            artistOrCategory = "SFX • Impact",
            trackType = AudioTrackType.SFX,
            durationMs = 2_000L,
            bpm = 0,
            baseFreqHz = 95.0,
            secondaryFreqHz = 48.0
        ),
        BuiltinAudioItem(
            id = "sfx_shutter",
            title = "Camera Shutter Snap",
            artistOrCategory = "SFX • Camera",
            trackType = AudioTrackType.SFX,
            durationMs = 900L,
            bpm = 0,
            baseFreqHz = 880.0,
            secondaryFreqHz = 440.0
        ),
        BuiltinAudioItem(
            id = "sfx_chime",
            title = "Sparkle UI Chime",
            artistOrCategory = "SFX • Accent",
            trackType = AudioTrackType.SFX,
            durationMs = 1_400L,
            bpm = 0,
            baseFreqHz = 523.25,
            secondaryFreqHz = 783.99
        )
    )

    fun ensureAudioClip(context: Context, item: BuiltinAudioItem, startTimeMs: Long = 0L): AudioClip {
        val dir = File(context.filesDir, "audio_lib").apply { mkdirs() }
        val file = File(dir, "${item.id}.wav")
        val waveform = mutableListOf<Float>()

        val sampleRate = 22050
        val totalSamples = ((item.durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(1000)

        if (!file.exists() || file.length() < 100L) {
            writeSynthWav(file, item, sampleRate, totalSamples)
        }

        val bucketSize = (totalSamples / 28).coerceAtLeast(1)
        for (i in 0 until 28) {
            val t = (i * bucketSize).toDouble() / sampleRate
            val pulse = if (item.bpm > 0) {
                val beatPeriod = 60.0 / item.bpm
                val phase = (t % beatPeriod) / beatPeriod
                (1.0 - phase * 0.65)
            } else {
                val progress = i / 28.0
                if (item.id == "sfx_whoosh") sin(progress * PI) else (1.0 - progress * 0.7)
            }
            waveform.add((0.2f + 0.78f * abs(pulse).toFloat()).coerceIn(0.15f, 1f))
        }

        return AudioClip(
            title = item.title,
            trackType = item.trackType,
            uriString = Uri.fromFile(file).toString(),
            startTimeMs = startTimeMs,
            durationMs = item.durationMs,
            trimStartMs = 0L,
            trimEndMs = item.durationMs,
            volume = if (item.trackType == AudioTrackType.SFX) 0.95f else 0.75f,
            fadeInMs = if (item.trackType == AudioTrackType.SFX) 50L else 500L,
            fadeOutMs = if (item.trackType == AudioTrackType.SFX) 150L else 700L,
            waveformSamples = waveform
        )
    }

    private fun writeSynthWav(
        outFile: File,
        item: BuiltinAudioItem,
        sampleRate: Int,
        totalSamples: Int
    ) {
        val pcmBytes = ByteArray(totalSamples * 2)
        val beatPeriod = if (item.bpm > 0) 60.0 / item.bpm else item.durationMs / 1000.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / totalSamples
            val envelope = when {
                item.trackType == AudioTrackType.SFX && item.id == "sfx_whoosh" -> {
                    sin(progress * PI)
                }
                item.trackType == AudioTrackType.SFX -> {
                    (1.0 - progress).coerceAtLeast(0.0)
                }
                else -> {
                    val beatPhase = (t % beatPeriod) / beatPeriod
                    val kickEnv = kotlin.math.exp(-beatPhase * 4.5)
                    val fadeIn = (t / 0.35).coerceIn(0.0, 1.0)
                    val fadeOut = ((item.durationMs / 1000.0 - t) / 0.5).coerceIn(0.0, 1.0)
                    (0.35 + 0.65 * kickEnv) * fadeIn * fadeOut
                }
            }

            val chordStep = if (item.bpm > 0) ((t / (beatPeriod * 2)).toInt() % 4) else 0
            val mult = when (chordStep) {
                0 -> 1.0
                1 -> 1.122
                2 -> 1.259
                else -> 1.498
            }

            val wave = if (item.id == "sfx_whoosh") {
                val sweepFreq = item.baseFreqHz - (item.baseFreqHz - item.secondaryFreqHz) * progress
                0.6 * sin(2.0 * PI * sweepFreq * t) + 0.4 * sin(2.0 * PI * sweepFreq * 1.5 * t)
            } else {
                0.55 * sin(2.0 * PI * item.baseFreqHz * mult * t) +
                    0.30 * sin(2.0 * PI * item.secondaryFreqHz * mult * t) +
                    0.15 * sin(2.0 * PI * item.baseFreqHz * 2.0 * t)
            }

            val sampleShort = (wave * envelope * 18_000.0).toInt().coerceIn(-32767, 32767).toShort()
            pcmBytes[i * 2] = (sampleShort.toInt() and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((sampleShort.toInt() shr 8) and 0xFF).toByte()
        }

        FileOutputStream(outFile).use { fos ->
            val dataSize = pcmBytes.size
            val chunkSize = 36 + dataSize
            val byteRate = sampleRate * 2
            val header = byteArrayOf(
                'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
                (chunkSize and 0xff).toByte(),
                ((chunkSize shr 8) and 0xff).toByte(),
                ((chunkSize shr 16) and 0xff).toByte(),
                ((chunkSize shr 24) and 0xff).toByte(),
                'W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(),
                'f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(),
                16, 0, 0, 0, // Subchunk1Size (16 for PCM)
                1, 0,       // AudioFormat (1 = PCM)
                1, 0,       // NumChannels (1 = Mono)
                (sampleRate and 0xff).toByte(),
                ((sampleRate shr 8) and 0xff).toByte(),
                ((sampleRate shr 16) and 0xff).toByte(),
                ((sampleRate shr 24) and 0xff).toByte(),
                (byteRate and 0xff).toByte(),
                ((byteRate shr 8) and 0xff).toByte(),
                ((byteRate shr 16) and 0xff).toByte(),
                ((byteRate shr 24) and 0xff).toByte(),
                2, 0,       // BlockAlign
                16, 0,      // BitsPerSample
                'd'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte(),
                (dataSize and 0xff).toByte(),
                ((dataSize shr 8) and 0xff).toByte(),
                ((dataSize shr 16) and 0xff).toByte(),
                ((dataSize shr 24) and 0xff).toByte()
            )
            fos.write(header)
            fos.write(pcmBytes)
        }
    }
}
