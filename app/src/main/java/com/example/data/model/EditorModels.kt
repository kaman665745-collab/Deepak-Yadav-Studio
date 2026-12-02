package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class MediaType { VIDEO, IMAGE }

enum class AspectRatioOption(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
    RATIO_9_16("9:16", 9f, 16f),
    RATIO_16_9("16:9", 16f, 9f),
    RATIO_1_1("1:1", 1f, 1f),
    RATIO_4_5("4:5", 4f, 5f);

    companion object {
        fun fromLabel(label: String): AspectRatioOption =
            entries.firstOrNull { it.label == label } ?: RATIO_9_16
    }
}

enum class TransitionType(val label: String, val durationMs: Long) {
    NONE("None", 0L),
    CROSSFADE("Crossfade", 500L),
    DISSOLVE("Dissolve", 600L),
    SLIDE_LEFT("Slide Left", 450L),
    ZOOM_IN("Zoom Punch", 400L),
    FLASH_WHITE("Flash Cut", 300L),
    GLITCH_CUT("Glitch Cut", 350L);

    companion object {
        fun fromName(name: String): TransitionType =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class FilterPreset(
    val key: String,
    val displayName: String,
    val saturationMult: Float,
    val contrastBoost: Float,
    val brightnessBoost: Float,
    val hueShiftDeg: Float,
    val tintHex: Long
) {
    NONE("NONE", "Original", 1f, 0f, 0f, 0f, 0x00000000),
    CYBER_NEON("CYBER_NEON", "Cyber Neon", 1.35f, 0.18f, 0.02f, 22f, 0x268B5CF6),
    CINEMA_TEAL("CINEMA_TEAL", "Cinema Teal", 1.12f, 0.15f, -0.04f, -14f, 0x220EA5E9),
    WARM_GOLDEN("WARM_GOLDEN", "Golden Hour", 1.25f, 0.08f, 0.06f, 8f, 0x24F59E0B),
    NOIR_MONO("NOIR_MONO", "Noir Mono", 0f, 0.30f, -0.05f, 0f, 0x18111827),
    VINTAGE_FILM("VINTAGE_FILM", "35mm Film", 0.85f, 0.12f, 0.02f, 12f, 0x20D97706),
    VIVID_POP("VIVID_POP", "Vivid Pop", 1.45f, 0.14f, 0.04f, 0f, 0x18EC4899),
    DREAMY_SOFT("DREAMY_SOFT", "Dreamy Glow", 1.08f, -0.08f, 0.10f, -6f, 0x20A78BFA);

    companion object {
        fun fromKey(key: String): FilterPreset =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

data class ColorAdjustments(
    val brightness: Float = 0f,   // -1f..1f
    val contrast: Float = 0f,     // -1f..1f
    val saturation: Float = 0f,   // -1f..1f
    val temperature: Float = 0f,  // -1f..1f
    val vignette: Float = 0f      // 0f..1f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("saturation", saturation.toDouble())
        put("temperature", temperature.toDouble())
        put("vignette", vignette.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): ColorAdjustments {
            if (obj == null) return ColorAdjustments()
            return ColorAdjustments(
                brightness = obj.optDouble("brightness", 0.0).toFloat(),
                contrast = obj.optDouble("contrast", 0.0).toFloat(),
                saturation = obj.optDouble("saturation", 0.0).toFloat(),
                temperature = obj.optDouble("temperature", 0.0).toFloat(),
                vignette = obj.optDouble("vignette", 0.0).toFloat()
            )
        }
    }
}

data class Keyframe(
    val id: String = UUID.randomUUID().toString().take(8),
    val timeOffsetMs: Long = 0L,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("timeOffsetMs", timeOffsetMs)
        put("scale", scale.toDouble())
        put("offsetX", offsetX.toDouble())
        put("offsetY", offsetY.toDouble())
        put("rotationDeg", rotationDeg.toDouble())
        put("opacity", opacity.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject): Keyframe = Keyframe(
            id = obj.optString("id", UUID.randomUUID().toString().take(8)),
            timeOffsetMs = obj.optLong("timeOffsetMs", 0L),
            scale = obj.optDouble("scale", 1.0).toFloat(),
            offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
            offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
            opacity = obj.optDouble("opacity", 1.0).toFloat()
        )
    }
}

data class VideoClip(
    val id: String = UUID.randomUUID().toString().take(10),
    val uriString: String,
    val title: String,
    val mediaType: MediaType,
    val sourceDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val speed: Float = 1f,
    val reversed: Boolean = false,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val transitionIn: TransitionType = TransitionType.NONE,
    val filterPreset: FilterPreset = FilterPreset.NONE,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val keyframes: List<Keyframe> = emptyList(),
    val fallbackDrawableKey: String? = null
) {
    val effectiveDurationMs: Long
        get() = (((trimEndMs - trimStartMs).coerceAtLeast(300L)) / speed.coerceIn(0.25f, 4f)).toLong()
            .coerceAtLeast(300L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uriString", uriString)
        put("title", title)
        put("mediaType", mediaType.name)
        put("sourceDurationMs", sourceDurationMs)
        put("trimStartMs", trimStartMs)
        put("trimEndMs", trimEndMs)
        put("speed", speed.toDouble())
        put("reversed", reversed)
        put("rotationDeg", rotationDeg.toDouble())
        put("scale", scale.toDouble())
        put("offsetX", offsetX.toDouble())
        put("offsetY", offsetY.toDouble())
        put("cropLeft", cropLeft.toDouble())
        put("cropTop", cropTop.toDouble())
        put("cropRight", cropRight.toDouble())
        put("cropBottom", cropBottom.toDouble())
        put("volume", volume.toDouble())
        put("muted", muted)
        put("fadeInMs", fadeInMs)
        put("fadeOutMs", fadeOutMs)
        put("transitionIn", transitionIn.name)
        put("filterPreset", filterPreset.key)
        put("adjustments", adjustments.toJson())
        put("keyframes", JSONArray().apply { keyframes.forEach { put(it.toJson()) } })
        if (fallbackDrawableKey != null) put("fallbackDrawableKey", fallbackDrawableKey)
    }

    companion object {
        fun fromJson(obj: JSONObject): VideoClip {
            val kfArray = obj.optJSONArray("keyframes")
            val kfs = if (kfArray != null) {
                (0 until kfArray.length()).map { Keyframe.fromJson(kfArray.getJSONObject(it)) }
            } else emptyList()
            return VideoClip(
                id = obj.optString("id", UUID.randomUUID().toString().take(10)),
                uriString = obj.optString("uriString", ""),
                title = obj.optString("title", "Clip"),
                mediaType = MediaType.entries.firstOrNull { it.name == obj.optString("mediaType") }
                    ?: MediaType.IMAGE,
                sourceDurationMs = obj.optLong("sourceDurationMs", 5000L),
                trimStartMs = obj.optLong("trimStartMs", 0L),
                trimEndMs = obj.optLong("trimEndMs", 5000L),
                speed = obj.optDouble("speed", 1.0).toFloat(),
                reversed = obj.optBoolean("reversed", false),
                rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
                scale = obj.optDouble("scale", 1.0).toFloat(),
                offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
                offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
                cropLeft = obj.optDouble("cropLeft", 0.0).toFloat(),
                cropTop = obj.optDouble("cropTop", 0.0).toFloat(),
                cropRight = obj.optDouble("cropRight", 1.0).toFloat(),
                cropBottom = obj.optDouble("cropBottom", 1.0).toFloat(),
                volume = obj.optDouble("volume", 1.0).toFloat(),
                muted = obj.optBoolean("muted", false),
                fadeInMs = obj.optLong("fadeInMs", 0L),
                fadeOutMs = obj.optLong("fadeOutMs", 0L),
                transitionIn = TransitionType.fromName(obj.optString("transitionIn", "NONE")),
                filterPreset = FilterPreset.fromKey(obj.optString("filterPreset", "NONE")),
                adjustments = ColorAdjustments.fromJson(obj.optJSONObject("adjustments")),
                keyframes = kfs,
                fallbackDrawableKey = obj.optString("fallbackDrawableKey").takeIf { it.isNotBlank() }
            )
        }
    }
}

enum class AudioTrackType(val label: String) {
    MUSIC("Music"),
    SFX("Sound FX"),
    VOICEOVER("Voiceover"),
    IMPORTED("Imported")
}

data class AudioClip(
    val id: String = UUID.randomUUID().toString().take(10),
    val title: String,
    val trackType: AudioTrackType,
    val uriString: String,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 8000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 8000L,
    val volume: Float = 0.85f,
    val fadeInMs: Long = 400L,
    val fadeOutMs: Long = 600L,
    val waveformSamples: List<Float> = defaultWaveform()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("trackType", trackType.name)
        put("uriString", uriString)
        put("startTimeMs", startTimeMs)
        put("durationMs", durationMs)
        put("trimStartMs", trimStartMs)
        put("trimEndMs", trimEndMs)
        put("volume", volume.toDouble())
        put("fadeInMs", fadeInMs)
        put("fadeOutMs", fadeOutMs)
        put("waveformSamples", JSONArray().apply { waveformSamples.forEach { put(it.toDouble()) } })
    }

    companion object {
        fun defaultWaveform(): List<Float> = List(28) { idx ->
            val phase = (idx * 0.65)
            (0.25f + 0.65f * kotlin.math.abs(kotlin.math.sin(phase)).toFloat()).coerceIn(0.15f, 1f)
        }

        fun fromJson(obj: JSONObject): AudioClip {
            val wf = obj.optJSONArray("waveformSamples")
            val samples = if (wf != null && wf.length() > 0) {
                (0 until wf.length()).map { wf.getDouble(it).toFloat() }
            } else defaultWaveform()
            return AudioClip(
                id = obj.optString("id", UUID.randomUUID().toString().take(10)),
                title = obj.optString("title", "Audio Track"),
                trackType = AudioTrackType.entries.firstOrNull { it.name == obj.optString("trackType") }
                    ?: AudioTrackType.MUSIC,
                uriString = obj.optString("uriString", ""),
                startTimeMs = obj.optLong("startTimeMs", 0L),
                durationMs = obj.optLong("durationMs", 8000L),
                trimStartMs = obj.optLong("trimStartMs", 0L),
                trimEndMs = obj.optLong("trimEndMs", 8000L),
                volume = obj.optDouble("volume", 0.85).toFloat(),
                fadeInMs = obj.optLong("fadeInMs", 400L),
                fadeOutMs = obj.optLong("fadeOutMs", 600L),
                waveformSamples = samples
            )
        }
    }
}

enum class TextAnimationType(val label: String) {
    NONE("Static"),
    FADE_UP("Fade Up"),
    TYPEWRITER("Typewriter"),
    POP_BOUNCE("Pop Bounce"),
    NEON_GLOW("Neon Glow");

    companion object {
        fun fromName(name: String): TextAnimationType =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

data class TextOverlayLayer(
    val id: String = UUID.randomUUID().toString().take(10),
    val text: String,
    val fontKey: String = "SPACE_GROTESK",
    val fontSizeSp: Float = 26f,
    val colorHex: Long = 0xFFFFFFFF,
    val backgroundHex: Long = 0x8809090D,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 3500L,
    val posX: Float = 0.5f,
    val posY: Float = 0.78f,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
    val animationType: TextAnimationType = TextAnimationType.FADE_UP
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("fontKey", fontKey)
        put("fontSizeSp", fontSizeSp.toDouble())
        put("colorHex", colorHex)
        put("backgroundHex", backgroundHex)
        put("startTimeMs", startTimeMs)
        put("durationMs", durationMs)
        put("posX", posX.toDouble())
        put("posY", posY.toDouble())
        put("rotationDeg", rotationDeg.toDouble())
        put("scale", scale.toDouble())
        put("animationType", animationType.name)
    }

    companion object {
        fun fromJson(obj: JSONObject): TextOverlayLayer = TextOverlayLayer(
            id = obj.optString("id", UUID.randomUUID().toString().take(10)),
            text = obj.optString("text", "Maya Studio"),
            fontKey = obj.optString("fontKey", "SPACE_GROTESK"),
            fontSizeSp = obj.optDouble("fontSizeSp", 26.0).toFloat(),
            colorHex = obj.optLong("colorHex", 0xFFFFFFFF),
            backgroundHex = obj.optLong("backgroundHex", 0x8809090D),
            startTimeMs = obj.optLong("startTimeMs", 0L),
            durationMs = obj.optLong("durationMs", 3500L),
            posX = obj.optDouble("posX", 0.5).toFloat(),
            posY = obj.optDouble("posY", 0.78).toFloat(),
            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
            scale = obj.optDouble("scale", 1.0).toFloat(),
            animationType = TextAnimationType.fromName(obj.optString("animationType", "FADE_UP"))
        )
    }
}

data class StickerOverlayLayer(
    val id: String = UUID.randomUUID().toString().take(10),
    val label: String,
    val iconKey: String,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 3000L,
    val posX: Float = 0.78f,
    val posY: Float = 0.22f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("iconKey", iconKey)
        put("startTimeMs", startTimeMs)
        put("durationMs", durationMs)
        put("posX", posX.toDouble())
        put("posY", posY.toDouble())
        put("scale", scale.toDouble())
        put("rotationDeg", rotationDeg.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject): StickerOverlayLayer = StickerOverlayLayer(
            id = obj.optString("id", UUID.randomUUID().toString().take(10)),
            label = obj.optString("label", "Spark"),
            iconKey = obj.optString("iconKey", "SPARK"),
            startTimeMs = obj.optLong("startTimeMs", 0L),
            durationMs = obj.optLong("durationMs", 3000L),
            posX = obj.optDouble("posX", 0.78).toFloat(),
            posY = obj.optDouble("posY", 0.22).toFloat(),
            scale = obj.optDouble("scale", 1.0).toFloat(),
            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat()
        )
    }
}

data class TimelineState(
    val clips: List<VideoClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textLayers: List<TextOverlayLayer> = emptyList(),
    val stickerLayers: List<StickerOverlayLayer> = emptyList(),
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    val masterFilter: FilterPreset = FilterPreset.NONE,
    val masterAdjustments: ColorAdjustments = ColorAdjustments()
) {
    val totalVideoDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }

    val totalAudioEndMs: Long
        get() = audioClips.maxOfOrNull { it.startTimeMs + it.effectiveDurationMs } ?: 0L

    val totalDurationMs: Long
        get() = maxOf(totalVideoDurationMs, totalAudioEndMs, 1000L)

    fun clipAtTime(timeMs: Long): Pair<VideoClip, Long>? {
        var cursor = 0L
        for (clip in clips) {
            val dur = clip.effectiveDurationMs
            if (timeMs in cursor until (cursor + dur)) {
                return clip to (timeMs - cursor)
            }
            cursor += dur
        }
        return clips.lastOrNull()?.let { it to it.effectiveDurationMs }
    }

    fun clipStartTimeMs(clipId: String): Long {
        var cursor = 0L
        for (clip in clips) {
            if (clip.id == clipId) return cursor
            cursor += clip.effectiveDurationMs
        }
        return 0L
    }

    fun toJsonString(): String {
        val root = JSONObject()
        root.put("aspectRatio", aspectRatio.label)
        root.put("masterFilter", masterFilter.key)
        root.put("masterAdjustments", masterAdjustments.toJson())
        root.put("clips", JSONArray().apply { clips.forEach { put(it.toJson()) } })
        root.put("audioClips", JSONArray().apply { audioClips.forEach { put(it.toJson()) } })
        root.put("textLayers", JSONArray().apply { textLayers.forEach { put(it.toJson()) } })
        root.put("stickerLayers", JSONArray().apply { stickerLayers.forEach { put(it.toJson()) } })
        return root.toString()
    }

    companion object {
        fun fromJsonString(json: String?): TimelineState {
            if (json.isNullOrBlank() || json == "{}") return TimelineState()
            return try {
                val root = JSONObject(json)
                val clipsArr = root.optJSONArray("clips")
                val audioArr = root.optJSONArray("audioClips")
                val textArr = root.optJSONArray("textLayers")
                val stickerArr = root.optJSONArray("stickerLayers")
                TimelineState(
                    clips = if (clipsArr != null) {
                        (0 until clipsArr.length()).map { VideoClip.fromJson(clipsArr.getJSONObject(it)) }
                    } else emptyList(),
                    audioClips = if (audioArr != null) {
                        (0 until audioArr.length()).map { AudioClip.fromJson(audioArr.getJSONObject(it)) }
                    } else emptyList(),
                    textLayers = if (textArr != null) {
                        (0 until textArr.length()).map { TextOverlayLayer.fromJson(textArr.getJSONObject(it)) }
                    } else emptyList(),
                    stickerLayers = if (stickerArr != null) {
                        (0 until stickerArr.length()).map { StickerOverlayLayer.fromJson(stickerArr.getJSONObject(it)) }
                    } else emptyList(),
                    aspectRatio = AspectRatioOption.fromLabel(root.optString("aspectRatio", "9:16")),
                    masterFilter = FilterPreset.fromKey(root.optString("masterFilter", "NONE")),
                    masterAdjustments = ColorAdjustments.fromJson(root.optJSONObject("masterAdjustments"))
                )
            } catch (_: Exception) {
                TimelineState()
            }
        }
    }
}

enum class TemplateCategory(val label: String) {
    TRENDING("Trending"),
    REELS("Reels"),
    SHORTS("Shorts"),
    CINEMATIC("Cinematic"),
    BIRTHDAY("Birthday"),
    TRAVEL("Travel"),
    BUSINESS("Business")
}

data class VideoTemplate(
    val id: String,
    val title: String,
    val category: TemplateCategory,
    val durationSec: Int,
    val clipSlots: Int,
    val aspectRatio: AspectRatioOption,
    val filterPreset: FilterPreset,
    val transition: TransitionType,
    val bpm: Int,
    val suggestedAudioTitle: String,
    val sampleTexts: List<String>,
    val previewDrawableKey: String,
    val accentHex: Long,
    val usesLabel: String,
    val description: String
)

object TemplateCatalog {
    val allTemplates: List<VideoTemplate> = listOf(
        VideoTemplate(
            id = "tpl_cyber_pulse",
            title = "Neon Tokyo Velocity",
            category = TemplateCategory.TRENDING,
            durationSec = 15,
            clipSlots = 4,
            aspectRatio = AspectRatioOption.RATIO_9_16,
            filterPreset = FilterPreset.CYBER_NEON,
            transition = TransitionType.GLITCH_CUT,
            bpm = 128,
            suggestedAudioTitle = "Cyber Pulse 128 BPM",
            sampleTexts = listOf("NIGHT DRIVE", "TOKYO DRIFT // 24FPS"),
            previewDrawableKey = "cinematic",
            accentHex = 0xFF8B5CF6,
            usesLabel = "428K uses",
            description = "Beat-synced velocity cuts with electric violet glow and glitch transitions."
        ),
        VideoTemplate(
            id = "tpl_alpine_horizon",
            title = "Golden Alpine Odyssey",
            category = TemplateCategory.TRAVEL,
            durationSec = 22,
            clipSlots = 3,
            aspectRatio = AspectRatioOption.RATIO_9_16,
            filterPreset = FilterPreset.WARM_GOLDEN,
            transition = TransitionType.CROSSFADE,
            bpm = 96,
            suggestedAudioTitle = "Lo-Fi Sunset Horizon",
            sampleTexts = listOf("BEYOND THE CLOUDS", "ALTITUDE 3,400M"),
            previewDrawableKey = "travel",
            accentHex = 0xFFF59E0B,
            usesLabel = "194K uses",
            description = "Warm golden-hour travel montage with smooth dissolves and serif titles."
        ),
        VideoTemplate(
            id = "tpl_studio_launch",
            title = "Minimalist Tech Launch",
            category = TemplateCategory.BUSINESS,
            durationSec = 18,
            clipSlots = 3,
            aspectRatio = AspectRatioOption.RATIO_16_9,
            filterPreset = FilterPreset.CINEMA_TEAL,
            transition = TransitionType.SLIDE_LEFT,
            bpm = 112,
            suggestedAudioTitle = "Future Bass Clean",
            sampleTexts = listOf("INTRODUCING NEXT GEN", "ENGINEERED FOR SPEED"),
            previewDrawableKey = "business",
            accentHex = 0xFF38BDF8,
            usesLabel = "86K uses",
            description = "Crisp architectural product showcase with clean slide transitions."
        ),
        VideoTemplate(
            id = "tpl_reels_beatdrop",
            title = "60s Viral Beat Drop",
            category = TemplateCategory.REELS,
            durationSec = 12,
            clipSlots = 5,
            aspectRatio = AspectRatioOption.RATIO_9_16,
            filterPreset = FilterPreset.VIVID_POP,
            transition = TransitionType.ZOOM_IN,
            bpm = 132,
            suggestedAudioTitle = "Cyber Pulse 128 BPM",
            sampleTexts = listOf("WAIT FOR THE DROP", "PURE ENERGY"),
            previewDrawableKey = "cinematic",
            accentHex = 0xFFEC4899,
            usesLabel = "612K uses",
            description = "High-retention Reels pacing with zoom punches and bold kinetic captions."
        ),
        VideoTemplate(
            id = "tpl_shorts_story",
            title = "60s Creator Hook Shorts",
            category = TemplateCategory.SHORTS,
            durationSec = 16,
            clipSlots = 3,
            aspectRatio = AspectRatioOption.RATIO_9_16,
            filterPreset = FilterPreset.DREAMY_SOFT,
            transition = TransitionType.FLASH_WHITE,
            bpm = 118,
            suggestedAudioTitle = "Pop Upbeat Spark",
            sampleTexts = listOf("3 SECRETS NOBODY TELLS YOU", "SAVE THIS FOR LATER"),
            previewDrawableKey = "travel",
            accentHex = 0xFF10B981,
            usesLabel = "315K uses",
            description = "Hook-first YouTube Shorts structure with bold pop-bounce subtitles."
        ),
        VideoTemplate(
            id = "tpl_cinema_trailer",
            title = "Anamorphic Film Trailer",
            category = TemplateCategory.CINEMATIC,
            durationSec = 24,
            clipSlots = 4,
            aspectRatio = AspectRatioOption.RATIO_16_9,
            filterPreset = FilterPreset.NOIR_MONO,
            transition = TransitionType.DISSOLVE,
            bpm = 84,
            suggestedAudioTitle = "Cinematic Swell",
            sampleTexts = listOf("A MAYA STUDIO ORIGINAL", "COMING SOON"),
            previewDrawableKey = "business",
            accentHex = 0xFFA78BFA,
            usesLabel = "142K uses",
            description = "Letterbox film mood with high-contrast grading and dramatic swells."
        ),
        VideoTemplate(
            id = "tpl_birthday_celebration",
            title = "Neon Birthday Flashback",
            category = TemplateCategory.BIRTHDAY,
            durationSec = 15,
            clipSlots = 4,
            aspectRatio = AspectRatioOption.RATIO_9_16,
            filterPreset = FilterPreset.VINTAGE_FILM,
            transition = TransitionType.FLASH_WHITE,
            bpm = 120,
            suggestedAudioTitle = "Pop Upbeat Spark",
            sampleTexts = listOf("HAPPY BIRTHDAY!", "BEST MOMENTS OF THE YEAR"),
            previewDrawableKey = "travel",
            accentHex = 0xFFF43F5E,
            usesLabel = "259K uses",
            description = "Celebratory throwback reel with flash cuts, vintage warmth, and confetti stickers."
        )
    )

    val popularEffects: List<Pair<String, FilterPreset>> = listOf(
        "Cyber Neon" to FilterPreset.CYBER_NEON,
        "Cinema Teal" to FilterPreset.CINEMA_TEAL,
        "Golden Hour" to FilterPreset.WARM_GOLDEN,
        "Noir Contrast" to FilterPreset.NOIR_MONO,
        "35mm Vintage" to FilterPreset.VINTAGE_FILM,
        "Vivid Pop" to FilterPreset.VIVID_POP,
        "Dreamy Glow" to FilterPreset.DREAMY_SOFT
    )
}

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    RES_720P("720p", 720, 1280),
    RES_1080P("1080p", 1080, 1920),
    RES_4K("4K", 2160, 3840);

    companion object {
        fun fromLabel(label: String): ExportResolution =
            entries.firstOrNull { it.label == label } ?: RES_1080P
    }
}

enum class ExportQuality(val label: String, val bitrateMbps: Float) {
    STANDARD("Standard", 6f),
    HIGH("High", 12f),
    ULTRA("Ultra Studio", 24f)
}

enum class VideoCodecOption(val label: String, val subtitle: String, val mimeType: String) {
    H264("AVC (H.264)", "Faster, universal compatibility", "video/avc"),
    H265("HEVC (H.265)", "Higher efficiency, smaller file", "video/hevc")
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.RES_1080P,
    val fps: Int = 30,
    val quality: ExportQuality = ExportQuality.HIGH,
    val codec: VideoCodecOption = VideoCodecOption.H264,
    val bitrateMbps: Float = 12f,
    val hdrEnabled: Boolean = false
)

sealed interface ExportProgressState {
    data object Idle : ExportProgressState
    data class Exporting(val progressPercent: Int, val statusLabel: String) : ExportProgressState
    data class Completed(
        val filePath: String,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val savedGalleryUri: String?
    ) : ExportProgressState
    data class Error(val message: String) : ExportProgressState
}
