package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.AspectRatioOption
import com.example.data.model.FilterPreset
import com.example.data.model.MediaType
import com.example.data.model.TextAnimationType
import com.example.data.model.VideoClip
import com.example.ui.components.buildPreviewColorMatrix
import com.example.ui.components.formatTimecode
import com.example.ui.components.resolveTemplateDrawable
import com.example.ui.theme.EditorFontOption
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.FxTrackViolet
import com.example.ui.theme.PlayheadAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextTrackGold
import com.example.ui.theme.WaveformEmerald
import com.example.ui.viewmodel.ActiveEditorSession
import com.example.ui.viewmodel.StudioViewModel
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    session: ActiveEditorSession,
    canUndo: Boolean,
    canRedo: Boolean,
    isAutoCutting: Boolean,
    onBack: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    onOpenExport: () -> Unit
) {
    BackHandler {
        viewModel.stopPlayback()
        viewModel.saveCurrentProjectNow()
        onBack()
    }

    val context = LocalContext.current
    var activeToolTab by remember { mutableStateOf(EditorToolTab.EDIT) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMediaUris(uris)
        }
    }

    // ExoPlayer for real video clip playback & audio preview
    val videoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    val audioPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopPlayback()
            videoPlayer.release()
            audioPlayer.release()
        }
    }

    val currentClipInfo = remember(session.timeline, session.playheadMs) {
        session.timeline.clipAtTime(session.playheadMs)
    }
    val activeClip = currentClipInfo?.first
    val localClipOffsetMs = currentClipInfo?.second ?: 0L

    // Sync video ExoPlayer whenever active video clip or play state changes
    LaunchedEffect(activeClip?.id, activeClip?.uriString, session.isPlaying) {
        if (activeClip != null && activeClip.mediaType == MediaType.VIDEO && activeClip.uriString.isNotBlank()) {
            val targetUri = Uri.parse(activeClip.uriString)
            val currentUri = videoPlayer.currentMediaItem?.localConfiguration?.uri
            if (currentUri != targetUri) {
                videoPlayer.setMediaItem(MediaItem.fromUri(targetUri))
                videoPlayer.prepare()
            }
            videoPlayer.setPlaybackSpeed(activeClip.speed.coerceIn(0.25f, 4f))
            videoPlayer.volume = if (activeClip.muted) 0f else activeClip.volume.coerceIn(0f, 1f)
            val targetPos = (activeClip.trimStartMs + (localClipOffsetMs * activeClip.speed).toLong())
                .coerceAtLeast(0L)
            if (kotlin.math.abs(videoPlayer.currentPosition - targetPos) > 350L) {
                videoPlayer.seekTo(targetPos)
            }
            videoPlayer.playWhenReady = session.isPlaying
        } else {
            videoPlayer.playWhenReady = false
        }
    }

    // Sync audio ExoPlayer for active audio track
    val activeAudioClip = remember(session.timeline.audioClips, session.playheadMs) {
        session.timeline.audioClips.firstOrNull {
            session.playheadMs in it.startTimeMs..(it.startTimeMs + it.effectiveDurationMs)
        }
    }
    LaunchedEffect(activeAudioClip?.id, activeAudioClip?.uriString, session.isPlaying) {
        if (activeAudioClip != null && activeAudioClip.uriString.isNotBlank()) {
            val uri = Uri.parse(activeAudioClip.uriString)
            if (audioPlayer.currentMediaItem?.localConfiguration?.uri != uri) {
                audioPlayer.setMediaItem(MediaItem.fromUri(uri))
                audioPlayer.prepare()
            }
            audioPlayer.volume = activeAudioClip.volume.coerceIn(0f, 1f)
            val offset = (session.playheadMs - activeAudioClip.startTimeMs + activeAudioClip.trimStartMs).coerceAtLeast(0L)
            if (kotlin.math.abs(audioPlayer.currentPosition - offset) > 400L) {
                audioPlayer.seekTo(offset)
            }
            audioPlayer.playWhenReady = session.isPlaying
        } else {
            audioPlayer.playWhenReady = false
        }
    }

    val selectedClip = session.timeline.clips.firstOrNull { it.id == session.selectedClipId }
        ?: activeClip
    val selectedAudio = session.timeline.audioClips.firstOrNull { it.id == session.selectedAudioId }
    val selectedText = session.timeline.textLayers.firstOrNull { it.id == session.selectedTextId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Editor Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = {
                        viewModel.stopPlayback()
                        viewModel.saveCurrentProjectNow()
                        onBack()
                    },
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Save and exit", tint = Color.White)
                }

                Column(
                    modifier = Modifier
                        .clickable { showRenameDialog = true }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (session.isDirty) "Editing • Tap to rename" else "Saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlue
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                // Aspect ratio cycler
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            val list = AspectRatioOption.entries
                            val next = list[(list.indexOf(session.timeline.aspectRatio) + 1) % list.size]
                            viewModel.setAspectRatio(next)
                        }
                        .testTag("editor_aspect_ratio_btn")
                ) {
                    Text(
                        text = session.timeline.aspectRatio.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = { viewModel.undo() },
                    enabled = canUndo,
                    modifier = Modifier.testTag("editor_undo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) Color.White else Color.Gray
                    )
                }
                IconButton(
                    onClick = { viewModel.redo() },
                    enabled = canRedo,
                    modifier = Modifier.testTag("editor_redo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) Color.White else Color.Gray
                    )
                }
                IconButton(
                    onClick = { viewModel.saveCurrentProjectNow() },
                    modifier = Modifier.testTag("editor_save_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save draft", tint = ElectricBlue)
                }

                Button(
                    onClick = {
                        viewModel.stopPlayback()
                        onOpenExport()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("editor_export_btn")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Video Preview Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isFullscreen) 1f else 0.40f)
                .background(Color(0xFF060609))
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val ratio = session.timeline.aspectRatio
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(ratio.ratioWidth / ratio.ratioHeight, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioCharcoal)
                    .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                if (activeClip == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable {
                                mediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                            .padding(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(ElectricViolet.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(28.dp))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap to Add Clips",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Import videos or photos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val interpolated = interpolateClipTransform(activeClip, localClipOffsetMs)
                    val activeFilter = if (activeClip.filterPreset != FilterPreset.NONE) {
                        activeClip.filterPreset
                    } else session.timeline.masterFilter
                    val colorMatrix = buildPreviewColorMatrix(activeFilter, activeClip.adjustments)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = interpolated.scale
                                scaleY = interpolated.scale
                                rotationZ = interpolated.rotationDeg
                                translationX = interpolated.offsetX * size.width
                                translationY = interpolated.offsetY * size.height
                                alpha = interpolated.opacity
                            }
                    ) {
                        if (activeClip.mediaType == MediaType.VIDEO && activeClip.uriString.isNotBlank()) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = videoPlayer
                                        useController = false
                                        layoutParams = FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (activeClip.uriString.startsWith("drawable://")) {
                            Image(
                                painter = painterResource(id = resolveTemplateDrawable(activeClip.fallbackDrawableKey)),
                                contentDescription = activeClip.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(colorMatrix)
                            )
                        } else {
                            AsyncImage(
                                model = activeClip.uriString,
                                contentDescription = activeClip.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(colorMatrix)
                            )
                        }

                        // Color grade tint wash
                        if (activeFilter.tintHex != 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(activeFilter.tintHex))
                            )
                        }
                    }

                    // Active Text Overlays at Playhead
                    val visibleTexts = session.timeline.textLayers.filter {
                        session.playheadMs in it.startTimeMs..(it.startTimeMs + it.durationMs)
                    }
                    visibleTexts.forEach { layer ->
                        val fontFamily = EditorFontOption.fromKey(layer.fontKey).fontFamily
                        val elapsed = (session.playheadMs - layer.startTimeMs).coerceAtLeast(0L)
                        val displayText = if (layer.animationType == TextAnimationType.TYPEWRITER) {
                            val chars = ((elapsed / 65L).toInt()).coerceIn(1, layer.text.length)
                            layer.text.take(chars)
                        } else layer.text

                        Surface(
                            color = Color(layer.backgroundHex),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset {
                                    IntOffset(
                                        x = ((layer.posX - 0.5f) * 240).roundToInt(),
                                        y = ((layer.posY - 0.5f) * 320).roundToInt()
                                    )
                                }
                                .clickable {
                                    viewModel.selectText(layer.id)
                                    activeToolTab = EditorToolTab.TEXT
                                }
                        ) {
                            Text(
                                text = displayText,
                                fontFamily = fontFamily,
                                fontSize = (layer.fontSizeSp * 0.72f).sp,
                                color = Color(layer.colorHex),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Active Sticker Overlays at Playhead
                    val visibleStickers = session.timeline.stickerLayers.filter {
                        session.playheadMs in it.startTimeMs..(it.startTimeMs + it.durationMs)
                    }
                    visibleStickers.forEach { sticker ->
                        Surface(
                            color = ElectricViolet.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clickable {
                                    viewModel.selectSticker(sticker.id)
                                    activeToolTab = EditorToolTab.STICKERS
                                }
                        ) {
                            Text(
                                text = sticker.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = { isFullscreen = !isFullscreen },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = "Toggle fullscreen preview",
                    tint = Color.White
                )
            }
        }

        if (!isFullscreen) {
            // Transport & Playhead Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCharcoal)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatTimecode(session.playheadMs)} / ${formatTimecode(session.timeline.totalDurationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.seekTo(session.playheadMs - 500L) }) {
                        Icon(Icons.Rounded.FastRewind, contentDescription = "Rewind 0.5s", tint = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet)
                            .clickable { viewModel.togglePlayback() }
                            .testTag("editor_play_pause_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (session.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (session.isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { viewModel.seekTo(session.playheadMs + 500L) }) {
                        Icon(Icons.Rounded.FastForward, contentDescription = "Forward 0.5s", tint = Color.White)
                    }
                }

                Surface(
                    color = ElectricBlue.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable(enabled = !isAutoCutting) { viewModel.runAutoCut() }
                        .testTag("editor_autocut_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAutoCutting) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = ElectricBlue)
                        } else {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(15.dp))
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("AutoCut", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                    }
                }
            }

            // Interactive Playhead Scrub Slider
            Slider(
                value = session.playheadMs.toFloat(),
                onValueChange = { viewModel.seekTo(it.toLong()) },
                valueRange = 0f..session.timeline.totalDurationMs.coerceAtLeast(1000L).toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = PlayheadAmber,
                    activeTrackColor = PlayheadAmber,
                    inactiveTrackColor = StudioBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(26.dp)
            )

            // Multi-Track Timeline Canvas & Lanes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.30f)
                    .background(Color(0xFF0E0E15))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                val timelineScroll = rememberScrollState()
                val pxPerSecond = 52.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(timelineScroll),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Time Ruler
                    val totalSec = ((session.timeline.totalDurationMs / 1000L) + 2L).toInt().coerceAtLeast(6)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        for (s in 0..totalSec step 2) {
                            Text(
                                text = "${s}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(pxPerSecond * 2)
                            )
                        }
                    }

                    // Track 1: Video / Image Clips
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        session.timeline.clips.forEachIndexed { idx, clip ->
                            val isSelected = selectedClip?.id == clip.id
                            val clipWidth = ((clip.effectiveDurationMs / 1000f) * 52f).coerceIn(58f, 340f).dp
                            Box(
                                modifier = Modifier
                                    .width(clipWidth)
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1F1F2D))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) ElectricViolet else StudioBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        viewModel.selectClip(clip.id)
                                        val start = session.timeline.clipStartTimeMs(clip.id)
                                        viewModel.seekTo(start)
                                    }
                            ) {
                                if (clip.uriString.startsWith("drawable://")) {
                                    Image(
                                        painter = painterResource(id = resolveTemplateDrawable(clip.fallbackDrawableKey)),
                                        contentDescription = clip.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        alpha = 0.72f
                                    )
                                } else {
                                    AsyncImage(
                                        model = clip.uriString,
                                        contentDescription = clip.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        alpha = 0.72f
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB09090D))))
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (clip.speed != 1f) {
                                            Text(
                                                "${clip.speed}x",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricBlue
                                            )
                                        }
                                        if (clip.keyframes.isNotEmpty()) {
                                            Icon(
                                                Icons.Rounded.Diamond,
                                                contentDescription = null,
                                                tint = PlayheadAmber,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = clip.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (idx < session.timeline.clips.lastIndex) {
                                Surface(
                                    color = StudioSurfaceElevated,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .border(1.dp, ElectricBlue.copy(0.6f), CircleShape)
                                        .clickable {
                                            viewModel.selectClip(session.timeline.clips[idx + 1].id)
                                            activeToolTab = EditorToolTab.TRANSITIONS
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.SwapHoriz,
                                            contentDescription = "Transition",
                                            tint = ElectricBlue,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Add Media Button on Timeline
                        Surface(
                            color = ElectricViolet.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .size(width = 48.dp, height = 52.dp)
                                .border(1.dp, ElectricViolet, RoundedCornerShape(10.dp))
                                .clickable {
                                    mediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                .testTag("timeline_add_media_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add media", tint = Color.White)
                            }
                        }
                    }

                    // Track 2: Text & Stickers
                    if (session.timeline.textLayers.isNotEmpty() || session.timeline.stickerLayers.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            session.timeline.textLayers.forEach { layer ->
                                val selected = selectedText?.id == layer.id
                                Surface(
                                    color = TextTrackGold.copy(alpha = if (selected) 0.95f else 0.72f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .width(((layer.durationMs / 1000f) * 44f).coerceIn(72f, 220f).dp)
                                        .height(26.dp)
                                        .clickable {
                                            viewModel.selectText(layer.id)
                                            activeToolTab = EditorToolTab.TEXT
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = "T  ${layer.text}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            session.timeline.stickerLayers.forEach { sticker ->
                                Surface(
                                    color = FxTrackViolet.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(26.dp)
                                        .clickable {
                                            viewModel.selectSticker(sticker.id)
                                            activeToolTab = EditorToolTab.STICKERS
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = sticker.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track 3: Audio Waveform Track
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (session.timeline.audioClips.isEmpty()) {
                            Surface(
                                color = WaveformEmerald.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(34.dp)
                                    .border(1.dp, WaveformEmerald.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable { onOpenAudioStudio() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = WaveformEmerald, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("+ Add Music / Voiceover", style = MaterialTheme.typography.labelSmall, color = WaveformEmerald)
                                }
                            }
                        } else {
                            session.timeline.audioClips.forEach { audio ->
                                val selected = selectedAudio?.id == audio.id
                                val w = ((audio.effectiveDurationMs / 1000f) * 46f).coerceIn(96f, 340f).dp
                                Surface(
                                    color = WaveformEmerald.copy(alpha = if (selected) 0.34f else 0.22f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .width(w)
                                        .height(36.dp)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = WaveformEmerald,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            viewModel.selectAudio(audio.id)
                                            activeToolTab = EditorToolTab.AUDIO
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "♪ ${audio.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(14.dp)
                                        ) {
                                            val bars = audio.waveformSamples
                                            if (bars.isNotEmpty()) {
                                                val step = size.width / bars.size
                                                bars.forEachIndexed { idx, amp ->
                                                    val barH = size.height * amp
                                                    val x = idx * step + step * 0.3f
                                                    drawLine(
                                                        color = WaveformEmerald,
                                                        start = Offset(x, size.height),
                                                        end = Offset(x, size.height - barH),
                                                        strokeWidth = (step * 0.55f).coerceAtLeast(2f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Context Tool Panel
            EditorToolPanel(
                activeTab = activeToolTab,
                selectedClip = selectedClip,
                selectedAudio = selectedAudio,
                selectedText = selectedText,
                masterFilter = session.timeline.masterFilter,
                masterAdjustments = session.timeline.masterAdjustments,
                canMergeNext = selectedClip != null &&
                    session.timeline.clips.indexOfFirst { it.id == selectedClip.id } in 0 until session.timeline.clips.lastIndex,
                onSplit = { viewModel.splitSelectedClipAtPlayhead() },
                onMergeNext = { viewModel.mergeWithNextClip(it) },
                onTrim = { id, s, e -> viewModel.trimClip(id, s, e) },
                onSpeed = { id, sp -> viewModel.updateClipSpeed(id, sp) },
                onReverse = { viewModel.toggleClipReverse(it) },
                onRotate = { viewModel.rotateClip90(it) },
                onTransform = { id, sc, x, y -> viewModel.updateClipTransform(id, sc, x, y) },
                onCrop = { id, l, t, r, b -> viewModel.updateClipCrop(id, l, t, r, b) },
                onDuplicate = { viewModel.duplicateClip(it) },
                onDeleteClip = { viewModel.removeClip(it) },
                onFilter = { id, f -> viewModel.updateClipFilter(id, f) },
                onAdjustments = { id, adj -> viewModel.updateColorAdjustments(id, adj) },
                onTransition = { id, tr -> viewModel.updateClipTransition(id, tr) },
                onAddKeyframe = { viewModel.addKeyframeAtPlayhead(it) },
                onAddText = { txt, font, col, anim -> viewModel.addTextOverlay(txt, font, col, anim) },
                onUpdateText = { viewModel.updateTextLayer(it) },
                onDeleteText = { viewModel.removeTextLayer(it) },
                onAddSticker = { lbl, key -> viewModel.addStickerOverlay(lbl, key) },
                onUpdateAudio = { viewModel.updateAudioClip(it) },
                onDeleteAudio = { viewModel.removeAudioClip(it) },
                onOpenAudioStudio = onOpenAudioStudio
            )

            // Bottom Editor Tool Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCharcoal)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    EditorToolTab.EDIT to Icons.Rounded.Tune,
                    EditorToolTab.TRANSFORM to Icons.Rounded.Crop,
                    EditorToolTab.AUDIO to Icons.Rounded.MusicNote,
                    EditorToolTab.TEXT to Icons.Rounded.TextFields,
                    EditorToolTab.STICKERS to Icons.Rounded.EmojiEmotions,
                    EditorToolTab.FILTERS to Icons.Rounded.FilterVintage,
                    EditorToolTab.ADJUST to Icons.Rounded.Tune,
                    EditorToolTab.TRANSITIONS to Icons.Rounded.SwapHoriz,
                    EditorToolTab.KEYFRAMES to Icons.Rounded.Diamond
                )
                tabs.forEach { (tab, icon) ->
                    val selected = activeToolTab == tab
                    EditorDockIcon(
                        icon = icon,
                        label = tab.label,
                        selected = selected,
                        onClick = { activeToolTab = tab }
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        var titleDraft by remember(session.title) { mutableStateOf(session.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    label = { Text("Project Title") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameCurrentProject(titleDraft)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private data class InterpolatedTransform(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val rotationDeg: Float,
    val opacity: Float
)

private fun interpolateClipTransform(clip: VideoClip, localOffsetMs: Long): InterpolatedTransform {
    if (clip.keyframes.isEmpty()) {
        return InterpolatedTransform(clip.scale, clip.offsetX, clip.offsetY, clip.rotationDeg, 1f)
    }
    val sorted = clip.keyframes.sortedBy { it.timeOffsetMs }
    if (localOffsetMs <= sorted.first().timeOffsetMs) {
        val k = sorted.first()
        return InterpolatedTransform(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity)
    }
    if (localOffsetMs >= sorted.last().timeOffsetMs) {
        val k = sorted.last()
        return InterpolatedTransform(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity)
    }
    val idx = sorted.indexOfLast { it.timeOffsetMs <= localOffsetMs }.coerceIn(0, sorted.lastIndex - 1)
    val a = sorted[idx]
    val b = sorted[idx + 1]
    val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L).toFloat()
    val t = ((localOffsetMs - a.timeOffsetMs) / span).coerceIn(0f, 1f)
    return InterpolatedTransform(
        scale = a.scale + (b.scale - a.scale) * t,
        offsetX = a.offsetX + (b.offsetX - a.offsetX) * t,
        offsetY = a.offsetY + (b.offsetY - a.offsetY) * t,
        rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * t,
        opacity = a.opacity + (b.opacity - a.opacity) * t
    )
}

@Composable
private fun EditorDockIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ElectricViolet.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) ElectricBlue else Color.White,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ElectricBlue else Color(0xFFA1A1B8)
        )
    }
}
