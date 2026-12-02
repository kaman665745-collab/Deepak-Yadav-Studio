package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.data.model.VideoTemplate
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LOCAL_GUEST_UID
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

const val ROUTE_HOME = "home"
const val ROUTE_TEMPLATES = "templates"
const val ROUTE_AI_STUDIO = "ai_studio"
const val ROUTE_PROJECTS = "projects"
const val ROUTE_PROFILE = "profile"
const val ROUTE_EDITOR = "editor"
const val ROUTE_AUDIO_STUDIO = "audio_studio"
const val ROUTE_EXPORT = "export"
const val ROUTE_AUTH = "auth"

private enum class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    HOME(ROUTE_HOME, "HOME", Icons.Rounded.Home, "nav_home"),
    TEMPLATES(ROUTE_TEMPLATES, "TEMPLATES", Icons.Rounded.Dashboard, "nav_templates"),
    AI_STUDIO(ROUTE_AI_STUDIO, "AI STUDIO", Icons.Rounded.AutoAwesome, "nav_ai_studio"),
    PROJECTS(ROUTE_PROJECTS, "PROJECTS", Icons.Rounded.FolderCopy, "nav_projects"),
    PROFILE(ROUTE_PROFILE, "PROFILE", Icons.Rounded.Person, "nav_profile")
}

@Composable
fun MayaAppRoot() {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUserUid by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUserUid = auth.currentUser?.uid
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (currentUserUid == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUserUid = Firebase.auth.currentUser?.uid
                },
                onUnauthenticated = {},
                scope = this
            )
        }
    }

    val studioKey = currentUserUid ?: LOCAL_GUEST_UID
    key(studioKey) {
        val viewModel: StudioViewModel = viewModel(
            key = studioKey,
            factory = StudioViewModel.provideFactory(studioKey)
        )
        AuthenticatedStudioShell(viewModel = viewModel)
    }
}

@Composable
private fun AuthenticatedStudioShell(
    viewModel: StudioViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val projects by viewModel.mergedProjects.collectAsStateWithLifecycle()
    val cloudProjectsState by viewModel.cloudProjectsState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val aiAssetsState by viewModel.aiAssetsState.collectAsStateWithLifecycle()
    val editorSession by viewModel.editor.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val isAutoCutting by viewModel.isAutoCutting.collectAsStateWithLifecycle()
    val exportConfig by viewModel.exportConfig.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordingAmplitude by viewModel.recordingAmplitude.collectAsStateWithLifecycle()
    val recordingDurationMs by viewModel.recordingDurationMs.collectAsStateWithLifecycle()
    val connectionResults by viewModel.connectionTestResults.collectAsStateWithLifecycle()
    val isTestingConnection by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    var pendingTemplatePreview by remember { mutableStateOf<VideoTemplate?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    val isTopLevelTab = currentRoute in listOf(
        ROUTE_HOME,
        ROUTE_TEMPLATES,
        ROUTE_AI_STUDIO,
        ROUTE_PROJECTS,
        ROUTE_PROFILE
    )

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val useRail = isTopLevelTab && maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = StudioCharcoal,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = ElectricBlue,
                                indicatorColor = ElectricViolet.copy(alpha = 0.28f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (isTopLevelTab) WindowInsets.statusBars else WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (isTopLevelTab && !useRail) {
                        NavigationBar(
                            containerColor = StudioCharcoal,
                            tonalElevation = 0.dp
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = ElectricBlue,
                                        indicatorColor = ElectricViolet.copy(alpha = 0.28f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                projects = projects,
                                notifications = notifications,
                                onCreateProjectWithMedia = { uris ->
                                    viewModel.startNewProjectWithMedia(uris, "Maya Cut")
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onStartBlankProject = {
                                    viewModel.startNewProject("Maya Studio Cut")
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onRunAutoCutWithMedia = { uris ->
                                    viewModel.startNewProjectWithMedia(uris, "AutoCut Reel")
                                    viewModel.runAutoCut("Dynamic Beat-Synced Reels")
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onOpenAiStudio = { navigateToTab(ROUTE_AI_STUDIO) },
                                onOpenTemplates = { navigateToTab(ROUTE_TEMPLATES) },
                                onOpenAudioStudio = { navController.navigate(ROUTE_AUDIO_STUDIO) },
                                onOpenProjects = { navigateToTab(ROUTE_PROJECTS) },
                                onOpenProfile = { navigateToTab(ROUTE_PROFILE) },
                                onOpenExistingProject = { doc ->
                                    viewModel.openProject(doc)
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onSelectTemplate = { tpl ->
                                    pendingTemplatePreview = tpl
                                    navigateToTab(ROUTE_TEMPLATES)
                                },
                                onStartWithEffect = { preset ->
                                    viewModel.startNewProject("Effect Studio")
                                    viewModel.updateClipFilter(null, preset)
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            )
                        }

                        composable(ROUTE_TEMPLATES) {
                            TemplatesScreen(
                                initialSelectedTemplate = pendingTemplatePreview,
                                onApplyTemplate = { template, mediaUris ->
                                    pendingTemplatePreview = null
                                    viewModel.startFromTemplate(template, mediaUris)
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            )
                        }

                        composable(ROUTE_AI_STUDIO) {
                            AiStudioScreen(
                                aiState = aiState,
                                aiAssetsState = aiAssetsState,
                                externalVideoApiUrl = preferences.externalVideoApiUrl,
                                onGenerate = { mode, topic -> viewModel.generateAiContent(mode, topic) },
                                onSaveResult = { mode, prompt, result ->
                                    viewModel.saveLastAiResultToCloud(mode, prompt, result)
                                },
                                onApplyToTimeline = { text ->
                                    viewModel.applyAiTextToTimeline(text)
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onDeleteAsset = { assetId -> viewModel.deleteAiAsset(assetId) },
                                onOpenSettings = { navigateToTab(ROUTE_PROFILE) },
                                onShowMessage = { msg -> viewModel.showBanner(msg) }
                            )
                        }

                        composable(ROUTE_PROJECTS) {
                            ProjectsScreen(
                                projects = projects,
                                cloudProjectsState = cloudProjectsState,
                                onOpenProject = { doc ->
                                    viewModel.openProject(doc)
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onCreateBlankProject = {
                                    viewModel.startNewProject("Maya Studio Cut")
                                    navController.navigate(ROUTE_EDITOR)
                                },
                                onRenameProject = { id, newTitle -> viewModel.renameSavedProject(id, newTitle) },
                                onDuplicateProject = { doc -> viewModel.duplicateProject(doc) },
                                onDeleteProject = { id -> viewModel.deleteSavedProject(id) },
                                onBackupAllToCloud = { viewModel.backupAllLocalProjectsToCloud() }
                            )
                        }

                        composable(ROUTE_PROFILE) {
                            ProfileSettingsScreen(
                                viewModel = viewModel,
                                preferences = preferences,
                                userProfileState = userProfileState,
                                connectionTestResults = connectionResults,
                                isTestingConnection = isTestingConnection,
                                onOpenAuthScreen = { navController.navigate(ROUTE_AUTH) }
                            )
                        }

                        composable(ROUTE_AUTH) {
                            AuthScreen(
                                onAuthSuccess = { navController.popBackStack() },
                                runAutoCheck = false,
                                onBackToStudio = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_EDITOR) {
                            EditorScreen(
                                viewModel = viewModel,
                                session = editorSession,
                                canUndo = canUndo,
                                canRedo = canRedo,
                                isAutoCutting = isAutoCutting,
                                onBack = { navController.popBackStack() },
                                onOpenAudioStudio = { navController.navigate(ROUTE_AUDIO_STUDIO) },
                                onOpenExport = {
                                    viewModel.resetExportState()
                                    navController.navigate(ROUTE_EXPORT)
                                }
                            )
                        }

                        composable(ROUTE_AUDIO_STUDIO) {
                            AudioStudioScreen(
                                viewModel = viewModel,
                                session = editorSession,
                                isRecording = isRecordingVoice,
                                recordingAmplitude = recordingAmplitude,
                                recordingDurationMs = recordingDurationMs,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_EXPORT) {
                            ExportScreen(
                                viewModel = viewModel,
                                session = editorSession,
                                config = exportConfig,
                                exportState = exportProgress,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
