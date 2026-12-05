package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.widget.Toast
import android.view.Surface
import android.graphics.RectF
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.DocumentEntity
import com.example.engine.ocr.DocumentFilterMode
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class ScannedPageItem(
    val rawBitmap: Bitmap,
    val filter: DocumentFilterMode = DocumentFilterMode.CLEAN_WHITEBOARD,
    val autoCropped: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    viewModel: WorkspaceViewModel,
    aiEnabled: Boolean,
    onClose: () -> Unit,
    onPdfSaved: (DocumentEntity) -> Unit
) {
    BackHandler { onClose() }

    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val pages = remember { mutableStateListOf<ScannedPageItem>() }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var previewMode by remember { mutableStateOf(false) }

    var docTitle by remember { mutableStateOf("") }
    var runOfflineOcr by remember { mutableStateOf(true) }
    var runCloudArabicOcr by remember { mutableStateOf(false) }
    var ocrPreviewText by remember { mutableStateOf("") }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            }
            loaded.forEach { bmp ->
                pages.add(ScannedPageItem(rawBitmap = bmp, filter = DocumentFilterMode.CLEAN_WHITEBOARD))
            }
            if (pages.isNotEmpty()) {
                selectedIdx = pages.lastIndex
                previewMode = true
            }
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.scanCamera) },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("scanner_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("scanner_gallery_btn")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = strings.imagesToPdf)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp)
        ) {
            if (!previewMode) {
                // Live CameraX capture stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            update = { previewView ->
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    runCatching {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageCapture
                                        )
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (isAr) "يحتاج الماسح الضوئي إلى إذن الكاميرا لالتقاط الصفحات، أو يمكنك استيراد الصور مباشرة."
                                else "Camera permission is needed to scan physical pages, or pick images directly.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                    Text(if (isAr) "منح إذن الكاميرا" else "Grant Camera")
                                }
                                OutlinedButton(onClick = {
                                    galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }) {
                                    Text(if (isAr) "اختيار صور" else "Pick Photos")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) "الصفحات الملتقطة: ${pages.size}" else "Pages: ${pages.size}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        onClick = {
                            if (!hasCameraPermission) {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                val outFile = File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
                                val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                imageCapture.takePicture(
                                    outputOptions,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            runCatching {
                                                val decoded = BitmapFactory.decodeFile(outFile.absolutePath)
                                                    ?: error("Image capture returned an unreadable image")
                                                val orientation = ExifInterface(outFile.absolutePath).getAttributeInt(
                                                    ExifInterface.TAG_ORIENTATION,
                                                    ExifInterface.ORIENTATION_NORMAL
                                                )
                                                val matrix = Matrix()
                                                when (orientation) {
                                                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                                                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                                                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                                                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                                                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                                                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                                                        matrix.postScale(-1f, 1f)
                                                        matrix.postRotate(90f)
                                                    }
                                                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                                                        matrix.postScale(-1f, 1f)
                                                        matrix.postRotate(270f)
                                                    }
                                                }
                                                val upright = if (orientation == ExifInterface.ORIENTATION_NORMAL ||
                                                    orientation == ExifInterface.ORIENTATION_UNDEFINED
                                                ) decoded else Bitmap.createBitmap(
                                                    decoded, 0, 0, decoded.width, decoded.height, matrix, true
                                                ).also { if (it !== decoded) decoded.recycle() }
                                                pages.add(ScannedPageItem(upright))
                                                selectedIdx = pages.lastIndex
                                            }.onFailure { error ->
                                                Toast.makeText(
                                                    context,
                                                    error.localizedMessage ?: "تعذر قراءة الصورة الملتقطة",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                            outFile.delete()
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            Toast.makeText(
                                                context,
                                                exception.localizedMessage ?: "تعذر التقاط الصفحة",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                )
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(66.dp)
                            .testTag("scanner_capture_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = strings.scanCamera, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
                        }
                    }

                    Button(
                        onClick = {
                            if (pages.isNotEmpty()) {
                                selectedIdx = 0
                                previewMode = true
                            }
                        },
                        enabled = pages.isNotEmpty(),
                        modifier = Modifier.testTag("scanner_review_btn")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "معاينة (${pages.size})" else "Review (${pages.size})")
                    }
                }
                Spacer(Modifier.height(14.dp))
            } else if (selectedIdx in pages.indices) {
                // Review, Enhance, OCR & Save as Searchable PDF
                val current = pages[selectedIdx]
                var filteredPreview by remember(selectedIdx, current.rawBitmap, current.filter) {
                    mutableStateOf<Bitmap?>(null)
                }
                LaunchedEffect(selectedIdx, current.rawBitmap, current.filter) {
                    filteredPreview = withContext(Dispatchers.Default) {
                        viewModel.ocrEngine.applyDocumentFilter(current.rawBitmap, current.filter)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val bmpToShow = filteredPreview ?: current.rawBitmap
                    Image(
                        bitmap = bmpToShow.asImageBitmap(),
                        contentDescription = "Scanned page ${selectedIdx + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Page strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(pages) { idx, item ->
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (idx == selectedIdx) 2.5.dp else 1.dp,
                                    color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedIdx = idx }
                        ) {
                            Image(
                                bitmap = item.rawBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Filter + crop + rotate controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DocumentFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = current.filter == mode,
                            onClick = { pages[selectedIdx] = current.copy(filter = mode) },
                            label = { Text(mode.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    OutlinedButton(onClick = {
                        val matrix = Matrix().apply { postRotate(90f) }
                        val rotated = Bitmap.createBitmap(current.rawBitmap, 0, 0, current.rawBitmap.width, current.rawBitmap.height, matrix, true)
                        pages[selectedIdx] = current.copy(rawBitmap = rotated)
                    }) {
                        Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(onClick = {
                        val bounds: RectF = viewModel.ocrEngine.detectDocumentBounds(current.rawBitmap)
                        val cropped = viewModel.ocrEngine.cropAndRotateBitmap(current.rawBitmap, bounds, 0f)
                        pages[selectedIdx] = current.copy(rawBitmap = cropped, autoCropped = true)
                    }) {
                        Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "قص تلقائي" else "Auto Crop")
                    }
                    IconButton(onClick = {
                        pages.removeAt(selectedIdx)
                        if (pages.isEmpty()) previewMode = false
                        else selectedIdx = selectedIdx.coerceAtMost(pages.lastIndex)
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.deletePage)
                    }
                }

                OutlinedTextField(
                    value = docTitle,
                    onValueChange = { docTitle = it },
                    placeholder = { Text(if (isAr) "اسم ملف المسح الضوئي" else "Scan Document Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = runOfflineOcr, onCheckedChange = {
                        runOfflineOcr = it
                        if (it) runCloudArabicOcr = false
                    })
                    Text(strings.ocrOfflineEnglish, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
                if (aiEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(checked = runCloudArabicOcr, onCheckedChange = {
                            runCloudArabicOcr = it
                            if (it) runOfflineOcr = false
                        })
                        Text(strings.ocrCloudArabic, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }

                if (ocrPreviewText.isNotBlank()) {
                    Text(
                        text = ocrPreviewText.take(180),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 2
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { previewMode = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isAr) "+ إضافة صفحة" else "+ More Pages")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val bmp = filteredPreview ?: current.rawBitmap
                                val res = if (runCloudArabicOcr && aiEnabled) {
                                    viewModel.ocrEngine.recognizeTextArabicBilingualCloud(bmp)
                                } else {
                                    viewModel.ocrEngine.recognizeTextOfflineLatin(bmp)
                                }
                                ocrPreviewText = res.getOrElse { it.localizedMessage ?: "OCR failed" }
                            }
                        }
                    ) {
                        Text("OCR")
                    }
                    Button(
                        onClick = {
                            viewModel.saveScannedPagesAsPdf(
                                title = docTitle,
                                pages = pages.map { it.rawBitmap to it.filter },
                                runOfflineOcr = runOfflineOcr,
                                runCloudArabicOcr = runCloudArabicOcr && aiEnabled,
                                onCreated = onPdfSaved
                            )
                        },
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("scanner_save_pdf_btn")
                    ) {
                        Text(strings.ocrMakeSearchablePdf, maxLines = 1)
                    }
                }
            }
        }
    }
}
