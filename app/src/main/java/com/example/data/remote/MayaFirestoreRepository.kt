package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MayaFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing cloud studio.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProjects(userId: String): Flow<List<VideoProjectDoc>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoProjectDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAiAssets(userId: String): Flow<List<AiStudioAssetDoc>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/ai_assets"
        emitAll(
            db.collection("users").document(userId).collection("ai_assets")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AiStudioAssetDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = buildUserProfileCreateMap(
                    userId = uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = photoUrl
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to displayName.trim().take(60).ifEmpty { "Creator" },
                    "email" to email?.trim()?.take(120),
                    "photoUrl" to photoUrl?.trim()?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserSettings(
        preferredResolution: String,
        preferredFps: Long,
        preferredTheme: String,
        preferredLanguage: String,
        cloudBackupEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val safeRes = if (preferredResolution in listOf("720p", "1080p", "4K")) preferredResolution else "1080p"
            val safeFps = if (preferredFps in listOf(24L, 30L, 60L)) preferredFps else 30L
            val safeTheme = if (preferredTheme in listOf("DARK_STUDIO", "MIDNIGHT_OLED", "SLATE_CONTRAST")) preferredTheme else "DARK_STUDIO"
            val safeLang = preferredLanguage.trim().take(40).ifEmpty { "English" }

            db.collection("users").document(uid).update(
                mapOf(
                    "preferredResolution" to safeRes,
                    "preferredFps" to safeFps,
                    "preferredTheme" to safeTheme,
                    "preferredLanguage" to safeLang,
                    "cloudBackupEnabled" to cloudBackupEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProject(projectId: String, project: VideoProjectDoc): Result<String> {
        var docPath = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeFirestoreId(projectId)
            val docRef = db.collection("users").document(uid).collection("projects").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = buildVideoProjectCreateMap(
                    userId = uid,
                    title = project.title,
                    aspectRatio = project.aspectRatio,
                    durationMs = project.durationMs,
                    clipCount = project.clipCount,
                    audioTrackCount = project.audioTrackCount,
                    textLayerCount = project.textLayerCount,
                    resolution = project.resolution,
                    fps = project.fps,
                    draftStatus = project.draftStatus,
                    filterPreset = project.filterPreset,
                    templateId = project.templateId,
                    thumbnailUri = project.thumbnailUri,
                    timelineJson = project.timelineJson,
                    exportedFilePath = project.exportedFilePath
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "title" to project.title.trim().take(100).ifEmpty { "Untitled Project" },
                    "aspectRatio" to project.aspectRatio,
                    "durationMs" to project.durationMs.coerceIn(0L, 86_400_000L),
                    "clipCount" to project.clipCount.coerceIn(0L, 500L),
                    "audioTrackCount" to project.audioTrackCount.coerceIn(0L, 100L),
                    "textLayerCount" to project.textLayerCount.coerceIn(0L, 200L),
                    "resolution" to project.resolution,
                    "fps" to project.fps,
                    "draftStatus" to project.draftStatus,
                    "filterPreset" to project.filterPreset.take(40).ifEmpty { "NONE" },
                    "templateId" to project.templateId?.take(60),
                    "thumbnailUri" to project.thumbnailUri?.take(500),
                    "timelineJson" to project.timelineJson.take(200_000).ifEmpty { "{}" },
                    "exportedFilePath" to project.exportedFilePath?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameProject(projectId: String, newTitle: String): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeFirestoreId(projectId)
            val safeTitle = newTitle.trim().take(100)
            require(safeTitle.isNotEmpty()) { "Project title cannot be empty" }
            docPath = "users/$uid/projects/$safeId"
            db.collection("users").document(uid).collection("projects").document(safeId)
                .update(
                    mapOf(
                        "title" to safeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeFirestoreId(projectId)
            docPath = "users/$uid/projects/$safeId"
            db.collection("users").document(uid).collection("projects").document(safeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAiAsset(
        kind: String,
        prompt: String,
        resultText: String,
        modelUsed: String,
        grounded: Boolean
    ): Result<String> {
        var docPath = "users/unauthenticated/ai_assets"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("ai_assets").document()
            docPath = docRef.path
            val safeKind = if (kind in listOf("SCRIPT", "TITLES", "CAPTIONS", "IDEAS", "STORY", "EDIT_ADVICE", "VOICEOVER")) {
                kind
            } else "SCRIPT"
            val payload = mapOf(
                "userId" to uid,
                "kind" to safeKind,
                "prompt" to prompt.trim().take(1000).ifEmpty { "AI Prompt" },
                "resultText" to resultText.trim().take(20_000).ifEmpty { "No output" },
                "modelUsed" to modelUsed.take(80).ifEmpty { "gemini-3.8-flash" },
                "grounded" to grounded,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAiAsset(assetId: String): Result<Unit> {
        var docPath = "users/unauthenticated/ai_assets/$assetId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeFirestoreId(assetId)
            docPath = "users/$uid/ai_assets/$safeId"
            db.collection("users").document(uid).collection("ai_assets").document(safeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeFirestoreId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifEmpty { "item_${System.currentTimeMillis()}" }
    }
}
