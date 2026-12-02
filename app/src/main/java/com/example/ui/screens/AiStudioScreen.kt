package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.AiStudioAssetDoc
import com.example.data.remote.AiStudioMode
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.PlayheadAmber
import com.example.ui.theme.RecordRose
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.WaveformEmerald
import com.example.ui.viewmodel.AiGenerationState
import com.example.ui.viewmodel.CloudStreamState
import java.util.Locale

@Composable
fun AiStudioScreen(
    aiState: AiGenerationState,
    aiAssetsState: CloudStreamState<List<AiStudioAssetDoc>>,
    externalVideoApiUrl: String,
    onGenerate: (AiStudioMode, String) -> Unit,
    onSaveResult: (AiStudioMode, String, String) -> Unit,
    onApplyToTimeline: (String) -> Unit,
    onDeleteAsset: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedMode by remember { mutableStateOf(AiStudioMode.SCRIPT) }
    var promptText by remember { mutableStateOf("") }
    var isSpeakingTts by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val starterChips = remember(selectedMode) {
        when (selectedMode) {
            AiStudioMode.SCRIPT -> listOf("Tech product 30s reveal", "Solo travel cinematic vlog", "Morning creator routine")
            AiStudioMode.TITLES -> listOf("AI video editing tips", "Night street photography", "Home studio desk setup")
            AiStudioMode.CAPTIONS -> listOf("Neon cyber edit launch", "Weekend mountain hike", "App showcase reel")
            AiStudioMode.IDEAS -> listOf("2026 short-form video trends", "Trending transition hooks", "Faceless AI storytelling")
            AiStudioMode.STORY -> listOf("A lone runner at dawn", "Cyberpunk Tokyo midnight", "Small cafe transformation")
            AiStudioMode.EDIT_ADVICE -> listOf("Boost 3-second retention", "Make pacing snappier", "Warm film color look")
            AiStudioMode.VOICEOVER -> listOf("Inspiring 20s travel narrator", "Bold tech launch voiceover", "Calm documentary intro")
        }
    }

    val savedAssets = (aiAssetsState as? CloudStreamState.Ready)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ElectricViolet,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Maya AI Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Powered by Firebase AI Logic • Low-latency scripts, Search-grounded trends & TTS voiceover",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mode Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiStudioMode.entries, key = { it.key }) { mode ->
                    val selected = mode == selectedMode
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.title) },
                        leadingIcon = if (mode.usesSearchGrounding) {
                            { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else if (mode.isLowLatency) {
                            { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("ai_mode_${mode.key.lowercase()}")
                    )
                }
            }
        }

        // Prompt Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioBorder, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedMode.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = selectedMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (selectedMode.usesSearchGrounding) {
                                ElectricBlue.copy(alpha = 0.18f)
                            } else if (selectedMode.isLowLatency) {
                                WaveformEmerald.copy(alpha = 0.18f)
                            } else {
                                ElectricViolet.copy(alpha = 0.18f)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = selectedMode.modelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedMode.usesSearchGrounding) ElectricBlue else if (selectedMode.isLowLatency) WaveformEmerald else ElectricViolet,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = {
                            Text("Describe your video topic, vibe, or target audience...")
                        },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricViolet,
                            unfocusedBorderColor = StudioBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_prompt_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(starterChips) { chip ->
                            Surface(
                                color = StudioSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                                    .clickable { promptText = chip }
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { onGenerate(selectedMode, promptText) },
                        enabled = aiState !is AiGenerationState.Loading && aiState !is AiGenerationState.Streaming,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(ElectricViolet, ElectricBlue)))
                            .testTag("ai_generate_button")
                    ) {
                        if (aiState is AiGenerationState.Loading || aiState is AiGenerationState.Streaming) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating with Gemini...", color = Color.White, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate ${selectedMode.title}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Generation Output Card
        if (aiState !is AiGenerationState.Idle) {
            item {
                val displayText = when (aiState) {
                    is AiGenerationState.Loading -> "Connecting to Gemini via App Check..."
                    is AiGenerationState.Streaming -> aiState.text
                    is AiGenerationState.Success -> aiState.text
                    is AiGenerationState.Error -> aiState.message
                    AiGenerationState.Idle -> ""
                }
                val isError = aiState is AiGenerationState.Error

                Surface(
                    color = if (isError) RecordRose.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isError) RecordRose.copy(alpha = 0.45f) else ElectricViolet.copy(alpha = 0.45f),
                            RoundedCornerShape(20.dp)
                        )
                        .testTag("ai_output_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (aiState) {
                                    is AiGenerationState.Streaming -> "Streaming Output..."
                                    is AiGenerationState.Success -> "Generated ${aiState.mode.title}"
                                    is AiGenerationState.Error -> "Generation Error"
                                    else -> "Working..."
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isError) RecordRose else ElectricBlue
                            )
                            if (aiState is AiGenerationState.Success) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(aiState.text))
                                        onShowMessage("Copied to clipboard")
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (aiState is AiGenerationState.Success) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onSaveResult(aiState.mode, aiState.prompt, aiState.text) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_save_asset_button")
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save", maxLines = 1)
                                }
                                Button(
                                    onClick = { onApplyToTimeline(aiState.text) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_apply_timeline_button")
                                ) {
                                    Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Text", maxLines = 1)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = {
                                    if (!ttsReady) {
                                        onShowMessage("On-device TTS voice engine is initializing...")
                                        return@OutlinedButton
                                    }
                                    if (isSpeakingTts) {
                                        tts.stop()
                                        isSpeakingTts = false
                                    } else {
                                        tts.speak(aiState.text.take(2500), TextToSpeech.QUEUE_FLUSH, null, "maya_vo")
                                        isSpeakingTts = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_tts_speak_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeakingTts) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isSpeakingTts) "Stop Voiceover Preview" else "Preview Voiceover with On-Device TTS")
                            }
                        }
                    }
                }
            }
        }

        // External Video & Masking Service Integration Status
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = PlayheadAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "External Video & Masking Pipelines",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Gemini scripts, titles, captions, Search trends, AutoCut & TTS run natively now. Heavy cloud GPU jobs (Text-to-Video, Image-to-Video, Cloud Background Removal) connect to your custom backend endpoint.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExternalPipelineRow(
                        name = "Text-to-Video Generator",
                        configured = externalVideoApiUrl.isNotBlank(),
                        endpoint = externalVideoApiUrl
                    )
                    ExternalPipelineRow(
                        name = "Image-to-Video Motion",
                        configured = externalVideoApiUrl.isNotBlank(),
                        endpoint = externalVideoApiUrl
                    )
                    ExternalPipelineRow(
                        name = "AI Background Removal",
                        configured = externalVideoApiUrl.isNotBlank(),
                        endpoint = externalVideoApiUrl
                    )
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("configure_external_api_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (externalVideoApiUrl.isBlank()) "Configure External Video API in Settings" else "Manage Endpoint: $externalVideoApiUrl")
                    }
                }
            }
        }

        // Saved AI Studio Library
        item {
            Text(
                text = "Saved AI Studio Library (${savedAssets.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        when (aiAssetsState) {
            is CloudStreamState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricViolet, modifier = Modifier.size(28.dp))
                    }
                }
            }
            is CloudStreamState.Error -> {
                item {
                    Text(
                        text = aiAssetsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = RecordRose
                    )
                }
            }
            is CloudStreamState.Ready -> {
                if (savedAssets.isEmpty()) {
                    item {
                        Text(
                            text = "Generate a script, title pack, or voiceover above and tap Save to sync it to Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(savedAssets, key = { it.id }) { asset ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = ElectricViolet.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "${asset.kind} • ${asset.modelUsed}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Row {
                                        TextButton(onClick = { onApplyToTimeline(asset.resultText) }) {
                                            Text("Use", color = ElectricBlue)
                                        }
                                        IconButton(onClick = { onDeleteAsset(asset.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete AI asset",
                                                tint = RecordRose
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = asset.prompt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = asset.resultText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ExternalPipelineRow(
    name: String,
    configured: Boolean,
    endpoint: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (configured) {
                Text(
                    text = endpoint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            color = if (configured) WaveformEmerald.copy(alpha = 0.18f) else PlayheadAmber.copy(alpha = 0.18f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = if (configured) "Endpoint Ready" else "External API Required",
                style = MaterialTheme.typography.labelSmall,
                color = if (configured) WaveformEmerald else PlayheadAmber,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
