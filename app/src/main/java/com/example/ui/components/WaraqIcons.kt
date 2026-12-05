package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Scanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DocumentEntity
import com.example.engine.formats.BlankPdfTemplate
import com.example.engine.pdf.PdfEngine
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Signature brand emblem matching the Waraq adaptive launcher icon:
 * Obsidian navy backing (#0D1C33), ivory folded archival sheet,
 * burnished gold fountain nib, and emerald collar ring.
 */
@Composable
fun WaraqBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cr = w * 0.26f

        // Obsidian navy squircle background with soft gold rim
        drawRoundRect(
            color = Color(0xFF0D1C33),
            cornerRadius = CornerRadius(cr, cr)
        )
        drawRoundRect(
            color = Color(0xFFF59E0B).copy(alpha = 0.42f),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = w * 0.032f)
        )

        // Ivory parchment sheet with folded top-right corner
        val pLeft = w * 0.25f
        val pRight = w * 0.75f
        val pTop = h * 0.20f
        val pBottom = h * 0.80f
        val fold = w * 0.14f

        val sheetPath = Path().apply {
            moveTo(pLeft, pTop)
            lineTo(pRight - fold, pTop)
            lineTo(pRight, pTop + fold)
            lineTo(pRight, pBottom)
            lineTo(pLeft, pBottom)
            close()
        }
        drawPath(path = sheetPath, color = Color(0xFFFAF8F3))

        // Subtle fold triangle
        val foldPath = Path().apply {
            moveTo(pRight - fold, pTop)
            lineTo(pRight - fold, pTop + fold)
            lineTo(pRight, pTop + fold)
            close()
        }
        drawPath(path = foldPath, color = Color(0xFFDCE5F7))

        // Burnished gold fountain pen nib crossing diagonally
        val nibPath = Path().apply {
            moveTo(w * 0.30f, h * 0.42f)
            lineTo(w * 0.43f, h * 0.30f)
            lineTo(w * 0.61f, h * 0.48f)
            lineTo(w * 0.70f, h * 0.72f)
            lineTo(w * 0.46f, h * 0.63f)
            close()
        }
        drawPath(path = nibPath, color = Color(0xFFF59E0B))
        drawPath(
            path = nibPath,
            color = Color(0xFF0D1C33),
            style = Stroke(width = w * 0.038f, join = StrokeJoin.Round)
        )

        // Emerald collar band
        drawLine(
            color = Color(0xFF14B8A6),
            start = Offset(w * 0.39f, h * 0.51f),
            end = Offset(w * 0.50f, h * 0.40f),
            strokeWidth = w * 0.068f,
            cap = StrokeCap.Butt
        )

        // Breather hole & slit
        drawCircle(
            color = Color(0xFF0D1C33),
            radius = w * 0.042f,
            center = Offset(w * 0.55f, h * 0.57f)
        )
        drawLine(
            color = Color(0xFF0D1C33),
            start = Offset(w * 0.55f, h * 0.57f),
            end = Offset(w * 0.70f, h * 0.72f),
            strokeWidth = w * 0.028f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Refined squircle tonal icon container with subtle vertical gradient & hairline border.
 */
@Composable
fun WaraqIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    containerColor: Color = tint.copy(alpha = 0.13f),
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        containerColor.copy(alpha = (containerColor.alpha * 1.25f).coerceAtMost(1f)),
                        containerColor.copy(alpha = (containerColor.alpha * 0.75f).coerceAtLeast(0.06f))
                    )
                )
            )
            .border(
                width = 1.dp,
                color = tint.copy(alpha = 0.22f),
                shape = RoundedCornerShape(cornerRadius)
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Color-coded editorial format cover card for PDF, EPUB, DOCX, XLSX, PPTX, TXT, RTF, and Images.
 */
@Composable
fun DocumentFormatThumb(
    doc: DocumentEntity,
    modifier: Modifier = Modifier
) {
    val ext = doc.extension.lowercase()
    val accent = when (ext) {
        "pdf" -> Color(0xFFBE123C)
        "epub" -> Color(0xFF0F766E)
        "docx", "doc" -> Color(0xFF1D4ED8)
        "xlsx", "xls" -> Color(0xFF15803D)
        "pptx", "ppt" -> Color(0xFFC2410C)
        "jpg", "jpeg", "png", "webp" -> Color(0xFF6D28D9)
        else -> Color(0xFF475569)
    }
    val thumbFile = doc.thumbnailPath?.let { File(it) }
    var renderedPdfThumb by remember(doc.id, doc.filePath, doc.thumbnailPath) {
        mutableStateOf<Bitmap?>(null)
    }
    LaunchedEffect(doc.id, doc.filePath, doc.thumbnailPath, pdfEngine) {
        if (ext == "pdf" && (thumbFile == null || !thumbFile.exists()) && pdfEngine != null) {
            renderedPdfThumb = withContext(Dispatchers.IO) {
                pdfEngine.renderPageBitmap(File(doc.filePath), 0, 420, isThumbnail = true)
            }
        }
    }

    Box(
        modifier = modifier
            .size(width = 58.dp, height = 78.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.28f),
                shape = RoundedCornerShape(12.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (thumbFile != null && thumbFile.exists()) {
            AsyncImage(
                model = thumbFile,
                contentDescription = doc.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle crisp format tag in bottom corner
            Surface(
                color = accent.copy(alpha = 0.92f),
                shape = RoundedCornerShape(topStart = 7.dp, bottomEnd = 10.dp),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = ext.uppercase().take(4),
                    color = Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        } else {
            // Editorial styled miniature document cover
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.05f))
                    )
                )
                // Left book/sheet binding spine
                drawRect(
                    color = accent,
                    topLeft = Offset.Zero,
                    size = Size(width = 4.dp.toPx(), height = size.height)
                )
                // Subtle folded corner cue
                val f = 10.dp.toPx()
                val fold = Path().apply {
                    moveTo(size.width - f, 0f)
                    lineTo(size.width, f)
                    lineTo(size.width - f, f)
                    close()
                }
                drawPath(fold, color = accent.copy(alpha = 0.30f))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(start = 4.dp)
            ) {
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = ext.uppercase().take(4),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${doc.pageCount}p",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }

        if (doc.hasPassword || doc.scannedImagePdf) {
            Surface(
                color = Color(0xFF0D1C33).copy(alpha = 0.85f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
            ) {
                Icon(
                    imageVector = if (doc.hasPassword) Icons.Rounded.Lock else Icons.Rounded.Scanner,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier
                        .padding(2.dp)
                        .size(11.dp)
                )
            }
        }
    }
}

/**
 * Samsung Notes style full-bleed portrait cover preview for Grid View cards.
 */
@Composable
fun DocumentCoverPreview(
    doc: DocumentEntity,
    modifier: Modifier = Modifier,
    pdfEngine: PdfEngine? = null
) {
    val ext = doc.extension.lowercase()
    val accent = when (ext) {
        "pdf" -> Color(0xFFE85D3F)
        "epub" -> Color(0xFF0E7C6B)
        "docx", "doc" -> Color(0xFF2563EB)
        "xlsx", "xls" -> Color(0xFF15803D)
        "pptx", "ppt" -> Color(0xFFC2410C)
        "jpg", "jpeg", "png", "webp" -> Color(0xFF7C3AED)
        else -> Color(0xFF475569)
    }
    val thumbFile = doc.thumbnailPath?.let { File(it) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape(18.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (thumbFile != null && thumbFile.exists()) {
            AsyncImage(
                model = thumbFile,
                contentDescription = doc.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (renderedPdfThumb != null) {
            Image(
                bitmap = renderedPdfThumb!!.asImageBitmap(),
                contentDescription = doc.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Samsung Notes clean lined-sheet preview for formats without a page thumbnail
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = Color(0xFFFCFBF8))
                drawRect(
                    color = accent,
                    topLeft = Offset.Zero,
                    size = Size(width = size.width, height = 6.dp.toPx())
                )
                val step = size.height / 9f
                for (i in 2..7) {
                    val y = step * i
                    drawLine(
                        color = Color(0xFFE2E6F0),
                        start = Offset(size.width * 0.12f, y),
                        end = Offset(size.width * 0.88f, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    color = accent.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = ext.uppercase().take(4),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = doc.title.substringBeforeLast('.').take(30),
                    color = Color(0xFF283548),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }

        // Top-end format & page pill
        Surface(
            color = Color(0xFF141824).copy(alpha = 0.78f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "${ext.uppercase().take(4)} • ${doc.pageCount}",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }

        if (doc.hasPassword || doc.scannedImagePdf) {
            Surface(
                color = accent.copy(alpha = 0.92f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = if (doc.hasPassword) Icons.Rounded.Lock else Icons.Rounded.Scanner,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(12.dp)
                )
            }
        }
    }
}

/**
 * Miniature paper preview for Samsung Notes style template selector cards.
 */
@Composable
fun PaperTemplateThumbnail(
    template: BlankPdfTemplate,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = Color(0xFFCBD5E1)
    val marginColor = Color(0xFFFCA5A5)
    Box(
        modifier = modifier
            .size(width = 66.dp, height = 86.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(
                width = if (selected) 2.2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            when (template) {
                BlankPdfTemplate.BLANK -> Unit
                BlankPdfTemplate.LINED -> {
                    val step = size.height / 7f
                    for (i in 1..6) {
                        val y = step * i
                        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }
                BlankPdfTemplate.GRID -> {
                    val rows = 7
                    val cols = 5
                    for (r in 1 until rows) {
                        val y = (size.height / rows) * r
                        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8.dp.toPx())
                    }
                    for (c in 1 until cols) {
                        val x = (size.width / cols) * c
                        drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8.dp.toPx())
                    }
                }
                BlankPdfTemplate.DOTTED -> {
                    for (r in 1..6) {
                        for (c in 1..4) {
                            drawCircle(
                                color = lineColor,
                                radius = 1.3.dp.toPx(),
                                center = Offset((size.width / 5f) * c, (size.height / 7f) * r)
                            )
                        }
                    }
                }
                BlankPdfTemplate.CORNELL_NOTES -> {
                    val topY = size.height * 0.16f
                    val botY = size.height * 0.80f
                    val cueX = size.width * 0.30f
                    drawLine(marginColor, Offset(0f, topY), Offset(size.width, topY), strokeWidth = 1.2.dp.toPx())
                    drawLine(marginColor, Offset(cueX, topY), Offset(cueX, botY), strokeWidth = 1.2.dp.toPx())
                    drawLine(marginColor, Offset(0f, botY), Offset(size.width, botY), strokeWidth = 1.2.dp.toPx())
                    for (i in 2..5) {
                        val y = (size.height / 7f) * i
                        drawLine(lineColor, Offset(cueX + 3.dp.toPx(), y), Offset(size.width, y), strokeWidth = 0.8.dp.toPx())
                    }
                }
            }
        }
    }
}

/**
 * Custom balanced 24x24 geometric ImageVectors for specialized PDF, ink, and document tools.
 */
object WaraqVectors {

    val FountainNib: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqFountainNib",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Pen nib body
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = {
                    moveTo(19.5f, 4.5f)
                    lineTo(15.2f, 2.8f)
                    lineTo(9.4f, 6.9f)
                    lineTo(4.0f, 18.6f)
                    lineTo(5.4f, 20.0f)
                    lineTo(17.1f, 14.6f)
                    lineTo(21.2f, 8.8f)
                    close()
                    moveTo(12.2f, 12.2f)
                    arcTo(1.3f, 1.3f, 0f, true, true, 12.19f, 12.21f)
                    close()
                }
            )
            // Slit to tip
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(4.7f, 19.3f)
                    lineTo(11.1f, 12.9f)
                }
            )
            // Base ferrule
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(14.5f, 3.0f)
                    lineTo(21.0f, 9.5f)
                }
            )
        }.build()
    }

    val SignatureFlourish: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqSignature",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = {
                    moveTo(3f, 19f)
                    lineTo(21f, 19f)
                }
            )
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = {
                    moveTo(4f, 14.5f)
                    curveTo(6.5f, 7.0f, 9.0f, 7.0f, 9.5f, 13.5f)
                    curveTo(10.0f, 16.5f, 12.5f, 9.5f, 14.5f, 12.0f)
                    curveTo(16.0f, 13.8f, 17.5f, 13.5f, 20.5f, 12.5f)
                }
            )
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = {
                    moveTo(17.5f, 3.5f)
                    lineTo(20.5f, 6.5f)
                    lineTo(15.0f, 12.0f)
                    lineTo(12.0f, 12.0f)
                    lineTo(12.0f, 9.0f)
                    close()
                }
            )
        }.build()
    }

    val SmartEraser: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqSmartEraser",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(15.2f, 4.3f)
                    lineTo(20.7f, 9.8f)
                    lineTo(10.5f, 20.0f)
                    lineTo(5.0f, 20.0f)
                    lineTo(2.8f, 17.8f)
                    lineTo(13.0f, 7.6f)
                    close()
                    moveTo(8.5f, 12.0f)
                    lineTo(14.0f, 17.5f)
                    moveTo(10.5f, 20.0f)
                    lineTo(21.0f, 20.0f)
                }
            )
            // Sparkle dot indicating smart stroke removal
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = {
                    moveTo(6.5f, 3.0f)
                    lineTo(7.4f, 5.1f)
                    lineTo(9.5f, 6.0f)
                    lineTo(7.4f, 6.9f)
                    lineTo(6.5f, 9.0f)
                    lineTo(5.6f, 6.9f)
                    lineTo(3.5f, 6.0f)
                    lineTo(5.6f, 5.1f)
                    close()
                }
            )
        }.build()
    }

    val LassoSelect: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqLasso",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(11f, 4f)
                    curveTo(16f, 4f, 20f, 6.9f, 20f, 10.5f)
                    curveTo(20f, 14.1f, 16f, 17f, 11f, 17f)
                    curveTo(6f, 17f, 3f, 14.1f, 3f, 10.5f)
                    curveTo(3f, 6.9f, 6f, 4f, 11f, 4f)
                    close()
                    moveTo(7.5f, 16.5f)
                    curveTo(7.0f, 19.5f, 9.5f, 21f, 12f, 21f)
                }
            )
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = {
                    moveTo(7.5f, 15.2f)
                    arcTo(1.8f, 1.8f, 0f, true, true, 7.49f, 15.21f)
                    close()
                }
            )
        }.build()
    }

    val HighlighterTip: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqHighlighter",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(15.5f, 3.5f)
                    lineTo(20.5f, 8.5f)
                    lineTo(11.5f, 17.5f)
                    lineTo(6.5f, 12.5f)
                    close()
                    moveTo(6.5f, 12.5f)
                    lineTo(4.0f, 17.5f)
                    lineTo(8.5f, 17.5f)
                    lineTo(11.5f, 17.5f)
                }
            )
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(3.5f, 20.5f)
                    lineTo(20.5f, 20.5f)
                }
            )
        }.build()
    }

    val StickyNoteFold: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqStickyNote",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(4f, 4f)
                    lineTo(20f, 4f)
                    lineTo(20f, 15f)
                    lineTo(15f, 20f)
                    lineTo(4f, 20f)
                    close()
                    moveTo(15f, 20f)
                    lineTo(15f, 15f)
                    lineTo(20f, 15f)
                    moveTo(7.5f, 9f)
                    lineTo(16.5f, 9f)
                    moveTo(7.5f, 13f)
                    lineTo(13f, 13f)
                }
            )
        }.build()
    }

    val DualPages: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaraqDualPages",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(3f, 5f)
                    lineTo(10.5f, 5f)
                    lineTo(12f, 6.5f)
                    lineTo(13.5f, 5f)
                    lineTo(21f, 5f)
                    lineTo(21f, 19f)
                    lineTo(13.5f, 19f)
                    lineTo(12f, 20.5f)
                    lineTo(10.5f, 19f)
                    lineTo(3f, 19f)
                    close()
                    moveTo(12f, 6.5f)
                    lineTo(12f, 20.0f)
                    moveTo(5.5f, 9.5f)
                    lineTo(9.5f, 9.5f)
                    moveTo(5.5f, 13.5f)
                    lineTo(9.5f, 13.5f)
                    moveTo(14.5f, 9.5f)
                    lineTo(18.5f, 9.5f)
                    moveTo(14.5f, 13.5f)
                    lineTo(18.5f, 13.5f)
                }
            )
        }.build()
    }
}
