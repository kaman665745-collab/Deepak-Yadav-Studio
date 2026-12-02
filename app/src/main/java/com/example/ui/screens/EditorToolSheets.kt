package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioClip
import com.example.data.model.ColorAdjustments
import com.example.data.model.FilterPreset
import com.example.data.model.TextAnimationType
import com.example.data.model.TextOverlayLayer
import com.example.data.model.TransitionType
import com.example.data.model.VideoClip
import com.example.ui.theme.EditorFontOption
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.PlayheadAmber
import com.example.ui.theme.RecordRose
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.WaveformEmerald

enum class EditorToolTab(val label: String) {
    EDIT("Edit"),
    TRANSFORM("Crop & Move"),
    FILTERS("Filters"),
    ADJUST("Adjust"),
    TEXT("Text"),
    STICKERS("Stickers"),
    TRANSITIONS("Transitions"),
    KEYFRAMES("Keyframes"),
    AUDIO("Audio")
}

@Composable
fun EditorToolPanel(
    activeTab: EditorToolTab,
    selectedClip: VideoClip?,
    selectedAudio: AudioClip?,
    selectedText: TextOverlayLayer?,
    masterFilter: FilterPreset,
    masterAdjustments: ColorAdjustments,
    canMergeNext: Boolean,
    onSplit: () -> Unit,
    onMergeNext: (String) -> Unit,
    onTrim: (String, Long, Long) -> Unit,
    onSpeed: (String, Float) -> Unit,
    onReverse: (String) -> Unit,
    onRotate: (String) -> Unit,
    onTransform: (String, Float, Float, Float) -> Unit,
    onCrop: (String, Float, Float, Float, Float) -> Unit,
    onDuplicate: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onFilter: (String?, FilterPreset) -> Unit,
    onAdjustments: (String?, ColorAdjustments) -> Unit,
    onTransition: (String, TransitionType) -> Unit,
    onAddKeyframe: (String) -> Unit,
    onAddText: (String, String, Long, TextAnimationType) -> Unit,
    onUpdateText: (TextOverlayLayer) -> Unit,
    onDeleteText: (String) -> Unit,
    onAddSticker: (String, String) -> Unit,
    onUpdateAudio: (AudioClip) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onOpenAudioStudio: () -> Unit
) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            when (activeTab) {
                EditorToolTab.EDIT -> {
                    if (selectedClip == null) {
                        EmptyToolHint("Tap a video or photo clip on the timeline to trim, split, speed-ramp, or reverse.")
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToolPillButton(Icons.Rounded.ContentCut, "Split", testTag = "editor_split_btn", onClick = onSplit)
                            ToolPillButton(Icons.Rounded.RotateRight, "Rotate", onClick = { onRotate(selectedClip.id) })
                            ToolPillButton(
                                Icons.Rounded.SwapHoriz,
                                if (selectedClip.reversed) "Reversed" else "Reverse",
                                highlighted = selectedClip.reversed,
                                onClick = { onReverse(selectedClip.id) }
                            )
                            if (canMergeNext) {
                                ToolPillButton(
                                    Icons.AutoMirrored.Rounded.CallMerge,
                                    "Merge",
                                    onClick = { onMergeNext(selectedClip.id) }
                                )
                            }
                            ToolPillButton(Icons.Rounded.ContentCopy, "Duplicate", onClick = { onDuplicate(selectedClip.id) })
                            ToolPillButton(Icons.Rounded.Delete, "Delete", tint = RecordRose, onClick = { onDeleteClip(selectedClip.id) })
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Speed & Trim controls
                        val dur = selectedClip.sourceDurationMs.coerceAtLeast(1000L).toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Speed: ${"%.2f".format(selectedClip.speed)}x", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { sp ->
                                    FilterChip(
                                        selected = kotlin.math.abs(selectedClip.speed - sp) < 0.05f,
                                        onClick = { onSpeed(selectedClip.id, sp) },
                                        label = { Text("${sp}x", style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricViolet,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Trim In/Out (${selectedClip.trimStartMs / 1000f}s - ${selectedClip.trimEndMs / 1000f}s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Slider(
                                value = (selectedClip.trimStartMs / dur).coerceIn(0f, 0.85f),
                                onValueChange = { frac ->
                                    val newStart = (frac * dur).toLong()
                                    onTrim(selectedClip.id, newStart, selectedClip.trimEndMs)
                                },
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                            )
                            Slider(
                                value = (selectedClip.trimEndMs / dur).coerceIn(0.15f, 1f),
                                onValueChange = { frac ->
                                    val newEnd = (frac * dur).toLong()
                                    onTrim(selectedClip.id, selectedClip.trimStartMs, newEnd)
                                },
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = ElectricViolet, activeTrackColor = ElectricViolet)
                            )
                        }
                    }
                }

                EditorToolTab.TRANSFORM -> {
                    if (selectedClip == null) {
                        EmptyToolHint("Select a clip to crop, zoom, or reposition on canvas.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LabeledSlider("Zoom Scale (${"%.2f".format(selectedClip.scale)}x)", selectedClip.scale, 0.5f..2.5f) {
                                onTransform(selectedClip.id, it, selectedClip.offsetX, selectedClip.offsetY)
                            }
                            LabeledSlider("Pan Horizontal", selectedClip.offsetX, -0.5f..0.5f) {
                                onTransform(selectedClip.id, selectedClip.scale, it, selectedClip.offsetY)
                            }
                            LabeledSlider("Crop Margins", selectedClip.cropLeft, 0f..0.35f) { margin ->
                                onCrop(selectedClip.id, margin, margin, 1f - margin, 1f - margin)
                            }
                        }
                    }
                }

                EditorToolTab.FILTERS -> {
                    val activeFilter = selectedClip?.filterPreset ?: masterFilter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPreset.entries.forEach { preset ->
                            val selected = preset == activeFilter
                            Surface(
                                color = if (selected) ElectricViolet else Color(0xFF252536),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (selected) ElectricBlue else StudioBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onFilter(selectedClip?.id, preset) }
                            ) {
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                EditorToolTab.ADJUST -> {
                    val adj = selectedClip?.adjustments ?: masterAdjustments
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        LabeledSlider("Brightness", adj.brightness, -0.6f..0.6f) {
                            onAdjustments(selectedClip?.id, adj.copy(brightness = it))
                        }
                        LabeledSlider("Contrast", adj.contrast, -0.6f..0.6f) {
                            onAdjustments(selectedClip?.id, adj.copy(contrast = it))
                        }
                        LabeledSlider("Saturation", adj.saturation, -0.8f..0.8f) {
                            onAdjustments(selectedClip?.id, adj.copy(saturation = it))
                        }
                        LabeledSlider("Warmth / Temp", adj.temperature, -0.6f..0.6f) {
                            onAdjustments(selectedClip?.id, adj.copy(temperature = it))
                        }
                    }
                }

                EditorToolTab.TEXT -> {
                    var draftText by remember(selectedText?.id) {
                        mutableStateOf(selectedText?.text ?: "")
                    }
                    var chosenFont by remember(selectedText?.id) {
                        mutableStateOf(selectedText?.fontKey ?: "SPACE_GROTESK")
                    }
                    var chosenAnim by remember(selectedText?.id) {
                        mutableStateOf(selectedText?.animationType ?: TextAnimationType.FADE_UP)
                    }
                    var chosenColor by remember(selectedText?.id) {
                        mutableStateOf(selectedText?.colorHex ?: 0xFFFFFFFF)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = {
                                draftText = it
                                if (selectedText != null) {
                                    onUpdateText(selectedText.copy(text = it))
                                }
                            },
                            placeholder = { Text("Enter headline or subtitle...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_text_input")
                        )
                        Button(
                            onClick = {
                                if (selectedText != null) {
                                    onUpdateText(
                                        selectedText.copy(
                                            text = draftText.ifBlank { "MAYA STUDIO" },
                                            fontKey = chosenFont,
                                            colorHex = chosenColor,
                                            animationType = chosenAnim
                                        )
                                    )
                                } else {
                                    onAddText(
                                        draftText.ifBlank { "MAYA STUDIO" },
                                        chosenFont,
                                        chosenColor,
                                        chosenAnim
                                    )
                                    draftText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            modifier = Modifier.testTag("editor_add_text_btn")
                        ) {
                            Text(if (selectedText != null) "Update" else "Add")
                        }
                        if (selectedText != null) {
                            IconButton(onClick = { onDeleteText(selectedText.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete text", tint = RecordRose)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorFontOption.entries.forEach { fontOpt ->
                            FilterChip(
                                selected = chosenFont == fontOpt.key,
                                onClick = {
                                    chosenFont = fontOpt.key
                                    selectedText?.let { onUpdateText(it.copy(fontKey = fontOpt.key)) }
                                },
                                label = {
                                    Text(
                                        fontOpt.displayName,
                                        fontFamily = fontOpt.fontFamily,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(0xFFFFFFFF, 0xFFFBBF24, 0xFF38BDF8, 0xFFA78BFA, 0xFFF43F5E).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (chosenColor == hex) 2.5.dp else 1.dp,
                                        color = if (chosenColor == hex) ElectricBlue else StudioBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        chosenColor = hex
                                        selectedText?.let { onUpdateText(it.copy(colorHex = hex)) }
                                    }
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        TextAnimationType.entries.forEach { anim ->
                            FilterChip(
                                selected = chosenAnim == anim,
                                onClick = {
                                    chosenAnim = anim
                                    selectedText?.let { onUpdateText(it.copy(animationType = anim)) }
                                },
                                label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                EditorToolTab.STICKERS -> {
                    val stickers = listOf(
                        "4K HDR" to "HDR",
                        "REC ●" to "REC",
                        "TRENDING" to "FIRE",
                        "AI CUT" to "SPARK",
                        "CINEMA" to "FILM",
                        "FOLLOW +" to "PLUS"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        stickers.forEach { (label, key) ->
                            Surface(
                                color = ElectricViolet.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .border(1.dp, ElectricViolet.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    .clickable { onAddSticker(label, key) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }

                EditorToolTab.TRANSITIONS -> {
                    if (selectedClip == null) {
                        EmptyToolHint("Select a clip to customize its incoming transition.")
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransitionType.entries.forEach { tr ->
                                FilterChip(
                                    selected = selectedClip.transitionIn == tr,
                                    onClick = { onTransition(selectedClip.id, tr) },
                                    label = { Text(tr.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue,
                                        selectedLabelColor = Color.Black
                                    )
                                )
                            }
                        }
                    }
                }

                EditorToolTab.KEYFRAMES -> {
                    if (selectedClip == null) {
                        EmptyToolHint("Select a clip and move the playhead to drop scale/position keyframes.")
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Keyframes (${selectedClip.keyframes.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Adjust zoom/position in Crop & Move, then pin a keyframe.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onAddKeyframe(selectedClip.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = PlayheadAmber, contentColor = Color.Black)
                            ) {
                                Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Keyframe")
                            }
                        }
                    }
                }

                EditorToolTab.AUDIO -> {
                    if (selectedAudio == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Add music, SFX, or voiceover narration",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenAudioStudio,
                                colors = ButtonDefaults.buttonColors(containerColor = WaveformEmerald, contentColor = Color.Black),
                                modifier = Modifier.testTag("editor_open_audio_studio")
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Audio Studio")
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(selectedAudio.title, style = MaterialTheme.typography.titleSmall, color = WaveformEmerald)
                                Row {
                                    OutlinedButton(onClick = onOpenAudioStudio) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add More")
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(onClick = { onDeleteAudio(selectedAudio.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove audio", tint = RecordRose)
                                    }
                                }
                            }
                            LabeledSlider("Volume (${(selectedAudio.volume * 100).toInt()}%)", selectedAudio.volume, 0f..2f) {
                                onUpdateAudio(selectedAudio.copy(volume = it))
                            }
                            LabeledSlider("Fade In (${selectedAudio.fadeInMs}ms)", selectedAudio.fadeInMs.toFloat(), 0f..3000f) {
                                onUpdateAudio(selectedAudio.copy(fadeInMs = it.toLong()))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolPillButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    tint: Color = Color.White,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) ElectricViolet else Color(0xFF242436),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricViolet)
        )
    }
}

@Composable
private fun EmptyToolHint(msg: String) {
    Text(
        text = msg,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 10.dp)
    )
}
