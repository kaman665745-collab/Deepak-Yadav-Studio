package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.AudioClip
import com.example.data.model.AudioTrackType
import com.example.media.BuiltinAudioItem
import com.example.media.BuiltinAudioSynth
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.RecordRose
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.WaveformEmerald
import com.example.ui.viewmodel.ActiveEditorSession
import com.example.ui.viewmodel.StudioViewModel
import kotlin.math.roundToInt

@Composable
fun AudioStudioScreen(
    viewModel: StudioViewModel,
    session: ActiveEditorSession,
    isRecording: Boolean,
    recordingAmplitude: Float,
    recordingDurationMs: Long,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var filterTab by remember { mutableStateOf<AudioTrackType?>(null) }
    var previewPlayingId by remember { mutableStateOf<String?>(null) }
    var micPermissionDenied by remember { mutableStateOf(false) }

    val previewPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        previewPlayingId = null
                    }
                }
            })
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewPlayer.release()
        }
    }

    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            viewModel.toggleVoiceRecording()
        } else {
            micPermissionDenied = true
            viewModel.showBanner("Microphone permission is needed to record voiceovers.")
        }
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAudioUri(uri)
        }
    }

    val catalogItems = remember(filterTab) {
        if (filterTab == null) BuiltinAudioSynth.catalog
        else BuiltinAudioSynth.catalog.filter { it.trackType == filterTab }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("audio_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Editor")
                }
                Column {
                    Text(
                        text = "Audio Studio",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${session.timeline.audioClips.size} active track(s) on timeline",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaveformEmerald
                    )
                }
            }
            OutlinedButton(
                onClick = { importAudioLauncher.launch(arrayOf("audio/*")) },
                modifier = Modifier.testTag("import_audio_file_button")
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Voiceover Recorder Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isRecording) RecordRose else StudioBorder,
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(RecordRose.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = RecordRose)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Voiceover Recorder", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (isRecording) "Recording • ${formatDurationShort(recordingDurationMs)}" else "Record narration directly onto your timeline",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isRecording) RecordRose else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    if (isRecording) {
                                        viewModel.toggleVoiceRecording()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            viewModel.toggleVoiceRecording()
                                        } else {
                                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRecording) RecordRose else ElectricViolet
                                ),
                                modifier = Modifier.testTag("voice_record_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRecording) "Stop" else "Record")
                            }
                        }

                        // Live amplitude meter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSurfaceElevated)
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(20) { idx ->
                                val level = if (isRecording) {
                                    ((recordingAmplitude * (0.4f + (idx % 5) * 0.15f))).coerceIn(0.15f, 1f)
                                } else 0.18f
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height((20 * level).dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (isRecording) RecordRose else StudioBorder)
                                )
                            }
                        }

                        if (micPermissionDenied) {
                            Text(
                                text = "Microphone access denied. Tap Record again to grant audio permission.",
                                style = MaterialTheme.typography.labelSmall,
                                color = RecordRose
                            )
                        }
                    }
                }
            }

            // Active Timeline Audio Tracks & Mixing
            if (session.timeline.audioClips.isNotEmpty()) {
                item {
                    Text(
                        text = "Timeline Audio Tracks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(session.timeline.audioClips, key = { it.id }) { audioClip ->
                    ActiveAudioTrackCard(
                        clip = audioClip,
                        onUpdate = { viewModel.updateAudioClip(it) },
                        onDelete = { viewModel.removeAudioClip(audioClip.id) }
                    )
                }
            }

            // Built-in Music & Sound FX Library
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Built-in Music & Sound FX",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = filterTab == null,
                            onClick = { filterTab = null },
                            label = { Text("All") }
                        )
                        FilterChip(
                            selected = filterTab == AudioTrackType.MUSIC,
                            onClick = { filterTab = AudioTrackType.MUSIC },
                            label = { Text("Music") }
                        )
                        FilterChip(
                            selected = filterTab == AudioTrackType.SFX,
                            onClick = { filterTab = AudioTrackType.SFX },
                            label = { Text("SFX") }
                        )
                    }
                }
            }

            items(catalogItems, key = { it.id }) { item ->
                val isPreviewing = previewPlayingId == item.id
                BuiltinAudioRow(
                    item = item,
                    isPreviewing = isPreviewing,
                    onTogglePreview = {
                        if (isPreviewing) {
                            previewPlayer.pause()
                            previewPlayingId = null
                        } else {
                            val clip = BuiltinAudioSynth.ensureAudioClip(context, item, 0L)
                            previewPlayer.setMediaItem(MediaItem.fromUri(clip.uriString))
                            previewPlayer.prepare()
                            previewPlayer.play()
                            previewPlayingId = item.id
                        }
                    },
                    onAdd = { viewModel.addBuiltinAudio(item) }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun BuiltinAudioRow(
    item: BuiltinAudioItem,
    isPreviewing: Boolean,
    onTogglePreview: () -> Unit,
    onAdd: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onTogglePreview,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.trackType == AudioTrackType.SFX) ElectricBlue.copy(alpha = 0.18f)
                        else WaveformEmerald.copy(alpha = 0.18f)
                    )
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPreviewing) "Pause preview" else "Preview audio",
                    tint = if (item.trackType == AudioTrackType.SFX) ElectricBlue else WaveformEmerald
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${item.artistOrCategory} • ${formatDurationShort(item.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onAdd,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_audio_${item.id}")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Use", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ActiveAudioTrackCard(
    clip: AudioClip,
    onUpdate: (AudioClip) -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WaveformEmerald.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (clip.trackType == AudioTrackType.VOICEOVER) Icons.Rounded.Mic else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = WaveformEmerald
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(clip.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${clip.trackType.label} • ${formatDurationShort(clip.effectiveDurationMs)} • Vol ${(clip.volume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove audio track", tint = RecordRose)
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))

                // Waveform strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    clip.waveformSamples.take(28).forEach { amp ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((18 * amp.coerceIn(0.15f, 1f)).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(WaveformEmerald.copy(alpha = 0.75f))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Volume: ${(clip.volume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall
                )
                Slider(
                    value = clip.volume,
                    onValueChange = { onUpdate(clip.copy(volume = it)) },
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = WaveformEmerald, activeTrackColor = WaveformEmerald)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fade In: ${clip.fadeInMs}ms", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = clip.fadeInMs.toFloat(),
                            onValueChange = { onUpdate(clip.copy(fadeInMs = it.toLong())) },
                            valueRange = 0f..2000f
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fade Out: ${clip.fadeOutMs}ms", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = clip.fadeOutMs.toFloat(),
                            onValueChange = { onUpdate(clip.copy(fadeOutMs = it.toLong())) },
                            valueRange = 0f..2000f
                        )
                    }
                }

                if (clip.durationMs > 1200L) {
                    Text(
                        text = "Trim End: ${formatDurationShort(clip.trimEndMs)} / ${formatDurationShort(clip.durationMs)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = clip.trimEndMs.toFloat(),
                        onValueChange = { onUpdate(clip.copy(trimEndMs = it.toLong().coerceAtLeast(clip.trimStartMs + 500L))) },
                        valueRange = (clip.trimStartMs + 500L).toFloat()..clip.durationMs.toFloat()
                    )
                }
            }
        }
    }
}
