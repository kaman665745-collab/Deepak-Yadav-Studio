package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Creator",
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredResolution: String = "1080p",
    val preferredFps: Long = 30L,
    val preferredTheme: String = "DARK_STUDIO",
    val preferredLanguage: String = "English",
    val cloudBackupEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoProjectDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Project",
    val aspectRatio: String = "9:16",
    val durationMs: Long = 0L,
    val clipCount: Long = 0L,
    val audioTrackCount: Long = 0L,
    val textLayerCount: Long = 0L,
    val resolution: String = "1080p",
    val fps: Long = 30L,
    val draftStatus: String = "DRAFT",
    val filterPreset: String = "NONE",
    val templateId: String? = null,
    val thumbnailUri: String? = null,
    val timelineJson: String = "{}",
    val exportedFilePath: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiStudioAssetDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = "SCRIPT",
    val prompt: String = "",
    val resultText: String = "",
    val modelUsed: String = "gemini-3.8-flash",
    val grounded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun buildUserProfileCreateMap(
    userId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    preferredResolution: String = "1080p",
    preferredFps: Long = 30L,
    preferredTheme: String = "DARK_STUDIO",
    preferredLanguage: String = "English",
    cloudBackupEnabled: Boolean = true
): Map<String, Any> = mapOf(
    "userId" to userId,
    "displayName" to displayName.trim().take(60).ifEmpty { "Creator" },
    "email" to email?.trim()?.take(120),
    "photoUrl" to photoUrl?.trim()?.take(500),
    "preferredResolution" to preferredResolution,
    "preferredFps" to preferredFps,
    "preferredTheme" to preferredTheme,
    "preferredLanguage" to preferredLanguage,
    "cloudBackupEnabled" to cloudBackupEnabled,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

fun buildVideoProjectCreateMap(
    userId: String,
    title: String,
    aspectRatio: String,
    durationMs: Long,
    clipCount: Long,
    audioTrackCount: Long,
    textLayerCount: Long,
    resolution: String,
    fps: Long,
    draftStatus: String,
    filterPreset: String,
    templateId: String?,
    thumbnailUri: String?,
    timelineJson: String,
    exportedFilePath: String?
): Map<String, Any> = mapOf(
    "userId" to userId,
    "title" to title.trim().take(100).ifEmpty { "Untitled Project" },
    "aspectRatio" to aspectRatio,
    "durationMs" to durationMs.coerceIn(0L, 86_400_000L),
    "clipCount" to clipCount.coerceIn(0L, 500L),
    "audioTrackCount" to audioTrackCount.coerceIn(0L, 100L),
    "textLayerCount" to textLayerCount.coerceIn(0L, 200L),
    "resolution" to resolution,
    "fps" to fps,
    "draftStatus" to draftStatus,
    "filterPreset" to filterPreset.take(40).ifEmpty { "NONE" },
    "templateId" to templateId?.take(60),
    "thumbnailUri" to thumbnailUri?.take(500),
    "timelineJson" to timelineJson.take(200_000).ifEmpty { "{}" },
    "exportedFilePath" to exportedFilePath?.take(500),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>
