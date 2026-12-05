package com.example.core.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required before cloud sync.")

    private fun safeFirestoreId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item_0" }

    fun observeSyncedDocs(userId: String): Flow<List<SyncedWorkspaceDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/workspace_docs"
        emitAll(
            db.collection("users").document(uid).collection("workspace_docs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedWorkspaceDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertWorkspaceDoc(
        docId: String,
        title: String,
        extension: String,
        fileSizeBytes: Long,
        pageCount: Long,
        lastReadPage: Long,
        folderId: String?,
        tags: List<String>,
        favorite: Boolean,
        trashed: Boolean,
        annotationsJson: String
    ): Result<Unit> {
        val safeId = safeFirestoreId(docId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workspace_docs/$safeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("workspace_docs").document(safeId)
            docPath = ref.path
            val existing = ref.get().await()
            val boundedTags = tags.take(15).map { it.take(40) }
            val boundedAnnotations = annotationsJson.take(440_000)
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to title.take(240).ifBlank { "Untitled" },
                    "extension" to extension.take(16).ifBlank { "pdf" },
                    "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                    "pageCount" to pageCount.coerceIn(0L, 50000L),
                    "lastReadPage" to lastReadPage.coerceAtLeast(0L),
                    "folderId" to folderId?.take(128),
                    "tags" to boundedTags,
                    "favorite" to favorite,
                    "trashed" to trashed,
                    "annotationsJson" to boundedAnnotations,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "title" to title.take(240).ifBlank { "Untitled" },
                    "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                    "pageCount" to pageCount.coerceIn(0L, 50000L),
                    "lastReadPage" to lastReadPage.coerceAtLeast(0L),
                    "folderId" to folderId?.take(128),
                    "tags" to boundedTags,
                    "favorite" to favorite,
                    "trashed" to trashed,
                    "annotationsJson" to boundedAnnotations,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertFolder(folderId: String, name: String, colorHex: String): Result<Unit> {
        val safeId = safeFirestoreId(folderId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/folders/$safeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("folders").document(safeId)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name.take(120).ifBlank { "Folder" },
                        "colorHex" to colorHex.take(16).ifBlank { "#1E3A8A" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to name.take(120).ifBlank { "Folder" },
                        "colorHex" to colorHex.take(16).ifBlank { "#1E3A8A" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertStudyNote(
        noteId: String,
        documentId: String,
        pageIndex: Long,
        chapterTitle: String?,
        title: String,
        content: String,
        noteType: String
    ): Result<Unit> {
        val safeId = safeFirestoreId(noteId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/study_notes/$safeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("study_notes").document(safeId)
            docPath = ref.path
            val validType = if (noteType in listOf("SUMMARY", "DEFINITION", "FORMULA", "CHAPTER_NOTE", "IMPORTANT")) noteType else "SUMMARY"
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "documentId" to safeFirestoreId(documentId),
                    "pageIndex" to pageIndex.coerceAtLeast(0L),
                    "chapterTitle" to chapterTitle?.take(200),
                    "title" to title.take(200).ifBlank { "Note" },
                    "content" to content.take(30000),
                    "noteType" to validType,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            } else {
                val payload = mapOf(
                    "chapterTitle" to chapterTitle?.take(200),
                    "title" to title.take(200).ifBlank { "Note" },
                    "content" to content.take(30000),
                    "noteType" to validType,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertFlashcard(
        cardId: String,
        documentId: String,
        pageIndex: Long,
        front: String,
        back: String,
        masteryLevel: Long
    ): Result<Unit> {
        val safeId = safeFirestoreId(cardId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/flashcards/$safeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("flashcards").document(safeId)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "documentId" to safeFirestoreId(documentId),
                        "pageIndex" to pageIndex.coerceAtLeast(0L),
                        "front" to front.take(2000).ifBlank { "Q" },
                        "back" to back.take(4000).ifBlank { "A" },
                        "masteryLevel" to masteryLevel.coerceIn(0L, 5L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "front" to front.take(2000).ifBlank { "Q" },
                        "back" to back.take(4000).ifBlank { "A" },
                        "masteryLevel" to masteryLevel.coerceIn(0L, 5L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertBookmark(
        bookmarkId: String,
        documentId: String,
        pageIndex: Long,
        label: String
    ): Result<Unit> {
        val safeId = safeFirestoreId(bookmarkId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$safeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(safeId)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "documentId" to safeFirestoreId(documentId),
                        "pageIndex" to pageIndex.coerceAtLeast(0L),
                        "label" to label.take(200).ifBlank { "Bookmark" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "label" to label.take(200).ifBlank { "Bookmark" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllSyncedDocs(): Result<List<SyncedWorkspaceDoc>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/workspace_docs"
        return try {
            val snap = db.collection("users").document(uid).collection("workspace_docs").get().await()
            Result.success(
                snap.toObjects(
                    SyncedWorkspaceDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }
}
