package com.example.ui.viewmodel

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.local.LocalProjectDao
import com.example.data.local.LocalProjectEntity
import com.example.data.local.StudioDatabase
import com.example.data.local.StudioPreferences
import com.example.data.local.StudioPreferencesState
import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioClip
import com.example.data.model.AudioTrackType
import com.example.data.model.ColorAdjustments
import com.example.data.model.ExportConfig
import com.example.data.model.ExportProgressState
import com.example.data.model.ExportQuality
import com.example.data.model.ExportResolution
import com.example.data.model.FilterPreset
import com.example.data.model.Keyframe
import com.example.data.model.MediaType
import com.example.data.model.StickerOverlayLayer
import com.example.data.model.TextAnimationType
import com.example.data.model.TextOverlayLayer
import com.example.data.model.TimelineState
import com.example.data.model.TransitionType
import com.example.data.model.VideoClip
import com.example.data.model.VideoCodecOption
import com.example.data.model.VideoTemplate
import com.example.data.remote.AiConnectionTestResult
import com.example.data.remote.AiStudioAssetDoc
import com.example.data.remote.AiStudioMode
import com.example.data.remote.AutoCutSuggestion
import com.example.data.remote.GeminiAiRepository
import com.example.data.remote.MayaFirestoreRepository
import com.example.data.remote.UserProfileDoc
import com.example.data.remote.VideoProjectDoc
import com.example.media.BuiltinAudioItem
import com.example.media.BuiltinAudioSynth
import com.example.media.VideoExportEngine
import com.example.media.VoiceRecorderManager
import com.example.ui.theme.StudioThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val TAG = "StudioViewModel"
const val LOCAL_GUEST_UID = "local_studio"

sealed interface CloudStreamState<out T> {
    data object Loading : CloudStreamState<Nothing>
    data class Ready<T>(val data: T) : CloudStreamState<T>
    data class Error(val message: String) : CloudStreamState<Nothing>
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data object Loading : AiGenerationState
    data class Streaming(val text: String, val mode: AiStudioMode) : AiGenerationState
    data class Success(val text: String, val mode: AiStudioMode, val prompt: String) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

data class ActiveEditorSession(
    val projectId: String = "proj_${UUID.randomUUID().toString().take(8)}",
    val title: String = "Untitled Cut",
    val templateId: String? = null,
    val timeline: TimelineState = TimelineState(),
    val selectedClipId: String? = null,
    val selectedAudioId: String? = null,
    val selectedTextId: String? = null,
    val selectedStickerId: String? = null,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val lastSavedAtMillis: Long? = null,
    val isDirty: Boolean = false
)

data class StudioNotification(
    val id: String,
    val title: String,
    val body: String,
    val timeLabel: String
)

class StudioViewModel(
    val currentUserId: String,
    private val firestoreRepo: MayaFirestoreRepository,
    private val aiRepo: GeminiAiRepository,
    private val localDao: LocalProjectDao,
    private val prefs: StudioPreferences,
    private val exportEngine: VideoExportEngine,
    private val appContext: Context
) : ViewModel() {

    private val voiceRecorder = VoiceRecorderManager(appContext)
    private var autoSaveJob: Job? = null
    private var playbackTickerJob: Job? = null
    private var recordingPollJob: Job? = null
    private var aiStreamJob: Job? = null

    val preferences: StateFlow<StudioPreferencesState> = prefs.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudioPreferencesState())

    fun isCloudAuthenticated(): Boolean =
        currentUserId != LOCAL_GUEST_UID && Firebase.auth.currentUser?.uid == currentUserId

    val userProfileState: StateFlow<CloudStreamState<UserProfileDoc?>> =
        if (!isCloudAuthenticated()) {
            flowOf<CloudStreamState<UserProfileDoc?>>(CloudStreamState.Ready(null))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Ready(null))
        } else {
            firestoreRepo.observeUserProfile(currentUserId)
                .map<UserProfileDoc?, CloudStreamState<UserProfileDoc?>> { CloudStreamState.Ready(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing profile", root)
                    emit(CloudStreamState.Error(root.message ?: "Failed to load profile"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Loading)
        }

    val cloudProjectsState: StateFlow<CloudStreamState<List<VideoProjectDoc>>> =
        if (!isCloudAuthenticated()) {
            flowOf<CloudStreamState<List<VideoProjectDoc>>>(CloudStreamState.Ready(emptyList()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Ready(emptyList()))
        } else {
            firestoreRepo.observeProjects(currentUserId)
                .map<List<VideoProjectDoc>, CloudStreamState<List<VideoProjectDoc>>> { CloudStreamState.Ready(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing cloud projects", root)
                    emit(CloudStreamState.Error(root.message ?: "Failed to load cloud projects"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Loading)
        }

    val localProjects: StateFlow<List<LocalProjectEntity>> =
        localDao.observeProjects(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mergedProjects: StateFlow<List<VideoProjectDoc>> = combine(
        cloudProjectsState,
        localProjects
    ) { cloudState, locals ->
        val cloudList = (cloudState as? CloudStreamState.Ready)?.data.orEmpty()
        val byId = LinkedHashMap<String, VideoProjectDoc>()
        cloudList.forEach { byId[it.id] = it }
        locals.forEach { local ->
            if (!byId.containsKey(local.id)) {
                byId[local.id] = VideoProjectDoc(
                    id = local.id,
                    userId = local.userId,
                    title = local.title,
                    aspectRatio = local.aspectRatio,
                    durationMs = local.durationMs,
                    clipCount = local.clipCount.toLong(),
                    audioTrackCount = local.audioTrackCount.toLong(),
                    textLayerCount = local.textLayerCount.toLong(),
                    resolution = local.resolution,
                    fps = local.fps.toLong(),
                    draftStatus = local.draftStatus,
                    filterPreset = local.filterPreset,
                    templateId = local.templateId,
                    thumbnailUri = local.thumbnailUri,
                    timelineJson = local.timelineJson,
                    exportedFilePath = local.exportedFilePath
                )
            }
        }
        byId.values.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val aiAssetsState: StateFlow<CloudStreamState<List<AiStudioAssetDoc>>> =
        if (!isCloudAuthenticated()) {
            flowOf<CloudStreamState<List<AiStudioAssetDoc>>>(CloudStreamState.Ready(emptyList()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Ready(emptyList()))
        } else {
            firestoreRepo.observeAiAssets(currentUserId)
                .map<List<AiStudioAssetDoc>, CloudStreamState<List<AiStudioAssetDoc>>> { CloudStreamState.Ready(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing AI assets", root)
                    emit(CloudStreamState.Error(root.message ?: "Failed to load AI assets"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudStreamState.Loading)
        }

    private val _editor = MutableStateFlow(ActiveEditorSession())
    val editor: StateFlow<ActiveEditorSession> = _editor.asStateFlow()

    private val undoStack = ArrayDeque<TimelineState>()
    private val redoStack = ArrayDeque<TimelineState>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _aiState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val aiState: StateFlow<AiGenerationState> = _aiState.asStateFlow()

    private val _autoCutState = MutableStateFlow<Result<AutoCutSuggestion>?>(null)
    val autoCutState: StateFlow<Result<AutoCutSuggestion>?> = _autoCutState.asStateFlow()

    private val _isAutoCutting = MutableStateFlow(false)
    val isAutoCutting: StateFlow<Boolean> = _isAutoCutting.asStateFlow()

    private val _exportConfig = MutableStateFlow(ExportConfig())
    val exportConfig: StateFlow<ExportConfig> = _exportConfig.asStateFlow()

    val exportProgress: StateFlow<ExportProgressState> = exportEngine.exportState

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _recordingAmplitude = MutableStateFlow(0.1f)
    val recordingAmplitude: StateFlow<Float> = _recordingAmplitude.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _connectionTestResults = MutableStateFlow<List<AiConnectionTestResult>>(emptyList())
    val connectionTestResults: StateFlow<List<AiConnectionTestResult>> = _connectionTestResults.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _notifications = MutableStateFlow(
        listOf(
            StudioNotification(
                id = "n1",
                title = "Gemini AI Studio Active",
                body = "Search Grounding (gemini-4-hydrogen) & Low-Latency hooks (gemini-3.1-flash-lite) are ready.",
                timeLabel = "Now"
            ),
            StudioNotification(
                id = "n2",
                title = "Media3 Hardware Pipeline",
                body = "720p, 1080p, and 4K MP4 rendering with custom font overlays is ready.",
                timeLabel = "Studio"
            )
        )
    )
    val notifications: StateFlow<List<StudioNotification>> = _notifications.asStateFlow()

    init {
        if (isCloudAuthenticated()) {
            syncSignedInProfile()
        }
        viewModelScope.launch {
            preferences.collect { p ->
                _exportConfig.update { current ->
                    current.copy(resolution = p.defaultResolution, fps = p.defaultFps)
                }
            }
        }
    }

    private fun syncSignedInProfile() {
        if (!isCloudAuthenticated()) return
        val user = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile(
                displayName = user.displayName ?: "Maya Creator",
                email = user.email,
                photoUrl = user.photoUrl?.toString()
            )
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    // --- Project Lifecycle ---

    fun startNewProject(initialTitle: String = "Maya Studio Cut", ratio: AspectRatioOption = AspectRatioOption.RATIO_9_16) {
        stopPlayback()
        undoStack.clear()
        redoStack.clear()
        updateUndoRedoFlags()
        val starterTimeline = TimelineState(
            aspectRatio = ratio,
            clips = emptyList()
        )
        _editor.value = ActiveEditorSession(
            projectId = "proj_${UUID.randomUUID().toString().take(8)}",
            title = initialTitle,
            timeline = starterTimeline,
            playheadMs = 0L
        )
    }

    fun startNewProjectWithMedia(uris: List<Uri>, initialTitle: String = "New Edit") {
        startNewProject(initialTitle = initialTitle)
        if (uris.isNotEmpty()) {
            importMediaUris(uris)
        }
    }

    fun startFromTemplate(template: VideoTemplate, replacementUris: List<Uri>) {
        stopPlayback()
        undoStack.clear()
        redoStack.clear()
        updateUndoRedoFlags()

        val clips = if (replacementUris.isNotEmpty()) {
            replacementUris.mapIndexed { idx, uri ->
                val clip = buildVideoClipFromUri(uri, idx + 1)
                clip.copy(
                    transitionIn = if (idx > 0) template.transition else TransitionType.NONE,
                    filterPreset = template.filterPreset
                )
            }
        } else {
            (0 until template.clipSlots).map { idx ->
                val dur = (template.durationSec * 1000L / template.clipSlots).coerceAtLeast(2500L)
                VideoClip(
                    uriString = "drawable://${template.previewDrawableKey}",
                    title = "${template.title} #${idx + 1}",
                    mediaType = MediaType.IMAGE,
                    sourceDurationMs = dur,
                    trimStartMs = 0L,
                    trimEndMs = dur,
                    transitionIn = if (idx > 0) template.transition else TransitionType.NONE,
                    filterPreset = template.filterPreset,
                    fallbackDrawableKey = template.previewDrawableKey
                )
            }
        }

        val matchingAudio = BuiltinAudioSynth.catalog.firstOrNull {
            it.title == template.suggestedAudioTitle
        } ?: BuiltinAudioSynth.catalog.first()

        val audioClip = BuiltinAudioSynth.ensureAudioClip(appContext, matchingAudio, 0L)

        val textLayers = template.sampleTexts.mapIndexed { idx, txt ->
            TextOverlayLayer(
                text = txt,
                fontKey = if (idx == 0) "BEBAS_NEUE" else "SPACE_GROTESK",
                fontSizeSp = if (idx == 0) 32f else 22f,
                startTimeMs = idx * 3000L,
                durationMs = 3000L,
                posX = 0.5f,
                posY = if (idx == 0) 0.72f else 0.82f,
                animationType = TextAnimationType.POP_BOUNCE
            )
        }

        val timeline = TimelineState(
            clips = clips,
            audioClips = listOf(audioClip),
            textLayers = textLayers,
            aspectRatio = template.aspectRatio,
            masterFilter = template.filterPreset
        )

        _editor.value = ActiveEditorSession(
            projectId = "proj_${UUID.randomUUID().toString().take(8)}",
            title = template.title,
            templateId = template.id,
            timeline = timeline,
            selectedClipId = clips.firstOrNull()?.id,
            playheadMs = 0L,
            isDirty = true
        )
        scheduleAutoSave()
    }

    fun openProject(doc: VideoProjectDoc) {
        stopPlayback()
        undoStack.clear()
        redoStack.clear()
        updateUndoRedoFlags()

        val parsed = TimelineState.fromJsonString(doc.timelineJson)
        _editor.value = ActiveEditorSession(
            projectId = doc.id.ifBlank { "proj_${UUID.randomUUID().toString().take(8)}" },
            title = doc.title,
            templateId = doc.templateId,
            timeline = parsed,
            selectedClipId = parsed.clips.firstOrNull()?.id,
            playheadMs = 0L,
            isDirty = false
        )
    }

    fun renameCurrentProject(newTitle: String) {
        val clean = newTitle.trim().take(100)
        if (clean.isEmpty()) return
        _editor.update { it.copy(title = clean, isDirty = true) }
        scheduleAutoSave()
    }

    fun renameSavedProject(projectId: String, newTitle: String) {
        val clean = newTitle.trim().take(100)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            localDao.renameProject(projectId, clean, System.currentTimeMillis())
            if (!isCloudAuthenticated()) return@launch
            val res = firestoreRepo.renameProject(projectId, clean)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Cloud rename failed"
            }
        }
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch {
            localDao.deleteProject(projectId)
            if (!isCloudAuthenticated()) {
                _statusBanner.value = "Project deleted"
                return@launch
            }
            val res = firestoreRepo.deleteProject(projectId)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Cloud delete failed"
            } else {
                _statusBanner.value = "Project deleted"
            }
        }
    }

    fun duplicateProject(doc: VideoProjectDoc) {
        viewModelScope.launch {
            val newId = "proj_${UUID.randomUUID().toString().take(8)}"
            val copyDoc = doc.copy(
                id = newId,
                title = "${doc.title} Copy",
                draftStatus = "DRAFT"
            )
            persistProjectDoc(newId, copyDoc)
            _statusBanner.value = "Duplicated \"${doc.title}\""
        }
    }

    fun saveCurrentProjectNow(draftStatus: String = "DRAFT", exportedPath: String? = null) {
        viewModelScope.launch {
            val session = _editor.value
            val doc = buildProjectDocFromSession(session, draftStatus, exportedPath)
            val res = persistProjectDoc(session.projectId, doc)
            if (res.isSuccess) {
                _editor.update { it.copy(lastSavedAtMillis = System.currentTimeMillis(), isDirty = false) }
                _statusBanner.value = when {
                    draftStatus == "EXPORTED" -> "Exported & saved to Studio"
                    isCloudAuthenticated() -> "Project saved"
                    else -> "Project saved locally"
                }
            } else {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Saved locally (cloud sync pending)"
            }
        }
    }

    fun backupAllLocalProjectsToCloud() {
        if (!isCloudAuthenticated()) {
            _statusBanner.value = "Sign in with Google on Profile tab to sync projects to Cloud."
            return
        }
        viewModelScope.launch {
            val locals = localDao.getAllForUser(currentUserId)
            var count = 0
            for (local in locals) {
                val doc = VideoProjectDoc(
                    id = local.id,
                    userId = currentUserId,
                    title = local.title,
                    aspectRatio = local.aspectRatio,
                    durationMs = local.durationMs,
                    clipCount = local.clipCount.toLong(),
                    audioTrackCount = local.audioTrackCount.toLong(),
                    textLayerCount = local.textLayerCount.toLong(),
                    resolution = local.resolution,
                    fps = local.fps.toLong(),
                    draftStatus = local.draftStatus,
                    filterPreset = local.filterPreset,
                    templateId = local.templateId,
                    thumbnailUri = local.thumbnailUri,
                    timelineJson = local.timelineJson,
                    exportedFilePath = local.exportedFilePath
                )
                if (firestoreRepo.saveProject(local.id, doc).isSuccess) count++
            }
            _statusBanner.value = "Cloud backup synced $count project(s)"
        }
    }

    private suspend fun persistProjectDoc(
        projectId: String,
        doc: VideoProjectDoc
    ): Result<String> {
        val now = System.currentTimeMillis()
        val local = LocalProjectEntity(
            id = projectId,
            userId = currentUserId,
            title = doc.title,
            aspectRatio = doc.aspectRatio,
            durationMs = doc.durationMs,
            clipCount = doc.clipCount.toInt(),
            audioTrackCount = doc.audioTrackCount.toInt(),
            textLayerCount = doc.textLayerCount.toInt(),
            resolution = doc.resolution,
            fps = doc.fps.toInt(),
            draftStatus = doc.draftStatus,
            filterPreset = doc.filterPreset,
            templateId = doc.templateId,
            thumbnailUri = doc.thumbnailUri,
            timelineJson = doc.timelineJson,
            exportedFilePath = doc.exportedFilePath,
            updatedAtMillis = now,
            syncedToCloud = false
        )
        localDao.upsertProject(local)

        if (!isCloudAuthenticated() || !preferences.value.cloudBackupEnabled) {
            return Result.success(projectId)
        }
        val res = firestoreRepo.saveProject(projectId, doc)
        if (res.isSuccess) {
            localDao.upsertProject(local.copy(syncedToCloud = true))
        }
        return res
    }

    private fun buildProjectDocFromSession(
        session: ActiveEditorSession,
        draftStatus: String,
        exportedPath: String?
    ): VideoProjectDoc {
        val cfg = _exportConfig.value
        return VideoProjectDoc(
            id = session.projectId,
            userId = currentUserId,
            title = session.title,
            aspectRatio = session.timeline.aspectRatio.label,
            durationMs = session.timeline.totalDurationMs,
            clipCount = session.timeline.clips.size.toLong(),
            audioTrackCount = session.timeline.audioClips.size.toLong(),
            textLayerCount = (session.timeline.textLayers.size + session.timeline.stickerLayers.size).toLong(),
            resolution = cfg.resolution.label,
            fps = cfg.fps.toLong(),
            draftStatus = if (session.templateId != null && draftStatus == "DRAFT") "TEMPLATE_MIX" else draftStatus,
            filterPreset = session.timeline.masterFilter.key,
            templateId = session.templateId,
            thumbnailUri = session.timeline.clips.firstOrNull()?.uriString,
            timelineJson = session.timeline.toJsonString(),
            exportedFilePath = exportedPath
        )
    }

    private fun scheduleAutoSave() {
        if (!preferences.value.autoSaveDrafts) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1800L)
            val session = _editor.value
            val doc = buildProjectDocFromSession(session, "DRAFT", null)
            persistProjectDoc(session.projectId, doc)
            _editor.update { it.copy(lastSavedAtMillis = System.currentTimeMillis(), isDirty = false) }
        }
    }

    // --- Undo / Redo & Timeline Mutations ---

    private fun commitTimelineMutation(mutator: (TimelineState) -> TimelineState) {
        val current = _editor.value
        val nextTimeline = mutator(current.timeline)
        if (nextTimeline == current.timeline) return

        undoStack.addLast(current.timeline)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        updateUndoRedoFlags()

        val clampedPlayhead = current.playheadMs.coerceIn(0L, nextTimeline.totalDurationMs)
        _editor.update {
            it.copy(
                timeline = nextTimeline,
                playheadMs = clampedPlayhead,
                isDirty = true
            )
        }
        scheduleAutoSave()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_editor.value.timeline)
        updateUndoRedoFlags()
        _editor.update {
            it.copy(
                timeline = prev,
                selectedClipId = prev.clips.firstOrNull()?.id,
                playheadMs = it.playheadMs.coerceIn(0L, prev.totalDurationMs),
                isDirty = true
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_editor.value.timeline)
        updateUndoRedoFlags()
        _editor.update {
            it.copy(
                timeline = next,
                selectedClipId = next.clips.firstOrNull()?.id,
                playheadMs = it.playheadMs.coerceIn(0L, next.totalDurationMs),
                isDirty = true
            )
        }
        scheduleAutoSave()
    }

    private fun updateUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    // --- Media Import ---

    fun importMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newClips = withContext(Dispatchers.IO) {
                uris.mapIndexed { idx, uri ->
                    buildVideoClipFromUri(uri, idx + 1)
                }
            }
            commitTimelineMutation { tl ->
                tl.copy(clips = tl.clips + newClips)
            }
            _editor.update { it.copy(selectedClipId = newClips.firstOrNull()?.id ?: it.selectedClipId) }
        }
    }

    fun replaceClipMedia(clipId: String, uri: Uri) {
        viewModelScope.launch {
            val fresh = withContext(Dispatchers.IO) { buildVideoClipFromUri(uri, 1) }
            commitTimelineMutation { tl ->
                tl.copy(
                    clips = tl.clips.map { old ->
                        if (old.id == clipId) {
                            fresh.copy(
                                id = old.id,
                                transitionIn = old.transitionIn,
                                filterPreset = old.filterPreset,
                                adjustments = old.adjustments
                            )
                        } else old
                    }
                )
            }
        }
    }

    private fun buildVideoClipFromUri(uri: Uri, index: Int): VideoClip {
        val resolver = appContext.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        val isVideo = mime.startsWith("video/")
        var displayName = "Clip $index"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0) displayName = cursor.getString(col) ?: displayName
            }
        }

        var durationMs = 4500L
        if (isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationMs = (durStr?.toLongOrNull() ?: 5000L).coerceIn(500L, 600_000L)
            } catch (_: Exception) {
                durationMs = 5000L
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        return VideoClip(
            uriString = uri.toString(),
            title = displayName.substringBeforeLast('.').take(28).ifEmpty { "Clip $index" },
            mediaType = if (isVideo) MediaType.VIDEO else MediaType.IMAGE,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs
        )
    }

    // --- Playback & Scrubbing ---

    fun seekTo(ms: Long) {
        val total = _editor.value.timeline.totalDurationMs
        _editor.update { it.copy(playheadMs = ms.coerceIn(0L, total)) }
    }

    fun togglePlayback() {
        if (_editor.value.isPlaying) {
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    private fun startPlayback() {
        playbackTickerJob?.cancel()
        _editor.update { state ->
            val start = if (state.playheadMs >= state.timeline.totalDurationMs - 60L) 0L else state.playheadMs
            state.copy(isPlaying = true, playheadMs = start)
        }
        playbackTickerJob = viewModelScope.launch {
            while (_editor.value.isPlaying) {
                delay(50L)
                val current = _editor.value
                val nextMs = current.playheadMs + 50L
                val total = current.timeline.totalDurationMs
                if (nextMs >= total) {
                    _editor.update { it.copy(playheadMs = 0L, isPlaying = false) }
                    break
                } else {
                    _editor.update { it.copy(playheadMs = nextMs) }
                }
            }
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        _editor.update { it.copy(isPlaying = false) }
    }

    // --- Selection ---

    fun selectClip(clipId: String?) {
        _editor.update { it.copy(selectedClipId = clipId, selectedTextId = null, selectedAudioId = null, selectedStickerId = null) }
    }

    fun selectAudio(audioId: String?) {
        _editor.update { it.copy(selectedAudioId = audioId, selectedClipId = null, selectedTextId = null, selectedStickerId = null) }
    }

    fun selectText(textId: String?) {
        _editor.update { it.copy(selectedTextId = textId, selectedClipId = null, selectedAudioId = null, selectedStickerId = null) }
    }

    fun selectSticker(stickerId: String?) {
        _editor.update { it.copy(selectedStickerId = stickerId, selectedClipId = null, selectedAudioId = null, selectedTextId = null) }
    }

    // --- Video Editing Tools ---

    fun setAspectRatio(ratio: AspectRatioOption) {
        commitTimelineMutation { it.copy(aspectRatio = ratio) }
    }

    fun splitSelectedClipAtPlayhead() {
        val state = _editor.value
        val targetId = state.selectedClipId ?: state.timeline.clipAtTime(state.playheadMs)?.first?.id ?: return
        val clipStart = state.timeline.clipStartTimeMs(targetId)
        val clip = state.timeline.clips.firstOrNull { it.id == targetId } ?: return
        val localOffset = state.playheadMs - clipStart
        if (localOffset < 350L || localOffset > clip.effectiveDurationMs - 350L) {
            _statusBanner.value = "Move playhead inside the clip to split"
            return
        }
        val sourceSplitPoint = clip.trimStartMs + (localOffset * clip.speed).toLong()
        val firstHalf = clip.copy(trimEndMs = sourceSplitPoint.coerceIn(clip.trimStartMs + 300L, clip.trimEndMs - 300L))
        val secondHalf = clip.copy(
            id = UUID.randomUUID().toString().take(10),
            title = "${clip.title} (2)",
            trimStartMs = firstHalf.trimEndMs,
            transitionIn = TransitionType.NONE
        )

        commitTimelineMutation { tl ->
            val idx = tl.clips.indexOfFirst { it.id == targetId }
            if (idx < 0) tl else {
                val updated = tl.clips.toMutableList()
                updated[idx] = firstHalf
                updated.add(idx + 1, secondHalf)
                tl.copy(clips = updated)
            }
        }
        _editor.update { it.copy(selectedClipId = secondHalf.id) }
    }

    fun mergeWithNextClip(clipId: String) {
        commitTimelineMutation { tl ->
            val idx = tl.clips.indexOfFirst { it.id == clipId }
            if (idx < 0 || idx >= tl.clips.lastIndex) return@commitTimelineMutation tl
            val first = tl.clips[idx]
            val second = tl.clips[idx + 1]
            val merged = first.copy(
                title = "${first.title}+",
                trimEndMs = (first.trimEndMs + second.effectiveDurationMs).coerceAtMost(first.sourceDurationMs.coerceAtLeast(first.trimEndMs + second.effectiveDurationMs))
            )
            val list = tl.clips.toMutableList()
            list[idx] = merged
            list.removeAt(idx + 1)
            tl.copy(clips = list)
        }
    }

    fun trimClip(clipId: String, trimStartMs: Long, trimEndMs: Long) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map { clip ->
                    if (clip.id == clipId) {
                        val safeStart = trimStartMs.coerceIn(0L, (clip.sourceDurationMs - 400L).coerceAtLeast(0L))
                        val safeEnd = trimEndMs.coerceIn(safeStart + 400L, clip.sourceDurationMs.coerceAtLeast(safeStart + 400L))
                        clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
                    } else clip
                }
            )
        }
    }

    fun updateClipSpeed(clipId: String, speed: Float) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) it.copy(speed = speed.coerceIn(0.25f, 4f)) else it
                }
            )
        }
    }

    fun toggleClipReverse(clipId: String) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) it.copy(reversed = !it.reversed) else it
                }
            )
        }
    }

    fun rotateClip90(clipId: String) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) else it
                }
            )
        }
    }

    fun updateClipTransform(clipId: String, scale: Float, offsetX: Float, offsetY: Float) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) {
                        it.copy(
                            scale = scale.coerceIn(0.5f, 3f),
                            offsetX = offsetX.coerceIn(-0.6f, 0.6f),
                            offsetY = offsetY.coerceIn(-0.6f, 0.6f)
                        )
                    } else it
                }
            )
        }
    }

    fun updateClipCrop(clipId: String, left: Float, top: Float, right: Float, bottom: Float) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) {
                        it.copy(
                            cropLeft = left.coerceIn(0f, 0.4f),
                            cropTop = top.coerceIn(0f, 0.4f),
                            cropRight = right.coerceIn(0.6f, 1f),
                            cropBottom = bottom.coerceIn(0.6f, 1f)
                        )
                    } else it
                }
            )
        }
    }

    fun updateClipTransition(clipId: String, transition: TransitionType) {
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) it.copy(transitionIn = transition) else it
                }
            )
        }
    }

    fun updateClipFilter(clipId: String?, filter: FilterPreset) {
        commitTimelineMutation { tl ->
            if (clipId == null) {
                tl.copy(masterFilter = filter)
            } else {
                tl.copy(
                    clips = tl.clips.map {
                        if (it.id == clipId) it.copy(filterPreset = filter) else it
                    }
                )
            }
        }
    }

    fun updateColorAdjustments(clipId: String?, adjustments: ColorAdjustments) {
        commitTimelineMutation { tl ->
            if (clipId == null) {
                tl.copy(masterAdjustments = adjustments)
            } else {
                tl.copy(
                    clips = tl.clips.map {
                        if (it.id == clipId) it.copy(adjustments = adjustments) else it
                    }
                )
            }
        }
    }

    fun addKeyframeAtPlayhead(clipId: String) {
        val state = _editor.value
        val clipStart = state.timeline.clipStartTimeMs(clipId)
        val clip = state.timeline.clips.firstOrNull { it.id == clipId } ?: return
        val localOffset = (state.playheadMs - clipStart).coerceIn(0L, clip.effectiveDurationMs)
        val kf = Keyframe(
            timeOffsetMs = localOffset,
            scale = clip.scale,
            offsetX = clip.offsetX,
            offsetY = clip.offsetY,
            rotationDeg = clip.rotationDeg,
            opacity = 1f
        )
        commitTimelineMutation { tl ->
            tl.copy(
                clips = tl.clips.map {
                    if (it.id == clipId) {
                        val updated = (it.keyframes.filterNot { existing ->
                            kotlin.math.abs(existing.timeOffsetMs - localOffset) < 120L
                        } + kf).sortedBy { k -> k.timeOffsetMs }
                        it.copy(keyframes = updated)
                    } else it
                }
            )
        }
        _statusBanner.value = "Keyframe added at ${localOffset / 1000f}s"
    }

    fun removeClip(clipId: String) {
        commitTimelineMutation { tl ->
            tl.copy(clips = tl.clips.filterNot { it.id == clipId })
        }
        _editor.update { it.copy(selectedClipId = it.timeline.clips.firstOrNull()?.id) }
    }

    fun duplicateClip(clipId: String) {
        commitTimelineMutation { tl ->
            val idx = tl.clips.indexOfFirst { it.id == clipId }
            if (idx < 0) tl else {
                val copy = tl.clips[idx].copy(
                    id = UUID.randomUUID().toString().take(10),
                    title = "${tl.clips[idx].title} Copy"
                )
                val list = tl.clips.toMutableList()
                list.add(idx + 1, copy)
                tl.copy(clips = list)
            }
        }
    }

    // --- Text & Stickers ---

    fun addTextOverlay(
        text: String,
        fontKey: String = "SPACE_GROTESK",
        colorHex: Long = 0xFFFFFFFF,
        animationType: TextAnimationType = TextAnimationType.FADE_UP
    ) {
        val layer = TextOverlayLayer(
            text = text.ifBlank { "MAYA STUDIO" },
            fontKey = fontKey,
            colorHex = colorHex,
            startTimeMs = _editor.value.playheadMs,
            durationMs = 3500L,
            animationType = animationType
        )
        commitTimelineMutation { tl -> tl.copy(textLayers = tl.textLayers + layer) }
        _editor.update { it.copy(selectedTextId = layer.id) }
    }

    fun updateTextLayer(layer: TextOverlayLayer) {
        commitTimelineMutation { tl ->
            tl.copy(textLayers = tl.textLayers.map { if (it.id == layer.id) layer else it })
        }
    }

    fun removeTextLayer(textId: String) {
        commitTimelineMutation { tl ->
            tl.copy(textLayers = tl.textLayers.filterNot { it.id == textId })
        }
        _editor.update { it.copy(selectedTextId = null) }
    }

    fun addStickerOverlay(label: String, iconKey: String) {
        val layer = StickerOverlayLayer(
            label = label,
            iconKey = iconKey,
            startTimeMs = _editor.value.playheadMs,
            durationMs = 3000L
        )
        commitTimelineMutation { tl -> tl.copy(stickerLayers = tl.stickerLayers + layer) }
        _editor.update { it.copy(selectedStickerId = layer.id) }
    }

    fun removeStickerLayer(stickerId: String) {
        commitTimelineMutation { tl ->
            tl.copy(stickerLayers = tl.stickerLayers.filterNot { it.id == stickerId })
        }
        _editor.update { it.copy(selectedStickerId = null) }
    }

    // --- Audio Studio & Mixing ---

    fun addBuiltinAudio(item: BuiltinAudioItem) {
        viewModelScope.launch {
            val clip = withContext(Dispatchers.IO) {
                BuiltinAudioSynth.ensureAudioClip(appContext, item, _editor.value.playheadMs)
            }
            commitTimelineMutation { tl -> tl.copy(audioClips = tl.audioClips + clip) }
            _editor.update { it.copy(selectedAudioId = clip.id) }
            _statusBanner.value = "Added \"${item.title}\" to audio track"
        }
    }

    fun importAudioUri(uri: Uri) {
        viewModelScope.launch {
            val clip = withContext(Dispatchers.IO) {
                var title = "Imported Audio"
                appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) title = c.getString(idx) ?: title
                    }
                }
                var dur = 10_000L
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(appContext, uri)
                    dur = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                        ?: 10_000L).coerceIn(500L, 600_000L)
                } catch (_: Exception) {
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }
                AudioClip(
                    title = title.substringBeforeLast('.').take(28),
                    trackType = AudioTrackType.IMPORTED,
                    uriString = uri.toString(),
                    startTimeMs = _editor.value.playheadMs,
                    durationMs = dur,
                    trimStartMs = 0L,
                    trimEndMs = dur
                )
            }
            commitTimelineMutation { tl -> tl.copy(audioClips = tl.audioClips + clip) }
            _editor.update { it.copy(selectedAudioId = clip.id) }
            _statusBanner.value = "Imported \"${clip.title}\""
        }
    }

    fun updateAudioClip(updated: AudioClip) {
        commitTimelineMutation { tl ->
            tl.copy(audioClips = tl.audioClips.map { if (it.id == updated.id) updated else it })
        }
    }

    fun removeAudioClip(audioId: String) {
        commitTimelineMutation { tl ->
            tl.copy(audioClips = tl.audioClips.filterNot { it.id == audioId })
        }
        _editor.update { it.copy(selectedAudioId = null) }
    }

    fun toggleVoiceRecording() {
        if (_isRecordingVoice.value) {
            stopVoiceRecording()
        } else {
            startVoiceRecording()
        }
    }

    private fun startVoiceRecording() {
        val res = voiceRecorder.startRecording()
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Microphone unavailable"
            return
        }
        _isRecordingVoice.value = true
        _recordingDurationMs.value = 0L
        recordingPollJob?.cancel()
        recordingPollJob = viewModelScope.launch {
            while (_isRecordingVoice.value) {
                delay(100L)
                _recordingAmplitude.value = voiceRecorder.pollAmplitude()
                _recordingDurationMs.value += 100L
            }
        }
    }

    private fun stopVoiceRecording() {
        recordingPollJob?.cancel()
        recordingPollJob = null
        _isRecordingVoice.value = false
        val res = voiceRecorder.stopRecording(_editor.value.playheadMs)
        res.onSuccess { clip ->
            commitTimelineMutation { tl -> tl.copy(audioClips = tl.audioClips + clip) }
            _editor.update { it.copy(selectedAudioId = clip.id) }
            _statusBanner.value = "Voiceover added to timeline"
        }.onFailure { err ->
            _statusBanner.value = err.localizedMessage ?: "Failed to save recording"
        }
    }

    // --- Gemini AI Studio & AutoCut ---

    fun generateAiContent(mode: AiStudioMode, topic: String) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            _aiState.value = AiGenerationState.Error("Enter a topic, brief, or prompt first.")
            return
        }
        aiStreamJob?.cancel()
        val tl = _editor.value.timeline
        val contextDesc = "Title: '${_editor.value.title}', Clips: ${tl.clips.size}, Duration: ${tl.totalDurationMs / 1000}s, Aspect: ${tl.aspectRatio.label}, Filter: ${tl.masterFilter.displayName}"

        aiStreamJob = viewModelScope.launch {
            _aiState.value = AiGenerationState.Loading
            var finalOutput = ""
            try {
                aiRepo.streamContent(mode, cleanTopic, contextDesc).collect { partial ->
                    finalOutput = partial
                    _aiState.value = AiGenerationState.Streaming(partial, mode)
                }
                _aiState.value = AiGenerationState.Success(finalOutput, mode, cleanTopic)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation error", e)
                _aiState.value = AiGenerationState.Error(e.localizedMessage ?: "Gemini generation failed.")
            }
        }
    }

    fun saveLastAiResultToCloud(mode: AiStudioMode, prompt: String, resultText: String) {
        if (!isCloudAuthenticated()) {
            _statusBanner.value = "Sign in with Google on Profile tab to save AI assets to Cloud."
            return
        }
        viewModelScope.launch {
            val res = firestoreRepo.saveAiAsset(
                kind = mode.key,
                prompt = prompt,
                resultText = resultText,
                modelUsed = mode.modelName,
                grounded = mode.usesSearchGrounding
            )
            _statusBanner.value = if (res.isSuccess) {
                "Saved to AI Studio library"
            } else {
                res.exceptionOrNull()?.message ?: "Failed to save AI asset"
            }
        }
    }

    fun deleteAiAsset(assetId: String) {
        if (!isCloudAuthenticated()) return
        viewModelScope.launch {
            firestoreRepo.deleteAiAsset(assetId)
        }
    }

    fun applyAiTextToTimeline(text: String) {
        val firstLine = text.lines().firstOrNull { it.isNotBlank() }?.take(60) ?: return
        addTextOverlay(
            text = firstLine,
            fontKey = "SPACE_GROTESK",
            animationType = TextAnimationType.FADE_UP
        )
        _statusBanner.value = "Applied AI headline overlay to timeline"
    }

    fun runAutoCut(mood: String = "Dynamic Reels & Viral Pacing") {
        viewModelScope.launch {
            _isAutoCutting.value = true
            _autoCutState.value = null
            val clips = _editor.value.timeline.clips
            val titles = if (clips.isEmpty()) listOf("Studio Highlight") else clips.map { it.title }
            val result = aiRepo.generateAutoCutPlan(clips.size.coerceAtLeast(1), titles, mood)
            _autoCutState.value = result
            _isAutoCutting.value = false

            result.onSuccess { plan ->
                val filter = FilterPreset.fromKey(plan.suggestedFilterKey)
                val transition = TransitionType.fromName(plan.suggestedTransition)
                commitTimelineMutation { tl ->
                    val updatedClips = tl.clips.mapIndexed { idx, clip ->
                        clip.copy(
                            filterPreset = filter,
                            transitionIn = if (idx > 0) transition else TransitionType.NONE
                        )
                    }
                    tl.copy(
                        clips = updatedClips,
                        masterFilter = filter,
                        textLayers = tl.textLayers + TextOverlayLayer(
                            text = plan.overlayTitle,
                            fontKey = "BEBAS_NEUE",
                            fontSizeSp = 30f,
                            startTimeMs = 0L,
                            durationMs = 3000L,
                            animationType = TextAnimationType.POP_BOUNCE
                        )
                    )
                }
                _statusBanner.value = "AutoCut applied: ${filter.displayName} + ${transition.label}"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "AutoCut failed"
            }
        }
    }

    // --- Export Engine ---

    fun updateExportConfig(transform: (ExportConfig) -> ExportConfig) {
        _exportConfig.update(transform)
    }

    fun startExport() {
        val session = _editor.value
        exportEngine.startExport(
            projectTitle = session.title,
            timeline = session.timeline,
            config = _exportConfig.value
        )
    }

    fun cancelExport() {
        exportEngine.cancelExport()
    }

    fun resetExportState() {
        exportEngine.reset()
    }

    fun buildShareExportIntent(filePath: String) = exportEngine.buildShareIntent(filePath)

    // --- Settings & Diagnostics ---

    fun setThemeMode(mode: StudioThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            if (!isCloudAuthenticated()) return@launch
            val p = preferences.value
            firestoreRepo.updateUserSettings(
                preferredResolution = p.defaultResolution.label,
                preferredFps = p.defaultFps.toLong(),
                preferredTheme = mode.key,
                preferredLanguage = p.language,
                cloudBackupEnabled = p.cloudBackupEnabled
            )
        }
    }

    fun setLanguage(language: String) {
        viewModelScope.launch {
            prefs.setLanguage(language)
            if (!isCloudAuthenticated()) return@launch
            val p = preferences.value
            firestoreRepo.updateUserSettings(
                preferredResolution = p.defaultResolution.label,
                preferredFps = p.defaultFps.toLong(),
                preferredTheme = p.themeMode.key,
                preferredLanguage = language,
                cloudBackupEnabled = p.cloudBackupEnabled
            )
        }
    }

    fun setDefaultExportPrefs(resolution: ExportResolution, fps: Int) {
        viewModelScope.launch {
            prefs.setDefaultExport(resolution, fps)
            if (!isCloudAuthenticated()) return@launch
            val p = preferences.value
            firestoreRepo.updateUserSettings(
                preferredResolution = resolution.label,
                preferredFps = fps.toLong(),
                preferredTheme = p.themeMode.key,
                preferredLanguage = p.language,
                cloudBackupEnabled = p.cloudBackupEnabled
            )
        }
    }

    fun setCloudBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setCloudBackupEnabled(enabled)
            if (!isCloudAuthenticated()) return@launch
            val p = preferences.value
            firestoreRepo.updateUserSettings(
                preferredResolution = p.defaultResolution.label,
                preferredFps = p.defaultFps.toLong(),
                preferredTheme = p.themeMode.key,
                preferredLanguage = p.language,
                cloudBackupEnabled = enabled
            )
        }
    }

    fun setAutoSaveDrafts(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoSaveDrafts(enabled) }
    }

    fun setExternalVideoApiUrl(url: String) {
        viewModelScope.launch { prefs.setExternalVideoApiUrl(url) }
    }

    fun runApiConnectionTests() {
        viewModelScope.launch {
            _isTestingConnection.value = true
            val results = listOf(
                aiRepo.testModelConnection("gemini-3.1-flash-lite"),
                aiRepo.testModelConnection("gemini-4-hydrogen"),
                aiRepo.testModelConnection("gemini-3.8-flash")
            )
            _connectionTestResults.value = results
            _isTestingConnection.value = false
        }
    }

    fun computeStorageStats(): Pair<Long, Int> {
        val exportFiles = File(appContext.filesDir, "exports").listFiles()?.toList().orEmpty()
        val recordingFiles = File(appContext.filesDir, "recordings").listFiles()?.toList().orEmpty()
        val cacheFiles = appContext.cacheDir.listFiles()?.toList().orEmpty()
        val all = exportFiles + recordingFiles + cacheFiles
        val totalBytes = all.sumOf { it.length() }
        return totalBytes to all.size
    }

    fun clearStudioCache() {
        viewModelScope.launch(Dispatchers.IO) {
            appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            _statusBanner.value = "Temporary studio cache cleared"
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder.release()
        exportEngine.cancelExport()
    }

    companion object {
        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudioViewModel(
                    currentUserId = currentUserId,
                    firestoreRepo = MayaFirestoreRepository(db),
                    aiRepo = GeminiAiRepository(),
                    localDao = StudioDatabase.getInstance(app).projectDao(),
                    prefs = StudioPreferences(app),
                    exportEngine = VideoExportEngine(app),
                    appContext = app.applicationContext
                )
            }
        }
    }
}
