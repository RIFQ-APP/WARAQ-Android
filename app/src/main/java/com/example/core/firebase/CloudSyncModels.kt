package com.example.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SyncedWorkspaceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val extension: String = "pdf",
    val fileSizeBytes: Long = 0L,
    val pageCount: Long = 0L,
    val lastReadPage: Long = 0L,
    val folderId: String? = null,
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val trashed: Boolean = false,
    val annotationsJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: String = "#1E3A8A",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedStudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val pageIndex: Long = 0L,
    val chapterTitle: String? = null,
    val title: String = "",
    val content: String = "",
    val noteType: String = "SUMMARY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedFlashcard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val pageIndex: Long = 0L,
    val front: String = "",
    val back: String = "",
    val masteryLevel: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val pageIndex: Long = 0L,
    val label: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
