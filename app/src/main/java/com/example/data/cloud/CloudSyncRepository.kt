package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.domain.MidadProject
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required for cloud synchronization.")
    }

    fun observeProfile(userId: String): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { it.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudProjects(userId: String): Flow<List<CloudProjectRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(userId).collection("projects")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(CloudProjectRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudExports(userId: String): Flow<List<CloudExportLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(userId).collection("exports")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(CloudExportLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observePublicTemplates(): Flow<List<CloudSharedTemplate>> = flow {
        val uid = requireUserId()
        val query = db.collection("shared_templates").whereEqualTo("publicVisible", true)
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(CloudSharedTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "shared_templates")
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(displayName: String, email: String?, photoUrl: String?): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            val cleanName = displayName.ifBlank { "Midad Creator" }.take(80)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to email?.take(120),
                    "photoUrl" to photoUrl?.take(500),
                    "subscriptionTier" to "FREE",
                    "cloudProjectsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to cleanName,
                    "email" to email?.take(120),
                    "photoUrl" to photoUrl?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun backupProject(project: MidadProject, collaboratorUids: List<String> = emptyList()): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeId = project.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "proj_default" }
            val docRef = db.collection("users").document(uid).collection("projects").document(safeId)
            path = docRef.path
            val timelineEncoded = json.encodeToString(project).take(195000)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to project.title.ifBlank { "Untitled" }.take(120),
                    "projectType" to project.type.name,
                    "aspectRatio" to project.aspectRatio.ratioW.toString() + ":" + project.aspectRatio.ratioH.toString(),
                    "durationMs" to project.totalDurationMs.coerceAtLeast(0L),
                    "timelineJson" to timelineEncoded,
                    "colorPresetName" to project.colorGrading.presetName.take(80).ifBlank { null },
                    "collaboratorUids" to collaboratorUids.take(10),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mapOf(
                    "title" to project.title.ifBlank { "Untitled" }.take(120),
                    "projectType" to project.type.name,
                    "aspectRatio" to project.aspectRatio.ratioW.toString() + ":" + project.aspectRatio.ratioH.toString(),
                    "durationMs" to project.totalDurationMs.coerceAtLeast(0L),
                    "timelineJson" to timelineEncoded,
                    "colorPresetName" to project.colorGrading.presetName.take(80).ifBlank { null },
                    "collaboratorUids" to collaboratorUids.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudProject(projectId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeId = projectId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val docRef = db.collection("users").document(uid).collection("projects").document(safeId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCloudExport(
        exportId: String,
        projectTitle: String,
        resolution: String,
        fps: Int,
        codec: String,
        fileSizeBytes: Long,
        shareCode: String?
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeId = exportId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val docRef = db.collection("users").document(uid).collection("exports").document(safeId)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "projectTitle" to projectTitle.ifBlank { "Midad Export" }.take(120),
                "resolution" to resolution.take(20),
                "fps" to fps.coerceIn(1, 240).toLong(),
                "codec" to codec.take(20),
                "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                "shareCode" to shareCode?.take(64),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishTemplate(
        title: String,
        category: String,
        description: String,
        aspectRatio: String,
        payloadJson: String,
        authorName: String
    ): Result<String> {
        var path = "shared_templates"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("shared_templates").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "authorName" to authorName.ifBlank { "Creator" }.take(80),
                "title" to title.ifBlank { "Template" }.take(100),
                "category" to category.take(40),
                "description" to description.take(500),
                "aspectRatio" to aspectRatio.take(16),
                "templatePayloadJson" to payloadJson.take(95000).ifBlank { "{}" },
                "publicVisible" to true,
                "downloadsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementTemplateDownload(templateId: String): Result<Unit> {
        val path = "shared_templates/$templateId"
        return try {
            requireUserId()
            db.collection("shared_templates").document(templateId)
                .update(
                    mapOf(
                        "downloadsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountCloudData(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            path = userDoc.path
            val projects = userDoc.collection("projects").get().await()
            for (doc in projects.documents) doc.reference.delete().await()
            val exports = userDoc.collection("exports").get().await()
            for (doc in exports.documents) doc.reference.delete().await()
            userDoc.delete().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
