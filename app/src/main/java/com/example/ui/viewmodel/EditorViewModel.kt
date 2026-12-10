package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.network.NetworkMonitor
import com.example.core.network.isOfflineOrNetworkError
import com.example.core.settings.PageViewMode
import com.example.core.settings.ReaderBackground
import com.example.core.settings.SettingsStore
import com.example.core.settings.WaraqSettings
import com.example.data.annotations.AnnotationItem
import com.example.data.annotations.AnnotationItemType
import com.example.data.annotations.DrawStroke
import com.example.data.annotations.InkToolType
import com.example.data.annotations.PageAnnotations
import com.example.data.annotations.StrokePoint
import com.example.data.local.BookmarkEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.PageTextCacheEntity
import com.example.data.local.StudyNoteEntity
import com.example.data.local.StudyNoteType
import com.example.data.local.WaraqRepository
import com.example.engine.ai.GeneratedMcqQuestion
import com.example.engine.ai.WaraqAiService
import com.example.engine.audio.VoiceNoteRecorder
import com.example.engine.formats.DocumentFormatEngine
import com.example.engine.formats.EpubChapter
import com.example.engine.ocr.DocumentFilterMode
import com.example.engine.ocr.OcrAndImageEngine
import com.example.engine.pdf.PagePaperSize
import com.example.engine.pdf.PaperBackgroundStyle
import com.example.engine.pdf.PdfEngine
import com.example.engine.pdf.PdfOutlineNode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot

enum class EditorMainTool {
    POINTER, HAND, PEN, HIGHLIGHT, ERASER, SMART_ERASER, LASSO, TEXT, SHAPES, IMAGE, COMMENTS, SIGNATURE
}

enum class EditorShapeKind {
    ARROW, LINE, RECTANGLE, OVAL, CHECK_MARK, CROSS_MARK, NUMBER_BADGE
}

enum class EditorTextMarkKind {
    TEXT_HIGHLIGHT, TEXT_UNDERLINE, TEXT_STRIKETHROUGH, TEXT_SQUIGGLY
}

enum class EditorCommentKind {
    STICKY_NOTE, TEXT_BOX, SIDE_COMMENT, EDUCATIONAL_STICKER, DATE_STAMP, CHECKBOX, HYPERLINK, ORIGINAL_TEXT_EDIT
}

enum class DocumentExportFormat {
    PDF, PNG, JPG, DOCX
}

data class LassoSelectionState(
    val pageIndex: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val selectedStrokeIds: Set<String> = emptySet(),
    val selectedItemIds: Set<String> = emptySet()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class EditorViewModel(
    private val appContext: Context,
    private val documentId: String,
    private val repository: WaraqRepository,
    val pdfEngine: PdfEngine,
    private val formatEngine: DocumentFormatEngine,
    val ocrEngine: OcrAndImageEngine,
    private val aiService: WaraqAiService,
    private val settingsStore: SettingsStore
) : ViewModel() {

    val voiceRecorder = VoiceNoteRecorder(appContext, repository.audioDir)
    private val networkMonitor = NetworkMonitor(appContext)

    val settings: StateFlow<WaraqSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, WaraqSettings())

    val document: StateFlow<DocumentEntity?> = repository.observeDocument(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.observeBookmarks(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyNotes: StateFlow<List<StudyNoteEntity>> = repository.observeStudyNotes(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = repository.observeFlashcards(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val versions: StateFlow<List<DocumentVersionEntity>> = repository.observeVersions(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _annotationsByPage = MutableStateFlow<Map<Int, PageAnnotations>>(emptyMap())
    val annotationsByPage = _annotationsByPage.asStateFlow()

    private val _currentPageIndex = MutableStateFlow(0)
    val currentPageIndex = _currentPageIndex.asStateFlow()

    private val _isEditMode = MutableStateFlow(true)
    val isEditMode = _isEditMode.asStateFlow()

    private val _activeTool = MutableStateFlow(EditorMainTool.HAND)
    val activeTool = _activeTool.asStateFlow()

    private val _activeInkTool = MutableStateFlow(InkToolType.INK_PEN)
    val activeInkTool = _activeInkTool.asStateFlow()

    private val _activeShape = MutableStateFlow(EditorShapeKind.ARROW)
    val activeShape = _activeShape.asStateFlow()

    private val _activeTextMark = MutableStateFlow(EditorTextMarkKind.TEXT_HIGHLIGHT)
    val activeTextMark = _activeTextMark.asStateFlow()

    private val _activeCommentKind = MutableStateFlow(EditorCommentKind.STICKY_NOTE)
    val activeCommentKind = _activeCommentKind.asStateFlow()

    private val toolStylePrefs = appContext.getSharedPreferences("waraq_tool_styles", Context.MODE_PRIVATE)
    private val _strokeColor = MutableStateFlow(toolStylePrefs.getLong("PEN:INK_PEN:color", 0xFF181B22L))
    val strokeColor = _strokeColor.asStateFlow()

    private val _strokeWidth = MutableStateFlow(toolStylePrefs.getFloat("PEN:INK_PEN:width", 0.005f))
    val strokeWidth = _strokeWidth.asStateFlow()

    private val _strokeAlpha = MutableStateFlow(toolStylePrefs.getFloat("PEN:INK_PEN:alpha", 1.0f))
    val strokeAlpha = _strokeAlpha.asStateFlow()

    private fun currentToolStyleKey(): String = when (_activeTool.value) {
        EditorMainTool.PEN -> "PEN:${_activeInkTool.value.name}"
        EditorMainTool.HIGHLIGHT -> "HIGHLIGHT:${_activeInkTool.value.name}"
        EditorMainTool.SHAPES -> "SHAPE:${_activeShape.value.name}"
        else -> _activeTool.value.name
    }

    private fun persistCurrentToolStyle() {
        val key = currentToolStyleKey()
        toolStylePrefs.edit()
            .putLong("$key:color", _strokeColor.value)
            .putFloat("$key:width", _strokeWidth.value)
            .putFloat("$key:alpha", _strokeAlpha.value)
            .apply()
    }

    private fun restoreToolStyle(key: String) {
        _strokeColor.value = toolStylePrefs.getLong("$key:color", 0xFF181B22L)
        _strokeWidth.value = toolStylePrefs.getFloat("$key:width", 0.005f).coerceIn(0.0015f, 0.03f)
        _strokeAlpha.value = toolStylePrefs.getFloat("$key:alpha", 1.0f).coerceIn(0.15f, 1.0f)
    }

    private val _paperStyle = MutableStateFlow(PaperBackgroundStyle.BLANK)
    val paperStyle = _paperStyle.asStateFlow()

    // Layers panel state
    private val _showInkLayer = MutableStateFlow(true)
    val showInkLayer = _showInkLayer.asStateFlow()

    private val _showAnnotationsLayer = MutableStateFlow(true)
    val showAnnotationsLayer = _showAnnotationsLayer.asStateFlow()

    private val _showBackgroundLayer = MutableStateFlow(true)
    val showBackgroundLayer = _showBackgroundLayer.asStateFlow()

    private val _lockInkLayer = MutableStateFlow(false)
    val lockInkLayer = _lockInkLayer.asStateFlow()

    // Lasso Selection & Clipboard
    private val _lassoSelection = MutableStateFlow<LassoSelectionState?>(null)
    val lassoSelection = _lassoSelection.asStateFlow()

    private val _lassoClipboardStrokes = MutableStateFlow<List<DrawStroke>>(emptyList())
    private val _lassoClipboardItems = MutableStateFlow<List<AnnotationItem>>(emptyList())
    private val _hasLassoClipboard = MutableStateFlow(false)
    val hasLassoClipboard = _hasLassoClipboard.asStateFlow()

    private val _pageViewMode = MutableStateFlow(PageViewMode.CONTINUOUS)
    val pageViewMode = _pageViewMode.asStateFlow()

    private val _focusMode = MutableStateFlow(false)
    val focusMode = _focusMode.asStateFlow()

    private val _nightMode = MutableStateFlow(false)
    val nightMode = _nightMode.asStateFlow()

    private val _outlineNodes = MutableStateFlow<List<PdfOutlineNode>>(emptyList())
    val outlineNodes = _outlineNodes.asStateFlow()

    private val _parsedSections = MutableStateFlow<List<EpubChapter>>(emptyList())
    val parsedSections = _parsedSections.asStateFlow()

    private val _formatWarning = MutableStateFlow<String?>(null)
    val formatWarning = _formatWarning.asStateFlow()

    private val _needsPassword = MutableStateFlow(false)
    val needsPassword = _needsPassword.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PageTextCacheEntity>>(emptyList())
    val searchResults = _searchResults.asStateFlow()

    private val _currentPageText = MutableStateFlow("")
    val currentPageText = _currentPageText.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState = _aiState.asStateFlow()

    private val _mcqQuestions = MutableStateFlow<List<GeneratedMcqQuestion>>(emptyList())
    val mcqQuestions = _mcqQuestions.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice = _isRecordingVoice.asStateFlow()
    // Keep the page captured at recording start, even if the user navigates before stopping.
    private var voiceRecordingPageIndex: Int? = null

    private val _playingAudioId = MutableStateFlow<String?>(null)
    val playingAudioId = _playingAudioId.asStateFlow()

    private val _hasUnsavedChanges = MutableStateFlow(false)
    val hasUnsavedChanges = _hasUnsavedChanges.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage = _toastMessage.asStateFlow()

    private val undoStack = ArrayDeque<Pair<Int, PageAnnotations>>()
    private val redoStack = ArrayDeque<Pair<Int, PageAnnotations>>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo = _canRedo.asStateFlow()

    private var autoSaveJob: Job? = null
    private var nextBadgeNumber = 1
    private var lastToolBeforeReadMode: EditorMainTool = EditorMainTool.PEN

    init {
        loadInitialState()
    }

    private fun loadInitialState() {
        viewModelScope.launch {
            repository.markOpened(documentId)
            val doc = repository.getDocument(documentId) ?: return@launch
            _currentPageIndex.value = doc.lastReadPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
            _annotationsByPage.value = repository.getAllAnnotationsMap(documentId)
            _pageViewMode.value = settings.value.pageViewMode

            val file = File(doc.filePath)
            if (doc.extension == "pdf") {
                val inspect = pdfEngine.inspectPdf(file)
                _needsPassword.value = inspect.needsPassword
                if (!inspect.needsPassword) {
                    if (file.length() <= 8L * 1024L * 1024L) {
                        _outlineNodes.value = pdfEngine.extractOutline(file)
                    } else {
                        _outlineNodes.value = emptyList()
                    }
                    refreshCurrentPageText(doc, _currentPageIndex.value)
                }
            } else if (doc.extension !in listOf("jpg", "jpeg", "png", "webp")) {
                val parsed = formatEngine.parseDocument(file, doc.extension)
                _parsedSections.value = parsed.sections
                _formatWarning.value = parsed.warningMessage
                _currentPageText.value = parsed.sections.getOrNull(_currentPageIndex.value)?.plainText.orEmpty()
            }
        }
    }

    fun clearToast() { _toastMessage.value = null }

    fun setEditMode(enabled: Boolean) {
        if (_isEditMode.value == enabled) return
        _isEditMode.value = enabled
        if (!enabled) {
            if (_activeTool.value != EditorMainTool.HAND) {
                lastToolBeforeReadMode = _activeTool.value
            }
            _activeTool.value = EditorMainTool.HAND
            _lassoSelection.value = null
        } else {
            if (_activeTool.value == EditorMainTool.HAND) {
                _activeTool.value = lastToolBeforeReadMode
            }
        }
    }

    fun setPaperStyle(style: PaperBackgroundStyle) {
        _paperStyle.value = style
    }

    fun toggleInkLayer() { _showInkLayer.value = !_showInkLayer.value }
    fun toggleAnnotationsLayer() { _showAnnotationsLayer.value = !_showAnnotationsLayer.value }
    fun toggleBackgroundLayer() { _showBackgroundLayer.value = !_showBackgroundLayer.value }
    fun toggleLockInkLayer() { _lockInkLayer.value = !_lockInkLayer.value }

    fun clearInkLayerOnCurrentPage() {
        val idx = _currentPageIndex.value
        val before = _annotationsByPage.value[idx] ?: return
        if (before.strokes.isEmpty()) return
        pushUndoSnapshot(idx, before)
        applyPageAnnotations(idx, before.copy(strokes = emptyList()))
    }

    fun clearAnnotationsLayerOnCurrentPage() {
        val idx = _currentPageIndex.value
        val before = _annotationsByPage.value[idx] ?: return
        if (before.items.isEmpty()) return
        pushUndoSnapshot(idx, before)
        applyPageAnnotations(idx, before.copy(items = emptyList()))
    }

    fun toggleFavoriteColor(argb: Long) {
        viewModelScope.launch {
            settingsStore.toggleFavoriteColor(argb)
        }
    }

    fun unlockWithPassword(password: String) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            val file = File(doc.filePath)
            val unlockedTemp = File(repository.exportsDir, "unlocked_${doc.id}.pdf")
            val res = pdfEngine.removePdfPassword(file, unlockedTemp, password)
            if (res.isSuccess) {
                unlockedTemp.copyTo(file, overwrite = true)
                unlockedTemp.delete()
                val inspect = pdfEngine.inspectPdf(file)
                _needsPassword.value = inspect.needsPassword
                repository.updateDocumentMetadata(doc.copy(pageCount = inspect.pageCount.coerceAtLeast(1), hasPassword = false))
                if (file.length() <= 8L * 1024L * 1024L) {
                    _outlineNodes.value = pdfEngine.extractOutline(file)
                } else {
                    _outlineNodes.value = emptyList()
                }
                refreshCurrentPageText(doc, _currentPageIndex.value)
                _toastMessage.value = "PDF unlocked"
            } else {
                unlockedTemp.delete()
                _toastMessage.value = "Incorrect password"
            }
        }
    }

    fun setCurrentPage(pageIndex: Int) {
        val doc = document.value ?: return
        val clamped = pageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        if (clamped == _currentPageIndex.value) return
        _currentPageIndex.value = clamped
        viewModelScope.launch {
            repository.updateLastReadPage(documentId, clamped)
            refreshCurrentPageText(doc, clamped)
        }
    }

    private suspend fun refreshCurrentPageText(doc: DocumentEntity, pageIndex: Int) {
        if (doc.extension == "pdf") {
            val cached = repository.getAllPageTexts(documentId).firstOrNull { it.pageIndex == pageIndex }?.textContent
            val pdfFile = File(doc.filePath)
            val txt = if (!cached.isNullOrBlank()) {
                cached
            } else if (pdfFile.length() <= 8L * 1024L * 1024L) {
                pdfEngine.extractPageText(pdfFile, pageIndex)
            } else {
                ""
            }
            _currentPageText.value = txt
            if (txt.isNotBlank() && cached == null) {
                repository.savePageTextCache(documentId, pageIndex, txt)
            }
        } else {
            _currentPageText.value = _parsedSections.value.getOrNull(pageIndex)?.plainText.orEmpty()
        }
    }

    fun selectMainTool(tool: EditorMainTool) {
        persistCurrentToolStyle()
        if (tool != EditorMainTool.HAND) {
            _isEditMode.value = true
            lastToolBeforeReadMode = tool
        }
        if (tool != EditorMainTool.LASSO) {
            _lassoSelection.value = null
        }
        _activeTool.value = tool
        restoreToolStyle(currentToolStyleKey())
    }

    fun selectInkTool(tool: InkToolType) {
        persistCurrentToolStyle()
        _isEditMode.value = true
        _activeInkTool.value = tool
        _activeTool.value = if (tool == InkToolType.HIGHLIGHTER) EditorMainTool.HIGHLIGHT else EditorMainTool.PEN
        lastToolBeforeReadMode = _activeTool.value
        restoreToolStyle(currentToolStyleKey())
    }

    fun selectShape(shape: EditorShapeKind) {
        persistCurrentToolStyle()
        _isEditMode.value = true
        _activeShape.value = shape
        _activeTool.value = EditorMainTool.SHAPES
        lastToolBeforeReadMode = EditorMainTool.SHAPES
        restoreToolStyle(currentToolStyleKey())
    }

    fun selectTextMark(mark: EditorTextMarkKind) {
        _isEditMode.value = true
        _activeTextMark.value = mark
        _activeTool.value = EditorMainTool.HIGHLIGHT
        lastToolBeforeReadMode = EditorMainTool.HIGHLIGHT
    }

    fun selectCommentKind(kind: EditorCommentKind) {
        _isEditMode.value = true
        _activeCommentKind.value = kind
        _activeTool.value = EditorMainTool.COMMENTS
        lastToolBeforeReadMode = EditorMainTool.COMMENTS
    }

    fun setColor(argb: Long) { _strokeColor.value = argb; persistCurrentToolStyle() }
    fun setWidth(norm: Float) { _strokeWidth.value = norm.coerceIn(0.0015f, 0.03f); persistCurrentToolStyle() }
    fun setAlpha(alpha: Float) { _strokeAlpha.value = alpha.coerceIn(0.15f, 1.0f); persistCurrentToolStyle() }
    fun setPageViewMode(mode: PageViewMode) { _pageViewMode.value = mode }
    fun toggleFocusMode() { _focusMode.value = !_focusMode.value }
    fun toggleNightMode() { _nightMode.value = !_nightMode.value }

    fun setReaderBg(bg: ReaderBackground) { viewModelScope.launch { settingsStore.setReaderBackground(bg) } }
    fun setReaderBrightness(b: Float) { viewModelScope.launch { settingsStore.setReaderBrightness(b) } }

    private fun pushUndoSnapshot(pageIndex: Int, before: PageAnnotations) {
        undoStack.addLast(pageIndex to before)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = false
    }

    fun undo() {
        val (pageIdx, prev) = undoStack.removeLastOrNull() ?: return
        val current = _annotationsByPage.value[pageIdx] ?: PageAnnotations()
        redoStack.addLast(pageIdx to current)
        applyPageAnnotations(pageIdx, prev)
        _lassoSelection.value = null
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun redo() {
        val (pageIdx, next) = redoStack.removeLastOrNull() ?: return
        val current = _annotationsByPage.value[pageIdx] ?: PageAnnotations()
        undoStack.addLast(pageIdx to current)
        applyPageAnnotations(pageIdx, next)
        _lassoSelection.value = null
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun addStroke(pageIndex: Int, points: List<StrokePoint>) {
        if (!_isEditMode.value || _lockInkLayer.value || points.isEmpty()) return
        val before = _annotationsByPage.value[pageIndex] ?: PageAnnotations()
        pushUndoSnapshot(pageIndex, before)
        val strokeTool = if (_activeTool.value == EditorMainTool.HIGHLIGHT) InkToolType.HIGHLIGHTER else _activeInkTool.value
        val stroke = DrawStroke(
            tool = strokeTool,
            colorArgb = _strokeColor.value,
            widthNorm = _strokeWidth.value,
            alpha = _strokeAlpha.value,
            points = points
        )
        applyPageAnnotations(pageIndex, before.copy(strokes = before.strokes + stroke))
    }

    fun eraseAt(pageIndex: Int, nx: Float, ny: Float, smartWholeStroke: Boolean) {
        if (!_isEditMode.value) return
        val before = _annotationsByPage.value[pageIndex] ?: PageAnnotations()
        val threshold = (_strokeWidth.value * 4.5f).coerceIn(0.012f, 0.09f)
        val remainingStrokes = if (_lockInkLayer.value) {
            before.strokes
        } else if (smartWholeStroke) {
            before.strokes.filterNot { stroke ->
                stroke.points.any { point -> hypot(point.x - nx, point.y - ny) < threshold }
            }
        } else {
            // Split strokes at erased points. Simply filtering points makes the renderer
            // reconnect the remaining points across the erased gap.
            before.strokes.flatMap { stroke ->
                val pieces = mutableListOf<com.example.data.annotations.DrawStroke>()
                val currentPiece = mutableListOf<com.example.data.annotations.StrokePoint>()
                fun flushPiece() {
                    if (currentPiece.isNotEmpty()) {
                        pieces += stroke.copy(points = currentPiece.toList())
                        currentPiece.clear()
                    }
                }
                stroke.points.forEach { point ->
                    if (hypot(point.x - nx, point.y - ny) < threshold * 0.85f) {
                        flushPiece()
                    } else {
                        currentPiece += point
                    }
                }
                flushPiece()
                pieces
            }
        }
        val remainingItems = before.items.filterNot { item ->
            nx in item.x..(item.x + item.width) && ny in item.y..(item.y + item.height)
        }
        if (remainingStrokes.size != before.strokes.size || remainingItems.size != before.items.size ||
            remainingStrokes != before.strokes
        ) {
            pushUndoSnapshot(pageIndex, before)
            applyPageAnnotations(pageIndex, PageAnnotations(remainingStrokes, remainingItems))
        }
    }

    fun moveAnnotationItem(pageIndex: Int, itemId: String, deltaX: Float, deltaY: Float) {
        if (!_isEditMode.value) return
        val current = _annotationsByPage.value[pageIndex] ?: return
        val updated = current.items.map { item ->
            if (item.id == itemId) {
                item.copy(
                    x = (item.x + deltaX).coerceIn(0f, 1f - item.width.coerceAtMost(0.9f)),
                    y = (item.y + deltaY).coerceIn(0f, 1f - item.height.coerceAtMost(0.9f))
                )
            } else item
        }
        applyPageAnnotations(pageIndex, current.copy(items = updated))
    }

    // --- Smart Lasso Selection, Drag Move, Cut / Copy / Paste / Delete ---
    fun selectInLasso(pageIndex: Int, minX: Float, minY: Float, maxX: Float, maxY: Float) {
        val pageAnn = _annotationsByPage.value[pageIndex] ?: PageAnnotations()
        val left = minOf(minX, maxX).coerceIn(0f, 1f)
        val right = maxOf(minX, maxX).coerceIn(0f, 1f)
        val top = minOf(minY, maxY).coerceIn(0f, 1f)
        val bottom = maxOf(minY, maxY).coerceIn(0f, 1f)
        if ((right - left) < 0.015f && (bottom - top) < 0.015f) {
            _lassoSelection.value = null
            return
        }

        val hitStrokes = if (_lockInkLayer.value) {
            emptyList()
        } else {
            pageAnn.strokes.filter { s ->
                s.points.any { p -> p.x in left..right && p.y in top..bottom }
            }
        }
        val hitItems = pageAnn.items.filter { item ->
            val ir = item.x + item.width
            val ib = item.y + item.height
            item.x <= right && ir >= left && item.y <= bottom && ib >= top
        }

        if (hitStrokes.isEmpty() && hitItems.isEmpty()) {
            _lassoSelection.value = null
            return
        }

        var bMinX = 1f
        var bMinY = 1f
        var bMaxX = 0f
        var bMaxY = 0f
        hitStrokes.forEach { s ->
            s.points.forEach { p ->
                bMinX = minOf(bMinX, p.x)
                bMinY = minOf(bMinY, p.y)
                bMaxX = maxOf(bMaxX, p.x)
                bMaxY = maxOf(bMaxY, p.y)
            }
        }
        hitItems.forEach { it ->
            bMinX = minOf(bMinX, it.x)
            bMinY = minOf(bMinY, it.y)
            bMaxX = maxOf(bMaxX, it.x + it.width)
            bMaxY = maxOf(bMaxY, it.y + it.height)
        }

        _lassoSelection.value = LassoSelectionState(
            pageIndex = pageIndex,
            minX = (bMinX - 0.015f).coerceIn(0f, 0.98f),
            minY = (bMinY - 0.015f).coerceIn(0f, 0.98f),
            maxX = (bMaxX + 0.015f).coerceIn(0.02f, 1f),
            maxY = (bMaxY + 0.015f).coerceIn(0.02f, 1f),
            selectedStrokeIds = hitStrokes.map { it.id }.toSet(),
            selectedItemIds = hitItems.map { it.id }.toSet()
        )
    }

    fun beginLassoMoveSnapshot(pageIndex: Int) {
        val before = _annotationsByPage.value[pageIndex] ?: return
        pushUndoSnapshot(pageIndex, before)
    }

    fun moveActiveLassoSelection(dx: Float, dy: Float) {
        val sel = _lassoSelection.value ?: return
        val current = _annotationsByPage.value[sel.pageIndex] ?: return
        val movedStrokes = current.strokes.map { s ->
            if (s.id in sel.selectedStrokeIds) {
                s.copy(points = s.points.map { p ->
                    p.copy(x = (p.x + dx).coerceIn(0f, 1f), y = (p.y + dy).coerceIn(0f, 1f))
                })
            } else s
        }
        val movedItems = current.items.map { item ->
            if (item.id in sel.selectedItemIds) {
                item.copy(
                    x = (item.x + dx).coerceIn(0f, (1f - item.width).coerceAtLeast(0f)),
                    y = (item.y + dy).coerceIn(0f, (1f - item.height).coerceAtLeast(0f))
                )
            } else item
        }
        applyPageAnnotations(sel.pageIndex, PageAnnotations(movedStrokes, movedItems))
        _lassoSelection.value = sel.copy(
            minX = (sel.minX + dx).coerceIn(0f, 0.96f),
            minY = (sel.minY + dy).coerceIn(0f, 0.96f),
            maxX = (sel.maxX + dx).coerceIn(0.04f, 1f),
            maxY = (sel.maxY + dy).coerceIn(0.04f, 1f)
        )
    }

    fun copySelectedLasso() {
        val sel = _lassoSelection.value ?: return
        val pageAnn = _annotationsByPage.value[sel.pageIndex] ?: return
        val copiedStrokes = pageAnn.strokes.filter { it.id in sel.selectedStrokeIds }
        val copiedItems = pageAnn.items.filter { it.id in sel.selectedItemIds }
        if (copiedStrokes.isEmpty() && copiedItems.isEmpty()) return
        _lassoClipboardStrokes.value = copiedStrokes
        _lassoClipboardItems.value = copiedItems
        _hasLassoClipboard.value = true
        _toastMessage.value = if (settings.value.language.code == "ar") "تم النسخ" else "Copied selection"
    }

    fun cutSelectedLasso() {
        val sel = _lassoSelection.value ?: return
        val pageAnn = _annotationsByPage.value[sel.pageIndex] ?: return
        val copiedStrokes = pageAnn.strokes.filter { it.id in sel.selectedStrokeIds }
        val copiedItems = pageAnn.items.filter { it.id in sel.selectedItemIds }
        if (copiedStrokes.isEmpty() && copiedItems.isEmpty()) return
        _lassoClipboardStrokes.value = copiedStrokes
        _lassoClipboardItems.value = copiedItems
        _hasLassoClipboard.value = true

        pushUndoSnapshot(sel.pageIndex, pageAnn)
        applyPageAnnotations(
            sel.pageIndex,
            PageAnnotations(
                strokes = pageAnn.strokes.filterNot { it.id in sel.selectedStrokeIds },
                items = pageAnn.items.filterNot { it.id in sel.selectedItemIds }
            )
        )
        _lassoSelection.value = null
        _toastMessage.value = if (settings.value.language.code == "ar") "تم القص" else "Cut selection"
    }

    fun pasteLassoAtCurrentPage() {
        val clipStrokes = _lassoClipboardStrokes.value
        val clipItems = _lassoClipboardItems.value
        if (clipStrokes.isEmpty() && clipItems.isEmpty()) return
        val targetPage = _currentPageIndex.value
        val before = _annotationsByPage.value[targetPage] ?: PageAnnotations()
        pushUndoSnapshot(targetPage, before)

        val offset = 0.03f
        val newStrokes = clipStrokes.map { s ->
            s.copy(
                id = UUID.randomUUID().toString(),
                points = s.points.map { p ->
                    p.copy(x = (p.x + offset).coerceIn(0f, 1f), y = (p.y + offset).coerceIn(0f, 1f))
                }
            )
        }
        val newItems = clipItems.map { item ->
            item.copy(
                id = UUID.randomUUID().toString(),
                x = (item.x + offset).coerceIn(0f, (1f - item.width).coerceAtLeast(0f)),
                y = (item.y + offset).coerceIn(0f, (1f - item.height).coerceAtLeast(0f))
            )
        }
        applyPageAnnotations(
            targetPage,
            PageAnnotations(before.strokes + newStrokes, before.items + newItems)
        )

        var bMinX = 1f
        var bMinY = 1f
        var bMaxX = 0f
        var bMaxY = 0f
        newStrokes.forEach { s ->
            s.points.forEach { p ->
                bMinX = minOf(bMinX, p.x); bMinY = minOf(bMinY, p.y)
                bMaxX = maxOf(bMaxX, p.x); bMaxY = maxOf(bMaxY, p.y)
            }
        }
        newItems.forEach { it ->
            bMinX = minOf(bMinX, it.x); bMinY = minOf(bMinY, it.y)
            bMaxX = maxOf(bMaxX, it.x + it.width); bMaxY = maxOf(bMaxY, it.y + it.height)
        }
        _lassoSelection.value = LassoSelectionState(
            pageIndex = targetPage,
            minX = (bMinX - 0.015f).coerceIn(0f, 0.98f),
            minY = (bMinY - 0.015f).coerceIn(0f, 0.98f),
            maxX = (bMaxX + 0.015f).coerceIn(0.02f, 1f),
            maxY = (bMaxY + 0.015f).coerceIn(0.02f, 1f),
            selectedStrokeIds = newStrokes.map { it.id }.toSet(),
            selectedItemIds = newItems.map { it.id }.toSet()
        )
    }

    fun deleteSelectedLasso() {
        val sel = _lassoSelection.value ?: return
        val before = _annotationsByPage.value[sel.pageIndex] ?: return
        pushUndoSnapshot(sel.pageIndex, before)
        applyPageAnnotations(
            sel.pageIndex,
            PageAnnotations(
                strokes = before.strokes.filterNot { it.id in sel.selectedStrokeIds },
                items = before.items.filterNot { it.id in sel.selectedItemIds }
            )
        )
        _lassoSelection.value = null
    }

    fun clearLassoSelection() {
        _lassoSelection.value = null
    }

    fun updateItem(pageIndex: Int, updatedItem: AnnotationItem) {
        val before = _annotationsByPage.value[pageIndex] ?: PageAnnotations()
        pushUndoSnapshot(pageIndex, before)
        val exists = before.items.any { it.id == updatedItem.id }
        val newList = if (exists) {
            before.items.map { if (it.id == updatedItem.id) updatedItem else it }
        } else {
            before.items + updatedItem
        }
        applyPageAnnotations(pageIndex, before.copy(items = newList))
    }

    fun deleteItem(pageIndex: Int, itemId: String) {
        val before = _annotationsByPage.value[pageIndex] ?: return
        pushUndoSnapshot(pageIndex, before)
        applyPageAnnotations(pageIndex, before.copy(items = before.items.filterNot { it.id == itemId }))
    }

    fun applyWatermarkToPages(
        pageIndices: IntRange,
        text: String,
        colorArgb: Long,
        fontSizeSp: Float,
        opacity: Float,
        rotationDeg: Float,
        tiled: Boolean
    ) {
        val value = text.trim()
        if (value.isEmpty()) {
            _toastMessage.value = "اكتب نص العلامة المائية أولاً"
            return
        }
        pageIndices.forEach { pageIndex ->
            if (pageIndex !in 0 until (document.value?.pageCount ?: 0)) return@forEach
            updateItem(
                pageIndex,
                AnnotationItem(
                    type = AnnotationItemType.WATERMARK,
                    x = 0.08f,
                    y = 0.08f,
                    width = 0.84f,
                    height = 0.84f,
                    colorArgb = colorArgb,
                    alpha = opacity.coerceIn(0.03f, 1f),
                    rotationDeg = rotationDeg.coerceIn(-90f, 90f),
                    text = value,
                    fontSizeSp = fontSizeSp.coerceIn(8f, 120f),
                    stickerKey = if (tiled) "TILED" else "SINGLE"
                )
            )
        }
        _toastMessage.value = "تمت إضافة العلامة المائية"
    }

    fun addShapeOrMarkFromDrag(pageIndex: Int, startX: Float, startY: Float, endX: Float, endY: Float) {
        if (!_isEditMode.value) return
        if (_activeTool.value == EditorMainTool.SHAPES && _activeShape.value == EditorShapeKind.LINE) {
            val left = minOf(startX, endX)
            val top = minOf(startY, endY)
            val width = (kotlin.math.abs(endX - startX)).coerceAtLeast(0.001f)
            val height = (kotlin.math.abs(endY - startY)).coerceAtLeast(0.001f)
            val item = AnnotationItem(
                type = AnnotationItemType.LINE,
                x = left,
                y = top,
                width = width,
                height = height,
                // Store both endpoints relative to the normalized bounding box. This preserves
                // negative-slope lines and remains stable when the item is moved or zoomed.
                text = listOf(
                    ((startX - left) / width).toString(),
                    ((startY - top) / height).toString(),
                    ((endX - left) / width).toString(),
                    ((endY - top) / height).toString()
                ).joinToString(","),
                colorArgb = _strokeColor.value,
                strokeWidthNorm = _strokeWidth.value,
                alpha = _strokeAlpha.value
            )
            updateItem(pageIndex, item)
            return
        }
        val width = kotlin.math.abs(endX - startX)
        val height = kotlin.math.abs(endY - startY)
        addShapeOrMarkAt(
            pageIndex,
            (startX + endX) / 2f,
            (startY + endY) / 2f,
            width.coerceAtLeast(0.025f),
            height.coerceAtLeast(0.02f)
        )
    }

    fun addShapeOrMarkAt(pageIndex: Int, nx: Float, ny: Float, requestedWidth: Float = 0f, requestedHeight: Float = 0f) {
        if (!_isEditMode.value) return
        val item = when (_activeTool.value) {
            EditorMainTool.SHAPES -> {
                val type = when (_activeShape.value) {
                    EditorShapeKind.ARROW -> AnnotationItemType.ARROW
                    EditorShapeKind.LINE -> AnnotationItemType.LINE
                    EditorShapeKind.RECTANGLE -> AnnotationItemType.RECTANGLE
                    EditorShapeKind.OVAL -> AnnotationItemType.OVAL
                    EditorShapeKind.CHECK_MARK -> AnnotationItemType.CHECK_MARK
                    EditorShapeKind.CROSS_MARK -> AnnotationItemType.CROSS_MARK
                    EditorShapeKind.NUMBER_BADGE -> AnnotationItemType.NUMBER_BADGE
                }
                val num = if (type == AnnotationItemType.NUMBER_BADGE) nextBadgeNumber++ else 1
                val defaultWidth = if (type == AnnotationItemType.NUMBER_BADGE) 0.08f else 0.22f
                val defaultHeight = if (type == AnnotationItemType.NUMBER_BADGE) 0.06f else 0.09f
                val w = if (requestedWidth > 0.015f) requestedWidth.coerceIn(0.025f, 0.95f) else defaultWidth
                val h = if (requestedHeight > 0.015f) requestedHeight.coerceIn(0.02f, 0.95f) else defaultHeight
                AnnotationItem(
                    type = type,
                    x = (nx - w / 2f).coerceIn(0.02f, 0.9f),
                    y = (ny - h / 2f).coerceIn(0.02f, 0.9f),
                    width = w,
                    height = h,
                    colorArgb = _strokeColor.value,
                    strokeWidthNorm = _strokeWidth.value,
                    alpha = _strokeAlpha.value,
                    numberValue = num
                )
            }
            EditorMainTool.HIGHLIGHT -> {
                val type = when (_activeTextMark.value) {
                    EditorTextMarkKind.TEXT_HIGHLIGHT -> AnnotationItemType.TEXT_HIGHLIGHT
                    EditorTextMarkKind.TEXT_UNDERLINE -> AnnotationItemType.TEXT_UNDERLINE
                    EditorTextMarkKind.TEXT_STRIKETHROUGH -> AnnotationItemType.TEXT_STRIKETHROUGH
                    EditorTextMarkKind.TEXT_SQUIGGLY -> AnnotationItemType.TEXT_SQUIGGLY
                }
                AnnotationItem(
                    type = type,
                    x = (nx - 0.14f).coerceIn(0.02f, 0.85f),
                    y = (ny - 0.015f).coerceIn(0.02f, 0.95f),
                    width = 0.28f,
                    height = 0.032f,
                    colorArgb = _strokeColor.value,
                    strokeWidthNorm = _strokeWidth.value
                )
            }
            else -> return
        }
        updateItem(pageIndex, item)
    }

    fun addCommentOrElement(
        pageIndex: Int,
        nx: Float,
        ny: Float,
        type: AnnotationItemType,
        text: String,
        url: String = "",
        stickerKey: String = "",
        bold: Boolean = false
    ) {
        if (!_isEditMode.value) return
        val finalText = when (type) {
            AnnotationItemType.DATE_STAMP -> {
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                if (text.isBlank()) fmt.format(Date()) else text
            }
            else -> text
        }
        val w = when (type) {
            AnnotationItemType.CHECKBOX -> 0.06f
            AnnotationItemType.STICKY_NOTE, AnnotationItemType.SIDE_COMMENT -> 0.30f
            AnnotationItemType.EDUCATIONAL_STICKER -> 0.22f
            else -> 0.34f
        }
        val h = when (type) {
            AnnotationItemType.CHECKBOX -> 0.045f
            AnnotationItemType.STICKY_NOTE, AnnotationItemType.SIDE_COMMENT -> 0.14f
            AnnotationItemType.EDUCATIONAL_STICKER -> 0.08f
            else -> 0.09f
        }
        updateItem(
            pageIndex,
            AnnotationItem(
                type = type,
                x = nx.coerceIn(0.02f, 0.9f - w.coerceAtMost(0.4f)),
                y = ny.coerceIn(0.02f, 0.9f - h.coerceAtMost(0.3f)),
                width = w,
                height = h,
                colorArgb = _strokeColor.value,
                text = finalText,
                url = url,
                stickerKey = stickerKey,
                bold = bold
            )
        )
    }

    fun insertImageOverlay(pageIndex: Int, uri: Uri, filter: DocumentFilterMode = DocumentFilterMode.ORIGINAL, rotationDeg: Float = 0f) {
        viewModelScope.launch {
            try {
                val savedFile = withContext(Dispatchers.IO) {
                    val rawFile = repository.copyUriToOverlays(uri)
                    // Decode with a bounded sample size. Decoding the original image directly
                    // can allocate hundreds of MB for modern phone photos and terminate the app.
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(rawFile.absolutePath, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported or unreadable image" }
                    var sample = 1
                    while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400 ||
                        (bounds.outWidth / sample.toLong()) * (bounds.outHeight / sample.toLong()) > 4_500_000L
                    ) sample *= 2
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val orig = BitmapFactory.decodeFile(rawFile.absolutePath, options)
                        ?: error("Unable to decode selected image")
                    try {
                        if (filter == DocumentFilterMode.ORIGINAL && rotationDeg == 0f) {
                            // Keep the original bytes for the overlay; rendering is sampled separately.
                            rawFile
                        } else {
                            val rotated = ocrEngine.cropAndRotateBitmap(orig, null, rotationDeg)
                            val filtered = ocrEngine.applyDocumentFilter(rotated, filter)
                            val processedFile = File(rawFile.parentFile, "processed_${rawFile.nameWithoutExtension}.png")
                            FileOutputStream(processedFile).use { fos ->
                                check(filtered.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                                    "Unable to write processed image"
                                }
                                fos.fd.sync()
                            }
                            if (filtered !== orig && filtered !== rotated) filtered.recycle()
                            if (rotated !== orig) rotated.recycle()
                            rawFile.delete()
                            processedFile
                        }
                    } finally {
                        if (!orig.isRecycled) orig.recycle()
                    }
                }
                updateItem(
                    pageIndex,
                    AnnotationItem(
                        type = AnnotationItemType.IMAGE_OVERLAY,
                        x = 0.20f,
                        y = 0.25f,
                        width = 0.45f,
                        height = 0.28f,
                        imagePath = savedFile.absolutePath
                    )
                )
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage ?: "Failed to insert image"
            }
        }
    }

    private fun applyPageAnnotations(pageIndex: Int, annotations: PageAnnotations) {
        _annotationsByPage.update { it + (pageIndex to annotations) }
        _hasUnsavedChanges.value = true
        scheduleAutoSave(pageIndex, annotations)
    }

    private fun scheduleAutoSave(pageIndex: Int, annotations: PageAnnotations) {
        autoSaveJob?.cancel()
        val delayMs = (settings.value.autoSaveIntervalSec * 1000L).coerceIn(1500L, 15000L)
        autoSaveJob = viewModelScope.launch {
            delay(delayMs)
            repository.savePageAnnotations(documentId, pageIndex, annotations)
            _hasUnsavedChanges.value = false
        }
    }

    fun saveAllNow(versionLabel: String = "") {
        viewModelScope.launch {
            autoSaveJob?.cancel()
            _annotationsByPage.value.forEach { (pageIdx, anns) ->
                repository.savePageAnnotations(documentId, pageIdx, anns)
            }
            val label = versionLabel.ifBlank {
                SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date())
            }
            repository.createVersionSnapshot(documentId, label)
            _hasUnsavedChanges.value = false
            _toastMessage.value = if (settings.value.language.code == "ar") "تم الحفظ وتوثيق النسخة" else "Saved & version recorded"
        }
    }

    fun restoreVersion(version: DocumentVersionEntity) {
        viewModelScope.launch {
            repository.restoreVersionSnapshot(version)
            _annotationsByPage.value = repository.getAllAnnotationsMap(documentId)
            _toastMessage.value = "Restored version: ${version.label}"
        }
    }

    fun exportDocumentAs(
        format: DocumentExportFormat,
        onReady: (List<File>, String) -> Unit
    ) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            saveAllNow("Export ${format.name}")
            val baseName = doc.title.substringBeforeLast('.').ifBlank { "waraq_document" }
            val isImageSource = doc.extension in listOf("jpg", "jpeg", "png", "webp")
            val isPdfOrImage = doc.extension == "pdf" || isImageSource

            when (format) {
                DocumentExportFormat.PDF -> {
                    val outFile = File(repository.exportsDir, "${baseName}_annotated.pdf")
                    val res = if (doc.extension == "pdf") {
                        pdfEngine.exportFlattenedAnnotatedPdf(
                            sourceFile = File(doc.filePath),
                            outFile = outFile,
                            annotationsByPage = _annotationsByPage.value,
                            paperStyle = _paperStyle.value
                        )
                    } else if (isImageSource) {
                        formatEngine.imageFilesToPdf(listOf(File(doc.filePath)), outFile)
                    } else {
                        val parsed = formatEngine.parseDocument(File(doc.filePath), doc.extension)
                        formatEngine.convertTextSectionsToPdf(doc.title, parsed.sections, outFile)
                    }
                    res.onSuccess {
                        repository.markShared(documentId)
                        onReady(listOf(it), "application/pdf")
                    }.onFailure {
                        _toastMessage.value = it.localizedMessage ?: "Export failed"
                    }
                }
                DocumentExportFormat.PNG, DocumentExportFormat.JPG -> {
                    val mime = if (format == DocumentExportFormat.JPG) "image/jpeg" else "image/png"
                    val compressFmt = if (format == DocumentExportFormat.JPG) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                    val res = if (isPdfOrImage) {
                        pdfEngine.exportFlattenedAnnotatedImages(
                            sourceFile = File(doc.filePath),
                            isImageSource = isImageSource,
                            outDir = repository.exportsDir,
                            baseName = baseName,
                            annotationsByPage = _annotationsByPage.value,
                            paperStyle = _paperStyle.value,
                            format = compressFmt,
                            quality = settings.value.imageExportQuality
                        )
                    } else {
                        val tempPdf = File(repository.exportsDir, "${baseName}_tmp.pdf")
                        val parsed = formatEngine.parseDocument(File(doc.filePath), doc.extension)
                        formatEngine.convertTextSectionsToPdf(doc.title, parsed.sections, tempPdf)
                        pdfEngine.exportFlattenedAnnotatedImages(
                            sourceFile = tempPdf,
                            isImageSource = false,
                            outDir = repository.exportsDir,
                            baseName = baseName,
                            annotationsByPage = _annotationsByPage.value,
                            paperStyle = _paperStyle.value,
                            format = compressFmt,
                            quality = settings.value.imageExportQuality
                        ).also { tempPdf.delete() }
                    }
                    res.onSuccess { files ->
                        repository.markShared(documentId)
                        onReady(files, mime)
                    }.onFailure {
                        _toastMessage.value = it.localizedMessage ?: "Export failed"
                    }
                }
                DocumentExportFormat.DOCX -> {
                    val pagesText = gatherPagesContext(currentPageOnly = false)
                    val outFile = File(repository.exportsDir, "${baseName}_waraq.docx")
                    formatEngine.exportAsWordDocx(
                        title = baseName,
                        pagesText = pagesText,
                        annotationsByPage = _annotationsByPage.value,
                        outFile = outFile
                    ).onSuccess {
                        repository.markShared(documentId)
                        onReady(
                            listOf(it),
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    }.onFailure {
                        _toastMessage.value = it.localizedMessage ?: "Word export failed"
                    }
                }
            }
        }
    }

    // --- Page Management ---
    fun addBlankPage(afterPageIndex: Int, size: PagePaperSize = PagePaperSize.A4) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            pdfEngine.addBlankPage(File(doc.filePath), afterPageIndex + 1, size).onSuccess { newCount ->
                repository.updateDocumentMetadata(doc.copy(pageCount = newCount))
                setCurrentPage(afterPageIndex + 1)
                _toastMessage.value = if (settings.value.language.code == "ar") "تمت إضافة صفحة" else "Added blank page"
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun deletePage(pageIndex: Int) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            pdfEngine.deletePage(File(doc.filePath), pageIndex).onSuccess { newCount ->
                repository.updateDocumentMetadata(doc.copy(pageCount = newCount))
                setCurrentPage(pageIndex.coerceAtMost(newCount - 1))
                _toastMessage.value = "Page deleted"
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun rotatePage(pageIndex: Int) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            pdfEngine.rotatePage(File(doc.filePath), pageIndex, 90).onSuccess {
                repository.updateDocumentMetadata(doc)
                _toastMessage.value = "Rotated 90°"
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun duplicatePage(pageIndex: Int) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            pdfEngine.duplicatePage(File(doc.filePath), pageIndex).onSuccess { newCount ->
                repository.updateDocumentMetadata(doc.copy(pageCount = newCount))
                _toastMessage.value = "Page duplicated"
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun movePageOrder(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            if (fromIndex == toIndex || fromIndex !in 0 until doc.pageCount || toIndex !in 0 until doc.pageCount) return@launch
            val order = (0 until doc.pageCount).toMutableList()
            val item = order.removeAt(fromIndex)
            order.add(toIndex, item)
            pdfEngine.reorderPages(File(doc.filePath), order).onSuccess {
                repository.updateDocumentMetadata(doc)
                setCurrentPage(toIndex)
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun extractPagesToNewDoc(selectedIndices: List<Int>, title: String) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            val newId = UUID.randomUUID().toString()
            val outFile = File(repository.docsDir, "$newId.pdf")
            pdfEngine.extractPages(File(doc.filePath), selectedIndices, outFile).onSuccess { count ->
                val thumb = pdfEngine.generateFirstPageThumbnail(outFile, File(repository.thumbsDir, "$newId.jpg"))
                repository.registerDocument(
                    id = newId,
                    title = title.trim().ifEmpty { "${doc.title.substringBeforeLast('.')}_extracted" } + ".pdf",
                    file = outFile,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    pageCount = count,
                    folderId = doc.folderId,
                    thumbnailPath = thumb
                )
                _toastMessage.value = "Extracted $count pages to workspace"
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun resizeAllPages(size: PagePaperSize) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            pdfEngine.resizeAllPages(File(doc.filePath), size).onSuccess {
                repository.updateDocumentMetadata(doc)
                _toastMessage.value = "Pages resized to ${size.name}"
            }.onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun insertPdfAtCurrent(uri: Uri) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            try {
                val (tempFile, _) = repository.copyUriToLocalDocs(uri)
                pdfEngine.insertPdfIntoPdf(File(doc.filePath), tempFile, _currentPageIndex.value + 1).onSuccess { newCount ->
                    repository.updateDocumentMetadata(doc.copy(pageCount = newCount))
                    _toastMessage.value = "Inserted PDF pages (total: $newCount)"
                }.onFailure { _toastMessage.value = it.localizedMessage }
                tempFile.delete()
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage
            }
        }
    }

    fun replaceCurrentPageWithPdf(uri: Uri) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            try {
                val (tempFile, _) = repository.copyUriToLocalDocs(uri)
                pdfEngine.replacePageWithPdfFirstPage(File(doc.filePath), _currentPageIndex.value, tempFile).onSuccess {
                    repository.updateDocumentMetadata(doc)
                    _toastMessage.value = "Page replaced"
                }.onFailure { _toastMessage.value = it.localizedMessage }
                tempFile.delete()
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage
            }
        }
    }

    // --- Search, Bookmarks, Study Notes, Flashcards, Voice ---
    fun searchInDocument(query: String) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            if (query.isBlank()) {
                _searchResults.value = emptyList()
                return@launch
            }
            val existing = repository.getAllPageTexts(documentId)
            if (existing.isEmpty() && doc.extension == "pdf") {
                val pdfFile = File(doc.filePath)
                if (pdfFile.length() > 8L * 1024L * 1024L) {
                    _toastMessage.value = if (settings.value.language.code == "ar")
                        "البحث النصي الشامل متوقف لهذا الملف الكبير لتجنب استهلاك الذاكرة"
                    else "Full-text indexing is disabled for this large PDF to protect memory."
                    return@launch
                }
                val all = pdfEngine.extractAllPagesText(pdfFile)
                all.forEach { (idx, t) ->
                    if (t.isNotBlank()) repository.savePageTextCache(documentId, idx, t)
                }
            }
            _searchResults.value = repository.searchInsideDocument(documentId, query)
        }
    }

    fun toggleBookmarkCurrentPage() {
        viewModelScope.launch {
            val idx = _currentPageIndex.value
            val existing = bookmarks.value.firstOrNull { it.pageIndex == idx }
            if (existing != null) {
                repository.deleteBookmark(existing.id)
                _toastMessage.value = "Bookmark removed"
            } else {
                repository.addBookmark(documentId, idx, "Page ${idx + 1}")
                _toastMessage.value = "Bookmarked page ${idx + 1}"
            }
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun addStudyNote(title: String, content: String, type: StudyNoteType, chapterTitle: String = "") {
        viewModelScope.launch {
            repository.saveStudyNote(
                docId = documentId,
                pageIndex = _currentPageIndex.value,
                chapterTitle = chapterTitle,
                title = title,
                content = content,
                noteType = type
            )
            _toastMessage.value = "Study note saved"
        }
    }

    fun deleteStudyNote(noteId: String) {
        viewModelScope.launch { repository.deleteStudyNote(noteId) }
    }

    fun startVoiceNoteRecording() {
        if (_isRecordingVoice.value) return
        val pageAtStart = _currentPageIndex.value
        voiceRecorder.startRecording()
            .onSuccess {
                voiceRecordingPageIndex = pageAtStart
                _isRecordingVoice.value = true
            }
            .onFailure { _toastMessage.value = it.localizedMessage ?: "Audio recording failed" }
    }

    fun stopAndSaveVoiceNote(title: String) {
        val pageForRecording = voiceRecordingPageIndex ?: _currentPageIndex.value
        val (file, durationMs) = voiceRecorder.stopRecording()
        voiceRecordingPageIndex = null
        _isRecordingVoice.value = false
        if (file != null && file.exists()) {
            if (durationMs < 500L || file.length() < 1024L) {
                file.delete()
                _toastMessage.value = if (settings.value.language.code == "ar") {
                    "التسجيل قصير جدًا ولم يتم حفظه."
                } else {
                    "Recording was too short and was not saved."
                }
                return
            }
            viewModelScope.launch {
                repository.saveStudyNote(
                    docId = documentId,
                    pageIndex = pageForRecording,
                    chapterTitle = "",
                    title = title.ifBlank { "Voice Note • P.${pageForRecording + 1}" },
                    content = "Audio note (${(durationMs / 1000).coerceAtLeast(1)}s)",
                    noteType = StudyNoteType.IMPORTANT,
                    audioPath = file.absolutePath,
                    audioDurationMs = durationMs
                )
                _toastMessage.value = "Voice note linked to page ${pageForRecording + 1}"
            }
        }
    }

    fun togglePlayVoiceNote(note: StudyNoteEntity) {
        val path = note.audioPath ?: return
        if (_playingAudioId.value == note.id) {
            voiceRecorder.stopPlayback()
            _playingAudioId.value = null
        } else {
            _playingAudioId.value = note.id
            voiceRecorder.playAudio(path) {
                _playingAudioId.value = null
            }
        }
    }

    fun addFlashcard(front: String, back: String) {
        viewModelScope.launch {
            repository.saveFlashcard(documentId, _currentPageIndex.value, front, back)
        }
    }

    fun reviewFlashcard(card: FlashcardEntity, delta: Int) {
        viewModelScope.launch { repository.updateFlashcardMastery(card, delta) }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch { repository.deleteFlashcard(cardId) }
    }

    private fun friendlyOfflineAiMsg(): String {
        return if (settings.value.language.code == "ar") {
            "المساعد الذكي السحابي يتطلب اتصالاً بالإنترنت. جميع أدوات القراءة والرسم والتعليق تعمل محليًا بدون إنترنت."
        } else {
            "Cloud AI features require an internet connection. Reading, drawing, and annotating work locally offline."
        }
    }

    // --- OCR on current page ---
    fun runOcrOnCurrentPage(useCloudArabic: Boolean) {
        viewModelScope.launch {
            val doc = document.value ?: return@launch
            if (useCloudArabic && !networkMonitor.checkCurrentConnectivity()) {
                _aiState.value = AiUiState.Error(friendlyOfflineAiMsg())
                return@launch
            }
            _aiState.value = AiUiState.Loading
            try {
                val pageIdx = _currentPageIndex.value
                val bmp = if (doc.extension == "pdf") {
                    pdfEngine.renderPageBitmap(File(doc.filePath), pageIdx, 1400, isThumbnail = false)
                } else {
                    BitmapFactory.decodeFile(doc.filePath)
                } ?: throw IllegalStateException("Cannot render page for OCR")

                val res = if (useCloudArabic) {
                    if (!settings.value.aiEnabled) throw IllegalStateException("Cloud AI is disabled in Settings")
                    ocrEngine.recognizeTextArabicBilingualCloud(bmp)
                } else {
                    ocrEngine.recognizeTextOfflineLatin(bmp)
                }
                res.onSuccess { extracted ->
                    repository.savePageTextCache(documentId, pageIdx, extracted)
                    _currentPageText.value = extracted
                    _aiState.value = AiUiState.Success("[Page ${pageIdx + 1} OCR]\n$extracted")
                }.onFailure { err ->
                    _aiState.value = AiUiState.Error(
                        if (err.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (err.localizedMessage ?: "OCR failed")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(
                    if (e.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (e.localizedMessage ?: "OCR error")
                )
            }
        }
    }

    // --- AI Document Assistant ---
    fun runAiAction(instruction: String, currentPageOnly: Boolean = false) {
        if (!settings.value.aiEnabled) {
            _aiState.value = AiUiState.Error("Cloud AI Assistant is disabled in Settings.")
            return
        }
        if (!networkMonitor.checkCurrentConnectivity()) {
            _aiState.value = AiUiState.Error(friendlyOfflineAiMsg())
            return
        }
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                val pagesContext = gatherPagesContext(currentPageOnly)
                val langHint = if (settings.value.language.code == "ar") "Respond in clear Arabic." else "Respond in clear English."
                aiService.streamDocumentAction(
                    systemPrompt = "You are Waraq AI, an academic and document workspace assistant. $langHint",
                    pagesContext = pagesContext,
                    userInstruction = instruction
                ).collect { partial ->
                    _aiState.value = AiUiState.Streaming(partial)
                }
                val finalState = _aiState.value
                if (finalState is AiUiState.Streaming) {
                    _aiState.value = AiUiState.Success(finalState.text)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("EditorVM", "AI timed out", e)
                _aiState.value = AiUiState.Error("AI request timed out after 60s. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("EditorVM", "AI action failed", e)
                _aiState.value = AiUiState.Error(
                    if (e.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (e.localizedMessage ?: "AI request failed")
                )
            }
        }
    }

    fun generateAiFlashcards(currentPageOnly: Boolean = false) {
        if (!settings.value.aiEnabled) {
            _aiState.value = AiUiState.Error("Cloud AI Assistant is disabled in Settings.")
            return
        }
        if (!networkMonitor.checkCurrentConnectivity()) {
            _aiState.value = AiUiState.Error(friendlyOfflineAiMsg())
            return
        }
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                val pagesContext = gatherPagesContext(currentPageOnly)
                aiService.generateFlashcards(pagesContext, settings.value.language.code)
                    .onSuccess { cards ->
                        cards.forEach { c ->
                            repository.saveFlashcard(documentId, (c.pageNumber - 1).coerceAtLeast(0), c.front, c.back)
                        }
                        _aiState.value = AiUiState.Success("Generated and saved ${cards.size} flashcards!")
                    }
                    .onFailure { err ->
                        _aiState.value = AiUiState.Error(
                            if (err.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (err.localizedMessage ?: "Flashcard generation failed")
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(
                    if (e.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (e.localizedMessage ?: "Flashcard generation failed")
                )
            }
        }
    }

    fun generateAiMcqQuiz(currentPageOnly: Boolean = false) {
        if (!settings.value.aiEnabled) {
            _aiState.value = AiUiState.Error("Cloud AI Assistant is disabled in Settings.")
            return
        }
        if (!networkMonitor.checkCurrentConnectivity()) {
            _aiState.value = AiUiState.Error(friendlyOfflineAiMsg())
            return
        }
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                val pagesContext = gatherPagesContext(currentPageOnly)
                aiService.generateMcqQuiz(pagesContext, settings.value.language.code)
                    .onSuccess { qs ->
                        _mcqQuestions.value = qs
                        _aiState.value = AiUiState.Success("Quiz ready (${qs.size} questions)")
                    }
                    .onFailure { err ->
                        _aiState.value = AiUiState.Error(
                            if (err.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (err.localizedMessage ?: "Quiz generation failed")
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(
                    if (e.isOfflineOrNetworkError()) friendlyOfflineAiMsg() else (e.localizedMessage ?: "Quiz generation failed")
                )
            }
        }
    }

    private suspend fun gatherPagesContext(currentPageOnly: Boolean): List<Pair<Int, String>> {
        val doc = document.value ?: return emptyList()
        if (currentPageOnly) {
            refreshCurrentPageText(doc, _currentPageIndex.value)
            return listOf(_currentPageIndex.value to _currentPageText.value)
        }
        val cached = repository.getAllPageTexts(documentId).map { it.pageIndex to it.textContent }
        if (cached.isNotEmpty()) return cached
        return if (doc.extension == "pdf") {
            val pdfFile = File(doc.filePath)
            if (pdfFile.length() > 8L * 1024L * 1024L) {
                emptyList()
            } else {
                val extracted = pdfEngine.extractAllPagesText(pdfFile)
                extracted.forEach { (idx, text) ->
                    if (text.isNotBlank()) repository.savePageTextCache(documentId, idx, text)
                }
                extracted
            }
        } else {
            _parsedSections.value.map { it.index to "${it.title}\n${it.plainText}" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder.release()
        networkMonitor.release()
    }
}
