package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "documents",
    indices = [Index("folderId"), Index("modifiedAt"), Index("trashed")]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val extension: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val lastReadPage: Int = 0,
    val folderId: String? = null,
    val tagsCsv: String = "",
    val favorite: Boolean = false,
    val shared: Boolean = false,
    val trashed: Boolean = false,
    val trashedAt: Long? = null,
    val hasPassword: Boolean = false,
    val scannedImagePdf: Boolean = false,
    val thumbnailPath: String? = null,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
) {
    fun tagsList(): List<String> =
        tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "page_annotations",
    indices = [Index(value = ["documentId", "pageIndex"], unique = true)]
)
data class PageAnnotationEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val pageIndex: Int,
    val strokesJson: String,
    val itemsJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "document_versions",
    indices = [Index("documentId")]
)
data class DocumentVersionEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val label: String,
    val annotationsSnapshotJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bookmarks",
    indices = [Index("documentId")]
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val pageIndex: Int,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

enum class StudyNoteType {
    SUMMARY, DEFINITION, FORMULA, CHAPTER_NOTE, IMPORTANT
}

@Entity(
    tableName = "study_notes",
    indices = [Index("documentId")]
)
data class StudyNoteEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val pageIndex: Int,
    val chapterTitle: String = "",
    val title: String,
    val content: String,
    val noteType: String = StudyNoteType.SUMMARY.name,
    val audioPath: String? = null,
    val audioDurationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "flashcards",
    indices = [Index("documentId")]
)
data class FlashcardEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val pageIndex: Int,
    val front: String,
    val back: String,
    val masteryLevel: Int = 0,
    val lastReviewedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "page_text_cache",
    primaryKeys = ["documentId", "pageIndex"]
)
data class PageTextCacheEntity(
    val documentId: String,
    val pageIndex: Int,
    val textContent: String
)
