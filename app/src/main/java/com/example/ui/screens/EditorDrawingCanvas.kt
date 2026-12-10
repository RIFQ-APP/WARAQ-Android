package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.data.annotations.AnnotationItem
import com.example.data.annotations.AnnotationItemType
import com.example.data.annotations.DrawStroke
import com.example.data.annotations.InkToolType
import com.example.data.annotations.PageAnnotations
import com.example.data.annotations.StrokePoint
import com.example.engine.ocr.DocumentFilterMode
import com.example.engine.ocr.OcrAndImageEngine
import com.example.engine.pdf.AnnotationCanvasRenderer
import com.example.engine.pdf.PaperBackgroundStyle
import com.example.engine.pdf.PdfEngine
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.EditorCommentKind
import com.example.ui.viewmodel.EditorMainTool
import com.example.ui.viewmodel.EditorTextMarkKind
import com.example.ui.viewmodel.LassoSelectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot

@Composable
fun InteractivePdfPageSurface(
    file: File,
    isImageFile: Boolean,
    pageIndex: Int,
    pdfEngine: PdfEngine,
    annotations: PageAnnotations,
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
    isScannedPdf: Boolean,
    onAddStroke: (List<StrokePoint>) -> Unit,
    onEraseAt: (Float, Float, Boolean) -> Unit,
    onMoveItem: (String, Float, Float) -> Unit,
    onSelectLassoRegion: (Float, Float, Float, Float) -> Unit,
    onBeginLassoMove: () -> Unit,
    onMoveActiveLasso: (Float, Float) -> Unit,
    onUpdateItem: (AnnotationItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onAddShapeOrMarkAt: (Float, Float, Float, Float) -> Unit,
    onAddCommentElement: (Float, Float, AnnotationItemType, String, String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"

    var pageBitmap by remember(file.absolutePath, file.lastModified(), pageIndex) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(file.absolutePath, file.lastModified(), pageIndex, isImageFile) {
        pageBitmap = withContext(Dispatchers.IO) {
            if (isImageFile) {
                // Decode large scans/photos at a display-sized resolution. Decoding the
                // original 40–100MB image can allocate hundreds of MB of pixel memory.
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sample = 1
                while (
                    bounds.outWidth / sample > 1800 ||
                    bounds.outHeight / sample > 2600 ||
                    (bounds.outWidth / sample.toLong()) * (bounds.outHeight / sample.toLong()) > 4_500_000L
                ) {
                    sample *= 2
                }
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = false
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
            } else {
                pdfEngine.renderPageBitmap(file, pageIndex, 1100, isThumbnail = false)
            }
        }
    }

    val livePoints = remember { mutableStateListOf<StrokePoint>() }
    var lassoDragStart by remember { mutableStateOf<Offset?>(null) }
    var lassoDragEnd by remember { mutableStateOf<Offset?>(null) }
    var movingExistingLasso by remember { mutableStateOf(false) }
    var draggedItemId by remember { mutableStateOf<String?>(null) }
    var shapeDragStart by remember { mutableStateOf<Offset?>(null) }
    var shapeDragEnd by remember { mutableStateOf<Offset?>(null) }

    var pendingPlacement by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var editingItem by remember { mutableStateOf<AnnotationItem?>(null) }
    var selectedItemId by remember { mutableStateOf<String?>(null) }

    val aspectRatio = remember(pageBitmap) {
        val b = pageBitmap
        if (b != null && b.height > 0) (b.width.toFloat() / b.height.toFloat()).coerceIn(0.45f, 1.8f)
        else 0.707f
    }

    val nightFilter = remember(nightMode) {
        if (!nightMode) null
        else ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val pageSurfaceColor = if (nightMode) Color(0xFF1A1D26) else Color.White

    Surface(
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 4.dp,
        color = pageSurfaceColor,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
            val heightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

            val bmp = pageBitmap
            if (showBackgroundLayer) {
                if (bmp == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${pageIndex + 1}",
                        contentScale = ContentScale.FillBounds,
                        colorFilter = nightFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            val pageLasso = lassoSelection?.takeIf { it.pageIndex == pageIndex }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(
                        isEditMode,
                        activeTool,
                        activeInkTool,
                        activeTextMark,
                        activeCommentKind,
                        annotations,
                        lockInkLayer,
                        widthPx,
                        heightPx
                    ) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / widthPx).coerceIn(0f, 1f)
                            val ny = (offset.y / heightPx).coerceIn(0f, 1f)

                            if (!isEditMode) {
                                // In Read Mode, allow tapping hyperlinks without editing
                                val linkHit = annotations.items.lastOrNull { item ->
                                    item.type == AnnotationItemType.HYPERLINK &&
                                        nx in item.x..(item.x + item.width) &&
                                        ny in item.y..(item.y + item.height) &&
                                        item.url.isNotBlank()
                                }
                                if (linkHit != null) {
                                    val safeUrl = if (linkHit.url.startsWith("http")) linkHit.url else "https://${linkHit.url}"
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                    }
                                }
                                return@detectTapGestures
                            }

                            when (activeTool) {
                                EditorMainTool.POINTER -> {
                                    val hit = annotations.items.lastOrNull { item ->
                                        nx in item.x..(item.x + item.width) && ny in item.y..(item.y + item.height)
                                    }
                                    selectedItemId = hit?.id
                                    if (hit != null) {
                                        when (hit.type) {
                                            AnnotationItemType.CHECKBOX -> {
                                                onUpdateItem(hit.copy(checked = !hit.checked))
                                            }
                                            AnnotationItemType.HYPERLINK -> {
                                                if (hit.url.isNotBlank()) {
                                                    val safeUrl = if (hit.url.startsWith("http")) hit.url else "https://${hit.url}"
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                                    }
                                                } else {
                                                    editingItem = hit
                                                }
                                            }
                                            else -> editingItem = hit
                                        }
                                    }
                                }
                                EditorMainTool.SHAPES -> onAddShapeOrMarkAt(nx, ny, 0f, 0f)
                                EditorMainTool.HIGHLIGHT -> onAddShapeOrMarkAt(nx, ny, 0f, 0f)
                                EditorMainTool.ERASER -> onEraseAt(nx, ny, false)
                                EditorMainTool.SMART_ERASER -> onEraseAt(nx, ny, true)
                                EditorMainTool.TEXT -> pendingPlacement = nx to ny
                                EditorMainTool.COMMENTS -> {
                                    when (activeCommentKind) {
                                        EditorCommentKind.DATE_STAMP -> {
                                            onAddCommentElement(nx, ny, AnnotationItemType.DATE_STAMP, "", "", "", false)
                                        }
                                        EditorCommentKind.CHECKBOX -> {
                                            onAddCommentElement(nx, ny, AnnotationItemType.CHECKBOX, "", "", "", false)
                                        }
                                        else -> pendingPlacement = nx to ny
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                    .pointerInput(
                        isEditMode,
                        activeTool,
                        activeInkTool,
                        strokeColor,
                        strokeWidth,
                        strokeAlpha,
                        lockInkLayer,
                        stylusSensitivity,
                        pageLasso,
                        widthPx,
                        heightPx,
                        annotations
                    ) {
                        if (!isEditMode || activeTool == EditorMainTool.HAND) return@pointerInput

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val nx = (startOffset.x / widthPx).coerceIn(0f, 1f)
                                val ny = (startOffset.y / heightPx).coerceIn(0f, 1f)
                                when (activeTool) {
                                    EditorMainTool.PEN, EditorMainTool.HIGHLIGHT -> {
                                        if (!lockInkLayer) {
                                            livePoints.clear()
                                            livePoints.add(StrokePoint(nx, ny, 0.7f))
                                        }
                                    }
                                    EditorMainTool.SHAPES -> {
                                        shapeDragStart = Offset(nx, ny)
                                        shapeDragEnd = Offset(nx, ny)
                                    }
                                    EditorMainTool.LASSO -> {
                                        val activeBox = pageLasso
                                        if (activeBox != null &&
                                            nx in activeBox.minX..activeBox.maxX &&
                                            ny in activeBox.minY..activeBox.maxY
                                        ) {
                                            movingExistingLasso = true
                                            onBeginLassoMove()
                                        } else {
                                            movingExistingLasso = false
                                            lassoDragStart = Offset(nx, ny)
                                            lassoDragEnd = Offset(nx, ny)
                                        }
                                    }
                                    EditorMainTool.POINTER -> {
                                        draggedItemId = annotations.items.lastOrNull { item ->
                                            nx in item.x..(item.x + item.width) && ny in item.y..(item.y + item.height)
                                        }?.id
                                    }
                                    else -> Unit
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val nx = (change.position.x / widthPx).coerceIn(0f, 1f)
                                val ny = (change.position.y / heightPx).coerceIn(0f, 1f)
                                val speedFactor = (1.15f - (hypot(dragAmount.x, dragAmount.y) / 90f)).coerceIn(0.45f, 1.1f)
                                val pressure = if (change.type == PointerType.Stylus) {
                                    (change.pressure * stylusSensitivity).coerceIn(0.2f, 1.6f)
                                } else {
                                    (0.65f * speedFactor * stylusSensitivity.coerceIn(0.7f, 1.3f)).coerceIn(0.3f, 1.3f)
                                }
                                when (activeTool) {
                                    EditorMainTool.PEN, EditorMainTool.HIGHLIGHT -> {
                                        // In pen/highlighter mode, allow both finger and stylus input.
                                        // Navigation remains available through the dedicated Hand tool.
                                        if (!lockInkLayer) {
                                            change.consume()
                                            livePoints.add(StrokePoint(nx, ny, pressure))
                                        }
                                    }
                                    EditorMainTool.ERASER -> {
                                        change.consume()
                                        onEraseAt(nx, ny, false)
                                    }
                                    EditorMainTool.SMART_ERASER -> {
                                        change.consume()
                                        onEraseAt(nx, ny, true)
                                    }
                                    EditorMainTool.SHAPES -> {
                                        change.consume()
                                        shapeDragEnd = Offset(nx, ny)
                                    }
                                    EditorMainTool.LASSO -> {
                                        change.consume()
                                        if (movingExistingLasso) {
                                            onMoveActiveLasso(dragAmount.x / widthPx, dragAmount.y / heightPx)
                                        } else {
                                            lassoDragEnd = Offset(nx, ny)
                                        }
                                    }
                                    EditorMainTool.POINTER -> {
                                        val itemId = draggedItemId
                                        if (itemId != null) {
                                            change.consume()
                                            onMoveItem(itemId, dragAmount.x / widthPx, dragAmount.y / heightPx)
                                        }
                                    }
                                    else -> Unit
                                }
                            },
                            onDragEnd = {
                                if ((activeTool == EditorMainTool.PEN || activeTool == EditorMainTool.HIGHLIGHT) &&
                                    livePoints.isNotEmpty()
                                ) {
                                    onAddStroke(livePoints.toList())
                                }
                                if (activeTool == EditorMainTool.SHAPES) {
                                    val start = shapeDragStart
                                    val end = shapeDragEnd
                                    if (start != null && end != null) {
                                        val width = kotlin.math.abs(end.x - start.x)
                                        val height = kotlin.math.abs(end.y - start.y)
                                        if (width > 0.015f || height > 0.015f) {
                                            onAddShapeOrMarkAt(
                                                (start.x + end.x) / 2f,
                                                (start.y + end.y) / 2f,
                                                width.coerceAtLeast(0.025f),
                                                height.coerceAtLeast(0.02f)
                                            )
                                        }
                                    }
                                }
                                if (activeTool == EditorMainTool.LASSO && !movingExistingLasso) {
                                    val s = lassoDragStart
                                    val e = lassoDragEnd
                                    if (s != null && e != null) {
                                        onSelectLassoRegion(
                                            minOf(s.x, e.x),
                                            minOf(s.y, e.y),
                                            maxOf(s.x, e.x),
                                            maxOf(s.y, e.y)
                                        )
                                    }
                                }
                                livePoints.clear()
                                lassoDragStart = null
                                lassoDragEnd = null
                                shapeDragStart = null
                                shapeDragEnd = null
                                movingExistingLasso = false
                                draggedItemId = null
                            },
                            onDragCancel = {
                                livePoints.clear()
                                shapeDragStart = null
                                shapeDragEnd = null
                                lassoDragStart = null
                                lassoDragEnd = null
                                movingExistingLasso = false
                                draggedItemId = null
                            }
                        )
                    }
            ) {
                val mergedAnnotations = if (livePoints.isNotEmpty()) {
                    val tempStroke = DrawStroke(
                        tool = if (activeTool == EditorMainTool.HIGHLIGHT) InkToolType.HIGHLIGHTER else activeInkTool,
                        colorArgb = strokeColor,
                        widthNorm = strokeWidth,
                        alpha = strokeAlpha,
                        points = livePoints.toList()
                    )
                    annotations.copy(strokes = annotations.strokes + tempStroke)
                } else {
                    annotations
                }

                drawIntoCanvas { canvas ->
                    AnnotationCanvasRenderer.drawPaperBackground(
                        canvas = canvas.nativeCanvas,
                        widthPx = size.width,
                        heightPx = size.height,
                        paperStyle = paperStyle,
                        nightMode = nightMode
                    )
                    AnnotationCanvasRenderer.drawAnnotationsOnCanvas(
                        context = context,
                        canvas = canvas.nativeCanvas,
                        widthPx = size.width,
                        heightPx = size.height,
                        annotations = mergedAnnotations,
                        renderInk = showInkLayer,
                        renderItems = showAnnotationsLayer
                    )
                    if (showAnnotationsLayer && selectedItemId != null) {
                        annotations.items.firstOrNull { it.id == selectedItemId }?.let { selected ->
                            val left = selected.x * size.width
                            val top = selected.y * size.height
                            val right = left + selected.width * size.width
                            val bottom = top + selected.height * size.height
                            val selectionPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                setColor(android.graphics.Color.rgb(37, 99, 235))
                                style = android.graphics.Paint.Style.STROKE
                                setStrokeWidth(2.dp.toPx())
                                pathEffect = android.graphics.DashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()), 0f)
                            }
                            canvas.nativeCanvas.drawRoundRect(left, top, right, bottom, 5.dp.toPx(), 5.dp.toPx(), selectionPaint)
                            val handlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                setColor(android.graphics.Color.WHITE)
                                style = android.graphics.Paint.Style.FILL
                            }
                            val handleBorder = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.rgb(37, 99, 235)
                                style = android.graphics.Paint.Style.STROKE
                                setStrokeWidth(2.dp.toPx())
                            }
                            listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom)).forEach { point ->
                                canvas.nativeCanvas.drawCircle(point.x, point.y, 5.dp.toPx(), handlePaint)
                                canvas.nativeCanvas.drawCircle(point.x, point.y, 5.dp.toPx(), handleBorder)
                            }
                        }
                    }
                }

                // Live size preview while dragging a shape.
                val shapeStart = shapeDragStart
                val shapeEnd = shapeDragEnd
                if (activeTool == EditorMainTool.SHAPES && shapeStart != null && shapeEnd != null) {
                    val left = minOf(shapeStart.x, shapeEnd.x) * size.width
                    val top = minOf(shapeStart.y, shapeEnd.y) * size.height
                    val width = kotlin.math.abs(shapeEnd.x - shapeStart.x) * size.width
                    val height = kotlin.math.abs(shapeEnd.y - shapeStart.y) * size.height
                    drawRect(
                        color = Color(0xFF2563EB).copy(alpha = 0.12f),
                        topLeft = Offset(left, top),
                        size = Size(width, height)
                    )
                    drawRect(
                        color = Color(0xFF2563EB),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        style = Stroke(width = 2.5f)
                    )
                }

                // Active Lasso Selection box
                pageLasso?.let { box ->
                    val left = box.minX * size.width
                    val top = box.minY * size.height
                    val w = (box.maxX - box.minX) * size.width
                    val h = (box.maxY - box.minY) * size.height
                    drawRect(
                        color = Color(0xFF2563EB).copy(alpha = 0.08f),
                        topLeft = Offset(left, top),
                        size = Size(w, h)
                    )
                    drawRect(
                        color = Color(0xFF2563EB),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        style = Stroke(
                            width = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                    val handleR = 7f
                    listOf(
                        Offset(left, top),
                        Offset(left + w, top),
                        Offset(left, top + h),
                        Offset(left + w, top + h)
                    ).forEach { corner ->
                        drawCircle(color = Color.White, radius = handleR, center = corner)
                        drawCircle(color = Color(0xFF2563EB), radius = handleR, center = corner, style = Stroke(2.5f))
                    }
                }

                // Live marquee while dragging Lasso
                val dragStart = lassoDragStart
                val dragEnd = lassoDragEnd
                if (dragStart != null && dragEnd != null) {
                    val left = minOf(dragStart.x, dragEnd.x) * size.width
                    val top = minOf(dragStart.y, dragEnd.y) * size.height
                    val w = kotlin.math.abs(dragEnd.x - dragStart.x) * size.width
                    val h = kotlin.math.abs(dragEnd.y - dragStart.y) * size.height
                    drawRect(
                        color = Color(0xFFF97316).copy(alpha = 0.12f),
                        topLeft = Offset(left, top),
                        size = Size(w, h)
                    )
                    drawRect(
                        color = Color(0xFFF97316),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        style = Stroke(
                            width = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    )
                }
            }
        }
    }

    pendingPlacement?.let { (nx, ny) ->
        var text by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var bold by remember { mutableStateOf(false) }
        val kind = if (activeTool == EditorMainTool.TEXT) EditorCommentKind.TEXT_BOX else activeCommentKind
        val stickers = listOf("⭐ ممتاز / Great", "📌 مهم / Important", "✅ راجع هنا / Review", "💡 قانون / Formula", "❓ سؤال / Question")
        var selectedSticker by remember { mutableStateOf(stickers.first()) }

        AlertDialog(
            onDismissRequest = { pendingPlacement = null },
            title = {
                Text(
                    when (kind) {
                        EditorCommentKind.STICKY_NOTE -> strings.stickyNote
                        EditorCommentKind.SIDE_COMMENT -> strings.sideComment
                        EditorCommentKind.EDUCATIONAL_STICKER -> strings.sticker
                        EditorCommentKind.HYPERLINK -> strings.hyperlink
                        EditorCommentKind.ORIGINAL_TEXT_EDIT -> strings.editOriginalText
                        else -> strings.textBox
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (kind == EditorCommentKind.ORIGINAL_TEXT_EDIT) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (isScannedPdf) {
                                    if (isAr) "تنبيه: هذا الملف يبدو ممسوحًا ضوئيًا كصورة. سيتم إدراج طبقة تعديل مرئية فوق الصفحة."
                                    else "Notice: Scanned PDF detected. Applying visible text-patch overlay."
                                } else strings.originalEditNotice,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (kind == EditorCommentKind.EDUCATIONAL_STICKER) {
                        stickers.forEach { st ->
                            FilterChip(
                                selected = selectedSticker == st,
                                onClick = { selectedSticker = st },
                                label = { Text(st) }
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = {
                                Text(
                                    if (kind == EditorCommentKind.HYPERLINK) "Link Title / عنوان الرابط"
                                    else if (isAr) "اكتب النص هنا..." else "Enter text..."
                                )
                            },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (kind == EditorCommentKind.HYPERLINK) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            placeholder = { Text("https://...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = bold,
                            onClick = { bold = !bold },
                            label = { Text("Bold") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val itemType = when (kind) {
                        EditorCommentKind.STICKY_NOTE -> AnnotationItemType.STICKY_NOTE
                        EditorCommentKind.SIDE_COMMENT -> AnnotationItemType.SIDE_COMMENT
                        EditorCommentKind.EDUCATIONAL_STICKER -> AnnotationItemType.EDUCATIONAL_STICKER
                        EditorCommentKind.HYPERLINK -> AnnotationItemType.HYPERLINK
                        EditorCommentKind.ORIGINAL_TEXT_EDIT -> AnnotationItemType.ORIGINAL_TEXT_EDIT
                        EditorCommentKind.DATE_STAMP -> AnnotationItemType.DATE_STAMP
                        EditorCommentKind.CHECKBOX -> AnnotationItemType.CHECKBOX
                        EditorCommentKind.TEXT_BOX -> AnnotationItemType.TEXT_BOX
                    }
                    val finalTxt = if (kind == EditorCommentKind.EDUCATIONAL_STICKER) selectedSticker else text
                    onAddCommentElement(nx, ny, itemType, finalTxt, url, selectedSticker, bold)
                    pendingPlacement = null
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingPlacement = null }) { Text(strings.cancel) }
            }
        )
    }

    editingItem?.let { item ->
        var txt by remember(item.id) { mutableStateOf(item.text) }
        var scaleW by remember(item.id) { mutableFloatStateOf(item.width) }
        var scaleH by remember(item.id) { mutableFloatStateOf(item.height) }
        var opacity by remember(item.id) { mutableFloatStateOf(item.alpha) }
        var fontSize by remember(item.id) { mutableFloatStateOf(item.fontSizeSp) }
        var boldText by remember(item.id) { mutableStateOf(item.bold) }
        var itemColor by remember(item.id) { mutableStateOf(item.colorArgb) }
        var rot by remember(item.id) { mutableFloatStateOf(item.rotationDeg) }
        val maxWidth = (1f - item.x).coerceAtLeast(0.06f)
        val maxHeight = (1f - item.y).coerceAtLeast(0.03f)

        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text(item.type.name.replace("_", " ")) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.type != AnnotationItemType.IMAGE_OVERLAY && item.type != AnnotationItemType.SIGNATURE) {
                        OutlinedTextField(
                            value = txt,
                            onValueChange = { txt = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (LocalWaraqLanguage.current.code == "ar") "النص" else "Text") }
                        )
                    }
                    Text(
                        "${if (LocalWaraqLanguage.current.code == "ar") "العرض" else "Width"}: ${(scaleW * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(value = scaleW.coerceIn(0.06f, maxWidth), onValueChange = { scaleW = it }, valueRange = 0.06f..maxWidth)
                    Text(
                        "${if (LocalWaraqLanguage.current.code == "ar") "الارتفاع" else "Height"}: ${(scaleH * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(value = scaleH.coerceIn(0.03f, maxHeight), onValueChange = { scaleH = it }, valueRange = 0.03f..maxHeight)
                    Text(
                        "${if (LocalWaraqLanguage.current.code == "ar") "الشفافية" else "Opacity"}: ${(opacity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.1f..1f)
                    if (item.type == AnnotationItemType.TEXT_BOX ||
                        item.type == AnnotationItemType.STICKY_NOTE ||
                        item.type == AnnotationItemType.SIDE_COMMENT ||
                        item.type == AnnotationItemType.HYPERLINK ||
                        item.type == AnnotationItemType.ORIGINAL_TEXT_EDIT
                    ) {
                        Text(
                            "${if (LocalWaraqLanguage.current.code == "ar") "حجم الخط" else "Font size"}: ${fontSize.toInt()} sp",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 8f..48f)
                        FilterChip(
                            selected = boldText,
                            onClick = { boldText = !boldText },
                            label = { Text(if (LocalWaraqLanguage.current.code == "ar") "خط عريض" else "Bold") }
                        )
                        Text(if (LocalWaraqLanguage.current.code == "ar") "لون النص" else "Text color")
                        val textColors = listOf(0xFF111827L to "Black", 0xFF1D4ED8L to "Blue", 0xFFDC2626L to "Red", 0xFF15803DL to "Green", 0xFF7E22CEL to "Purple", 0xFFEA580CL to "Orange")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            textColors.forEach { (argb, label) ->
                                FilterChip(selected = itemColor == argb, onClick = { itemColor = argb }, label = { Text(label) })
                            }
                        }
                    }
                    Text("Rotation: ${rot.toInt()}°", style = MaterialTheme.typography.labelMedium)
                    Slider(value = rot, onValueChange = { rot = it }, valueRange = -180f..180f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateItem(
                        item.copy(
                            text = txt,
                            width = scaleW.coerceIn(0.06f, maxWidth),
                            height = scaleH.coerceIn(0.03f, maxHeight),
                            alpha = opacity,
                            fontSizeSp = fontSize,
                            bold = boldText,
                            colorArgb = itemColor,
                            rotationDeg = rot
                        )
                    )
                    editingItem = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onDeleteItem(item.id)
                        editingItem = null
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.deletePermanently)
                    }
                    TextButton(onClick = { editingItem = null }) { Text(strings.cancel) }
                }
            }
        )
    }
}

@Composable
fun SignaturePadDialog(
    strokeColor: Long,
    onDismiss: () -> Unit,
    onSaveSignature: (List<List<StrokePoint>>) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val strokes = remember { mutableStateListOf<List<StrokePoint>>() }
    val active = remember { mutableStateListOf<StrokePoint>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.toolSignature) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    val wPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val hPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { o ->
                                        active.clear()
                                        active.add(StrokePoint((o.x / wPx).coerceIn(0f, 1f), (o.y / hPx).coerceIn(0f, 1f)))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        active.add(
                                            StrokePoint(
                                                (change.position.x / wPx).coerceIn(0f, 1f),
                                                (change.position.y / hPx).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDragEnd = {
                                        if (active.isNotEmpty()) strokes.add(active.toList())
                                        active.clear()
                                    }
                                )
                            }
                    ) {
                        val all = strokes.toList() + if (active.isNotEmpty()) listOf(active.toList()) else emptyList()
                        all.forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                    pts.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(strokeColor),
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = { strokes.clear() }) {
                    Text(strings.undo)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (strokes.isNotEmpty()) onSaveSignature(strokes.toList())
                },
                enabled = strokes.isNotEmpty()
            ) { Text(strings.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun ImageEnhanceAndInsertDialog(
    imageUri: Uri,
    ocrEngine: OcrAndImageEngine,
    onDismiss: () -> Unit,
    onConfirm: (DocumentFilterMode, Float) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val context = LocalContext.current
    var filter by remember { mutableStateOf(DocumentFilterMode.ORIGINAL) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(imageUri, filter, rotation) {
        previewBmp?.recycle()
        previewBmp = null
        previewBmp = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(imageUri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "تعذر قراءة الصورة" }
                var sample = 1
                while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800 ||
                    (bounds.outWidth / sample.toLong()) * (bounds.outHeight / sample.toLong()) > 3_200_000L
                ) sample *= 2
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val orig = context.contentResolver.openInputStream(imageUri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                } ?: error("تعذر فتح الصورة")
                val rotated = ocrEngine.cropAndRotateBitmap(orig, null, rotation)
                val filtered = ocrEngine.applyDocumentFilter(rotated, filter)
                if (rotated !== orig && rotated !== filtered) rotated.recycle()
                if (orig !== filtered) orig.recycle()
                filtered
            }.getOrElse { null }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { previewBmp?.recycle() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.toolImage) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    previewBmp?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = strings.toolImage,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: CircularProgressIndicator()
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DocumentFilterMode.entries.forEach { m ->
                        FilterChip(
                            selected = filter == m,
                            onClick = { filter = m },
                            label = { Text(m.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedButton(onClick = { rotation = (rotation + 90f) % 360f }) {
                    Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.rotatePage} (${rotation.toInt()}°)")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(filter, rotation) }) { Text(strings.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
