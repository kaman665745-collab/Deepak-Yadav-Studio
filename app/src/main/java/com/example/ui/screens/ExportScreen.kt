package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExportConfig
import com.example.data.model.ExportProgressState
import com.example.data.model.ExportQuality
import com.example.data.model.ExportResolution
import com.example.data.model.VideoCodecOption
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.PlayheadAmber
import com.example.ui.theme.RecordRose
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.WaveformEmerald
import com.example.ui.viewmodel.ActiveEditorSession
import com.example.ui.viewmodel.StudioViewModel
import java.util.Locale

@Composable
fun ExportScreen(
    viewModel: StudioViewModel,
    session: ActiveEditorSession,
    config: ExportConfig,
    exportState: ExportProgressState,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    BackHandler {
        if (exportState is ExportProgressState.Exporting) {
            viewModel.cancelExport()
        }
        onBack()
    }

    LaunchedEffect(exportState) {
        if (exportState is ExportProgressState.Completed) {
            viewModel.saveCurrentProjectNow("EXPORTED", exportState.filePath)
        }
    }

    val durationSec = (session.timeline.totalDurationMs / 1000f).coerceAtLeast(1f)
    val estimatedMb = (config.bitrateMbps * durationSec / 8f).coerceAtLeast(0.4f)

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
                    modifier = Modifier.testTag("export_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Editor")
                }
                Column {
                    Text("Export Studio", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${session.title} • ${session.timeline.aspectRatio.label} • ${formatDurationShort(session.timeline.totalDurationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlue
                    )
                }
            }
            Surface(
                color = ElectricViolet.copy(alpha = 0.2f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "MP4",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricViolet,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // HDR & Output Format Card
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
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("HDR Tone Pipeline", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Preserve highlight headroom when supported by hardware",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.hdrEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateExportConfig { it.copy(hdrEnabled = enabled) }
                                }
                            )
                        }

                        // Resolution
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Resolution", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExportResolution.entries.forEach { res ->
                                    FilterChip(
                                        selected = config.resolution == res,
                                        onClick = { viewModel.updateExportConfig { it.copy(resolution = res) } },
                                        label = { Text(res.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricViolet.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier.testTag("export_res_${res.label}")
                                    )
                                }
                            }
                            if (config.resolution == ExportResolution.RES_4K) {
                                Text(
                                    text = "4K encoding uses hardware MediaCodec where supported by device.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PlayheadAmber
                                )
                            }
                        }

                        // Frame Rate
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Frames Per Second (FPS)", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(24, 30, 60).forEach { fps ->
                                    FilterChip(
                                        selected = config.fps == fps,
                                        onClick = { viewModel.updateExportConfig { it.copy(fps = fps) } },
                                        label = { Text("$fps FPS") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricViolet.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier.testTag("export_fps_$fps")
                                    )
                                }
                            }
                        }

                        // Codec Selection
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Video Codec", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            VideoCodecOption.entries.forEach { codec ->
                                val selected = config.codec == codec
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) ElectricViolet.copy(alpha = 0.16f) else StudioSurfaceElevated)
                                        .border(
                                            1.dp,
                                            if (selected) ElectricViolet else StudioBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { viewModel.updateExportConfig { it.copy(codec = codec) } }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(codec.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = codec.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PlayheadAmber)
                                    }
                                }
                            }
                        }

                        // Quality & Bitrate
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quality Preset & Bitrate", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExportQuality.entries.forEach { q ->
                                    FilterChip(
                                        selected = config.quality == q,
                                        onClick = {
                                            viewModel.updateExportConfig {
                                                it.copy(quality = q, bitrateMbps = q.bitrateMbps)
                                            }
                                        },
                                        label = { Text(q.label) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Target Bitrate", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = String.format(Locale.US, "%.1f Mbps", config.bitrateMbps),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PlayheadAmber
                                )
                            }
                            Slider(
                                value = config.bitrateMbps,
                                onValueChange = { mbps -> viewModel.updateExportConfig { it.copy(bitrateMbps = mbps) } },
                                valueRange = 2f..50f,
                                colors = SliderDefaults.colors(thumbColor = PlayheadAmber, activeTrackColor = PlayheadAmber)
                            )
                        }
                    }
                }
            }

            // Estimated Size & Primary Export Action
            item {
                Text(
                    text = String.format(
                        Locale.US,
                        "Estimated MP4 size: %.1f MB (%d clip(s), %d audio track(s))",
                        estimatedMb,
                        session.timeline.clips.size,
                        session.timeline.audioClips.size
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Export State Card
            item {
                when (exportState) {
                    is ExportProgressState.Idle -> {
                        Button(
                            onClick = { viewModel.startExport() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.horizontalGradient(listOf(ElectricViolet, ElectricBlue)))
                                .testTag("start_export_button")
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Render & Export ${config.resolution.label} MP4",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    is ExportProgressState.Exporting -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ElectricBlue, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(exportState.statusLabel, style = MaterialTheme.typography.titleSmall)
                                    Text("${exportState.progressPercent}%", color = ElectricBlue, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = ElectricViolet
                                )
                                OutlinedButton(
                                    onClick = { viewModel.cancelExport() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cancel_export_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cancel Render")
                                }
                            }
                        }
                    }

                    is ExportProgressState.Completed -> {
                        val sizeMb = exportState.fileSizeBytes / (1024f * 1024f)
                        Surface(
                            color = WaveformEmerald.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, WaveformEmerald, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WaveformEmerald)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Export Complete!", style = MaterialTheme.typography.titleMedium, color = WaveformEmerald)
                                }
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Rendered %.2f MB MP4 (%s). %s",
                                        sizeMb,
                                        formatDurationShort(exportState.durationMs),
                                        if (exportState.savedGalleryUri != null) "Saved to Movies/MayaVideoStudio." else "Saved to studio storage."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val shareIntent = viewModel.buildShareExportIntent(exportState.filePath)
                                            if (shareIntent != null) {
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Maya Video"))
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("share_export_button")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share Video")
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.resetExportState() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.HighQuality, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("New Export")
                                    }
                                }
                            }
                        }
                    }

                    is ExportProgressState.Error -> {
                        Surface(
                            color = RecordRose.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, RecordRose, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Export Error", style = MaterialTheme.typography.titleSmall, color = RecordRose)
                                Text(exportState.message, style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = { viewModel.startExport() },
                                    colors = ButtonDefaults.buttonColors(containerColor = RecordRose)
                                ) {
                                    Text("Retry Export")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
