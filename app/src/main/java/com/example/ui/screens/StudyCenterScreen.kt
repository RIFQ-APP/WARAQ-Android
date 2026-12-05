package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BookmarkEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.StudyNoteEntity
import com.example.engine.audio.VoiceNoteRecorder
import com.example.ui.components.WaraqIconBadge
import com.example.ui.components.WaraqVectors
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.launch

@Composable
fun StudyCenterScreen(
    viewModel: WorkspaceViewModel,
    documents: List<DocumentEntity>,
    flashcards: List<FlashcardEntity>,
    studyNotes: List<StudyNoteEntity>,
    bookmarks: List<BookmarkEntity>,
    onOpenDocumentAtPage: (DocumentEntity, Int) -> Unit,
    onOpenDualReader: (DocumentEntity, DocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val recorder = remember { VoiceNoteRecorder(context, viewModel.repository.audioDir) }
    var playingId by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        onDispose { recorder.release() }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDualPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.studyCenter,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isAr) "البطاقات التعليمية، الملخصات، الملاحظات الصوتية والقراءة المقسمة"
                    else "Flashcards, chapter notes, voice memos, and split-screen study",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { showDualPicker = true },
                enabled = documents.size >= 2,
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier.testTag("launch_dual_reader_btn")
            ) {
                Icon(WaraqVectors.DualPages, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.splitDualReader, maxLines = 1)
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tabs = listOf(
                "${strings.flashcards} (${flashcards.size})",
                "${strings.studyCenter} (${studyNotes.size})",
                "${strings.bookmarks} (${bookmarks.size})",
                "${strings.readingProgress} (${documents.size})"
            )
            tabs.forEachIndexed { idx, label ->
                item {
                    val selected = selectedTab == idx
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = if (selected) 2.dp else 0.dp,
                        modifier = Modifier
                            .clickable { selectedTab = idx }
                            .testTag("study_tab_$idx")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (selectedTab) {
            0 -> FlashcardDeckSection(
                flashcards = flashcards,
                documents = documents,
                onReview = { card, delta ->
                    scope.launch { viewModel.repository.updateFlashcardMastery(card, delta) }
                },
                onOpenDoc = { doc, page -> onOpenDocumentAtPage(doc, page) }
            )
            1 -> StudyNotesSection(
                notes = studyNotes,
                documents = documents,
                playingId = playingId,
                onPlayToggle = { note ->
                    val path = note.audioPath ?: return@StudyNotesSection
                    if (playingId == note.id) {
                        recorder.stopPlayback()
                        playingId = null
                    } else {
                        playingId = note.id
                        recorder.playAudio(path) { playingId = null }
                    }
                },
                onDelete = { id -> scope.launch { viewModel.repository.deleteStudyNote(id) } },
                onOpenDoc = onOpenDocumentAtPage
            )
            2 -> BookmarksSection(
                bookmarks = bookmarks,
                documents = documents,
                onDelete = { id -> scope.launch { viewModel.repository.deleteBookmark(id) } },
                onOpenDoc = onOpenDocumentAtPage
            )
            else -> ReadingProgressSection(
                documents = documents,
                onOpenDoc = { onOpenDocumentAtPage(it, it.lastReadPage) }
            )
        }
    }

    if (showDualPicker && documents.size >= 2) {
        DualReaderPickerDialog(
            documents = documents,
            onDismiss = { showDualPicker = false },
            onStart = { left, right ->
                showDualPicker = false
                onOpenDualReader(left, right)
            }
        )
    }
}

@Composable
private fun FlashcardDeckSection(
    flashcards: List<FlashcardEntity>,
    documents: List<DocumentEntity>,
    onReview: (FlashcardEntity, Int) -> Unit,
    onOpenDoc: (DocumentEntity, Int) -> Unit
) {
    val isAr = LocalWaraqLanguage.current.code == "ar"
    if (flashcards.isEmpty()) {
        EmptyStudyCard(
            icon = Icons.Rounded.Style,
            title = if (isAr) "لا توجد بطاقات تعليمية بعد" else "No Flashcards Yet",
            subtitle = if (isAr) "افتح أي مستند واستخدم المساعد الذكي أو لوحة الدراسة لإنشاء بطاقات مراجعة."
            else "Open any document and use Study Panel or AI Flashcards to build your deck."
        )
        return
    }

    var currentIdx by remember(flashcards.size) { mutableIntStateOf(0) }
    var flipped by remember(currentIdx) { mutableStateOf(false) }
    val safeIdx = currentIdx.coerceIn(0, flashcards.lastIndex)
    val card = flashcards[safeIdx]
    val doc = documents.firstOrNull { it.id == card.documentId }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = if (flipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { flipped = !flipped }
                    .testTag("flashcard_interactive_card")
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (flipped) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${safeIdx + 1} / ${flashcards.size} • ${if (flipped) (if (isAr) "الإجابة" else "Answer") else (if (isAr) "السؤال" else "Prompt")}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (flipped) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isAr) "اضغط للقلب" else "Tap to flip",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = if (flipped) card.back else card.front,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (doc != null) {
                            TextButton(onClick = { onOpenDoc(doc, card.pageIndex) }) {
                                Text("${doc.title.take(22)} • P.${card.pageIndex + 1}")
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (level in 1..5) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (level <= card.masteryLevel) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                                        )
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${card.masteryLevel}/5",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                onReview(card, -1)
                                flipped = false
                                currentIdx = (safeIdx + 1) % flashcards.size
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "تحتاج مراجعة" else "Practice")
                        }
                        Button(
                            onClick = {
                                onReview(card, +1)
                                flipped = false
                                currentIdx = (safeIdx + 1) % flashcards.size
                            },
                            shape = CircleShape,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "أتقنتها" else "Mastered")
                        }
                    }
                }
            }
        }

        items(flashcards, key = { it.id }) { item ->
            val parentDoc = documents.firstOrNull { it.id == item.documentId }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        currentIdx = flashcards.indexOf(item).coerceAtLeast(0)
                        flipped = false
                    }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(item.front, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(item.back, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (parentDoc != null) {
                        Spacer(Modifier.height(4.dp))
                        Text("${parentDoc.title} • P.${item.pageIndex + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyNotesSection(
    notes: List<StudyNoteEntity>,
    documents: List<DocumentEntity>,
    playingId: String?,
    onPlayToggle: (StudyNoteEntity) -> Unit,
    onDelete: (String) -> Unit,
    onOpenDoc: (DocumentEntity, Int) -> Unit
) {
    val isAr = LocalWaraqLanguage.current.code == "ar"
    if (notes.isEmpty()) {
        EmptyStudyCard(
            icon = Icons.Rounded.School,
            title = if (isAr) "لا توجد ملاحظات أو ملخصات" else "No Study Notes Yet",
            subtitle = if (isAr) "أضف ملخصات الصفحات أو التعريفات والقوانين أو الملاحظات الصوتية من داخل أي مستند."
            else "Add page summaries, formulas, or voice memos inside any document."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(notes, key = { it.id }) { note ->
            val doc = documents.firstOrNull { it.id == note.documentId }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = note.noteType,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Row {
                            if (!note.audioPath.isNullOrBlank()) {
                                IconButton(onClick = { onPlayToggle(note) }) {
                                    Icon(
                                        imageVector = if (playingId == note.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play voice note",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            IconButton(onClick = { onDelete(note.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(note.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!note.audioPath.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(4.dp))
                            Text("${(note.audioDurationMs / 1000).coerceAtLeast(1)}s • P.${note.pageIndex + 1}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (doc != null) {
                        TextButton(onClick = { onOpenDoc(doc, note.pageIndex) }) {
                            Text("${doc.title} • P.${note.pageIndex + 1}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarksSection(
    bookmarks: List<BookmarkEntity>,
    documents: List<DocumentEntity>,
    onDelete: (String) -> Unit,
    onOpenDoc: (DocumentEntity, Int) -> Unit
) {
    val isAr = LocalWaraqLanguage.current.code == "ar"
    if (bookmarks.isEmpty()) {
        EmptyStudyCard(
            icon = Icons.Rounded.Bookmark,
            title = if (isAr) "لا توجد إشارات مرجعية" else "No Bookmarks Yet",
            subtitle = if (isAr) "احفظ الصفحات المهمة للرجوع السريع من شريط المحرر."
            else "Bookmark important pages inside the editor for instant jump access."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(bookmarks, key = { it.id }) { bm ->
            val doc = documents.firstOrNull { it.id == bm.documentId }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = doc != null) {
                        if (doc != null) onOpenDoc(doc, bm.pageIndex)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WaraqIconBadge(
                        icon = Icons.Rounded.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        size = 42.dp,
                        iconSize = 21.dp,
                        cornerRadius = 13.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bm.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${doc?.title ?: "Document"} • P.${bm.pageIndex + 1}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDelete(bm.id) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingProgressSection(
    documents: List<DocumentEntity>,
    onOpenDoc: (DocumentEntity) -> Unit
) {
    val isAr = LocalWaraqLanguage.current.code == "ar"
    if (documents.isEmpty()) {
        EmptyStudyCard(
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            title = if (isAr) "لا توجد مستندات بعد" else "No Documents Tracked",
            subtitle = if (isAr) "ابدأ بفتح ملف من الشاشة الرئيسية." else "Open any document from Home to track your reading progress."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(documents, key = { it.id }) { doc ->
            val pct = if (doc.pageCount > 0) ((doc.lastReadPage + 1).toFloat() / doc.pageCount).coerceIn(0f, 1f) else 0f
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDoc(doc) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(doc.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text("${(pct * 100).toInt()}% (${doc.lastReadPage + 1}/${doc.pageCount})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStudyCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            WaraqIconBadge(
                icon = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                size = 64.dp,
                iconSize = 32.dp,
                cornerRadius = 20.dp
            )
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DualReaderPickerDialog(
    documents: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onStart: (DocumentEntity, DocumentEntity) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    var leftDoc by remember { mutableStateOf(documents.first()) }
    var rightDoc by remember { mutableStateOf(documents.getOrElse(1) { documents.first() }) }
    var expandLeft by remember { mutableStateOf(false) }
    var expandRight by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.splitDualReader) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (isAr) "المستند الأول:" else "Primary Document:", style = MaterialTheme.typography.labelMedium)
                Box {
                    OutlinedButton(onClick = { expandLeft = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(leftDoc.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = expandLeft, onDismissRequest = { expandLeft = false }) {
                        documents.forEach { d ->
                            DropdownMenuItem(text = { Text(d.title) }, onClick = { leftDoc = d; expandLeft = false })
                        }
                    }
                }
                HorizontalDivider()
                Text(if (isAr) "المستند الثاني:" else "Secondary Document:", style = MaterialTheme.typography.labelMedium)
                Box {
                    OutlinedButton(onClick = { expandRight = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(rightDoc.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = expandRight, onDismissRequest = { expandRight = false }) {
                        documents.forEach { d ->
                            DropdownMenuItem(text = { Text(d.title) }, onClick = { rightDoc = d; expandRight = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onStart(leftDoc, rightDoc) }) { Text(strings.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
