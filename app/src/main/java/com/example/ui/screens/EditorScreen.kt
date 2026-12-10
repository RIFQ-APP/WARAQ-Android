package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.settings.PageViewMode
import com.example.core.settings.ReaderBackground
import com.example.core.settings.SettingsStore
import com.example.data.annotations.AnnotationItem
import com.example.data.annotations.AnnotationItemType
import com.example.data.annotations.InkToolType
import com.example.data.annotations.PageAnnotations
import com.example.data.annotations.StrokePoint
import com.example.data.local.DocumentEntity
import com.example.data.local.WaraqRepository
import com.example.engine.ai.WaraqAiService
import com.example.engine.formats.DocumentFormatEngine
import com.example.engine.ocr.OcrAndImageEngine
import com.example.engine.pdf.PagePaperSize
import com.example.engine.pdf.PaperBackgroundStyle
import com.example.engine.pdf.PdfEngine
import com.example.ui.components.WaraqVectors
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.DocumentExportFormat
import com.example.ui.viewmodel.EditorCommentKind
import com.example.ui.viewmodel.EditorMainTool
import com.example.ui.viewmodel.EditorShapeKind
import com.example.ui.viewmodel.EditorTextMarkKind
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.LassoSelectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    documentId: String,
    initialPage: Int?,
    repository: WaraqRepository,
    pdfEngine: PdfEngine,
    formatEngine: DocumentFormatEngine,
    ocrEngine: OcrAndImageEngine,
    settingsStore: SettingsStore,
    isWideScreen: Boolean,
    onShareFiles: (List<File>, String) -> Unit,
    onConvertNonPdfToPdf: (DocumentEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val aiService = remember { WaraqAiService() }
    val viewModel = remember(documentId) {
        EditorViewModel(
            appContext = context.applicationContext,
            documentId = documentId,
            repository = repository,
            pdfEngine = pdfEngine,
            formatEngine = formatEngine,
            ocrEngine = ocrEngine,
            aiService = aiService,
            settingsStore = settingsStore
        )
    }

    LaunchedEffect(initialPage) {
        if (initialPage != null && initialPage >= 0) {
            viewModel.setCurrentPage(initialPage)
        }
    }

    val doc by viewModel.document.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val annotationsByPage by viewModel.annotationsByPage.collectAsStateWithLifecycle()
    val currentPageIndex by viewModel.currentPageIndex.collectAsStateWithLifecycle()
    val isEditMode by viewModel.isEditMode.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val activeInkTool by viewModel.activeInkTool.collectAsStateWithLifecycle()
    val activeShape by viewModel.activeShape.collectAsStateWithLifecycle()
    val activeTextMark by viewModel.activeTextMark.collectAsStateWithLifecycle()
    val activeCommentKind by viewModel.activeCommentKind.collectAsStateWithLifecycle()
    val strokeColor by viewModel.strokeColor.collectAsStateWithLifecycle()
    val strokeWidth by viewModel.strokeWidth.collectAsStateWithLifecycle()
    val strokeAlpha by viewModel.strokeAlpha.collectAsStateWithLifecycle()
    val paperStyle by viewModel.paperStyle.collectAsStateWithLifecycle()
    val showInkLayer by viewModel.showInkLayer.collectAsStateWithLifecycle()
    val showAnnotationsLayer by viewModel.showAnnotationsLayer.collectAsStateWithLifecycle()
    val showBackgroundLayer by viewModel.showBackgroundLayer.collectAsStateWithLifecycle()
    val lockInkLayer by viewModel.lockInkLayer.collectAsStateWithLifecycle()
    val lassoSelection by viewModel.lassoSelection.collectAsStateWithLifecycle()
    val hasLassoClipboard by viewModel.hasLassoClipboard.collectAsStateWithLifecycle()
    val pageViewMode by viewModel.pageViewMode.collectAsStateWithLifecycle()
    val focusMode by viewModel.focusMode.collectAsStateWithLifecycle()
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()
    val outlineNodes by viewModel.outlineNodes.collectAsStateWithLifecycle()
    val parsedSections by viewModel.parsedSections.collectAsStateWithLifecycle()
    val formatWarning by viewModel.formatWarning.collectAsStateWithLifecycle()
    val needsPassword by viewModel.needsPassword.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val studyNotes by viewModel.studyNotes.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val currentPageText by viewModel.currentPageText.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val mcqQuestions by viewModel.mcqQuestions.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val playingAudioId by viewModel.playingAudioId.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    var activePanel by remember { mutableStateOf<EditorPanelTab?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showGoToPageDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showLayersDrawer by remember { mutableStateOf(false) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var showPenSubBar by remember { mutableStateOf(false) }
    var activeDockGroup by remember { mutableStateOf("draw") }
    var showPageSorterStrip by remember { mutableStateOf(false) }
    var draggedPageIndex by remember { mutableIntStateOf(-1) }
    var pageDragOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomPan by remember { mutableStateOf(Offset.Zero) }
    val zoomTransformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (zoomScale * zoomChange).coerceIn(0.75f, 4f)
        zoomScale = nextScale
        zoomPan = if (nextScale <= 1f) Offset.Zero else zoomPan + panChange
    }
    var readerFontSizeSp by remember { mutableFloatStateOf(17f) }

    // SAF grants access to the selected image without broad storage permissions.
    // It also exposes images from both gallery providers and file managers.
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pendingImageUri = uri
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceNoteRecording()
        } else {
            Toast.makeText(context, if (isAr) "يرجى منح إذن الميكروفون" else "Microphone permission required", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        when {
            focusMode -> viewModel.toggleFocusMode()
            showLayersDrawer -> showLayersDrawer = false
            activePanel != null -> activePanel = null
            else -> onBack()
        }
    }

    androidx.compose.runtime.DisposableEffect(focusMode) {
        var baseContext: Context = context
        while (baseContext is ContextWrapper && baseContext !is Activity) {
            baseContext = baseContext.baseContext
        }
        val activity = baseContext as? Activity
        val window = activity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        if (focusMode) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    val currentDoc = doc
    if (currentDoc == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.loading)
        }
        return
    }

    val isPdfOrImage = currentDoc.extension == "pdf" || currentDoc.extension in listOf("jpg", "jpeg", "png", "webp")
    val isImageFile = currentDoc.extension in listOf("jpg", "jpeg", "png", "webp")
    val isBookmarkedCurrent = bookmarks.any { it.pageIndex == currentPageIndex }

    Scaffold(
        containerColor = if (nightMode) Color(0xFF0E1016) else MaterialTheme.colorScheme.background,
        topBar = {
            if (!focusMode) {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        title = {
                            Column {
                                Text(
                                    text = currentDoc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.clickable {
                                        if (currentDoc.extension == "pdf") {
                                            showPageSorterStrip = !showPageSorterStrip
                                        } else {
                                            showGoToPageDialog = true
                                        }
                                    }
                                ) {
                                    androidx.compose.animation.AnimatedContent(
                                            targetState = currentPageIndex,
                                            transitionSpec = { fadeIn() + slideInVertically { it / 3 } togetherWith fadeOut() + slideOutVertically { -it / 3 } },
                                            label = "current-page-indicator"
                                        ) { pageIndex ->
                                            Text(
                                                text = "${pageIndex + 1}/${currentDoc.pageCount.coerceAtLeast(1)} ▾",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    Text(
                                        text = "• ${if (hasUnsavedChanges) strings.saving else strings.saved}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_btn")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.close)
                            }
                        },
                        actions = {
                            if (isPdfOrImage) {
                                // Read Mode vs Edit Mode compact segmented pill
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .testTag("editor_mode_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            onClick = { viewModel.setEditMode(false) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (!isEditMode) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            contentColor = if (!isEditMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MenuBook,
                                                contentDescription = strings.readMode,
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                                    .size(16.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = { viewModel.setEditMode(true) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isEditMode) MaterialTheme.colorScheme.secondary else Color.Transparent,
                                            contentColor = if (isEditMode) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = strings.editMode,
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                                    .size(16.dp)
                                            )
                                        }
                                    }
                                }

                                if (isEditMode) {
                                    IconButton(
                                        onClick = { viewModel.undo() },
                                        enabled = canUndo,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("editor_undo_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = strings.undo, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.redo() },
                                        enabled = canRedo,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("editor_redo_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = strings.redo, modifier = Modifier.size(20.dp))
                                    }
                                }

                                IconButton(
                                    onClick = { activePanel = EditorPanelTab.PAGES },
                                    modifier = Modifier.size(36.dp).testTag("editor_pages_manager_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.GridView,
                                        contentDescription = strings.pagesManager,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { showLayersDrawer = !showLayersDrawer },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("editor_layers_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.Layers,
                                        contentDescription = strings.layersTitle,
                                        tint = if (showLayersDrawer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showExportDialog = true },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("editor_export_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = strings.exportAs, modifier = Modifier.size(20.dp))
                            }

                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("editor_more_btn")
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = strings.moreOptions, modifier = Modifier.size(20.dp))
                                }
                                DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(strings.save) },
                                        leadingIcon = { Icon(Icons.Rounded.Save, null) },
                                        onClick = { showOverflowMenu = false; viewModel.saveAllNow() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.aiAssistant) },
                                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.secondary) },
                                        onClick = { showOverflowMenu = false; activePanel = EditorPanelTab.AI_ASSISTANT }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isRecordingVoice) strings.stopRecording else strings.recordVoiceNote) },
                                        leadingIcon = {
                                            Icon(
                                                if (isRecordingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                                null,
                                                tint = if (isRecordingVoice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            if (isRecordingVoice) {
                                                viewModel.stopAndSaveVoiceNote("")
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) viewModel.startVoiceNoteRecording()
                                                else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isBookmarkedCurrent) "${strings.bookmarks} ✓" else strings.bookmarks) },
                                        leadingIcon = {
                                            Icon(
                                                if (isBookmarkedCurrent) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                null
                                            )
                                        },
                                        onClick = { showOverflowMenu = false; viewModel.toggleBookmarkCurrentPage() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.studyCenter) },
                                        leadingIcon = { Icon(Icons.Rounded.School, null) },
                                        onClick = { showOverflowMenu = false; activePanel = EditorPanelTab.STUDY_AUDIO }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.pagesManager) },
                                        leadingIcon = { Icon(Icons.Rounded.GridView, null) },
                                        onClick = { showOverflowMenu = false; activePanel = EditorPanelTab.PAGES }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.outlineToc) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, null) },
                                        onClick = { showOverflowMenu = false; activePanel = EditorPanelTab.OUTLINE }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("${strings.searchInDoc} & ${strings.versionHistory}") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                        onClick = { showOverflowMenu = false; activePanel = EditorPanelTab.SEARCH_HISTORY }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.goToPage) },
                                        onClick = { showOverflowMenu = false; showGoToPageDialog = true }
                                    )
                                    if (isPdfOrImage) {
                                        DropdownMenuItem(
                                            text = { Text(strings.continuousMode) },
                                            onClick = { showOverflowMenu = false; viewModel.setPageViewMode(PageViewMode.CONTINUOUS) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.singlePageMode) },
                                            onClick = { showOverflowMenu = false; viewModel.setPageViewMode(PageViewMode.SINGLE) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.twoPageMode) },
                                            onClick = { showOverflowMenu = false; viewModel.setPageViewMode(PageViewMode.TWO_PAGE) }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text(strings.convertToPdf) },
                                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                            onClick = { showOverflowMenu = false; onConvertNonPdfToPdf(currentDoc) }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.nightMode) },
                                        leadingIcon = { Icon(Icons.Rounded.DarkMode, null) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleNightMode() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.focusMode) },
                                        leadingIcon = { Icon(Icons.Rounded.CenterFocusStrong, null) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleFocusMode() }
                                    )
                                }
                            }
                        }
                    )

                    // Visual Bitmap Thumbnail Page Strip (Samsung Notes style)
                    AnimatedVisibility(visible = showPageSorterStrip && currentDoc.extension == "pdf") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(currentDoc.pageCount.coerceAtLeast(1)) { idx ->
                                    val isCurrent = idx == currentPageIndex
                                    var thumbBmp by remember(currentDoc.filePath, currentDoc.modifiedAt, idx) {
                                        mutableStateOf<Bitmap?>(null)
                                    }
                                    LaunchedEffect(currentDoc.filePath, currentDoc.modifiedAt, idx) {
                                        thumbBmp = withContext(Dispatchers.IO) {
                                            pdfEngine.renderPageBitmap(File(currentDoc.filePath), idx, 160, isThumbnail = true)
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .pointerInput(idx, currentDoc.pageCount) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggedPageIndex = idx
                                                        pageDragOffsetX = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        pageDragOffsetX += dragAmount.x
                                                    },
                                                    onDragEnd = {
                                                        val step = (pageDragOffsetX / 62.dp.toPx()).toInt()
                                                        val target = (idx + step).coerceIn(0, currentDoc.pageCount - 1)
                                                        if (step != 0) viewModel.movePageOrder(idx, target)
                                                        draggedPageIndex = -1
                                                        pageDragOffsetX = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggedPageIndex = -1
                                                        pageDragOffsetX = 0f
                                                    }
                                                )
                                            }
                                            .clickable { viewModel.setCurrentPage(idx) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 52.dp, height = 70.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White)
                                                .border(
                                                    width = if (isCurrent || draggedPageIndex == idx) 2.6.dp else 1.dp,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                                    shape = RoundedCornerShape(8.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val bmp = thumbBmp
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "Page ${idx + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Text("${idx + 1}", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                item {
                                    Surface(
                                        onClick = { viewModel.addBlankPage(currentPageIndex, PagePaperSize.A4) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = strings.addBlankPage, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.height(2.dp))
                                            Text(strings.addBlankPage, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .alpha(settings.readerBrightness)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (nightMode) Color(0xFF0E1016) else MaterialTheme.colorScheme.background
                        )
                        .transformable(state = zoomTransformState)
                ) {
                    if (needsPassword) {
                        var pwdInput by remember { mutableStateOf("") }
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 3.dp,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Text(if (isAr) "ملف PDF محمي بكلمة مرور" else "Password-Protected PDF", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(
                                        value = pwdInput,
                                        onValueChange = { pwdInput = it },
                                        placeholder = { Text("Password") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Button(onClick = { viewModel.unlockWithPassword(pwdInput) }) {
                                        Text(strings.unlockPdf)
                                    }
                                }
                            }
                        }
                    } else if (isPdfOrImage) {
                        PdfDocumentViewport(
                            doc = currentDoc,
                            isImageFile = isImageFile,
                            pdfEngine = pdfEngine,
                            pageViewMode = pageViewMode,
                            currentPageIndex = currentPageIndex,
                            annotationsByPage = annotationsByPage,
                            isEditMode = isEditMode,
                            activeTool = activeTool,
                            activeInkTool = activeInkTool,
                            activeTextMark = activeTextMark,
                            activeCommentKind = activeCommentKind,
                            strokeColor = strokeColor,
                            strokeWidth = strokeWidth,
                            strokeAlpha = strokeAlpha,
                            paperStyle = paperStyle,
                            showInkLayer = showInkLayer,
                            showAnnotationsLayer = showAnnotationsLayer,
                            showBackgroundLayer = showBackgroundLayer,
                            lockInkLayer = lockInkLayer,
                            stylusSensitivity = settings.stylusPressureSensitivity,
                            lassoSelection = lassoSelection,
                            nightMode = nightMode,
                            zoomScale = zoomScale,
                            zoomPan = zoomPan,
                            onPageVisible = viewModel::setCurrentPage,
                            onAddStroke = viewModel::addStroke,
                            onEraseAt = viewModel::eraseAt,
                            onMoveItem = viewModel::moveAnnotationItem,
                            onSelectLassoRegion = viewModel::selectInLasso,
                            onBeginLassoMove = viewModel::beginLassoMoveSnapshot,
                            onMoveActiveLasso = viewModel::moveActiveLassoSelection,
                            onUpdateItem = viewModel::updateItem,
                            onDeleteItem = viewModel::deleteItem,
                            onAddShapeOrMarkAt = { pageIdx, sx, sy, ex, ey -> viewModel.addShapeOrMarkFromDrag(pageIdx, sx, sy, ex, ey) },
                            onAddCommentElement = viewModel::addCommentOrElement
                        )

                        // Floating compact zoom pill
                        if (!focusMode) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    IconButton(onClick = { zoomScale = (zoomScale - 0.2f).coerceAtLeast(0.8f) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.ZoomOut, null, modifier = Modifier.size(16.dp))
                                    }
                                    Text("${(zoomScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { zoomScale = (zoomScale + 0.2f).coerceAtMost(2.5f) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.ZoomIn, null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // Slide-out Side Layers Drawer
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showLayersDrawer && !focusMode,
                            enter = fadeIn() + slideInHorizontally { it },
                            exit = fadeOut() + slideOutHorizontally { it },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 10.dp, top = 56.dp, bottom = 148.dp)
                        ) {
                            LayersSideDrawer(
                                showInkLayer = showInkLayer,
                                showAnnotationsLayer = showAnnotationsLayer,
                                showBackgroundLayer = showBackgroundLayer,
                                lockInkLayer = lockInkLayer,
                                paperStyle = paperStyle,
                                onToggleInk = viewModel::toggleInkLayer,
                                onToggleAnnotations = viewModel::toggleAnnotationsLayer,
                                onToggleBackground = viewModel::toggleBackgroundLayer,
                                onToggleLockInk = viewModel::toggleLockInkLayer,
                                onClearInk = viewModel::clearInkLayerOnCurrentPage,
                                onClearAnnotations = viewModel::clearAnnotationsLayerOnCurrentPage,
                                onSelectPaperStyle = viewModel::setPaperStyle,
                                onClose = { showLayersDrawer = false }
                            )
                        }

                        // Bottom Dock: Read Mode Quick Pill vs Samsung Notes Smart Edit Dock
                        if (!focusMode) {
                            if (!isEditMode) {
                                // Slim Read-Mode Control Pill
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(bottom = 14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        IconButton(
                                            onClick = { viewModel.setCurrentPage(currentPageIndex - 1) },
                                            enabled = currentPageIndex > 0,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null)
                                        }
                                        Text(
                                            text = "${currentPageIndex + 1} / ${currentDoc.pageCount.coerceAtLeast(1)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = { viewModel.setCurrentPage(currentPageIndex + 1) },
                                            enabled = currentPageIndex < currentDoc.pageCount - 1,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                                        }
                                        IconButton(onClick = { viewModel.toggleNightMode() }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.DarkMode, contentDescription = strings.nightMode, modifier = Modifier.size(18.dp))
                                        }
                                        Surface(
                                            onClick = { viewModel.setEditMode(true) },
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            ) {
                                                Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text(strings.editMode, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Samsung Notes Smart Stationery Dock + Secondary Control Bar + Lasso Action Bar
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 10.dp, top = 0.dp, bottom = 8.dp)
                                        .heightIn(max = if (isLandscape) 220.dp else 340.dp)
                                ) {
                                    // Floating Lasso Cut/Copy/Paste Action Bar
                                    AnimatedVisibility(
                                        visible = lassoSelection != null || (activeTool == EditorMainTool.LASSO && hasLassoClipboard),
                                        enter = fadeIn() + slideInVertically { it / 2 },
                                        exit = fadeOut() + slideOutVertically { it / 2 }
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            shadowElevation = 4.dp,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (lassoSelection != null) {
                                                    TextButton(onClick = { viewModel.cutSelectedLasso() }) {
                                                        Icon(Icons.Rounded.ContentCut, null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(strings.lassoCut, style = MaterialTheme.typography.labelMedium)
                                                    }
                                                    TextButton(onClick = { viewModel.copySelectedLasso() }) {
                                                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(strings.lassoCopy, style = MaterialTheme.typography.labelMedium)
                                                    }
                                                    TextButton(onClick = { viewModel.deleteSelectedLasso() }) {
                                                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(strings.lassoDelete, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                                                    }
                                                }
                                                if (hasLassoClipboard) {
                                                    TextButton(onClick = { viewModel.pasteLassoAtCurrentPage() }) {
                                                        Icon(Icons.Rounded.ContentPaste, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(strings.lassoPaste, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                if (lassoSelection != null) {
                                                    IconButton(onClick = { viewModel.clearLassoSelection() }, modifier = Modifier.size(28.dp)) {
                                                        Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Animated Secondary Control Bar above Dock
                                    val showSecondary = showPenSubBar
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showSecondary,
                                        enter = fadeIn() + slideInVertically { it / 2 },
                                        exit = fadeOut() + slideOutVertically { it / 2 }
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                                            shadowElevation = 4.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp)
                                                .verticalScroll(rememberScrollState())
                                                .padding(bottom = 8.dp)
                                        ) {
                                            EditorSubToolBar(
                                                activeTool = activeTool,
                                                activeInkTool = activeInkTool,
                                                activeShape = activeShape,
                                                activeTextMark = activeTextMark,
                                                activeCommentKind = activeCommentKind,
                                                strokeColor = strokeColor,
                                                strokeWidth = strokeWidth,
                                                strokeAlpha = strokeAlpha,
                                                penColors = settings.penColors,
                                                favoriteColors = settings.favoriteColors,
                                                paperStyle = paperStyle,
                                                onSelectInk = viewModel::selectInkTool,
                                                onSelectShape = viewModel::selectShape,
                                                onSelectTextMark = viewModel::selectTextMark,
                                                onSelectCommentKind = viewModel::selectCommentKind,
                                                onSelectColor = viewModel::setColor,
                                                onToggleFavoriteColor = viewModel::toggleFavoriteColor,
                                                onSelectPaperStyle = viewModel::setPaperStyle,
                                                onWidthChange = viewModel::setWidth,
                                                onAlphaChange = viewModel::setAlpha
                                            )
                                        }
                                    }

                                    // Main Smart Stationery Dock — grouped tools keep the editor compact and discoverable.
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                                        shadowElevation = 5.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                                            verticalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FilterChip(
                                                    selected = activeDockGroup == "draw",
                                                    onClick = { activeDockGroup = "draw" },
                                                    label = { Text(if (isAr) "الرسم" else "Draw") }
                                                )
                                                FilterChip(
                                                    selected = activeDockGroup == "edit",
                                                    onClick = { activeDockGroup = "edit" },
                                                    label = { Text(if (isAr) "تحديد وتحرير" else "Edit") }
                                                )
                                                FilterChip(
                                                    selected = activeDockGroup == "insert",
                                                    onClick = { activeDockGroup = "insert" },
                                                    label = { Text(if (isAr) "إدراج" else "Insert") }
                                                )
                                                FilterChip(
                                                    selected = activeDockGroup == "navigate",
                                                    onClick = { activeDockGroup = "navigate" },
                                                    label = { Text(if (isAr) "تنقّل" else "Navigate") }
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                when (activeDockGroup) {
                                                    "draw" -> {
                                                        ToolPill(WaraqVectors.FountainNib, strings.toolPen, activeTool == EditorMainTool.PEN, Color(strokeColor)) {
                                                            showPenSubBar = if (activeTool == EditorMainTool.PEN) !showPenSubBar else true
                                                            viewModel.selectMainTool(EditorMainTool.PEN)
                                                        }
                                                        ToolPill(WaraqVectors.HighlighterTip, strings.toolHighlight, activeTool == EditorMainTool.HIGHLIGHT, Color(strokeColor).copy(alpha = 0.65f)) {
                                                            showPenSubBar = if (activeTool == EditorMainTool.HIGHLIGHT) !showPenSubBar else true
                                                            viewModel.selectMainTool(EditorMainTool.HIGHLIGHT)
                                                        }
                                                        ToolPill(Icons.Rounded.AutoFixNormal, strings.toolEraser, activeTool == EditorMainTool.ERASER) {
                                                            showPenSubBar = if (activeTool == EditorMainTool.ERASER) !showPenSubBar else true
                                                            viewModel.selectMainTool(EditorMainTool.ERASER)
                                                        }
                                                        ToolPill(WaraqVectors.SmartEraser, strings.toolSmartEraser, activeTool == EditorMainTool.SMART_ERASER) {
                                                            showPenSubBar = if (activeTool == EditorMainTool.SMART_ERASER) !showPenSubBar else true
                                                            viewModel.selectMainTool(EditorMainTool.SMART_ERASER)
                                                        }
                                                    }
                                                    "edit" -> {
                                                        ToolPill(WaraqVectors.LassoSelect, strings.toolLasso, activeTool == EditorMainTool.LASSO) {
                                                            showPenSubBar = false
                                                            viewModel.selectMainTool(EditorMainTool.LASSO)
                                                        }
                                                        ToolPill(Icons.Rounded.TouchApp, strings.toolPointer, activeTool == EditorMainTool.POINTER) {
                                                            showPenSubBar = false
                                                            viewModel.selectMainTool(EditorMainTool.POINTER)
                                                        }
                                                        ToolPill(Icons.Rounded.Category, strings.toolShapes, activeTool == EditorMainTool.SHAPES) {
                                                            showPenSubBar = if (activeTool == EditorMainTool.SHAPES) !showPenSubBar else true
                                                            viewModel.selectMainTool(EditorMainTool.SHAPES)
                                                        }
                                                        ToolPill(Icons.Rounded.TextFields, strings.toolText, activeTool == EditorMainTool.TEXT) {
                                                            showPenSubBar = false
                                                            viewModel.selectMainTool(EditorMainTool.TEXT)
                                                        }
                                                        ToolPill(WaraqVectors.StickyNoteFold, strings.toolComments, activeTool == EditorMainTool.COMMENTS) {
                                                            showPenSubBar = if (activeTool == EditorMainTool.COMMENTS) !showPenSubBar else true
                                                            viewModel.selectMainTool(EditorMainTool.COMMENTS)
                                                        }
                                                    }
                                                    "insert" -> {
                                                        ToolPill(Icons.Rounded.AddPhotoAlternate, strings.toolImage, false) {
                                                            imagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/*"))
                                                        }
                                                        ToolPill(Icons.Rounded.TextFields, "العلامة المائية", false) {
                                                            showWatermarkDialog = true
                                                        }
                                                    }
                                                    else -> {
                                                        ToolPill(Icons.Rounded.PanTool, strings.toolHand, activeTool == EditorMainTool.HAND) {
                                                            showPenSubBar = false
                                                            viewModel.selectMainTool(EditorMainTool.HAND)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        ReflowableDocReaderViewport(
                            doc = currentDoc,
                            sections = parsedSections,
                            currentIndex = currentPageIndex,
                            warning = formatWarning,
                            readerBackground = settings.readerBackground,
                            nightMode = nightMode,
                            fontSizeSp = readerFontSizeSp,
                            brightness = settings.readerBrightness,
                            onSelectSection = viewModel::setCurrentPage,
                            onFontSizeChange = { readerFontSizeSp = it },
                            onBackgroundChange = viewModel::setReaderBg,
                            onBrightnessChange = viewModel::setReaderBrightness,
                            onConvertToPdf = { onConvertNonPdfToPdf(currentDoc) }
                        )
                    }
                }

                // Side docked panel on Tablets / Wide screens
                val panel = activePanel
                if (isWideScreen && panel != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .width(360.dp)
                            .fillMaxHeight()
                    ) {
                        EditorSidePanelContent(
                            panelTab = panel,
                            viewModel = viewModel,
                            doc = currentDoc,
                            currentPageIndex = currentPageIndex,
                            annotationsByPage = annotationsByPage,
                            outlineNodes = outlineNodes,
                            parsedSections = parsedSections,
                            bookmarks = bookmarks,
                            studyNotes = studyNotes,
                            flashcards = flashcards,
                            versions = versions,
                            searchResults = searchResults,
                            currentPageText = currentPageText,
                            aiState = aiState,
                            mcqQuestions = mcqQuestions,
                            aiEnabled = settings.aiEnabled,
                            isRecordingVoice = isRecordingVoice,
                            playingAudioId = playingAudioId,
                            onJumpToPage = { idx -> viewModel.setCurrentPage(idx) },
                            onClosePanel = { activePanel = null }
                        )
                    }
                }
            }

            if (focusMode) {
                SmallFloatingActionButton(
                    onClick = { viewModel.toggleFocusMode() },
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = strings.focusMode)
                }
            }
        }
    }

    val panel = activePanel
    if (!isWideScreen && panel != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activePanel = null },
            sheetState = sheetState
        ) {
            EditorSidePanelContent(
                panelTab = panel,
                viewModel = viewModel,
                doc = currentDoc,
                currentPageIndex = currentPageIndex,
                annotationsByPage = annotationsByPage,
                outlineNodes = outlineNodes,
                parsedSections = parsedSections,
                bookmarks = bookmarks,
                studyNotes = studyNotes,
                flashcards = flashcards,
                versions = versions,
                searchResults = searchResults,
                currentPageText = currentPageText,
                aiState = aiState,
                mcqQuestions = mcqQuestions,
                aiEnabled = settings.aiEnabled,
                isRecordingVoice = isRecordingVoice,
                playingAudioId = playingAudioId,
                onJumpToPage = { idx ->
                    viewModel.setCurrentPage(idx)
                    activePanel = null
                },
                onClosePanel = { activePanel = null }
            )
        }
    }

    // Multi-format Export & Share Dialog (PDF, PNG, JPG, Word .docx)
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(strings.exportAs, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormatOptionRow(
                        icon = Icons.Rounded.PictureAsPdf,
                        title = strings.exportFormatPdf,
                        tint = Color(0xFFDC2626)
                    ) {
                        showExportDialog = false
                        viewModel.exportDocumentAs(DocumentExportFormat.PDF, onShareFiles)
                    }
                    ExportFormatOptionRow(
                        icon = Icons.Rounded.Image,
                        title = strings.exportFormatPng,
                        tint = Color(0xFF2563EB)
                    ) {
                        showExportDialog = false
                        viewModel.exportDocumentAs(DocumentExportFormat.PNG, onShareFiles)
                    }
                    ExportFormatOptionRow(
                        icon = Icons.Rounded.Image,
                        title = strings.exportFormatJpg,
                        tint = Color(0xFFF97316)
                    ) {
                        showExportDialog = false
                        viewModel.exportDocumentAs(DocumentExportFormat.JPG, onShareFiles)
                    }
                    ExportFormatOptionRow(
                        icon = Icons.Rounded.Description,
                        title = strings.exportFormatWord,
                        tint = Color(0xFF0D9488)
                    ) {
                        showExportDialog = false
                        viewModel.exportDocumentAs(DocumentExportFormat.DOCX, onShareFiles)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showGoToPageDialog) {
        var pageInput by remember { mutableStateOf("${currentPageIndex + 1}") }
        AlertDialog(
            onDismissRequest = { showGoToPageDialog = false },
            title = { Text(strings.goToPage) },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { pageInput = it },
                    placeholder = { Text("1..${currentDoc.pageCount.coerceAtLeast(1)}") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val p = (pageInput.toIntOrNull() ?: 1) - 1
                    viewModel.setCurrentPage(p)
                    showGoToPageDialog = false
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showGoToPageDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showWatermarkDialog) {
        WatermarkDialog(
            pageCount = currentDoc.pageCount.coerceAtLeast(1),
            onDismiss = { showWatermarkDialog = false },
            onApply = { fromPage, toPage, text, color, size, opacity, rotation, tiled ->
                viewModel.applyWatermarkToPages(
                    fromPage..toPage,
                    text,
                    color,
                    size,
                    opacity,
                    rotation,
                    tiled
                )
                showWatermarkDialog = false
            }
        )
    }

    pendingImageUri?.let { uri ->
        ImageEnhanceAndInsertDialog(
            imageUri = uri,
            ocrEngine = ocrEngine,
            onDismiss = { pendingImageUri = null },
            onConfirm = { filter, rot ->
                viewModel.insertImageOverlay(currentPageIndex, uri, filter, rot)
                pendingImageUri = null
            }
        )
    }
}

@Composable
private fun ExportFormatOptionRow(
    icon: ImageVector,
    title: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tint.copy(alpha = 0.14f)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(8.dp).size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LayersSideDrawer(
    showInkLayer: Boolean,
    showAnnotationsLayer: Boolean,
    showBackgroundLayer: Boolean,
    lockInkLayer: Boolean,
    paperStyle: PaperBackgroundStyle,
    onToggleInk: () -> Unit,
    onToggleAnnotations: () -> Unit,
    onToggleBackground: () -> Unit,
    onToggleLockInk: () -> Unit,
    onClearInk: () -> Unit,
    onClearAnnotations: () -> Unit,
    onSelectPaperStyle: (PaperBackgroundStyle) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalWaraqStrings.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shadowElevation = 6.dp,
        modifier = Modifier
            .width(268.dp)
            .border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Layers, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.layersTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Layer 1: Ink & Handwriting
            LayerControlCard(
                title = strings.layerInk,
                visible = showInkLayer,
                locked = lockInkLayer,
                onToggleVisible = onToggleInk,
                onToggleLock = onToggleLockInk,
                onClear = onClearInk
            )
            // Layer 2: Comments & Shapes
            LayerControlCard(
                title = strings.layerAnnotations,
                visible = showAnnotationsLayer,
                locked = null,
                onToggleVisible = onToggleAnnotations,
                onToggleLock = null,
                onClear = onClearAnnotations
            )
            // Layer 3: Paper / PDF Background
            LayerControlCard(
                title = strings.layerBackground,
                visible = showBackgroundLayer,
                locked = null,
                onToggleVisible = onToggleBackground,
                onToggleLock = null,
                onClear = null
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Text(strings.paperStyleTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val styles = listOf(
                    PaperBackgroundStyle.BLANK to strings.paperBlank,
                    PaperBackgroundStyle.LINED to strings.paperLined,
                    PaperBackgroundStyle.GRID to strings.paperGrid,
                    PaperBackgroundStyle.DOTTED to strings.paperDotted
                )
                styles.forEach { (st, label) ->
                    FilterChip(
                        selected = paperStyle == st,
                        onClick = { onSelectPaperStyle(st) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LayerControlCard(
    title: String,
    visible: Boolean,
    locked: Boolean?,
    onToggleVisible: () -> Unit,
    onToggleLock: (() -> Unit)?,
    onClear: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleVisible, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = title,
                    tint = if (visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (locked != null && onToggleLock != null) {
                IconButton(onClick = onToggleLock, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = if (locked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            if (onClear != null) {
                IconButton(onClick = onClear, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfDocumentViewport(
    doc: DocumentEntity,
    isImageFile: Boolean,
    pdfEngine: PdfEngine,
    pageViewMode: PageViewMode,
    currentPageIndex: Int,
    annotationsByPage: Map<Int, PageAnnotations>,
    isEditMode: Boolean,
    activeTool: EditorMainTool,
    activeInkTool: InkToolType,
    activeTextMark: EditorTextMarkKind,
    activeCommentKind: EditorCommentKind,
    strokeColor: Long,
    strokeWidth: Float,
    strokeAlpha: Float,
    paperStyle: PaperBackgroundStyle,
    showInkLayer: Boolean,
    showAnnotationsLayer: Boolean,
    showBackgroundLayer: Boolean,
    lockInkLayer: Boolean,
    stylusSensitivity: Float,
    lassoSelection: LassoSelectionState?,
    nightMode: Boolean,
    zoomScale: Float,
    zoomPan: Offset,
    onPageVisible: (Int) -> Unit,
    onAddStroke: (Int, List<StrokePoint>) -> Unit,
    onEraseAt: (Int, Float, Float, Boolean) -> Unit,
    onMoveItem: (Int, String, Float, Float) -> Unit,
    onSelectLassoRegion: (Int, Float, Float, Float, Float) -> Unit,
    onBeginLassoMove: (Int) -> Unit,
    onMoveActiveLasso: (Float, Float) -> Unit,
    onUpdateItem: (Int, AnnotationItem) -> Unit,
    onDeleteItem: (Int, String) -> Unit,
    onAddShapeOrMarkAt: (Int, Float, Float, Float, Float) -> Unit,
    onAddCommentElement: (Int, Float, Float, AnnotationItemType, String, String, String, Boolean) -> Unit
) {
    val file = remember(doc.filePath) { File(doc.filePath) }
    val pageCount = doc.pageCount.coerceAtLeast(1)

    when (pageViewMode) {
        PageViewMode.CONTINUOUS -> {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPageIndex.coerceIn(0, pageCount - 1))
            LaunchedEffect(currentPageIndex) {
                if (listState.firstVisibleItemIndex != currentPageIndex && currentPageIndex in 0 until pageCount) {
                    listState.animateScrollToItem(currentPageIndex)
                }
            }
            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }.collect { idx ->
                    onPageVisible(idx)
                }
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = if (isEditMode) 170.dp else 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = !isEditMode || activeTool == EditorMainTool.HAND || activeTool == EditorMainTool.POINTER,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = zoomPan.x
                        translationY = zoomPan.y
                    }
            ) {
                itemsIndexed((0 until pageCount).toList(), key = { _, p -> "${doc.id}_p$p" }) { _, pIdx ->
                    InteractivePdfPageSurface(
                        file = file,
                        isImageFile = isImageFile,
                        pageIndex = pIdx,
                        pdfEngine = pdfEngine,
                        annotations = annotationsByPage[pIdx] ?: PageAnnotations(),
                        isEditMode = isEditMode,
                        activeTool = activeTool,
                        activeInkTool = activeInkTool,
                        activeTextMark = activeTextMark,
                        activeCommentKind = activeCommentKind,
                        strokeColor = strokeColor,
                        strokeWidth = strokeWidth,
                        strokeAlpha = strokeAlpha,
                        paperStyle = paperStyle,
                        showInkLayer = showInkLayer,
                        showAnnotationsLayer = showAnnotationsLayer,
                        showBackgroundLayer = showBackgroundLayer,
                        lockInkLayer = lockInkLayer,
                        stylusSensitivity = stylusSensitivity,
                        lassoSelection = lassoSelection,
                        nightMode = nightMode,
                        isScannedPdf = doc.scannedImagePdf,
                        onAddStroke = { pts -> onAddStroke(pIdx, pts) },
                        onEraseAt = { x, y, smart -> onEraseAt(pIdx, x, y, smart) },
                        onMoveItem = { id, dx, dy -> onMoveItem(pIdx, id, dx, dy) },
                        onSelectLassoRegion = { x1, y1, x2, y2 -> onSelectLassoRegion(pIdx, x1, y1, x2, y2) },
                        onBeginLassoMove = { onBeginLassoMove(pIdx) },
                        onMoveActiveLasso = onMoveActiveLasso,
                        onUpdateItem = { item -> onUpdateItem(pIdx, item) },
                        onDeleteItem = { id -> onDeleteItem(pIdx, id) },
                        onAddShapeOrMarkAt = { x, y, w, h -> onAddShapeOrMarkAt(pIdx, x, y, w, h) },
                        onAddCommentElement = { x, y, t, txt, url, sk, b -> onAddCommentElement(pIdx, x, y, t, txt, url, sk, b) }
                    )
                }
            }
        }
        PageViewMode.SINGLE -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = if (isEditMode) 142.dp else 12.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InteractivePdfPageSurface(
                    file = file,
                    isImageFile = isImageFile,
                    pageIndex = currentPageIndex,
                    pdfEngine = pdfEngine,
                    annotations = annotationsByPage[currentPageIndex] ?: PageAnnotations(),
                    isEditMode = isEditMode,
                    activeTool = activeTool,
                    activeInkTool = activeInkTool,
                    activeTextMark = activeTextMark,
                    activeCommentKind = activeCommentKind,
                    strokeColor = strokeColor,
                    strokeWidth = strokeWidth,
                    strokeAlpha = strokeAlpha,
                    paperStyle = paperStyle,
                    showInkLayer = showInkLayer,
                    showAnnotationsLayer = showAnnotationsLayer,
                    showBackgroundLayer = showBackgroundLayer,
                    lockInkLayer = lockInkLayer,
                    stylusSensitivity = stylusSensitivity,
                    lassoSelection = lassoSelection,
                    nightMode = nightMode,
                    isScannedPdf = doc.scannedImagePdf,
                    onAddStroke = { pts -> onAddStroke(currentPageIndex, pts) },
                    onEraseAt = { x, y, smart -> onEraseAt(currentPageIndex, x, y, smart) },
                    onMoveItem = { id, dx, dy -> onMoveItem(currentPageIndex, id, dx, dy) },
                    onSelectLassoRegion = { x1, y1, x2, y2 -> onSelectLassoRegion(currentPageIndex, x1, y1, x2, y2) },
                    onBeginLassoMove = { onBeginLassoMove(currentPageIndex) },
                    onMoveActiveLasso = onMoveActiveLasso,
                    onUpdateItem = { item -> onUpdateItem(currentPageIndex, item) },
                    onDeleteItem = { id -> onDeleteItem(currentPageIndex, id) },
                    onAddShapeOrMarkAt = { x, y, w, h -> onAddShapeOrMarkAt(currentPageIndex, x, y, w, h) },
                    onAddCommentElement = { x, y, t, txt, url, sk, b -> onAddCommentElement(currentPageIndex, x, y, t, txt, url, sk, b) },
                    modifier = Modifier.graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onPageVisible(currentPageIndex - 1) }, enabled = currentPageIndex > 0) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null)
                    }
                    Text("${currentPageIndex + 1} / $pageCount", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(onClick = { onPageVisible(currentPageIndex + 1) }, enabled = currentPageIndex < pageCount - 1) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                }
            }
        }
        PageViewMode.TWO_PAGE -> {
            val leftIdx = (currentPageIndex / 2) * 2
            val rightIdx = leftIdx + 1
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = if (isEditMode) 170.dp else 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InteractivePdfPageSurface(
                        file = file,
                        isImageFile = isImageFile,
                        pageIndex = leftIdx,
                        pdfEngine = pdfEngine,
                        annotations = annotationsByPage[leftIdx] ?: PageAnnotations(),
                        isEditMode = isEditMode,
                        activeTool = activeTool,
                        activeInkTool = activeInkTool,
                        activeTextMark = activeTextMark,
                        activeCommentKind = activeCommentKind,
                        strokeColor = strokeColor,
                        strokeWidth = strokeWidth,
                        strokeAlpha = strokeAlpha,
                        paperStyle = paperStyle,
                        showInkLayer = showInkLayer,
                        showAnnotationsLayer = showAnnotationsLayer,
                        showBackgroundLayer = showBackgroundLayer,
                        lockInkLayer = lockInkLayer,
                        stylusSensitivity = stylusSensitivity,
                        lassoSelection = lassoSelection,
                        nightMode = nightMode,
                        isScannedPdf = doc.scannedImagePdf,
                        onAddStroke = { pts -> onAddStroke(leftIdx, pts) },
                        onEraseAt = { x, y, smart -> onEraseAt(leftIdx, x, y, smart) },
                        onMoveItem = { id, dx, dy -> onMoveItem(leftIdx, id, dx, dy) },
                        onSelectLassoRegion = { x1, y1, x2, y2 -> onSelectLassoRegion(leftIdx, x1, y1, x2, y2) },
                        onBeginLassoMove = { onBeginLassoMove(leftIdx) },
                        onMoveActiveLasso = onMoveActiveLasso,
                        onUpdateItem = { item -> onUpdateItem(leftIdx, item) },
                        onDeleteItem = { id -> onDeleteItem(leftIdx, id) },
                        onAddShapeOrMarkAt = { x, y, w, h -> onAddShapeOrMarkAt(leftIdx, x, y, w, h) },
                        onAddCommentElement = { x, y, t, txt, url, sk, b -> onAddCommentElement(leftIdx, x, y, t, txt, url, sk, b) },
                        modifier = Modifier.weight(1f)
                    )
                    if (rightIdx < pageCount) {
                        InteractivePdfPageSurface(
                            file = file,
                            isImageFile = isImageFile,
                            pageIndex = rightIdx,
                            pdfEngine = pdfEngine,
                            annotations = annotationsByPage[rightIdx] ?: PageAnnotations(),
                            isEditMode = isEditMode,
                            activeTool = activeTool,
                            activeInkTool = activeInkTool,
                            activeTextMark = activeTextMark,
                            activeCommentKind = activeCommentKind,
                            strokeColor = strokeColor,
                            strokeWidth = strokeWidth,
                            strokeAlpha = strokeAlpha,
                            paperStyle = paperStyle,
                            showInkLayer = showInkLayer,
                            showAnnotationsLayer = showAnnotationsLayer,
                            showBackgroundLayer = showBackgroundLayer,
                            lockInkLayer = lockInkLayer,
                            stylusSensitivity = stylusSensitivity,
                            lassoSelection = lassoSelection,
                            nightMode = nightMode,
                            isScannedPdf = doc.scannedImagePdf,
                            onAddStroke = { pts -> onAddStroke(rightIdx, pts) },
                            onEraseAt = { x, y, smart -> onEraseAt(rightIdx, x, y, smart) },
                            onMoveItem = { id, dx, dy -> onMoveItem(rightIdx, id, dx, dy) },
                            onSelectLassoRegion = { x1, y1, x2, y2 -> onSelectLassoRegion(rightIdx, x1, y1, x2, y2) },
                            onBeginLassoMove = { onBeginLassoMove(rightIdx) },
                            onMoveActiveLasso = onMoveActiveLasso,
                            onUpdateItem = { item -> onUpdateItem(rightIdx, item) },
                            onDeleteItem = { id -> onDeleteItem(rightIdx, id) },
                            onAddShapeOrMarkAt = { x, y, w, h -> onAddShapeOrMarkAt(rightIdx, x, y, w, h) },
                            onAddCommentElement = { x, y, t, txt, url, sk, b -> onAddCommentElement(rightIdx, x, y, t, txt, url, sk, b) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onPageVisible((leftIdx - 2).coerceAtLeast(0)) }, enabled = leftIdx > 0) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null)
                    }
                    Text("${leftIdx + 1}-${rightIdx.coerceAtMost(pageCount - 1) + 1} / $pageCount")
                    OutlinedButton(onClick = { onPageVisible((leftIdx + 2).coerceAtMost(pageCount - 1)) }, enabled = rightIdx < pageCount - 1) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReflowableDocReaderViewport(
    doc: DocumentEntity,
    sections: List<com.example.engine.formats.EpubChapter>,
    currentIndex: Int,
    warning: String?,
    readerBackground: ReaderBackground,
    nightMode: Boolean,
    fontSizeSp: Float,
    brightness: Float,
    onSelectSection: (Int) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onBackgroundChange: (ReaderBackground) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onConvertToPdf: () -> Unit
) {
    val strings = LocalWaraqStrings.current
    val effectiveBg = if (nightMode) ReaderBackground.NIGHT_INK else readerBackground
    val (bgColor, textColor) = when (effectiveBg) {
        ReaderBackground.PAPER_WHITE -> Color(0xFFFFFFFF) to Color(0xFF181B22)
        ReaderBackground.WARM_SEPIA -> Color(0xFFF6EFE0) to Color(0xFF3E2F1C)
        ReaderBackground.SLATE_DARK -> Color(0xFF1E212B) to Color(0xFFF1F5F9)
        ReaderBackground.NIGHT_INK -> Color(0xFF0E1016) to Color(0xFFE2E8F0)
    }

    val section = sections.getOrNull(currentIndex)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(16.dp)
    ) {
        if (!warning.isNullOrBlank()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp)) {
                Text(warning, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReaderBackground.entries.forEach { bg ->
                FilterChip(
                    selected = readerBackground == bg,
                    onClick = { onBackgroundChange(bg) },
                    label = { Text(bg.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                )
            }
            OutlinedButton(onClick = { onFontSizeChange((fontSizeSp - 1f).coerceAtLeast(12f)) }) { Text("A-") }
            OutlinedButton(onClick = { onFontSizeChange((fontSizeSp + 1f).coerceAtMost(28f)) }) { Text("A+") }
            Button(onClick = onConvertToPdf) {
                Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.convertToPdf)
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            if (section != null) {
                if (section.title.isNotBlank()) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    text = section.plainText,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.6f).sp,
                    color = textColor
                )
            } else {
                Text(doc.title, color = textColor)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = { onSelectSection(currentIndex - 1) }, enabled = currentIndex > 0) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null)
            }
            Text(
                "${currentIndex + 1} / ${sections.size.coerceAtLeast(1)} • ${(brightness * 100).toInt()}%",
                color = textColor,
                style = MaterialTheme.typography.labelMedium
            )
            OutlinedButton(onClick = { onSelectSection(currentIndex + 1) }, enabled = currentIndex < sections.lastIndex) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
            }
        }
    }
}

@Composable
private fun EditorSubToolBar(
    activeTool: EditorMainTool,
    activeInkTool: InkToolType,
    activeShape: EditorShapeKind,
    activeTextMark: EditorTextMarkKind,
    activeCommentKind: EditorCommentKind,
    strokeColor: Long,
    strokeWidth: Float,
    strokeAlpha: Float,
    penColors: List<Long>,
    favoriteColors: List<Long>,
    paperStyle: PaperBackgroundStyle,
    onSelectInk: (InkToolType) -> Unit,
    onSelectShape: (EditorShapeKind) -> Unit,
    onSelectTextMark: (EditorTextMarkKind) -> Unit,
    onSelectCommentKind: (EditorCommentKind) -> Unit,
    onSelectColor: (Long) -> Unit,
    onToggleFavoriteColor: (Long) -> Unit,
    onSelectPaperStyle: (PaperBackgroundStyle) -> Unit,
    onWidthChange: (Float) -> Unit,
    onAlphaChange: (Float) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isFavColor = favoriteColors.contains(strokeColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (activeTool) {
            EditorMainTool.PEN -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tools = listOf(
                        InkToolType.INK_PEN to strings.penInk,
                        InkToolType.FREEHAND to strings.penFreehand,
                        InkToolType.PENCIL to strings.penPencil,
                        InkToolType.CRAYON to strings.penCrayon,
                        InkToolType.CALLIGRAPHY to (if (LocalWaraqLanguage.current.code == "ar") "خط" else "Calligraphy")
                    )
                    tools.forEach { (t, label) ->
                        FilterChip(
                            selected = activeInkTool == t,
                            onClick = { onSelectInk(t) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
            EditorMainTool.HIGHLIGHT -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val marks = listOf(
                        EditorTextMarkKind.TEXT_HIGHLIGHT to strings.toolHighlight,
                        EditorTextMarkKind.TEXT_UNDERLINE to strings.underline,
                        EditorTextMarkKind.TEXT_STRIKETHROUGH to strings.strikethrough,
                        EditorTextMarkKind.TEXT_SQUIGGLY to strings.squiggly
                    )
                    marks.forEach { (m, label) ->
                        FilterChip(
                            selected = activeTextMark == m,
                            onClick = { onSelectTextMark(m) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
            EditorMainTool.SHAPES -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val shapes = listOf(
                        EditorShapeKind.ARROW to strings.arrow,
                        EditorShapeKind.LINE to strings.line,
                        EditorShapeKind.RECTANGLE to strings.rectangle,
                        EditorShapeKind.OVAL to strings.circle,
                        EditorShapeKind.CHECK_MARK to strings.checkMark,
                        EditorShapeKind.CROSS_MARK to strings.crossMark,
                        EditorShapeKind.NUMBER_BADGE to strings.numberBadge
                    )
                    shapes.forEach { (s, label) ->
                        FilterChip(
                            selected = activeShape == s,
                            onClick = { onSelectShape(s) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
            EditorMainTool.ERASER, EditorMainTool.SMART_ERASER -> {
                Text(
                    text = if (LocalWaraqLanguage.current.code == "ar") "حجم الممحاة" else "Eraser size",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            EditorMainTool.COMMENTS -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val comments = listOf(
                        EditorCommentKind.STICKY_NOTE to strings.stickyNote,
                        EditorCommentKind.TEXT_BOX to strings.textBox,
                        EditorCommentKind.SIDE_COMMENT to strings.sideComment,
                        EditorCommentKind.EDUCATIONAL_STICKER to strings.sticker,
                        EditorCommentKind.DATE_STAMP to strings.dateStamp,
                        EditorCommentKind.CHECKBOX to strings.checkbox,
                        EditorCommentKind.HYPERLINK to strings.hyperlink,
                        EditorCommentKind.ORIGINAL_TEXT_EDIT to strings.editOriginalText
                    )
                    comments.forEach { (k, label) ->
                        FilterChip(
                            selected = activeCommentKind == k,
                            onClick = { onSelectCommentKind(k) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
            else -> Unit
        }

        // Live Stroke Preview + Standard Swatches + Save Favorite Color Star
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(64.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                val p = Path().apply {
                    moveTo(8f, size.height * 0.65f)
                    cubicTo(
                        size.width * 0.35f, size.height * 0.15f,
                        size.width * 0.65f, size.height * 0.85f,
                        size.width - 8f, size.height * 0.35f
                    )
                }
                drawPath(
                    path = p,
                    color = Color(strokeColor).copy(alpha = strokeAlpha),
                    style = Stroke(
                        width = (strokeWidth * 650f).coerceIn(2f, 16f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val allPalette = (penColors + favoriteColors).distinct()
                allPalette.forEach { argb ->
                    val selected = strokeColor == argb
                    Box(
                        modifier = Modifier
                            .size(if (selected) 28.dp else 22.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 2.5.dp else 0.8.dp,
                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { onSelectColor(argb) }
                    )
                }
            }

            IconButton(
                onClick = { onToggleFavoriteColor(strokeColor) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isFavColor) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = strings.saveColor,
                    tint = if (isFavColor) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Favorite Colors + Paper Style quick row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.favoriteColors,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            favoriteColors.forEach { fav ->
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(fav))
                        .border(
                            width = if (strokeColor == fav) 2.dp else 0.8.dp,
                            color = if (strokeColor == fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(fav) }
                )
            }
            Spacer(Modifier.width(6.dp))
            listOf(
                PaperBackgroundStyle.BLANK to strings.paperBlank,
                PaperBackgroundStyle.LINED to strings.paperLined,
                PaperBackgroundStyle.GRID to strings.paperGrid,
                PaperBackgroundStyle.DOTTED to strings.paperDotted
            ).forEach { (st, lbl) ->
                Surface(
                    onClick = { onSelectPaperStyle(st) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (paperStyle == st) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Thickness & Opacity Sliders with crisp labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${if (activeTool == EditorMainTool.ERASER || activeTool == EditorMainTool.SMART_ERASER) (if (LocalWaraqLanguage.current.code == "ar") "حجم الممحاة" else "Eraser size") else strings.thickness}: ${(strokeWidth * 1000).toInt()}px",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = strokeWidth,
                    onValueChange = onWidthChange,
                    valueRange = 0.002f..0.022f
                )
            }
            Column(modifier = Modifier.weight(0.9f)) {
                Text(
                    text = "${strings.opacity}: ${(strokeAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = strokeAlpha,
                    onValueChange = onAlphaChange,
                    valueRange = 0.25f..1.0f
                )
            }
        }
    }
}

@Composable
private fun ToolPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    inkDotColor: Color? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .width(68.dp)
            .border(
                width = if (selected) 1.5.dp else 0.7.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    modifier = Modifier.size(21.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (inkDotColor != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(inkDotColor)
                            .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WatermarkDialog(
    pageCount: Int,
    onDismiss: () -> Unit,
    onApply: (Int, Int, String, Long, Float, Float, Float, Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(0x55334455L) }
    var fontSize by remember { mutableFloatStateOf(34f) }
    var opacity by remember { mutableFloatStateOf(0.22f) }
    var rotation by remember { mutableFloatStateOf(-35f) }
    var tiled by remember { mutableStateOf(true) }
    var allPages by remember { mutableStateOf(true) }
    var fromPage by remember { mutableStateOf("1") }
    var toPage by remember { mutableStateOf(pageCount.toString()) }
    val colors = listOf(0x55334455L, 0x55D32F2FL, 0x552563EBL, 0x550D9488L, 0x55A855F7L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("العلامة المائية") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("النص") },
                    placeholder = { Text("مثال: AHMED") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = 3
                )
                Text("اللون", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colors.forEach { c ->
                        Surface(
                            onClick = { color = c },
                            shape = CircleShape,
                            color = Color(c),
                            modifier = Modifier.size(30.dp).border(
                                if (color == c) 2.dp else 0.dp,
                                MaterialTheme.colorScheme.primary,
                                CircleShape
                            )
                        ) {}
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(104.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (tiled && text.isNotBlank()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                repeat(3) {
                                    Text(
                                        text = "$text   $text",
                                        color = Color(color).copy(alpha = opacity),
                                        fontSize = (fontSize * 0.42f).coerceIn(8f, 24f).let { it.sp },
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = text.ifBlank { "AHMED" },
                                color = Color(color).copy(alpha = opacity),
                                fontSize = fontSize.coerceIn(12f, 42f).sp,
                                modifier = Modifier.graphicsLayer(rotationZ = rotation)
                            )
                        }
                    }
                }
                Text("حجم الخط: ${fontSize.toInt()}")
                androidx.compose.material3.Slider(
                    value = fontSize, onValueChange = { fontSize = it }, valueRange = 12f..90f
                )
                Text("الشفافية: ${(opacity * 100).toInt()}%")
                androidx.compose.material3.Slider(
                    value = opacity, onValueChange = { opacity = it }, valueRange = 0.04f..0.8f
                )
                Text("زاوية الميلان: ${rotation.toInt()}°")
                androidx.compose.material3.Slider(
                    value = rotation, onValueChange = { rotation = it }, valueRange = -90f..90f
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = tiled, onCheckedChange = { tiled = it })
                    Text("تكرار العلامة داخل الصفحة")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = allPages, onCheckedChange = { allPages = it })
                    Text("تطبيق على كل الصفحات")
                }
                if (!allPages) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.OutlinedTextField(
                            value = fromPage, onValueChange = { fromPage = it.filter(Char::isDigit).take(4) },
                            label = { Text("من صفحة") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = toPage, onValueChange = { toPage = it.filter(Char::isDigit).take(4) },
                            label = { Text("إلى صفحة") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                }
                Text("ستظهر العلامة فوق محتوى الصفحات عند تصدير PDF.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank() && (allPages ||
                    ((fromPage.toIntOrNull() ?: 0) in 1..pageCount &&
                     (toPage.toIntOrNull() ?: 0) in (fromPage.toIntOrNull() ?: 1)..pageCount)),
                onClick = {
                    val from = if (allPages) 1 else fromPage.toInt()
                    val to = if (allPages) pageCount else toPage.toInt()
                    onApply(from - 1, to - 1, text.trim(), color, fontSize, opacity, rotation, tiled)
                }
            ) { Text("تطبيق") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

