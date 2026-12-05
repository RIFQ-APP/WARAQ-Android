package com.example.data.local

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.data.annotations.PageAnnotations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class StorageStats(
    val usedBytes: Long,
    val availableBytes: Long
)

class WaraqRepository(
    private val context: Context,
    private val dao: WaraqDao
) {
    val docsDir: File = File(context.filesDir, "waraq_docs").apply { mkdirs() }
    val exportsDir: File = File(context.filesDir, "waraq_exports").apply { mkdirs() }
    val audioDir: File = File(context.filesDir, "waraq_audio").apply { mkdirs() }
    val thumbsDir: File = File(context.filesDir, "waraq_thumbs").apply { mkdirs() }
    val overlaysDir: File = File(context.filesDir, "waraq_overlays").apply { mkdirs() }

    val folders: Flow<List<FolderEntity>> = dao.observeFolders()
    val activeDocuments: Flow<List<DocumentEntity>> = dao.observeActiveDocuments()
    val trashedDocuments: Flow<List<DocumentEntity>> = dao.observeTrashedDocuments()
    val allBookmarks: Flow<List<BookmarkEntity>> = dao.observeAllBookmarks()
    val allStudyNotes: Flow<List<StudyNoteEntity>> = dao.observeAllStudyNotes()
    val allFlashcards: Flow<List<FlashcardEntity>> = dao.observeAllFlashcards()

    fun observeDocument(docId: String): Flow<DocumentEntity?> = dao.observeDocumentById(docId)
    fun observeAnnotations(docId: String): Flow<List<PageAnnotationEntity>> = dao.observeAnnotationsForDocument(docId)
    fun observeVersions(docId: String): Flow<List<DocumentVersionEntity>> = dao.observeVersions(docId)
    fun observeBookmarks(docId: String): Flow<List<BookmarkEntity>> = dao.observeBookmarks(docId)
    fun observeStudyNotes(docId: String): Flow<List<StudyNoteEntity>> = dao.observeStudyNotes(docId)
    fun observeFlashcards(docId: String): Flow<List<FlashcardEntity>> = dao.observeFlashcards(docId)

    suspend fun getDocument(docId: String): DocumentEntity? = dao.getDocumentById(docId)

    suspend fun getStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val used = context.filesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val statFs = StatFs(context.filesDir.absolutePath)
        val avail = statFs.availableBytes
        StorageStats(usedBytes = used, availableBytes = avail)
    }

    suspend fun createFolder(name: String, colorHex: String): FolderEntity {
        val folder = FolderEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "New Folder" },
            colorHex = colorHex
        )
        dao.upsertFolder(folder)
        return folder
    }

    suspend fun deleteFolder(folderId: String) {
        dao.clearFolderFromDocuments(folderId)
        dao.deleteFolder(folderId)
    }

    fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document_${System.currentTimeMillis()}.pdf"
    }

    suspend fun copyUriToLocalDocs(uri: Uri, preferredName: String? = null): Pair<File, String> =
        withContext(Dispatchers.IO) {
            val rawName = preferredName ?: resolveDisplayName(uri)
            val ext = rawName.substringAfterLast('.', "pdf").lowercase()
            val safeId = UUID.randomUUID().toString()
            val outFile = File(docsDir, "$safeId.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open input stream for $uri")
            outFile to rawName
        }

    suspend fun copyUriToOverlays(uri: Uri): File = withContext(Dispatchers.IO) {
        val outFile = File(overlaysDir, "overlay_${UUID.randomUUID()}.png")
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Unable to read image stream")
        outFile
    }

    suspend fun registerDocument(
        id: String = UUID.randomUUID().toString(),
        title: String,
        file: File,
        extension: String,
        mimeType: String,
        pageCount: Int,
        folderId: String? = null,
        hasPassword: Boolean = false,
        scannedImagePdf: Boolean = false,
        thumbnailPath: String? = null
    ): DocumentEntity {
        val now = System.currentTimeMillis()
        val entity = DocumentEntity(
            id = id,
            title = title,
            filePath = file.absolutePath,
            extension = extension.lowercase(),
            mimeType = mimeType,
            fileSizeBytes = file.length(),
            pageCount = pageCount,
            lastReadPage = 0,
            folderId = folderId,
            hasPassword = hasPassword,
            scannedImagePdf = scannedImagePdf,
            thumbnailPath = thumbnailPath,
            lastOpenedAt = now,
            modifiedAt = now,
            createdAt = now
        )
        dao.upsertDocument(entity)
        return entity
    }

    suspend fun updateDocumentMetadata(doc: DocumentEntity) {
        dao.upsertDocument(doc.copy(modifiedAt = System.currentTimeMillis()))
    }

    suspend fun markOpened(docId: String) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun updateLastReadPage(docId: String, pageIndex: Int) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(lastReadPage = pageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))))
    }

    suspend fun renameDocument(docId: String, newTitle: String) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(title = newTitle.trim().ifEmpty { doc.title }, modifiedAt = System.currentTimeMillis()))
    }

    suspend fun toggleFavorite(docId: String) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(favorite = !doc.favorite))
    }

    suspend fun markShared(docId: String) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(shared = true, modifiedAt = System.currentTimeMillis()))
    }

    suspend fun moveToFolder(docId: String, folderId: String?) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(folderId = folderId, modifiedAt = System.currentTimeMillis()))
    }

    suspend fun updateTags(docId: String, tags: List<String>) {
        val doc = dao.getDocumentById(docId) ?: return
        val csv = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(15).joinToString(",")
        dao.upsertDocument(doc.copy(tagsCsv = csv, modifiedAt = System.currentTimeMillis()))
    }

    suspend fun duplicateDocument(docId: String): DocumentEntity? = withContext(Dispatchers.IO) {
        val doc = dao.getDocumentById(docId) ?: return@withContext null
        val src = File(doc.filePath)
        if (!src.exists()) return@withContext null
        val newId = UUID.randomUUID().toString()
        val dest = File(docsDir, "$newId.${doc.extension}")
        src.copyTo(dest, overwrite = true)
        val newDoc = doc.copy(
            id = newId,
            title = "${doc.title} (Copy)",
            filePath = dest.absolutePath,
            fileSizeBytes = dest.length(),
            favorite = false,
            shared = false,
            createdAt = System.currentTimeMillis(),
            modifiedAt = System.currentTimeMillis(),
            lastOpenedAt = System.currentTimeMillis()
        )
        dao.upsertDocument(newDoc)
        val anns = dao.getAnnotationsForDocumentSync(docId)
        anns.forEach { a ->
            dao.upsertPageAnnotation(a.copy(id = "${newId}_p${a.pageIndex}", documentId = newId))
        }
        newDoc
    }

    suspend fun moveToTrash(docId: String) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(trashed = true, trashedAt = System.currentTimeMillis()))
    }

    suspend fun restoreFromTrash(docId: String) {
        val doc = dao.getDocumentById(docId) ?: return
        dao.upsertDocument(doc.copy(trashed = false, trashedAt = null))
    }

    suspend fun deletePermanently(docId: String) = withContext(Dispatchers.IO) {
        val doc = dao.getDocumentById(docId)
        if (doc != null) {
            File(doc.filePath).delete()
            doc.thumbnailPath?.let { File(it).delete() }
        }
        dao.deleteAnnotationsForDocument(docId)
        dao.deleteVersionsForDocument(docId)
        dao.deleteBookmarksForDocument(docId)
        dao.deleteStudyNotesForDocument(docId)
        dao.deleteFlashcardsForDocument(docId)
        dao.deleteTextCacheForDocument(docId)
        dao.deleteDocumentHard(docId)
    }

    suspend fun emptyTrash(trashedDocs: List<DocumentEntity>) {
        trashedDocs.forEach { deletePermanently(it.id) }
    }

    // Page annotations & versioning
    suspend fun savePageAnnotations(docId: String, pageIndex: Int, annotations: PageAnnotations) {
        val entity = PageAnnotationEntity(
            id = "${docId}_p${pageIndex}",
            documentId = docId,
            pageIndex = pageIndex,
            strokesJson = PageAnnotations.strokesToJson(annotations.strokes),
            itemsJson = PageAnnotations.itemsToJson(annotations.items),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPageAnnotation(entity)
        val doc = dao.getDocumentById(docId)
        if (doc != null) {
            dao.upsertDocument(doc.copy(modifiedAt = System.currentTimeMillis()))
        }
    }

    suspend fun getAllAnnotationsMap(docId: String): Map<Int, PageAnnotations> {
        return dao.getAnnotationsForDocumentSync(docId).associate { entity ->
            entity.pageIndex to PageAnnotations(
                strokes = PageAnnotations.strokesFromJson(entity.strokesJson),
                items = PageAnnotations.itemsFromJson(entity.itemsJson)
            )
        }
    }

    suspend fun createVersionSnapshot(docId: String, label: String) {
        val anns = dao.getAnnotationsForDocumentSync(docId)
        val root = JSONArray()
        anns.forEach { a ->
            root.put(JSONObject().apply {
                put("page", a.pageIndex)
                put("strokes", a.strokesJson)
                put("items", a.itemsJson)
            })
        }
        dao.insertVersion(
            DocumentVersionEntity(
                id = UUID.randomUUID().toString(),
                documentId = docId,
                label = label,
                annotationsSnapshotJson = root.toString()
            )
        )
    }

    suspend fun restoreVersionSnapshot(version: DocumentVersionEntity) {
        dao.deleteAnnotationsForDocument(version.documentId)
        val arr = runCatching { JSONArray(version.annotationsSnapshotJson) }.getOrElse { JSONArray() }
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val page = obj.getInt("page")
            dao.upsertPageAnnotation(
                PageAnnotationEntity(
                    id = "${version.documentId}_p$page",
                    documentId = version.documentId,
                    pageIndex = page,
                    strokesJson = obj.optString("strokes", "[]"),
                    itemsJson = obj.optString("items", "[]")
                )
            )
        }
    }

    suspend fun serializeAnnotationsBundle(docId: String): String {
        val anns = dao.getAnnotationsForDocumentSync(docId)
        val root = JSONObject()
        anns.forEach { a ->
            root.put(a.pageIndex.toString(), JSONObject().apply {
                put("strokes", a.strokesJson)
                put("items", a.itemsJson)
            })
        }
        return root.toString()
    }

    // Bookmarks
    suspend fun addBookmark(docId: String, pageIndex: Int, label: String): BookmarkEntity {
        val bm = BookmarkEntity(
            id = "${docId}_bm_${pageIndex}_${UUID.randomUUID().toString().take(6)}",
            documentId = docId,
            pageIndex = pageIndex,
            label = label.trim().ifEmpty { "Page ${pageIndex + 1}" }
        )
        dao.upsertBookmark(bm)
        return bm
    }

    suspend fun deleteBookmark(bookmarkId: String) = dao.deleteBookmark(bookmarkId)

    // Study notes
    suspend fun saveStudyNote(
        docId: String,
        pageIndex: Int,
        chapterTitle: String,
        title: String,
        content: String,
        noteType: StudyNoteType,
        audioPath: String? = null,
        audioDurationMs: Long = 0L
    ): StudyNoteEntity {
        val note = StudyNoteEntity(
            id = UUID.randomUUID().toString(),
            documentId = docId,
            pageIndex = pageIndex,
            chapterTitle = chapterTitle,
            title = title.trim().ifEmpty { "Note" },
            content = content,
            noteType = noteType.name,
            audioPath = audioPath,
            audioDurationMs = audioDurationMs
        )
        dao.upsertStudyNote(note)
        return note
    }

    suspend fun deleteStudyNote(noteId: String) = dao.deleteStudyNote(noteId)

    // Flashcards
    suspend fun saveFlashcard(
        docId: String,
        pageIndex: Int,
        front: String,
        back: String,
        masteryLevel: Int = 0
    ): FlashcardEntity {
        val card = FlashcardEntity(
            id = UUID.randomUUID().toString(),
            documentId = docId,
            pageIndex = pageIndex,
            front = front.trim(),
            back = back.trim(),
            masteryLevel = masteryLevel.coerceIn(0, 5)
        )
        dao.upsertFlashcard(card)
        return card
    }

    suspend fun updateFlashcardMastery(card: FlashcardEntity, delta: Int) {
        dao.upsertFlashcard(
            card.copy(
                masteryLevel = (card.masteryLevel + delta).coerceIn(0, 5),
                lastReviewedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteFlashcard(cardId: String) = dao.deleteFlashcard(cardId)

    // Full text cache
    suspend fun savePageTextCache(docId: String, pageIndex: Int, text: String) {
        dao.upsertPageTextCache(PageTextCacheEntity(docId, pageIndex, text))
    }

    suspend fun getAllPageTexts(docId: String): List<PageTextCacheEntity> = dao.getAllPageTexts(docId)

    suspend fun searchInsideDocument(docId: String, query: String): List<PageTextCacheEntity> {
        if (query.isBlank()) return emptyList()
        return dao.searchPageTextsInDocument(docId, query.trim())
    }

    suspend fun searchDocumentIdsByContent(query: String): Set<String> {
        if (query.isBlank()) return emptySet()
        return dao.searchDocumentIdsByText(query.trim()).toSet()
    }

    suspend fun wipeAllLocalData() = withContext(Dispatchers.IO) {
        dao.clearAllAnnotations()
        dao.clearAllVersions()
        dao.clearAllBookmarks()
        dao.clearAllStudyNotes()
        dao.clearAllFlashcards()
        dao.clearAllTextCache()
        dao.clearAllDocuments()
        dao.clearAllFolders()
        listOf(docsDir, exportsDir, audioDir, thumbsDir, overlaysDir).forEach { dir ->
            dir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
