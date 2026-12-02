package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.local.StudioPreferencesState
import com.example.data.model.ExportResolution
import com.example.data.remote.AiConnectionTestResult
import com.example.data.remote.UserProfileDoc
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.PlayheadAmber
import com.example.ui.theme.RecordRose
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioThemeMode
import com.example.ui.theme.WaveformEmerald
import com.example.ui.viewmodel.CloudStreamState
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    viewModel: StudioViewModel,
    preferences: StudioPreferencesState,
    userProfileState: CloudStreamState<UserProfileDoc?>,
    connectionTestResults: List<AiConnectionTestResult>,
    isTestingConnection: Boolean,
    onOpenAuthScreen: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val firebaseUser = Firebase.auth.currentUser
    val cloudProfile = (userProfileState as? CloudStreamState.Ready)?.data
    var isSigningIn by remember { mutableStateOf(false) }

    var externalUrlInput by remember(preferences.externalVideoApiUrl) {
        mutableStateOf(preferences.externalVideoApiUrl)
    }
    var storageStats by remember { mutableStateOf(viewModel.computeStorageStats()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioBorder, RoundedCornerShape(22.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ElectricViolet, ElectricBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        val photo = firebaseUser?.photoUrl?.toString() ?: cloudProfile?.photoUrl
                        if (!photo.isNullOrBlank()) {
                            AsyncImage(
                                model = photo,
                                contentDescription = "User avatar",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = (firebaseUser?.displayName?.firstOrNull() ?: 'M').uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = firebaseUser?.displayName ?: cloudProfile?.displayName ?: "Maya Creator",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = firebaseUser?.email ?: cloudProfile?.email ?: "Offline Studio Mode • Sign in for Cloud Sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = if (firebaseUser != null) WaveformEmerald else PlayheadAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (firebaseUser != null) {
                                    "Firebase Cloud Sync • ${viewModel.currentUserId.take(8)}..."
                                } else {
                                    "Local Device Studio • Sign in to sync"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (firebaseUser != null) WaveformEmerald else PlayheadAmber
                            )
                        }
                    }
                }
            }
        }

        // Theme & Language
        item {
            SettingsCard(title = "Appearance & Language", icon = Icons.Rounded.Palette) {
                Text("Studio Theme", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_${mode.key.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Studio Language", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("English", "Spanish", "Japanese", "Hindi").forEach { lang ->
                        FilterChip(
                            selected = preferences.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang) }
                        )
                    }
                }
            }
        }

        // Export & Sync Preferences
        item {
            SettingsCard(title = "Export & Project Sync", icon = Icons.Rounded.Speed) {
                Text("Default Export Resolution", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportResolution.entries.forEach { res ->
                        FilterChip(
                            selected = preferences.defaultResolution == res,
                            onClick = { viewModel.setDefaultExportPrefs(res, preferences.defaultFps) },
                            label = { Text(res.label) }
                        )
                    }
                }
                Text("Default Frame Rate", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        FilterChip(
                            selected = preferences.defaultFps == fps,
                            onClick = { viewModel.setDefaultExportPrefs(preferences.defaultResolution, fps) },
                            label = { Text("$fps FPS") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-save Drafts", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Save timeline edits automatically after changes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.autoSaveDrafts,
                        onCheckedChange = { viewModel.setAutoSaveDrafts(it) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cloud Firestore Backup", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Sync project metadata & timelines to your Firebase account",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.cloudBackupEnabled,
                        onCheckedChange = { viewModel.setCloudBackupEnabled(it) }
                    )
                }
            }
        }

        // Gemini AI Logic Diagnostics & External API Endpoint
        item {
            SettingsCard(title = "Gemini AI & External Endpoints", icon = Icons.Rounded.AutoAwesome) {
                Text(
                    text = "Gemini requests authenticate automatically via Firebase AI Logic & App Check — no API keys stored in the APK.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { viewModel.runApiConnectionTests() },
                    enabled = !isTestingConnection,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_gemini_connection_button")
                ) {
                    if (isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Testing Gemini Models...")
                    } else {
                        Text("Test Gemini AI Connection")
                    }
                }

                connectionTestResults.forEach { res ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurfaceElevated)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (res.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (res.success) WaveformEmerald else RecordRose,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(res.modelName, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = externalUrlInput,
                    onValueChange = { externalUrlInput = it },
                    label = { Text("Optional External Video Render API URL") },
                    placeholder = { Text("https://api.yourstudio.example/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        viewModel.setExternalVideoApiUrl(externalUrlInput)
                        viewModel.showBanner("External Video API configuration updated")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save External Endpoint")
                }
            }
        }

        // Storage & Privacy
        item {
            SettingsCard(title = "Storage & Security", icon = Icons.Rounded.Storage) {
                val mb = storageStats.first / (1024f * 1024f)
                Text(
                    text = String.format(
                        Locale.US,
                        "Local studio files: %.2f MB across %d file(s)",
                        mb,
                        storageStats.second
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        viewModel.clearStudioCache()
                        storageStats = viewModel.computeStorageStats()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clear_cache_button")
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Temporary Render Cache")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = WaveformEmerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Zero-permission Photo Picker & strict per-user Firestore rules active.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaveformEmerald
                    )
                }
            }
        }

        // Sign In / Sign Out
        item {
            if (firebaseUser == null) {
                Button(
                    onClick = {
                        isSigningIn = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isSigningIn = false
                                viewModel.showBanner("Signed in with Google — Cloud Sync active")
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                viewModel.showBanner(msg)
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isSigningIn = false
                            }
                        )
                    },
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_google_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Signing in...", color = Color.White, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Continue with Google (Cloud Sync)", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenAuthScreen,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_auth_screen_button")
                ) {
                    Text("Account & Sign-In Details", color = ElectricBlue)
                }
            } else {
                Button(
                    onClick = { signOut(credentialManager, scope) },
                    colors = ButtonDefaults.buttonColors(containerColor = RecordRose.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .border(1.dp, RecordRose.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = RecordRose)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", color = RecordRose, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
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
                Icon(icon, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}
