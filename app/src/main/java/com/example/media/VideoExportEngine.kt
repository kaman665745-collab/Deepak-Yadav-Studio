package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.R
import com.example.data.model.AspectRatioOption
import com.example.data.model.ExportConfig
import com.example.data.model.ExportProgressState
import com.example.data.model.FilterPreset
import com.example.data.model.MediaType
import com.example.data.model.TimelineState
import com.example.data.model.VideoClip
import com.example.data.model.VideoCodecOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private const val TAG = "VideoExportEngine"

@OptIn(UnstableApi::class)
class VideoExportEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    private val _exportState = MutableStateFlow<ExportProgressState>(ExportProgressState.Idle)
    val exportState: StateFlow<ExportProgressState> = _exportState.asStateFlow()

    fun reset() {
        stopPolling()
        activeTransformer?.cancel()
        activeTransformer = null
        _exportState.value = ExportProgressState.Idle
    }

    fun cancelExport() {
        stopPolling()
        activeTransformer?.cancel()
        activeTransformer = null
        _exportState.value = ExportProgressState.Idle
    }

    fun startExport(
        projectTitle: String,
        timeline: TimelineState,
        config: ExportConfig
    ) {
        if (timeline.clips.isEmpty()) {
            _exportState.value = ExportProgressState.Error("Add at least one video or photo clip before exporting.")
            return
        }

        stopPolling()
        activeTransformer?.cancel()
        _exportState.value = ExportProgressState.Exporting(2, "Preparing Media3 composition...")

        try {
            val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
            val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifEmpty { "maya_export" }
            val outFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")

            val (targetWidth, targetHeight) = computeTargetSize(config, timeline.aspectRatio)

            val videoEditedItems = timeline.clips.map { clip ->
                buildEditedVideoItem(clip, timeline, targetWidth, targetHeight, config.fps)
            }

            val videoSequence = EditedMediaItemSequence.Builder(videoEditedItems).build()
            val sequences = mutableListOf(videoSequence)

            // Attach non-empty audio track sequence if audio clips exist
            val audioEditedItems = timeline.audioClips.mapNotNull { audioClip ->
                if (audioClip.uriString.isBlank()) return@mapNotNull null
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(audioClip.uriString))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(audioClip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(audioClip.trimEndMs.coerceAtLeast(audioClip.trimStartMs + 300L))
                            .build()
                    )
                    .build()

                val gain = audioClip.volume.coerceIn(0f, 2f)
                val gainProcessor = ChannelMixingAudioProcessor().apply {
                    putChannelMixingMatrix(ChannelMixingMatrix(1, 1, floatArrayOf(gain)))
                    putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(gain, 0f, 0f, gain)))
                }

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf<AudioProcessor>(gainProcessor), emptyList()))
                    .build()
            }

            if (audioEditedItems.isNotEmpty()) {
                sequences.add(EditedMediaItemSequence.Builder(audioEditedItems).build())
            }

            val composition = Composition.Builder(sequences).build()

            val videoMime = if (config.codec == VideoCodecOption.H265) {
                MimeTypes.VIDEO_H265
            } else {
                MimeTypes.VIDEO_H264
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(videoMime)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopPolling()
                        val fileSize = outFile.length()
                        val galleryUri = saveExportToGallery(outFile, outFile.name)
                        _exportState.value = ExportProgressState.Completed(
                            filePath = outFile.absolutePath,
                            fileSizeBytes = fileSize,
                            durationMs = exportResult.durationMs.takeIf { it > 0 } ?: timeline.totalDurationMs,
                            savedGalleryUri = galleryUri
                        )
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        stopPolling()
                        Log.e(TAG, "Media3 Transformer export failed", exportException)
                        _exportState.value = ExportProgressState.Error(
                            exportException.localizedMessage ?: "Export failed during rendering."
                        )
                    }
                })
                .build()

            activeTransformer = transformer
            transformer.start(composition, outFile.absolutePath)
            startPolling(transformer)
        } catch (e: Exception) {
            stopPolling()
            Log.e(TAG, "Failed to configure Media3 export", e)
            _exportState.value = ExportProgressState.Error(
                e.localizedMessage ?: "Could not initialize video renderer."
            )
        }
    }

    private fun buildEditedVideoItem(
        clip: VideoClip,
        timeline: TimelineState,
        targetWidth: Int,
        targetHeight: Int,
        fps: Int
    ): EditedMediaItem {
        val resolvedUri = resolveClipUri(clip)
        val mediaItemBuilder = MediaItem.Builder().setUri(resolvedUri)

        if (clip.mediaType == MediaType.VIDEO) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()

        // Crop if modified
        if (clip.cropLeft > 0.01f || clip.cropTop > 0.01f || clip.cropRight < 0.99f || clip.cropBottom < 0.99f) {
            val ndcLeft = (clip.cropLeft * 2f - 1f).coerceIn(-1f, 0.8f)
            val ndcRight = (clip.cropRight * 2f - 1f).coerceIn(ndcLeft + 0.1f, 1f)
            val ndcBottom = (1f - clip.cropBottom * 2f).coerceIn(-1f, 0.8f)
            val ndcTop = (1f - clip.cropTop * 2f).coerceIn(ndcBottom + 0.1f, 1f)
            videoEffects.add(Crop(ndcLeft, ndcRight, ndcBottom, ndcTop))
        }

        // Rotation & Scale
        if (clip.rotationDeg != 0f || clip.scale != 1f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(-clip.rotationDeg)
                    .setScale(clip.scale.coerceIn(0.5f, 3f), clip.scale.coerceIn(0.5f, 3f))
                    .build()
            )
        }

        // Color filter & manual adjustments
        val activeFilter = if (clip.filterPreset != FilterPreset.NONE) clip.filterPreset else timeline.masterFilter
        val brightness = (clip.adjustments.brightness + timeline.masterAdjustments.brightness + activeFilter.brightnessBoost)
            .coerceIn(-0.9f, 0.9f)
        val contrast = (clip.adjustments.contrast + timeline.masterAdjustments.contrast + activeFilter.contrastBoost)
            .coerceIn(-0.9f, 0.9f)
        val saturationShift = ((activeFilter.saturationMult - 1f) * 100f +
            (clip.adjustments.saturation + timeline.masterAdjustments.saturation) * 100f)
            .coerceIn(-100f, 100f)

        if (activeFilter == FilterPreset.NOIR_MONO) {
            videoEffects.add(RgbFilter.createGrayscaleFilter())
        }
        if (kotlin.math.abs(brightness) > 0.01f) {
            videoEffects.add(Brightness(brightness))
        }
        if (kotlin.math.abs(contrast) > 0.01f) {
            videoEffects.add(Contrast(contrast))
        }
        if (kotlin.math.abs(saturationShift) > 1f || kotlin.math.abs(activeFilter.hueShiftDeg) > 0.5f) {
            videoEffects.add(
                HslAdjustment.Builder()
                    .adjustHue(activeFilter.hueShiftDeg)
                    .adjustSaturation(saturationShift)
                    .build()
            )
        }

        // Target presentation size
        videoEffects.add(
            Presentation.createForWidthAndHeight(
                targetWidth,
                targetHeight,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        )

        // Burn in active text & sticker overlays onto rendered frames
        if (timeline.textLayers.isNotEmpty() || timeline.stickerLayers.isNotEmpty()) {
            val overlayBitmap = renderOverlayBitmap(timeline, targetWidth, targetHeight)
            val overlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)
            videoEffects.add(OverlayEffect(listOf(overlay)))
        }

        val audioProcessors = mutableListOf<AudioProcessor>()
        if (!clip.muted && clip.mediaType == MediaType.VIDEO && kotlin.math.abs(clip.volume - 1f) > 0.02f) {
            val gain = clip.volume.coerceIn(0f, 2f)
            val gainProcessor = ChannelMixingAudioProcessor().apply {
                putChannelMixingMatrix(ChannelMixingMatrix(1, 1, floatArrayOf(gain)))
                putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(gain, 0f, 0f, gain)))
            }
            audioProcessors.add(gainProcessor)
        }

        val builder = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(clip.muted || clip.mediaType == MediaType.IMAGE)
            .setEffects(Effects(audioProcessors, videoEffects))

        if (clip.mediaType == MediaType.IMAGE) {
            builder.setDurationUs(clip.effectiveDurationMs * 1000L)
            builder.setFrameRate(fps.coerceIn(24, 60))
        }

        return builder.build()
    }

    private fun resolveClipUri(clip: VideoClip): Uri {
        if (clip.uriString.isNotBlank() && !clip.uriString.startsWith("drawable://")) {
            return Uri.parse(clip.uriString)
        }
        // Render fallback studio still image to local PNG for Media3 Image input
        val cacheFile = File(context.cacheDir, "clip_fallback_${clip.id}.png")
        if (!cacheFile.exists()) {
            val resId = when (clip.fallbackDrawableKey) {
                "cinematic" -> R.drawable.img_template_cinematic_1796216572568
                "travel" -> R.drawable.img_template_travel_1796216572387
                "business" -> R.drawable.img_template_business_1796216573331
                else -> R.drawable.img_hero_studio_1796216570908
            }
            val bmp = android.graphics.BitmapFactory.decodeResource(context.resources, resId)
            FileOutputStream(cacheFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }
        return Uri.fromFile(cacheFile)
    }

    private fun renderOverlayBitmap(
        timeline: TimelineState,
        width: Int,
        height: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        timeline.textLayers.forEach { layer ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.colorHex.toInt()
                textSize = (layer.fontSizeSp * (width / 360f) * layer.scale).coerceIn(28f, 160f)
                textAlign = Paint.Align.CENTER
                typeface = resolveTypeface(layer.fontKey)
            }
            val cx = layer.posX.coerceIn(0.1f, 0.9f) * width
            val cy = layer.posY.coerceIn(0.1f, 0.9f) * height
            val textWidth = paint.measureText(layer.text)
            val pad = 24f

            if ((layer.backgroundHex ushr 24) > 0) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = layer.backgroundHex.toInt()
                }
                val rect = RectF(
                    cx - textWidth / 2f - pad,
                    cy - paint.textSize - pad * 0.4f,
                    cx + textWidth / 2f + pad,
                    cy + pad * 0.6f
                )
                canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
            }
            canvas.save()
            canvas.rotate(layer.rotationDeg, cx, cy)
            canvas.drawText(layer.text, cx, cy, paint)
            canvas.restore()
        }

        timeline.stickerLayers.forEach { sticker ->
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(210, 139, 92, 246)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 36f * (width / 720f) * sticker.scale
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            val cx = sticker.posX.coerceIn(0.1f, 0.9f) * width
            val cy = sticker.posY.coerceIn(0.1f, 0.9f) * height
            val w = textPaint.measureText(sticker.label) + 40f
            val rect = RectF(cx - w / 2f, cy - 42f, cx + w / 2f, cy + 20f)
            canvas.drawRoundRect(rect, 24f, 24f, badgePaint)
            canvas.drawText(sticker.label, cx, cy, textPaint)
        }

        return bitmap
    }

    private fun resolveTypeface(fontKey: String): Typeface {
        val resId = when (fontKey) {
            "BEBAS_NEUE" -> R.font.bebas_neue
            "PLAYFAIR" -> R.font.playfair_display
            "PACIFICO" -> R.font.pacifico
            "MONTSERRAT" -> R.font.montserrat
            "JETBRAINS_MONO" -> R.font.jetbrains_mono
            "JAKARTA" -> R.font.plus_jakarta_sans
            else -> R.font.space_grotesk
        }
        return ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT_BOLD
    }

    private fun computeTargetSize(config: ExportConfig, ratio: AspectRatioOption): Pair<Int, Int> {
        val shortEdge = when (config.resolution.label) {
            "720p" -> 720
            "4K" -> 2160
            else -> 1080
        }
        return when (ratio) {
            AspectRatioOption.RATIO_9_16 -> shortEdge to (shortEdge * 16 / 9)
            AspectRatioOption.RATIO_16_9 -> (shortEdge * 16 / 9) to shortEdge
            AspectRatioOption.RATIO_1_1 -> shortEdge to shortEdge
            AspectRatioOption.RATIO_4_5 -> shortEdge to (shortEdge * 5 / 4)
        }
    }

    private fun startPolling(transformer: Transformer) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = holder.progress.coerceIn(0, 99)
                    _exportState.value = ExportProgressState.Exporting(
                        progressPercent = pct,
                        statusLabel = "Encoding MP4 frames ($pct%)..."
                    )
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 350L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun saveExportToGallery(sourceFile: File, displayName: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MayaVideoStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri.toString()
                } else null
            } else {
                sourceFile.absolutePath
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore gallery save skipped: ${e.message}")
            null
        }
    }

    fun buildShareIntent(filePath: String): Intent? {
        val file = File(filePath)
        if (!file.exists()) return null
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
