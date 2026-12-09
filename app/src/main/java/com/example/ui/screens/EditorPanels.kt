package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.annotations.PageAnnotations
import com.example.data.local.BookmarkEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.PageTextCacheEntity
import com.example.data.local.StudyNoteEntity
import com.example.data.local.StudyNoteType
import com.example.engine.ai.GeneratedMcqQuestion
import com.example.engine.formats.EpubChapter
import com.example.engine.pdf.PagePaperSize
import com.example.engine.pdf.PdfOutlineNode
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.EditorViewModel
import java.io.File
import java.text.DateFormat
import java.util.Date

enum class EditorPanelTab {
    PAGES, OUTLINE, SEARCH_HISTORY, STUDY_AUDIO, AI_ASSISTANT
}

@Composable
fun EditorSidePanelContent(
    panelTab: EditorPanelTab,
    viewModel: EditorViewModel,
    doc: DocumentEntity,
    currentPageIndex: Int,
    annotationsByPage: Map<Int, PageAnnotations>,
    outlineNodes: List<PdfOutlineNode>,
    parsedSections: List<EpubChapter>,
    bookmarks: List<BookmarkEntity>,
    studyNotes: List<StudyNoteEntity>,
    flashcards: List<FlashcardEntity>,
    versions: List<DocumentVersionEntity>,
    searchResults: List<PageTextCacheEntity>,
    currentPageText: String,
    aiState: AiUiState,
    mcqQuestions: List<GeneratedMcqQuestion>,
    aiEnabled: Boolean,
    isRecordingVoice: Boolean,
    playingAudioId: String?,
    onJumpToPage: (Int) -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalWaraqStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when (panelTab) {
                    EditorPanelTab.PAGES -> strings.pagesManager
                    EditorPanelTab.OUTLINE -> "${strings.outlineToc} & ${strings.bookmarks}"
                    EditorPanelTab.SEARCH_HISTORY -> "${strings.searchInDoc} & ${strings.versionHistory}"
                    EditorPanelTab.STUDY_AUDIO -> "${strings.studyCenter} & ${strings.voiceNotes}"
                    EditorPanelTab.AI_ASSISTANT -> strings.aiAssistant
                },
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = onClosePanel) {
                Icon(Icons.Filled.Close, contentDescription = strings.close)
            }
        }
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))

        when (panelTab) {
            EditorPanelTab.PAGES -> PagesManagerPanel(
                viewModel = viewModel,
                doc = doc,
                currentPageIndex = currentPageIndex,
                onJumpToPage = onJumpToPage
            )
            EditorPanelTab.OUTLINE -> OutlineBookmarksAnnotationsPanel(
                outlineNodes = outlineNodes,
                parsedSections = parsedSections,
                bookmarks = bookmarks,
                annotationsByPage = annotationsByPage,
                onJumpToPage = onJumpToPage,
                onDeleteBookmark = viewModel::deleteBookmark,
                onDeleteAnnotationItem = viewModel::deleteItem
            )
            EditorPanelTab.SEARCH_HISTORY -> SearchAndHistoryPanel(
                viewModel = viewModel,
                searchResults = searchResults,
                versions = versions,
                onJumpToPage = onJumpToPage
            )
            EditorPanelTab.STUDY_AUDIO -> StudyAndVoicePanel(
                viewModel = viewModel,
                currentPageIndex = currentPageIndex,
                currentPageText = currentPageText,
                studyNotes = studyNotes,
                flashcards = flashcards,
                isRecordingVoice = isRecordingVoice,
                playingAudioId = playingAudioId,
                onJumpToPage = onJumpToPage
            )
            EditorPanelTab.AI_ASSISTANT -> AiAssistantPanel(
                viewModel = viewModel,
                aiEnabled = aiEnabled,
                aiState = aiState,
                mcqQuestions = mcqQuestions,
                onJumpToPage = onJumpToPage
            )
        }
    }
}

@Composable
private fun PagesManagerPanel(
    viewModel: EditorViewModel,
    doc: DocumentEntity,
    currentPageIndex: Int,
    onJumpToPage: (Int) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val selectedForExtract = remember { mutableStateListOf<Int>() }
    var paperSize by remember { mutableStateOf(PagePaperSize.A4) }
    var pagePendingDelete by remember { mutableIntStateOf(-1) }

    val insertPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.insertPdfAtCurrent(uri)
    }
    val replacePageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.replaceCurrentPageWithPdf(uri)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (doc.extension == "pdf") {
            // Actions bar for current page
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = { viewModel.addBlankPage(currentPageIndex, paperSize) },
                    label = { Text(strings.addBlankPage) },
                    leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { viewModel.rotatePage(currentPageIndex) },
                    label = { Text(strings.rotatePage) },
                    leadingIcon = { Icon(Icons.Filled.RotateRight, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { viewModel.duplicatePage(currentPageIndex) },
                    label = { Text(strings.duplicatePage) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp)) }
                )
                if (doc.pageCount > 1) {
                    AssistChip(
                        onClick = { pagePendingDelete = currentPageIndex },
                        label = { Text(strings.deletePage) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, Modifier.size(16.dp)) }
                    )
                }
                AssistChip(
                    onClick = { insertPdfLauncher.launch(arrayOf("application/pdf")) },
                    label = { Text(strings.insertPdf) }
                )
                AssistChip(
                    onClick = { replacePageLauncher.launch(arrayOf("application/pdf")) },
                    label = { Text(strings.replacePage) },
                    leadingIcon = { Icon(Icons.Filled.FindReplace, null, Modifier.size(16.dp)) }
                )
            }

            // Resize & paper size selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PagePaperSize.entries.forEach { sz ->
                    FilterChip(
                        selected = paperSize == sz,
                        onClick = { paperSize = sz },
                        label = { Text(sz.name) }
                    )
                }
                OutlinedButton(onClick = { viewModel.resizeAllPages(paperSize) }) {
                    Text(strings.resizePages)
                }
            }

            if (selectedForExtract.isNotEmpty()) {
                Button(
                    onClick = {
                        viewModel.extractPagesToNewDoc(selectedForExtract.toList(), "${doc.title.substringBeforeLast('.')}_ext")
                        selectedForExtract.clear()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("${strings.extractPages} (${selectedForExtract.size})")
                }
            }
        }

        // Thumbnails / Pages grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(max = 420.dp)
        ) {
            items((0 until doc.pageCount).toList()) { idx ->
                var thumb by remember(doc.filePath, doc.modifiedAt, idx) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(doc.filePath, doc.modifiedAt, idx) {
                    if (doc.extension == "pdf") {
                        thumb = viewModel.pdfEngine.renderPageBitmap(File(doc.filePath), idx, 220, isThumbnail = true)
                    }
                }
                val isSelectedExtract = selectedForExtract.contains(idx)
                Card(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .border(
                            width = if (idx == currentPageIndex) 2.5.dp else 1.dp,
                            color = if (idx == currentPageIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onJumpToPage(idx) }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            thumb?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } ?: Text("${idx + 1}", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${if (isAr) "صفحة" else "Page"} ${idx + 1}", style = MaterialTheme.typography.labelSmall)
                        if (doc.extension == "pdf") {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (idx > 0) {
                                    IconButton(
                                        onClick = { viewModel.movePageOrder(idx, idx - 1) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(14.dp))
                                    }
                                }
                                if (idx < doc.pageCount - 1) {
                                    IconButton(
                                        onClick = { viewModel.movePageOrder(idx, idx + 1) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(14.dp))
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        if (isSelectedExtract) selectedForExtract.remove(idx)
                                        else selectedForExtract.add(idx)
                                    }
                                ) {
                                    Text(if (isSelectedExtract) "✓" else "Ext", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pagePendingDelete >= 0) {
        AlertDialog(
            onDismissRequest = { pagePendingDelete = -1 },
            title = { Text(strings.deletePage) },
            text = {
                Text(
                    if (isAr) "هل تريد حذف الصفحة رقم ${pagePendingDelete + 1}؟ لا يمكن التراجع عن هذا الإجراء." 
                    else "Delete page ${pagePendingDelete + 1}? This action cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePage(pagePendingDelete)
                    pagePendingDelete = -1
                }) { Text(strings.deletePage) }
            },
            dismissButton = {
                TextButton(onClick = { pagePendingDelete = -1 }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun OutlineBookmarksAnnotationsPanel(
    outlineNodes: List<PdfOutlineNode>,
    parsedSections: List<EpubChapter>,
    bookmarks: List<BookmarkEntity>,
    annotationsByPage: Map<Int, PageAnnotations>,
    onJumpToPage: (Int) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDeleteAnnotationItem: (Int, String) -> Unit
) {
    val strings = LocalWaraqStrings.current
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.heightIn(max = 460.dp)
    ) {
        item { Text(strings.outlineToc, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
        if (outlineNodes.isNotEmpty()) {
            items(outlineNodes) { node ->
                TextButton(
                    onClick = { onJumpToPage(node.pageIndex) },
                    modifier = Modifier.padding(start = (node.level * 12).dp)
                ) {
                    Text("${node.title}  (P.${node.pageIndex + 1})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else if (parsedSections.isNotEmpty()) {
            items(parsedSections) { ch ->
                TextButton(onClick = { onJumpToPage(ch.index) }) {
                    Text("${ch.title}  (Sec.${ch.index + 1})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("${strings.bookmarks} (${bookmarks.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        items(bookmarks, key = { it.id }) { bm ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onJumpToPage(bm.pageIndex) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Bookmark, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${bm.label} • P.${bm.pageIndex + 1}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                    Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(strings.annotationsList, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        annotationsByPage.toSortedMap().forEach { (pageIdx, pageAnns) ->
            if (pageAnns.strokes.isNotEmpty()) {
                item(key = "strokes_$pageIdx") {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJumpToPage(pageIdx) }
                    ) {
                        Text(
                            "P.${pageIdx + 1}: ${pageAnns.strokes.size} ink strokes",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
            items(pageAnns.items, key = { "ann_${pageIdx}_${it.id}" }) { item ->
                Card(
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJumpToPage(pageIdx) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("P.${pageIdx + 1} • ${item.type.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            if (item.text.isNotBlank()) {
                                Text(item.text, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        IconButton(onClick = { onDeleteAnnotationItem(pageIdx, item.id) }) {
                            Icon(Icons.Filled.Delete, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAndHistoryPanel(
    viewModel: EditorViewModel,
    searchResults: List<PageTextCacheEntity>,
    versions: List<DocumentVersionEntity>,
    onJumpToPage: (Int) -> Unit
) {
    val strings = LocalWaraqStrings.current
    var query by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 460.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    viewModel.searchInDocument(it)
                },
                placeholder = { Text(strings.searchInDoc) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { viewModel.saveAllNow() }) {
                Icon(Icons.Filled.Save, null, modifier = Modifier.size(16.dp))
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (searchResults.isNotEmpty()) {
                item { Text("Matches (${searchResults.size})", style = MaterialTheme.typography.labelMedium) }
                items(searchResults, key = { "${it.documentId}_${it.pageIndex}" }) { hit ->
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJumpToPage(hit.pageIndex) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("P.${hit.pageIndex + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(hit.textContent.take(180), style = MaterialTheme.typography.bodySmall, maxLines = 3)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.History, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.versionHistory} (${versions.size})", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(versions, key = { it.id }) { v ->
                Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(v.createdAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { viewModel.restoreVersion(v) }) {
                            Icon(Icons.Filled.Restore, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.restoreVersion)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyAndVoicePanel(
    viewModel: EditorViewModel,
    currentPageIndex: Int,
    currentPageText: String,
    studyNotes: List<StudyNoteEntity>,
    flashcards: List<FlashcardEntity>,
    isRecordingVoice: Boolean,
    playingAudioId: String?,
    onJumpToPage: (Int) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val panelMaxHeight = if (configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) 280.dp else 480.dp

    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var noteType by remember { mutableStateOf(StudyNoteType.SUMMARY) }

    var cardFront by remember { mutableStateOf("") }
    var cardBack by remember { mutableStateOf("") }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceNoteRecording()
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.heightIn(max = panelMaxHeight)
    ) {
        item {
            // Voice recording control
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${strings.voiceNotes} • P.${currentPageIndex + 1}", style = MaterialTheme.typography.labelLarge)
                    if (isRecordingVoice) {
                        Button(onClick = { viewModel.stopAndSaveVoiceNote(noteTitle) }) {
                            Icon(Icons.Filled.Stop, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.stopRecording)
                        }
                    } else {
                        Button(onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (granted) viewModel.startVoiceNoteRecording()
                            else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }) {
                            Icon(Icons.Filled.Mic, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.recordVoiceNote)
                        }
                    }
                }
            }
        }

        if (currentPageText.isNotBlank()) {
            item {
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(if (isAr) "نص الصفحة المستخرج (قابل للنسخ):" else "Extracted Page Text:", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(currentPageText.take(400), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isAr) "إضافة ملخص / تعريف / قانون" else "Add Summary / Definition / Formula", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudyNoteType.entries.forEach { t ->
                            FilterChip(selected = noteType == t, onClick = { noteType = t }, label = { Text(t.name) })
                        }
                    }
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        placeholder = { Text(if (isAr) "عنوان الملاحظة أو الفصل" else "Note or chapter title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteContent,
                        onValueChange = { noteContent = it },
                        placeholder = { Text(if (isAr) "اكتب الملخص أو القانون..." else "Write summary, formula, or definition...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (noteContent.isNotBlank()) {
                                viewModel.addStudyNote(noteTitle, noteContent, noteType)
                                noteTitle = ""
                                noteContent = ""
                            }
                        },
                        enabled = noteContent.isNotBlank()
                    ) { Text(strings.save) }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${strings.flashcards} (${flashcards.size})", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = cardFront,
                        onValueChange = { cardFront = it },
                        placeholder = { Text(if (isAr) "الوجه الأمامي (السؤال)" else "Front (Question)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cardBack,
                        onValueChange = { cardBack = it },
                        placeholder = { Text(if (isAr) "الوجه الخلفي (الإجابة)" else "Back (Answer)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            if (cardFront.isNotBlank() && cardBack.isNotBlank()) {
                                viewModel.addFlashcard(cardFront, cardBack)
                                cardFront = ""
                                cardBack = ""
                            }
                        },
                        enabled = cardFront.isNotBlank() && cardBack.isNotBlank()
                    ) { Text("+ ${strings.flashcards}") }
                }
            }
        }

        items(studyNotes, key = { it.id }) { note ->
            Card(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onJumpToPage(note.pageIndex) }
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${note.noteType} • P.${note.pageIndex + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(note.title, style = MaterialTheme.typography.titleSmall)
                        Text(note.content, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!note.audioPath.isNullOrBlank()) {
                        IconButton(onClick = { viewModel.togglePlayVoiceNote(note) }) {
                            Icon(if (playingAudioId == note.id) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
                        }
                    }
                    IconButton(onClick = { viewModel.deleteStudyNote(note.id) }) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AiAssistantPanel(
    viewModel: EditorViewModel,
    aiEnabled: Boolean,
    aiState: AiUiState,
    mcqQuestions: List<GeneratedMcqQuestion>,
    onJumpToPage: (Int) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    var prompt by remember { mutableStateOf("") }
    var currentPageOnly by remember { mutableStateOf(true) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .heightIn(max = 500.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (!aiEnabled) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                Text(strings.aiDisabledNotice, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
            return@Column
        }

        Text(strings.aiSourceDisclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = currentPageOnly,
                onClick = { currentPageOnly = true },
                label = { Text(if (isAr) "الصفحة الحالية فقط" else "Current Page") }
            )
            FilterChip(
                selected = !currentPageOnly,
                onClick = { currentPageOnly = false },
                label = { Text(if (isAr) "المستند بالكامل" else "Full Document") }
            )
        }

        // Quick AI & OCR action chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssistChip(onClick = { viewModel.runAiAction("Summarize the main points concisely.", currentPageOnly) }, label = { Text(if (currentPageOnly) strings.aiSummarizePage else strings.aiSummarizeDoc) })
            AssistChip(onClick = { viewModel.runAiAction("Explain the concepts in simple academic terms.", currentPageOnly) }, label = { Text(strings.aiExplainText) })
            AssistChip(onClick = { viewModel.runAiAction("Simplify the text for quick revision.", currentPageOnly) }, label = { Text(strings.aiSimplifyText) })
            AssistChip(onClick = { viewModel.runAiAction("Translate Arabic to English or English to Arabic faithfully.", currentPageOnly) }, label = { Text(strings.aiTranslateArEn) })
            AssistChip(onClick = { viewModel.runAiAction("Extract key ideas as bullet points with page numbers.", currentPageOnly) }, label = { Text(strings.aiExtractKeyIdeas) })
            AssistChip(onClick = { viewModel.runAiAction("Extract all key terms, definitions, and formulas.", currentPageOnly) }, label = { Text(strings.aiExtractTerms) })
            AssistChip(onClick = { viewModel.runAiAction("Convert any tabular data into a clean structured Markdown table.", currentPageOnly) }, label = { Text(strings.aiConvertTable) })
            AssistChip(onClick = { viewModel.generateAiFlashcards(currentPageOnly) }, label = { Text(strings.aiGenerateFlashcards) })
            AssistChip(onClick = { viewModel.generateAiMcqQuiz(currentPageOnly) }, label = { Text(strings.aiGenerateQuestions) })
            AssistChip(onClick = { viewModel.runOcrOnCurrentPage(useCloudArabic = false) }, label = { Text("OCR (Offline EN)") })
            AssistChip(onClick = { viewModel.runOcrOnCurrentPage(useCloudArabic = true) }, label = { Text(if (isAr) "استخراج الكتابة اليدوية" else "Handwriting OCR") })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text(strings.aiAskPlaceholder) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = {
                    if (prompt.isNotBlank()) {
                        viewModel.runAiAction(prompt, currentPageOnly)
                        prompt = ""
                    }
                },
                modifier = Modifier.testTag("ai_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.aiAssistant)
            }
        }

        when (aiState) {
            AiUiState.Idle -> Unit
            AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(strings.loading)
            }
            is AiUiState.Streaming -> {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(aiState.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AiUiState.Success -> {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(aiState.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                }
            }
            is AiUiState.Error -> {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(aiState.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }
        }

        if (mcqQuestions.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(strings.mcqQuiz, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            mcqQuestions.forEachIndexed { qIdx, q ->
                var chosen by remember(q.question) { mutableIntStateOf(-1) }
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${qIdx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        q.options.forEachIndexed { oIdx, opt ->
                            val selected = chosen == oIdx
                            val isCorrect = oIdx == q.correctIndex
                            val bg = when {
                                chosen == -1 -> MaterialTheme.colorScheme.surfaceVariant
                                isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                selected -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { chosen = oIdx }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(opt, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    if (chosen != -1 && isCorrect) {
                                        Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        if (chosen != -1) {
                            Text(
                                text = "${q.explanation} • [P.${q.pageNumber}]",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.clickable { onJumpToPage((q.pageNumber - 1).coerceAtLeast(0)) }
                            )
                        }
                    }
                }
            }
        }
    }
}
