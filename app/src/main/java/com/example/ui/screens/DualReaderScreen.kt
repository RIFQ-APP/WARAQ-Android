package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DocumentEntity
import com.example.engine.formats.DocumentFormatEngine
import com.example.engine.formats.EpubChapter
import com.example.engine.pdf.PdfEngine
import com.example.ui.theme.LocalWaraqStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DualReaderScreen(
    allDocuments: List<DocumentEntity>,
    initialLeftDoc: DocumentEntity,
    initialRightDoc: DocumentEntity,
    pdfEngine: PdfEngine,
    formatEngine: DocumentFormatEngine,
    isWideScreen: Boolean,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val strings = LocalWaraqStrings.current
    var leftDoc by remember { mutableStateOf(initialLeftDoc) }
    var rightDoc by remember { mutableStateOf(initialRightDoc) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.splitDualReader) },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("dual_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        }
    ) { innerPadding ->
        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DualDocumentPane(
                    doc = leftDoc,
                    allDocuments = allDocuments,
                    pdfEngine = pdfEngine,
                    formatEngine = formatEngine,
                    onSelectDoc = { leftDoc = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                DualDocumentPane(
                    doc = rightDoc,
                    allDocuments = allDocuments,
                    pdfEngine = pdfEngine,
                    formatEngine = formatEngine,
                    onSelectDoc = { rightDoc = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DualDocumentPane(
                    doc = leftDoc,
                    allDocuments = allDocuments,
                    pdfEngine = pdfEngine,
                    formatEngine = formatEngine,
                    onSelectDoc = { leftDoc = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                DualDocumentPane(
                    doc = rightDoc,
                    allDocuments = allDocuments,
                    pdfEngine = pdfEngine,
                    formatEngine = formatEngine,
                    onSelectDoc = { rightDoc = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DualDocumentPane(
    doc: DocumentEntity,
    allDocuments: List<DocumentEntity>,
    pdfEngine: PdfEngine,
    formatEngine: DocumentFormatEngine,
    onSelectDoc: (DocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var pageIdx by remember(doc.id) { mutableIntStateOf(doc.lastReadPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))) }
    var docMenu by remember { mutableStateOf(false) }
    var bmp by remember(doc.id, pageIdx) { mutableStateOf<Bitmap?>(null) }
    var textSections by remember(doc.id) { mutableStateOf<List<EpubChapter>>(emptyList()) }
    var isLoading by remember(doc.id, pageIdx) { mutableStateOf(true) }

    LaunchedEffect(doc.id, pageIdx) {
        isLoading = true
        val file = File(doc.filePath)
        when {
            doc.extension == "pdf" -> {
                bmp = pdfEngine.renderPageBitmap(file, pageIdx, 1000, isThumbnail = false)
            }
            doc.extension in listOf("jpg", "jpeg", "png", "webp") -> {
                bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.absolutePath) }
            }
            else -> {
                if (textSections.isEmpty()) {
                    textSections = formatEngine.parseDocument(file, doc.extension).sections
                }
            }
        }
        isLoading = false
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pane Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    TextButton(onClick = { docMenu = true }) {
                        Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = docMenu, onDismissRequest = { docMenu = false }) {
                        allDocuments.forEach { d ->
                            DropdownMenuItem(text = { Text(d.title) }, onClick = {
                                onSelectDoc(d)
                                docMenu = false
                            })
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (pageIdx > 0) pageIdx-- },
                        enabled = pageIdx > 0
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    Text("${pageIdx + 1}/${doc.pageCount.coerceAtLeast(1)}", style = MaterialTheme.typography.labelMedium)
                    IconButton(
                        onClick = { if (pageIdx < doc.pageCount - 1) pageIdx++ },
                        enabled = pageIdx < doc.pageCount - 1
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                    }
                }
            }

            // Pane Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator()
                } else if (bmp != null) {
                    Image(
                        bitmap = bmp!!.asImageBitmap(),
                        contentDescription = doc.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    val sec = textSections.getOrNull(pageIdx)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        if (sec != null) {
                            Text(sec.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text(sec.plainText, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF171D2E))
                        } else {
                            Text("Unable to preview page", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
