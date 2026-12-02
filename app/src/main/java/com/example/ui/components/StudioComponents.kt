package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ColorMatrix
import com.example.R
import com.example.data.model.ColorAdjustments
import com.example.data.model.FilterPreset
import java.util.Locale

@DrawableRes
fun resolveTemplateDrawable(key: String?): Int = when (key) {
    "cinematic" -> R.drawable.img_template_cinematic_1796216572568
    "travel" -> R.drawable.img_template_travel_1796216572387
    "business" -> R.drawable.img_template_business_1796216573331
    else -> R.drawable.img_hero_studio_1796216570908
}

fun formatTimecode(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val centis = (safe % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
}

fun formatDurationShort(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

fun buildPreviewColorMatrix(
    filter: FilterPreset,
    adjustments: ColorAdjustments
): ColorMatrix {
    val sat = (filter.saturationMult + adjustments.saturation).coerceIn(0f, 2.5f)
    val satMatrix = ColorMatrix().apply { setToSaturation(sat) }

    val contrast = (1f + filter.contrastBoost + adjustments.contrast).coerceIn(0.3f, 2.2f)
    val brightnessOffset = ((filter.brightnessBoost + adjustments.brightness) * 255f).coerceIn(-160f, 160f)
    val translate = (1f - contrast) * 128f + brightnessOffset
    val warmShift = adjustments.temperature * 28f

    val bcMatrix = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate + warmShift,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate - warmShift,
            0f, 0f, 0f, 1f, 0f
        )
    )
    satMatrix.timesAssign(bcMatrix)
    return satMatrix
}
