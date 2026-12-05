package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WaraqDao {
    // Folders
    @Query("SELECT * FROM folders ORDER BY createdAt DESC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: String)

    // Documents
    @Query("SELECT * FROM documents WHERE trashed = 0 ORDER BY lastOpenedAt DESC")
    fun observeActiveDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE trashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    suspend fun getDocumentById(docId: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    fun observeDocumentById(docId: String): Flow<DocumentEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: DocumentEntity)

    @Update
    suspend fun updateDocument(doc: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteDocumentHard(docId: String)

    @Query("UPDATE documents SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromDocuments(folderId: String)

    // Annotations
    @Query("SELECT * FROM page_annotations WHERE documentId = :docId ORDER BY pageIndex ASC")
    fun observeAnnotationsForDocument(docId: String): Flow<List<PageAnnotationEntity>>

    @Query("SELECT * FROM page_annotations WHERE documentId = :docId ORDER BY pageIndex ASC")
    suspend fun getAnnotationsForDocumentSync(docId: String): List<PageAnnotationEntity>

    @Query("SELECT * FROM page_annotations WHERE documentId = :docId AND pageIndex = :pageIndex LIMIT 1")
    suspend fun getPageAnnotation(docId: String, pageIndex: Int): PageAnnotationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPageAnnotation(annotation: PageAnnotationEntity)

    @Query("DELETE FROM page_annotations WHERE documentId = :docId")
    suspend fun deleteAnnotationsForDocument(docId: String)

    // Version history
    @Query("SELECT * FROM document_versions WHERE documentId = :docId ORDER BY createdAt DESC")
    fun observeVersions(docId: String): Flow<List<DocumentVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: DocumentVersionEntity)

    @Query("DELETE FROM document_versions WHERE documentId = :docId")
    suspend fun deleteVersionsForDocument(docId: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE documentId = :docId ORDER BY pageIndex ASC")
    fun observeBookmarks(docId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)

    @Query("DELETE FROM bookmarks WHERE documentId = :docId")
    suspend fun deleteBookmarksForDocument(docId: String)

    // Study Notes
    @Query("SELECT * FROM study_notes WHERE documentId = :docId ORDER BY pageIndex ASC, createdAt DESC")
    fun observeStudyNotes(docId: String): Flow<List<StudyNoteEntity>>

    @Query("SELECT * FROM study_notes ORDER BY createdAt DESC")
    fun observeAllStudyNotes(): Flow<List<StudyNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyNote(note: StudyNoteEntity)

    @Query("DELETE FROM study_notes WHERE id = :noteId")
    suspend fun deleteStudyNote(noteId: String)

    @Query("DELETE FROM study_notes WHERE documentId = :docId")
    suspend fun deleteStudyNotesForDocument(docId: String)

    // Flashcards
    @Query("SELECT * FROM flashcards WHERE documentId = :docId ORDER BY createdAt DESC")
    fun observeFlashcards(docId: String): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards ORDER BY createdAt DESC")
    fun observeAllFlashcards(): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :cardId")
    suspend fun deleteFlashcard(cardId: String)

    @Query("DELETE FROM flashcards WHERE documentId = :docId")
    suspend fun deleteFlashcardsForDocument(docId: String)

    // Text cache for whole-book and workspace search
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPageTextCache(entry: PageTextCacheEntity)

    @Query("SELECT * FROM page_text_cache WHERE documentId = :docId ORDER BY pageIndex ASC")
    suspend fun getAllPageTexts(docId: String): List<PageTextCacheEntity>

    @Query("SELECT * FROM page_text_cache WHERE documentId = :docId AND textContent LIKE '%' || :query || '%' ORDER BY pageIndex ASC")
    suspend fun searchPageTextsInDocument(docId: String, query: String): List<PageTextCacheEntity>

    @Query("SELECT DISTINCT documentId FROM page_text_cache WHERE textContent LIKE '%' || :query || '%'")
    suspend fun searchDocumentIdsByText(query: String): List<String>

    @Query("DELETE FROM page_text_cache WHERE documentId = :docId")
    suspend fun deleteTextCacheForDocument(docId: String)

    @Query("DELETE FROM documents")
    suspend fun clearAllDocuments()

    @Query("DELETE FROM folders")
    suspend fun clearAllFolders()

    @Query("DELETE FROM page_annotations")
    suspend fun clearAllAnnotations()

    @Query("DELETE FROM document_versions")
    suspend fun clearAllVersions()

    @Query("DELETE FROM bookmarks")
    suspend fun clearAllBookmarks()

    @Query("DELETE FROM study_notes")
    suspend fun clearAllStudyNotes()

    @Query("DELETE FROM flashcards")
    suspend fun clearAllFlashcards()

    @Query("DELETE FROM page_text_cache")
    suspend fun clearAllTextCache()
}
