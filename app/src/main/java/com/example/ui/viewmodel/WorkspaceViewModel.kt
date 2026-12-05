package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.CloudSyncRepository
import com.example.core.i18n.AppLanguage
import com.example.core.network.NetworkMonitor
import com.example.core.network.isOfflineOrNetworkError
import com.example.core.settings.PageViewMode
import com.example.core.settings.ReaderBackground
import com.example.core.settings.SettingsStore
import com.example.core.settings.ThemeMode
import com.example.core.settings.WaraqSettings
import com.example.data.local.BookmarkEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.FolderEntity
import com.example.data.local.StorageStats
import com.example.data.local.StudyNoteEntity
import com.example.data.local.WaraqDatabase
import com.example.data.local.WaraqRepository
import com.example.engine.formats.BlankPdfTemplate
import com.example.engine.formats.DocumentFormatEngine
import com.example.engine.ocr.DocumentFilterMode
import com.example.engine.ocr.OcrAndImageEngine
import com.example.engine.pdf.PdfEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class WorkspaceFilter {
    RECENT, ALL, FAVORITES, RECENTLY_MODIFIED, SHARED, FOLDER, TRASH
}

enum class DocumentTypeFilter {
    ALL, PDF, OFFICE_BOOKS, IMAGES
}

enum class SortOrder {
    DATE_DESC, NAME_ASC, SIZE_DESC
}

class WorkspaceViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = WaraqDatabase.getInstance(application)
    val repository = WaraqRepository(application, db.waraqDao())
    val settingsStore = SettingsStore(application)
    val pdfEngine = PdfEngine(application)
    val formatEngine = DocumentFormatEngine(application)
    val ocrEngine = OcrAndImageEngine(application)
    private val networkMonitor = NetworkMonitor(application)
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    private val cloudSyncRepo by lazy { CloudSyncRepository(application) }

    val settings: StateFlow<WaraqSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, WaraqSettings())

    val folders: StateFlow<List<FolderEntity>> = repository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDocuments: StateFlow<List<DocumentEntity>> = repository.activeDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedDocuments: StateFlow<List<DocumentEntity>> = repository.trashedDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBookmarks: StateFlow<List<BookmarkEntity>> = repository.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyNotes: StateFlow<List<StudyNoteEntity>> = repository.allStudyNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFlashcards: StateFlow<List<FlashcardEntity>> = repository.allFlashcards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFilter = MutableStateFlow(WorkspaceFilter.ALL)
    val selectedFilter = _selectedFilter.asStateFlow()

    private val _selectedFolderId = MutableStateFlow<String?>(null)
    val selectedFolderId = _selectedFolderId.asStateFlow()

    private val _typeFilter = MutableStateFlow(DocumentTypeFilter.ALL)
    val typeFilter = _typeFilter.asStateFlow()

    private val _selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedTagFilter = _selectedTagFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder = _sortOrder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _contentMatchedDocIds = MutableStateFlow<Set<String>>(emptySet())

    private val _storageStats = MutableStateFlow(StorageStats(0L, 0L))
    val storageStats = _storageStats.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    val recentDocuments: StateFlow<List<DocumentEntity>> = combine(activeDocuments) { arr ->
        arr[0].sortedByDescending { it.lastOpenedAt }.take(10)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredDocuments: StateFlow<List<DocumentEntity>> = combine(
        activeDocuments,
        trashedDocuments,
        selectedFilter,
        selectedFolderId,
        typeFilter,
        selectedTagFilter,
        sortOrder,
        searchQuery,
        _contentMatchedDocIds
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val active = arr[0] as List<DocumentEntity>
        @Suppress("UNCHECKED_CAST")
        val trashed = arr[1] as List<DocumentEntity>
        val filter = arr[2] as WorkspaceFilter
        val folderId = arr[3] as String?
        val docType = arr[4] as DocumentTypeFilter
        val tagFilter = arr[5] as String?
        val sort = arr[6] as SortOrder
        val query = (arr[7] as String).trim()
        @Suppress("UNCHECKED_CAST")
        val contentIds = arr[8] as Set<String>

        val base = when (filter) {
            WorkspaceFilter.RECENT -> active.sortedByDescending { it.lastOpenedAt }.take(12)
            WorkspaceFilter.ALL -> active
            WorkspaceFilter.FAVORITES -> active.filter { it.favorite }
            WorkspaceFilter.RECENTLY_MODIFIED -> active.sortedByDescending { it.modifiedAt }
            WorkspaceFilter.SHARED -> active.filter { it.shared }
            WorkspaceFilter.FOLDER -> active.filter { it.folderId == folderId }
            WorkspaceFilter.TRASH -> trashed
        }.filter { doc ->
            val ext = doc.extension.lowercase()
            val matchesType = when (docType) {
                DocumentTypeFilter.ALL -> true
                DocumentTypeFilter.PDF -> ext == "pdf"
                DocumentTypeFilter.OFFICE_BOOKS -> ext in listOf("docx", "doc", "xlsx", "xls", "pptx", "ppt", "epub", "rtf", "txt")
                DocumentTypeFilter.IMAGES -> ext in listOf("jpg", "jpeg", "png", "webp")
            }
            val matchesTag = tagFilter == null || doc.tagsList().any { it.equals(tagFilter, ignoreCase = true) }
            matchesType && matchesTag
        }

        val searched = if (query.isBlank()) {
            base
        } else {
            base.filter { doc ->
                doc.title.contains(query, ignoreCase = true) ||
                    doc.tagsCsv.contains(query, ignoreCase = true) ||
                    doc.extension.contains(query, ignoreCase = true) ||
                    contentIds.contains(doc.id)
            }
        }

        when (sort) {
            SortOrder.DATE_DESC -> searched.sortedByDescending { it.modifiedAt }
            SortOrder.NAME_ASC -> searched.sortedBy { it.title.lowercase() }
            SortOrder.SIZE_DESC -> searched.sortedByDescending { it.fileSizeBytes }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun setFilter(filter: WorkspaceFilter, folderId: String? = null) {
        _selectedFilter.value = filter
        _selectedFolderId.value = folderId
    }

    fun setTypeFilter(type: DocumentTypeFilter) {
        _typeFilter.value = type
    }

    fun setTagFilter(tag: String?) {
        _selectedTagFilter.value = tag
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            _contentMatchedDocIds.value = repository.searchDocumentIdsByContent(query)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun importExternalUri(uri: Uri, onOpened: (DocumentEntity) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val (localFile, displayName) = repository.copyUriToLocalDocs(uri)
                val ext = displayName.substringAfterLast('.', "pdf").lowercase()
                val docId = UUID.randomUUID().toString()
                val registered = registerLocalFile(docId, displayName, localFile, ext)
                refreshStorageStats()
                _statusMessage.value = "Imported: ${registered.title}"
                onOpened(registered)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Import failed", e)
                _statusMessage.value = e.localizedMessage ?: "Failed to import file"
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun registerLocalFile(
        docId: String,
        displayName: String,
        localFile: File,
        ext: String
    ): DocumentEntity {
        return when (ext) {
            "pdf" -> {
                val info = pdfEngine.inspectPdf(localFile)
                val thumbFile = File(repository.thumbsDir, "$docId.jpg")
                val thumbPath = if (!info.needsPassword) {
                    pdfEngine.generateFirstPageThumbnail(localFile, thumbFile)
                } else null
                val entity = repository.registerDocument(
                    id = docId,
                    title = displayName,
                    file = localFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = info.pageCount.coerceAtLeast(1),
                    hasPassword = info.needsPassword || info.isEncrypted,
                    scannedImagePdf = info.isLikelyScanned,
                    thumbnailPath = thumbPath
                )
                // Full-document PDFBox text extraction loads the PDF object graph and can
                // exhaust memory on large textbooks/scans. Index only small PDFs at import;
                // large files remain readable and can be processed page-by-page on demand.
                if (!info.needsPassword && localFile.length() <= 8L * 1024L * 1024L) {
                    val pagesText = pdfEngine.extractAllPagesText(localFile)
                    pagesText.forEach { (idx, pageText) ->
                        if (pageText.isNotBlank()) repository.savePageTextCache(docId, idx, pageText)
                    }
                }
                entity
            }
            "jpg", "jpeg", "png", "webp" -> {
                // Convert image directly or keep image? Keep original + support convert to PDF
                val entity = repository.registerDocument(
                    id = docId,
                    title = displayName,
                    file = localFile,
                    extension = ext,
                    mimeType = "image/$ext",
                    pageCount = 1,
                    thumbnailPath = localFile.absolutePath
                )
                entity
            }
            else -> {
                val parsed = formatEngine.parseDocument(localFile, ext)
                val entity = repository.registerDocument(
                    id = docId,
                    title = displayName,
                    file = localFile,
                    extension = ext,
                    mimeType = mimeTypeForExtension(ext),
                    pageCount = parsed.sections.size.coerceAtLeast(1)
                )
                parsed.sections.forEach { ch ->
                    repository.savePageTextCache(docId, ch.index, "${ch.title}\n${ch.plainText}")
                }
                entity
            }
        }
    }

    fun createNewPdf(title: String, template: BlankPdfTemplate, pages: Int, folderId: String?, onCreated: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val docId = UUID.randomUUID().toString()
                val safeTitle = title.trim().ifEmpty { "Untitled" }.removeSuffix(".pdf") + ".pdf"
                val outFile = File(repository.docsDir, "$docId.pdf")
                formatEngine.createTemplatePdf(outFile, template, pages, title.trim()).getOrThrow()
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$docId.jpg"))
                val doc = repository.registerDocument(
                    id = docId,
                    title = safeTitle,
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = pages,
                    folderId = folderId,
                    thumbnailPath = thumb
                )
                refreshStorageStats()
                onCreated(doc)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to create PDF"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createNewTextDocument(title: String, body: String, asPdf: Boolean, folderId: String?, onCreated: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val docId = UUID.randomUUID().toString()
                val cleanTitle = title.trim().ifEmpty { "Document" }
                if (asPdf) {
                    val outFile = File(repository.docsDir, "$docId.pdf")
                    formatEngine.convertTextSectionsToPdf(
                        cleanTitle,
                        listOf(com.example.engine.formats.EpubChapter("", body, 0)),
                        outFile
                    ).getOrThrow()
                    val info = pdfEngine.inspectPdf(outFile)
                    val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$docId.jpg"))
                    val doc = repository.registerDocument(
                        id = docId,
                        title = "$cleanTitle.pdf",
                        file = outFile,
                        extension = "pdf",
                        mimeType = "application/pdf",
                        pageCount = info.pageCount.coerceAtLeast(1),
                        folderId = folderId,
                        thumbnailPath = thumb
                    )
                    repository.savePageTextCache(docId, 0, body)
                    refreshStorageStats()
                    onCreated(doc)
                } else {
                    val outFile = File(repository.docsDir, "$docId.txt")
                    withContext(Dispatchers.IO) { outFile.writeText(body, Charsets.UTF_8) }
                    val doc = repository.registerDocument(
                        id = docId,
                        title = "$cleanTitle.txt",
                        file = outFile,
                        extension = "txt",
                        mimeType = "text/plain",
                        pageCount = 1,
                        folderId = folderId
                    )
                    repository.savePageTextCache(docId, 0, body)
                    refreshStorageStats()
                    onCreated(doc)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to create document"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveScannedPagesAsPdf(
        title: String,
        pages: List<Pair<Bitmap, DocumentFilterMode>>,
        runOfflineOcr: Boolean,
        runCloudArabicOcr: Boolean,
        onCreated: (DocumentEntity) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val docId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$docId.pdf")
                val processed = withContext(Dispatchers.IO) {
                    pages.map { (bmp, filter) ->
                        val enhanced = ocrEngine.applyDocumentFilter(bmp, filter)
                        val text = when {
                            runCloudArabicOcr -> ocrEngine.recognizeTextArabicBilingualCloud(enhanced).getOrDefault("")
                            runOfflineOcr -> ocrEngine.recognizeTextOfflineLatin(enhanced).getOrDefault("")
                            else -> ""
                        }
                        enhanced to text
                    }
                }
                ocrEngine.createSearchablePdf(processed, outFile).getOrThrow()
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$docId.jpg"))
                val doc = repository.registerDocument(
                    id = docId,
                    title = title.trim().ifEmpty { "Scan_${System.currentTimeMillis()}" }.removeSuffix(".pdf") + ".pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = processed.size,
                    scannedImagePdf = !runOfflineOcr && !runCloudArabicOcr,
                    thumbnailPath = thumb
                )
                processed.forEachIndexed { idx, (_, text) ->
                    if (text.isNotBlank()) repository.savePageTextCache(docId, idx, text)
                }
                refreshStorageStats()
                onCreated(doc)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Scan export failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun convertDocumentToPdf(doc: DocumentEntity, onCreated: (DocumentEntity) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val srcFile = File(doc.filePath)
                val docId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$docId.pdf")
                if (doc.extension in listOf("jpg", "jpeg", "png", "webp")) {
                    formatEngine.imageFilesToPdf(listOf(srcFile), outFile).getOrThrow()
                } else {
                    val parsed = formatEngine.parseDocument(srcFile, doc.extension)
                    formatEngine.convertTextSectionsToPdf(parsed.title, parsed.sections, outFile).getOrThrow()
                }
                val info = pdfEngine.inspectPdf(outFile)
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$docId.jpg"))
                val newDoc = repository.registerDocument(
                    id = docId,
                    title = "${doc.title.substringBeforeLast('.')}.pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = info.pageCount.coerceAtLeast(1),
                    folderId = doc.folderId,
                    thumbnailPath = thumb
                )
                refreshStorageStats()
                _statusMessage.value = "Converted to PDF: ${newDoc.title}"
                onCreated(newDoc)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Conversion failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun mergeSelectedPdfs(docs: List<DocumentEntity>, outputTitle: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val docId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$docId.pdf")
                val files = docs.map { File(it.filePath) }
                val count = pdfEngine.mergePdfs(files, outFile).getOrThrow()
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$docId.jpg"))
                repository.registerDocument(
                    id = docId,
                    title = outputTitle.trim().ifEmpty { "Merged_Document" }.removeSuffix(".pdf") + ".pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = count.coerceAtLeast(1),
                    thumbnailPath = thumb
                )
                refreshStorageStats()
                _statusMessage.value = "Merged ${docs.size} PDFs ($count pages)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Merge failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun splitPdfDocument(doc: DocumentEntity, pagesPerPart: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val baseName = doc.title.substringBeforeLast('.')
                val tempDir = File(repository.exportsDir, "split_${UUID.randomUUID()}").apply { mkdirs() }
                val parts = pdfEngine.splitPdfEveryNPages(File(doc.filePath), pagesPerPart, tempDir, baseName).getOrThrow()
                parts.forEachIndexed { idx, partFile ->
                    val newId = UUID.randomUUID().toString()
                    val dest = File(repository.docsDir, "$newId.pdf")
                    partFile.copyTo(dest, overwrite = true)
                    partFile.delete()
                    val count = pdfEngine.inspectPdf(dest).pageCount
                    val thumb = pdfEngine.generateFirstPageThumbnail(dest, File(repository.thumbsDir, "$newId.jpg"))
                    repository.registerDocument(
                        id = newId,
                        title = "${baseName}_part_${idx + 1}.pdf",
                        file = dest,
                        extension = "pdf",
                        mimeType = "application/pdf",
                        pageCount = count.coerceAtLeast(1),
                        folderId = doc.folderId,
                        thumbnailPath = thumb
                    )
                }
                tempDir.deleteRecursively()
                refreshStorageStats()
                _statusMessage.value = "Split into ${parts.size} PDF files"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Split failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun compressPdfDocument(doc: DocumentEntity, quality: Int = 62) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val newId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$newId.pdf")
                val compressedBytes = pdfEngine.compressPdf(File(doc.filePath), outFile, quality).getOrThrow()
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$newId.jpg"))
                repository.registerDocument(
                    id = newId,
                    title = "${doc.title.substringBeforeLast('.')}_compressed.pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = doc.pageCount,
                    folderId = doc.folderId,
                    thumbnailPath = thumb
                )
                refreshStorageStats()
                _statusMessage.value = "Compressed to ${compressedBytes / 1024} KB"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Compression failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun protectPdfDocument(doc: DocumentEntity, password: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val newId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$newId.pdf")
                pdfEngine.protectPdfWithPassword(File(doc.filePath), outFile, password).getOrThrow()
                repository.registerDocument(
                    id = newId,
                    title = "${doc.title.substringBeforeLast('.')}_protected.pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = doc.pageCount,
                    folderId = doc.folderId,
                    hasPassword = true
                )
                refreshStorageStats()
                _statusMessage.value = "Password protection applied"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Protection failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun unlockPdfDocument(doc: DocumentEntity, currentPassword: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val newId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$newId.pdf")
                pdfEngine.removePdfPassword(File(doc.filePath), outFile, currentPassword).getOrThrow()
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$newId.jpg"))
                val info = pdfEngine.inspectPdf(outFile)
                repository.registerDocument(
                    id = newId,
                    title = "${doc.title.substringBeforeLast('.')}_unlocked.pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = info.pageCount.coerceAtLeast(1),
                    folderId = doc.folderId,
                    hasPassword = false,
                    thumbnailPath = thumb
                )
                refreshStorageStats()
                _statusMessage.value = "Password removed (authorized)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Invalid password or unlock error"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun imagesToPdfFromUris(uris: List<Uri>, outputTitle: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val bitmaps = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                }
                val newId = UUID.randomUUID().toString()
                val outFile = File(repository.docsDir, "$newId.pdf")
                formatEngine.imagesToPdf(bitmaps, outFile).getOrThrow()
                bitmaps.forEach { it.recycle() }
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$newId.jpg"))
                repository.registerDocument(
                    id = newId,
                    title = outputTitle.trim().ifEmpty { "Images_Bundle" }.removeSuffix(".pdf") + ".pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = uris.size,
                    thumbnailPath = thumb
                )
                refreshStorageStats()
                _statusMessage.value = "Created PDF from ${uris.size} images"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Images to PDF failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportDocumentPagesAsImages(doc: DocumentEntity, onExported: (List<File>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val quality = settings.value.imageExportQuality
                val outDir = File(repository.exportsDir, "imgs_${doc.id.take(8)}").apply { mkdirs() }
                val files = pdfEngine.exportPagesAsImages(
                    File(doc.filePath),
                    outDir,
                    doc.title.substringBeforeLast('.'),
                    Bitmap.CompressFormat.PNG,
                    quality
                ).getOrThrow()
                _statusMessage.value = "Exported ${files.size} page images"
                onExported(files)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Export images failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    // Folder & document organization actions
    fun createFolder(name: String, colorHex: String) {
        viewModelScope.launch {
            val f = repository.createFolder(name, colorHex)
            if (isOnline.value && settings.value.cloudSyncEnabled && Firebase.auth.currentUser != null) {
                runCatching { cloudSyncRepo.upsertFolder(f.id, f.name, f.colorHex) }
            }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteFolder(folderId)
            if (_selectedFolderId.value == folderId) setFilter(WorkspaceFilter.ALL)
        }
    }

    fun renameDocument(docId: String, title: String) {
        viewModelScope.launch { repository.renameDocument(docId, title) }
    }

    fun toggleFavorite(docId: String) {
        viewModelScope.launch { repository.toggleFavorite(docId) }
    }

    fun moveToFolder(docId: String, folderId: String?) {
        viewModelScope.launch { repository.moveToFolder(docId, folderId) }
    }

    fun updateTags(docId: String, tags: List<String>) {
        viewModelScope.launch { repository.updateTags(docId, tags) }
    }

    fun duplicateDocument(docId: String) {
        viewModelScope.launch {
            repository.duplicateDocument(docId)
            refreshStorageStats()
        }
    }

    fun moveToTrash(docId: String) {
        viewModelScope.launch { repository.moveToTrash(docId) }
    }

    fun restoreFromTrash(docId: String) {
        viewModelScope.launch { repository.restoreFromTrash(docId) }
    }

    fun deletePermanently(docId: String) {
        viewModelScope.launch {
            repository.deletePermanently(docId)
            refreshStorageStats()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash(trashedDocuments.value)
            refreshStorageStats()
        }
    }

    fun markShared(docId: String) {
        viewModelScope.launch { repository.markShared(docId) }
    }

    // Settings updates
    fun setLanguage(lang: AppLanguage) { viewModelScope.launch { settingsStore.setLanguage(lang) } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { settingsStore.setThemeMode(mode) } }
    fun setAiEnabled(enabled: Boolean) { viewModelScope.launch { settingsStore.setAiEnabled(enabled) } }
    fun setCloudSyncEnabled(enabled: Boolean) { viewModelScope.launch { settingsStore.setCloudSyncEnabled(enabled) } }
    fun setAutoSaveSec(sec: Int) { viewModelScope.launch { settingsStore.setAutoSaveIntervalSec(sec) } }
    fun setDefaultPageViewMode(mode: PageViewMode) { viewModelScope.launch { settingsStore.setPageViewMode(mode) } }
    fun setReaderBackground(bg: ReaderBackground) { viewModelScope.launch { settingsStore.setReaderBackground(bg) } }
    fun setReaderBrightness(v: Float) { viewModelScope.launch { settingsStore.setReaderBrightness(v) } }
    fun setImageQuality(q: Int) { viewModelScope.launch { settingsStore.setImageExportQuality(q) } }
    fun setRedactMetadata(redact: Boolean) { viewModelScope.launch { settingsStore.setRedactMetadataOnShare(redact) } }
    fun setPenColors(colors: List<Long>) { viewModelScope.launch { settingsStore.setPenColors(colors) } }
    fun setStylusPressureSensitivity(v: Float) { viewModelScope.launch { settingsStore.setStylusPressureSensitivity(v) } }
    fun updateShortcut(action: String, binding: String) { viewModelScope.launch { settingsStore.updateShortcut(action, binding) } }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            repository.wipeAllLocalData()
            refreshStorageStats()
            _statusMessage.value = "All local workspace data wiped"
        }
    }

    fun syncWorkspaceToCloud() {
        viewModelScope.launch {
            if (Firebase.auth.currentUser == null) {
                _statusMessage.value = "Sign in with Google first to sync"
                return@launch
            }
            if (!networkMonitor.checkCurrentConnectivity()) {
                _statusMessage.value = if (settings.value.language == AppLanguage.AR) {
                    "محفوظ محليًا • ستتم المزامنة تلقائيًا عند توفر الإنترنت"
                } else {
                    "Saved locally • Will sync when connection is available"
                }
                return@launch
            }
            _isBusy.value = true
            try {
                var syncedCount = 0
                folders.value.forEach { f ->
                    cloudSyncRepo.upsertFolder(f.id, f.name, f.colorHex)
                }
                activeDocuments.value.forEach { doc ->
                    val anns = repository.serializeAnnotationsBundle(doc.id)
                    val res = cloudSyncRepo.upsertWorkspaceDoc(
                        docId = doc.id,
                        title = doc.title,
                        extension = doc.extension,
                        fileSizeBytes = doc.fileSizeBytes,
                        pageCount = doc.pageCount.toLong(),
                        lastReadPage = doc.lastReadPage.toLong(),
                        folderId = doc.folderId,
                        tags = doc.tagsList(),
                        favorite = doc.favorite,
                        trashed = doc.trashed,
                        annotationsJson = anns
                    )
                    if (res.isSuccess) syncedCount++
                }
                allStudyNotes.value.forEach { n ->
                    cloudSyncRepo.upsertStudyNote(
                        n.id, n.documentId, n.pageIndex.toLong(), n.chapterTitle, n.title, n.content, n.noteType
                    )
                }
                allFlashcards.value.forEach { c ->
                    cloudSyncRepo.upsertFlashcard(
                        c.id, c.documentId, c.pageIndex.toLong(), c.front, c.back, c.masteryLevel.toLong()
                    )
                }
                allBookmarks.value.forEach { b ->
                    cloudSyncRepo.upsertBookmark(b.id, b.documentId, b.pageIndex.toLong(), b.label)
                }
                _statusMessage.value = "Synced $syncedCount documents metadata & notes to your Google cloud"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = if (e.isOfflineOrNetworkError()) {
                    if (settings.value.language == AppLanguage.AR) {
                        "محفوظ محليًا • تعذّر الوصول للسحابة حاليًا"
                    } else {
                        "Saved locally • Cloud sync paused offline"
                    }
                } else {
                    e.localizedMessage ?: "Cloud sync failed"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.release()
    }

    private fun mimeTypeForExtension(ext: String): String = when (ext.lowercase()) {
        "pdf" -> "application/pdf"
        "epub" -> "application/epub+zip"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "doc" -> "application/msword"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "xls" -> "application/vnd.ms-excel"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "ppt" -> "application/vnd.ms-powerpoint"
        "rtf" -> "application/rtf"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }

    private companion object {
        const val TAG = "WorkspaceVM"
    }
}
