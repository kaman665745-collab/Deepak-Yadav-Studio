package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.data.model.AudioClip
import com.example.data.model.AudioTrackType
import java.io.File

private const val TAG = "VoiceRecorderManager"

class VoiceRecorderManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMillis: Long = 0L
    private val capturedSamples = mutableListOf<Float>()

    fun startRecording(): Result<File> {
        return try {
            val dir = File(context.filesDir, "recordings").apply { mkdirs() }
            val outFile = File(dir, "voiceover_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(128000)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            currentFile = outFile
            startTimeMillis = System.currentTimeMillis()
            capturedSamples.clear()
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording", e)
            release()
            Result.failure(e)
        }
    }

    fun pollAmplitude(): Float {
        return try {
            val raw = recorder?.maxAmplitude ?: 0
            val normalized = (raw / 32767f).coerceIn(0.08f, 1f)
            capturedSamples.add(normalized)
            normalized
        } catch (_: Exception) {
            0.1f
        }
    }

    fun stopRecording(timelineStartMs: Long = 0L): Result<AudioClip> {
        return try {
            val file = currentFile ?: return Result.failure(IllegalStateException("No active recording"))
            val durationMs = (System.currentTimeMillis() - startTimeMillis).coerceAtLeast(800L)
            recorder?.apply {
                try {
                    stop()
                } catch (e: Exception) {
                    Log.w(TAG, "Recorder stop warning: ${e.message}")
                }
                release()
            }
            recorder = null
            currentFile = null

            val waveform = if (capturedSamples.isEmpty()) {
                AudioClip.defaultWaveform()
            } else {
                val step = (capturedSamples.size / 28).coerceAtLeast(1)
                (0 until 28).map { idx ->
                    val sampleIdx = (idx * step).coerceAtMost(capturedSamples.lastIndex)
                    capturedSamples[sampleIdx]
                }
            }

            Result.success(
                AudioClip(
                    title = "Voiceover ${durationMs / 1000}s",
                    trackType = AudioTrackType.VOICEOVER,
                    uriString = Uri.fromFile(file).toString(),
                    startTimeMs = timelineStartMs,
                    durationMs = durationMs,
                    trimStartMs = 0L,
                    trimEndMs = durationMs,
                    volume = 1.0f,
                    fadeInMs = 150L,
                    fadeOutMs = 200L,
                    waveformSamples = waveform
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop voice recording", e)
            release()
            Result.failure(e)
        }
    }

    fun release() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentFile = null
    }
}
