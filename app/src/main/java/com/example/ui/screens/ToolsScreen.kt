package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.DocumentEntity
import com.example.ui.components.WaraqIconBadge
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.WorkspaceViewModel

private enum class ActiveToolDialog {
    NONE, MERGE, SPLIT, CONVERT, EXPORT_IMAGES, COMPRESS, PROTECT, UNLOCK
}

@Composable
fun ToolsScreen(
    viewModel: WorkspaceViewModel,
    documents: List<DocumentEntity>,
    onOpenScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current

    var activeDialog by remember { mutableStateOf(ActiveToolDialog.NONE) }
    val selectedMergeIds = remember { mutableStateListOf<String>() }
    var mergeTitle by remember { mutableStateOf("Merged_Waraq") }
    var splitChunk by remember { mutableIntStateOf(2) }
    var passwordInput by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.imagesToPdfFromUris(uris, "Images_${System.currentTimeMillis()}")
        }
    }

    val pdfDocs = remember(documents) { documents.filter { it.extension == "pdf" && !it.hasPassword } }
    val lockedPdfDocs = remember(documents) { documents.filter { it.extension == "pdf" && it.hasPassword } }
    val convertibleDocs = remember(documents) { documents.filter { it.extension != "pdf" } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(
                    text = strings.navTools,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = strings.ocrTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Category 1: Smart Capture & OCR
        item {
            OneUiToolGroup(title = if (isAr) "المسح الذكي والتحويل البصري" else "Smart Capture & OCR") {
                OneUiToolRow(
                    icon = Icons.Rounded.DocumentScanner,
                    accent = Color(0xFFE85D3F),
                    title = strings.scanCamera,
                    subtitle = "${strings.enhanceImage} • ${strings.ocrMakeSearchablePdf}",
                    badge = "OCR",
                    tag = "tool_scan_camera",
                    onClick = onOpenScanner
                )
                OneUiGroupDivider()
                OneUiToolRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    accent = Color(0xFF6D28D9),
                    title = strings.imagesToPdf,
                    subtitle = "JPG, PNG, WEBP → PDF",
                    tag = "tool_images_to_pdf",
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }

        // Category 2: Conversion & Export
        item {
            OneUiToolGroup(title = if (isAr) "التحويل والتصدير" else "Conversion & Optimization") {
                OneUiToolRow(
                    icon = Icons.Rounded.PictureAsPdf,
                    accent = Color(0xFF1D4ED8),
                    title = strings.convertToPdf,
                    subtitle = "EPUB, DOCX, XLSX, PPTX, RTF, TXT → PDF",
                    badge = "${convertibleDocs.size}",
                    tag = "tool_convert_to_pdf",
                    onClick = { activeDialog = ActiveToolDialog.CONVERT }
                )
                OneUiGroupDivider()
                OneUiToolRow(
                    icon = Icons.Rounded.Image,
                    accent = Color(0xFF0F766E),
                    title = strings.exportPagesAsImages,
                    subtitle = "PDF → PNG / JPG / WEBP",
                    badge = "${pdfDocs.size}",
                    tag = "tool_export_images",
                    onClick = { activeDialog = ActiveToolDialog.EXPORT_IMAGES }
                )
                OneUiGroupDivider()
                OneUiToolRow(
                    icon = Icons.Rounded.Compress,
                    accent = Color(0xFF15803D),
                    title = strings.compressPdf,
                    subtitle = if (isAr) "تقليل حجم الملف للمشاركة السريعة" else "Reduce file size cleanly for sharing",
                    tag = "tool_compress_pdf",
                    onClick = { activeDialog = ActiveToolDialog.COMPRESS }
                )
            }
        }

        // Category 3: Organization & Security
        item {
            OneUiToolGroup(title = if (isAr) "التنظيم والأمان" else "Organize & Security") {
                OneUiToolRow(
                    icon = Icons.AutoMirrored.Rounded.MergeType,
                    accent = Color(0xFFBE123C),
                    title = strings.mergePdfs,
                    subtitle = if (isAr) "${pdfDocs.size} ملف PDF متاح للدمج" else "${pdfDocs.size} PDFs available",
                    badge = "${pdfDocs.size}",
                    tag = "tool_merge_pdfs",
                    onClick = { selectedMergeIds.clear(); activeDialog = ActiveToolDialog.MERGE }
                )
                OneUiGroupDivider()
                OneUiToolRow(
                    icon = Icons.AutoMirrored.Rounded.CallSplit,
                    accent = Color(0xFF0284C7),
                    title = strings.splitPdf,
                    subtitle = if (isAr) "تقسيم ملف PDF متعدد الصفحات" else "Split multi-page PDF into parts",
                    tag = "tool_split_pdf",
                    onClick = { activeDialog = ActiveToolDialog.SPLIT }
                )
                OneUiGroupDivider()
                OneUiToolRow(
                    icon = Icons.Rounded.Lock,
                    accent = Color(0xFF334155),
                    title = strings.protectPdf,
                    subtitle = if (isAr) "تشفير PDF بكلمة مرور 128-bit" else "Encrypt PDF with 128-bit password",
                    tag = "tool_protect_pdf",
                    onClick = { passwordInput = ""; activeDialog = ActiveToolDialog.PROTECT }
                )
                OneUiGroupDivider()
                OneUiToolRow(
                    icon = Icons.Rounded.LockOpen,
                    accent = Color(0xFF475569),
                    title = strings.unlockPdf,
                    subtitle = if (isAr) "يتطلب كلمة المرور المصرح بها" else "Requires valid authorized password",
                    badge = if (lockedPdfDocs.isNotEmpty()) "${lockedPdfDocs.size}" else null,
                    tag = "tool_unlock_pdf",
                    onClick = { passwordInput = ""; activeDialog = ActiveToolDialog.UNLOCK }
                )
            }
        }
    }

    when (activeDialog) {
        ActiveToolDialog.NONE -> Unit
        ActiveToolDialog.MERGE -> {
            AlertDialog(
                onDismissRequest = { activeDialog = ActiveToolDialog.NONE },
                title = { Text(strings.mergePdfs) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = mergeTitle,
                            onValueChange = { mergeTitle = it },
                            label = { Text(if (isAr) "اسم الملف الناتج" else "Output Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.height(220.dp)) {
                            items(pdfDocs, key = { it.id }) { doc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (selectedMergeIds.contains(doc.id)) selectedMergeIds.remove(doc.id)
                                            else selectedMergeIds.add(doc.id)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = selectedMergeIds.contains(doc.id),
                                        onCheckedChange = { checked ->
                                            if (checked) selectedMergeIds.add(doc.id) else selectedMergeIds.remove(doc.id)
                                        }
                                    )
                                    Text(doc.title, maxLines = 1)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = selectedMergeIds.size >= 2,
                        onClick = {
                            val chosen = pdfDocs.filter { selectedMergeIds.contains(it.id) }
                            viewModel.mergeSelectedPdfs(chosen, mergeTitle)
                            activeDialog = ActiveToolDialog.NONE
                        }
                    ) { Text(strings.confirm) }
                },
                dismissButton = { TextButton(onClick = { activeDialog = ActiveToolDialog.NONE }) { Text(strings.cancel) } }
            )
        }
        ActiveToolDialog.SPLIT -> {
            AlertDialog(
                onDismissRequest = { activeDialog = ActiveToolDialog.NONE },
                title = { Text(strings.splitPdf) },
                text = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAr) "عدد الصفحات بكل قسم: $splitChunk" else "Pages per part: $splitChunk")
                            TextButton(onClick = { if (splitChunk > 1) splitChunk-- }) { Text("-1") }
                            TextButton(onClick = { if (splitChunk < 20) splitChunk++ }) { Text("+1") }
                        }
                        LazyColumn(modifier = Modifier.height(220.dp)) {
                            items(pdfDocs, key = { it.id }) { doc ->
                                TextButton(onClick = {
                                    viewModel.splitPdfDocument(doc, splitChunk)
                                    activeDialog = ActiveToolDialog.NONE
                                }) {
                                    Text("${doc.title} (${doc.pageCount} p)")
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = ActiveToolDialog.NONE }) { Text(strings.close) } }
            )
        }
        ActiveToolDialog.CONVERT -> {
            PickSingleDocDialog(
                title = strings.convertToPdf,
                docs = convertibleDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onPick = { doc ->
                    viewModel.convertDocumentToPdf(doc)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }
        ActiveToolDialog.EXPORT_IMAGES -> {
            PickSingleDocDialog(
                title = strings.exportPagesAsImages,
                docs = pdfDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onPick = { doc ->
                    viewModel.exportDocumentPagesAsImages(doc) { files ->
                        val first = files.firstOrNull()
                        if (first != null && first.exists()) {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", first)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, doc.title))
                        }
                    }
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }
        ActiveToolDialog.COMPRESS -> {
            PickSingleDocDialog(
                title = strings.compressPdf,
                docs = pdfDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onPick = { doc ->
                    viewModel.compressPdfDocument(doc)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }
        ActiveToolDialog.PROTECT -> {
            AlertDialog(
                onDismissRequest = { activeDialog = ActiveToolDialog.NONE },
                title = { Text(strings.protectPdf) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text(if (isAr) "كلمة المرور (4 أحرف فأكثر)" else "Password (min 4 chars)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.height(200.dp)) {
                            items(pdfDocs, key = { it.id }) { doc ->
                                TextButton(onClick = {
                                    if (passwordInput.length >= 4) {
                                        viewModel.protectPdfDocument(doc, passwordInput)
                                        activeDialog = ActiveToolDialog.NONE
                                    } else {
                                        Toast.makeText(context, "Password >= 4 chars", Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Text(doc.title)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = ActiveToolDialog.NONE }) { Text(strings.close) } }
            )
        }
        ActiveToolDialog.UNLOCK -> {
            AlertDialog(
                onDismissRequest = { activeDialog = ActiveToolDialog.NONE },
                title = { Text(strings.unlockPdf) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text(if (isAr) "كلمة المرور الحالية" else "Current Password") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        if (lockedPdfDocs.isEmpty()) {
                            Text(if (isAr) "لا توجد ملفات PDF مقفلة في مساحة العمل." else "No password-protected PDFs in workspace.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            LazyColumn(modifier = Modifier.height(180.dp)) {
                                items(lockedPdfDocs, key = { it.id }) { doc ->
                                    TextButton(onClick = {
                                        viewModel.unlockPdfDocument(doc, passwordInput)
                                        activeDialog = ActiveToolDialog.NONE
                                    }) { Text(doc.title) }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = ActiveToolDialog.NONE }) { Text(strings.close) } }
            )
        }
    }
}

@Composable
private fun OneUiToolGroup(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun OneUiGroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    )
}

@Composable
private fun PickSingleDocDialog(
    title: String,
    docs: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onPick: (DocumentEntity) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (docs.isEmpty()) {
                Text(if (isAr) "لا توجد ملفات متوافقة في مساحة العمل." else "No matching documents found in workspace.")
            } else {
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(docs, key = { it.id }) { doc ->
                        TextButton(onClick = { onPick(doc) }) {
                            Text("${doc.title} (${doc.extension.uppercase()})")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.close) } }
    )
}

@Composable
private fun OneUiToolRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    tag: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WaraqIconBadge(
            icon = icon,
            contentDescription = title,
            tint = accent,
            size = 44.dp,
            iconSize = 22.dp,
            cornerRadius = 14.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                color = accent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
