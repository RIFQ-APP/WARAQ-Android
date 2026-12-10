package com.example.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.annotations.AnnotationItem
import com.example.data.annotations.AnnotationItemType
import com.example.data.annotations.DrawStroke
import com.example.data.annotations.InkToolType
import com.example.data.annotations.PageAnnotations
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class PaperBackgroundStyle {
    BLANK, LINED, GRID, DOTTED
}

object AnnotationCanvasRenderer {

    fun drawPaperBackground(
        canvas: Canvas,
        widthPx: Float,
        heightPx: Float,
        paperStyle: PaperBackgroundStyle,
        nightMode: Boolean
    ) {
        if (paperStyle == PaperBackgroundStyle.BLANK) return
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (nightMode) 0xFF334155L.toInt() else 0xFFD4DCEB.toInt()
            strokeWidth = (widthPx / 650f).coerceIn(1f, 2.2f)
            style = Paint.Style.STROKE
        }
        val step = (widthPx / 20f).coerceIn(22f, 52f)

        when (paperStyle) {
            PaperBackgroundStyle.BLANK -> Unit
            PaperBackgroundStyle.LINED -> {
                var y = step * 1.6f
                while (y < heightPx - step) {
                    canvas.drawLine(step * 0.8f, y, widthPx - step * 0.8f, y, linePaint)
                    y += step
                }
            }
            PaperBackgroundStyle.GRID -> {
                var x = step
                while (x < widthPx - step * 0.5f) {
                    canvas.drawLine(x, step * 0.6f, x, heightPx - step * 0.6f, linePaint)
                    x += step
                }
                var y = step
                while (y < heightPx - step * 0.5f) {
                    canvas.drawLine(step * 0.6f, y, widthPx - step * 0.6f, y, linePaint)
                    y += step
                }
            }
            PaperBackgroundStyle.DOTTED -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (nightMode) 0xFF475569L.toInt() else 0xFF94A3B8.toInt()
                    style = Paint.Style.FILL
                }
                val r = (widthPx / 340f).coerceIn(1.3f, 2.8f)
                var y = step
                while (y < heightPx - step * 0.5f) {
                    var x = step
                    while (x < widthPx - step * 0.5f) {
                        canvas.drawCircle(x, y, r, dotPaint)
                        x += step
                    }
                    y += step
                }
            }
        }
    }

    fun drawAnnotationsOnCanvas(
        context: Context,
        canvas: Canvas,
        widthPx: Float,
        heightPx: Float,
        annotations: PageAnnotations,
        renderInk: Boolean = true,
        renderItems: Boolean = true
    ) {
        val arabicTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic)
        }.getOrNull() ?: Typeface.DEFAULT

        if (renderInk) {
            annotations.strokes.forEach { stroke ->
                drawStroke(canvas, widthPx, heightPx, stroke)
            }
        }

        if (renderItems) {
            annotations.items.forEach { item ->
                drawItem(canvas, widthPx, heightPx, item, arabicTypeface)
            }
        }
    }

    private fun drawStroke(canvas: Canvas, w: Float, h: Float, stroke: DrawStroke) {
        if (stroke.points.isEmpty()) return
        val baseColor = stroke.colorArgb.toInt()
        val effectiveAlpha = when (stroke.tool) {
            InkToolType.HIGHLIGHTER -> (stroke.alpha * 0.38f).coerceIn(0.1f, 0.7f)
            InkToolType.PENCIL -> (stroke.alpha * 0.76f).coerceIn(0.15f, 1f)
            InkToolType.CRAYON -> (stroke.alpha * 0.88f).coerceIn(0.2f, 1f)
            InkToolType.CALLIGRAPHY -> stroke.alpha.coerceIn(0.1f, 1f)
            else -> stroke.alpha.coerceIn(0.1f, 1f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = (effectiveAlpha * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeCap = if (stroke.tool == InkToolType.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            val mult = when (stroke.tool) {
                InkToolType.HIGHLIGHTER -> 3.0f
                InkToolType.CRAYON -> 1.85f
                InkToolType.CALLIGRAPHY -> 1.35f
                InkToolType.PENCIL -> 0.78f
                else -> 1.0f
            }
            strokeWidth = (stroke.widthNorm * w * mult).coerceAtLeast(1.5f)
            if (stroke.tool == InkToolType.PENCIL) {
                pathEffect = DashPathEffect(floatArrayOf(5f, 1.4f), 0f)
            }
        }

        if (stroke.points.size == 1) {
            val pt = stroke.points.first()
            val dotPaint = Paint(paint).apply { style = Paint.Style.FILL }
            canvas.drawCircle(pt.x * w, pt.y * h, paint.strokeWidth / 2f, dotPaint)
            return
        }

        when (stroke.tool) {
            InkToolType.CALLIGRAPHY -> {
                // A broad nib impression with pressure-responsive width, suitable for lettering.
                for (i in 0 until stroke.points.size - 1) {
                    val p0 = stroke.points[i]
                    val p1 = stroke.points[i + 1]
                    val pressure = ((p0.pressure + p1.pressure) / 2f).coerceIn(0.2f, 1.5f)
                    paint.strokeWidth = (stroke.widthNorm * w * (0.9f + pressure * 0.9f) * 1.35f).coerceAtLeast(1.8f)
                    canvas.drawLine(p0.x * w, p0.y * h, p1.x * w, p1.y * h, paint)
                }
            }
            InkToolType.INK_PEN -> {
                // Smooth quadratic fountain pen curves with natural pressure tapering
                for (i in 0 until stroke.points.size - 1) {
                    val p0 = stroke.points[i]
                    val p1 = stroke.points[i + 1]
                    val avgPressure = ((p0.pressure + p1.pressure) / 2f).coerceIn(0.22f, 1.55f)
                    paint.strokeWidth = (stroke.widthNorm * w * (0.48f + avgPressure * 0.92f)).coerceAtLeast(1.4f)
                    val cx = ((p0.x + p1.x) * 0.5f) * w
                    val cy = ((p0.y + p1.y) * 0.5f) * h
                    val seg = Path().apply {
                        moveTo(p0.x * w, p0.y * h)
                        quadTo(p0.x * w, p0.y * h, cx, cy)
                        lineTo(p1.x * w, p1.y * h)
                    }
                    canvas.drawPath(seg, paint)
                }
            }
            InkToolType.PENCIL -> {
                // Pressure-sensitive graphite grain
                for (i in 0 until stroke.points.size - 1) {
                    val p0 = stroke.points[i]
                    val p1 = stroke.points[i + 1]
                    val avgP = ((p0.pressure + p1.pressure) / 2f).coerceIn(0.25f, 1.4f)
                    paint.alpha = ((effectiveAlpha * (0.55f + avgP * 0.35f)).coerceIn(0.18f, 1f) * 255).toInt()
                    paint.strokeWidth = (stroke.widthNorm * w * (0.55f + avgP * 0.55f)).coerceAtLeast(1.2f)
                    canvas.drawLine(p0.x * w, p0.y * h, p1.x * w, p1.y * h, paint)
                }
            }
            else -> {
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x * w, first.y * h)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    val midX = ((prev.x + curr.x) / 2f) * w
                    val midY = ((prev.y + curr.y) / 2f) * h
                    path.quadTo(prev.x * w, prev.y * h, midX, midY)
                }
                val last = stroke.points.last()
                path.lineTo(last.x * w, last.y * h)
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun drawItem(
        canvas: Canvas,
        w: Float,
        h: Float,
        item: AnnotationItem,
        typeface: Typeface
    ) {
        val left = item.x * w
        val top = item.y * h
        val boxW = (item.width * w).coerceAtLeast(16f)
        val boxH = (item.height * h).coerceAtLeast(16f)
        val rect = RectF(left, top, left + boxW, top + boxH)

        canvas.save()
        if (item.rotationDeg != 0f) {
            canvas.rotate(item.rotationDeg, rect.centerX(), rect.centerY())
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.colorArgb.toInt()
            alpha = (item.alpha * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = (item.strokeWidthNorm * w).coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        when (item.type) {
            AnnotationItemType.TEXT_HIGHLIGHT -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = item.colorArgb.toInt()
                    alpha = 95
                    style = Paint.Style.FILL
                }
                canvas.drawRect(rect, p)
            }
            AnnotationItemType.TEXT_UNDERLINE -> {
                canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, strokePaint)
            }
            AnnotationItemType.TEXT_STRIKETHROUGH -> {
                canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), strokePaint)
            }
            AnnotationItemType.TEXT_SQUIGGLY -> {
                val path = Path()
                path.moveTo(rect.left, rect.bottom)
                var cx = rect.left
                val step = 10f
                var up = true
                while (cx < rect.right) {
                    val nx = (cx + step).coerceAtMost(rect.right)
                    val ny = if (up) rect.bottom - 5f else rect.bottom + 2f
                    path.lineTo(nx, ny)
                    cx = nx
                    up = !up
                }
                canvas.drawPath(path, strokePaint)
            }
            AnnotationItemType.RECTANGLE -> canvas.drawRect(rect, strokePaint)
            AnnotationItemType.OVAL -> canvas.drawOval(rect, strokePaint)
            AnnotationItemType.LINE -> {
                val endpoints = item.text.split(",").mapNotNull { it.toFloatOrNull() }
                if (endpoints.size == 4) {
                    canvas.drawLine(
                        rect.left + rect.width() * endpoints[0].coerceIn(0f, 1f),
                        rect.top + rect.height() * endpoints[1].coerceIn(0f, 1f),
                        rect.left + rect.width() * endpoints[2].coerceIn(0f, 1f),
                        rect.top + rect.height() * endpoints[3].coerceIn(0f, 1f),
                        strokePaint
                    )
                } else {
                    canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, strokePaint)
                }
            }
            AnnotationItemType.ARROW -> {
                canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), strokePaint)
                val angle = atan2(0.0, (rect.right - rect.left).toDouble())
                val headLen = (strokePaint.strokeWidth * 4.5f).coerceIn(14f, 36f)
                val a1 = angle + Math.toRadians(150.0)
                val a2 = angle - Math.toRadians(150.0)
                canvas.drawLine(
                    rect.right,
                    rect.centerY(),
                    (rect.right + headLen * cos(a1)).toFloat(),
                    (rect.centerY() + headLen * sin(a1)).toFloat(),
                    strokePaint
                )
                canvas.drawLine(
                    rect.right,
                    rect.centerY(),
                    (rect.right + headLen * cos(a2)).toFloat(),
                    (rect.centerY() + headLen * sin(a2)).toFloat(),
                    strokePaint
                )
            }
            AnnotationItemType.CHECK_MARK -> {
                val p = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 1.4f }
                val path = Path().apply {
                    moveTo(rect.left + rect.width() * 0.15f, rect.top + rect.height() * 0.55f)
                    lineTo(rect.left + rect.width() * 0.42f, rect.top + rect.height() * 0.82f)
                    lineTo(rect.left + rect.width() * 0.88f, rect.top + rect.height() * 0.2f)
                }
                canvas.drawPath(path, p)
            }
            AnnotationItemType.CROSS_MARK -> {
                val p = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 1.4f }
                canvas.drawLine(rect.left + 4f, rect.top + 4f, rect.right - 4f, rect.bottom - 4f, p)
                canvas.drawLine(rect.right - 4f, rect.top + 4f, rect.left + 4f, rect.bottom - 4f, p)
            }
            AnnotationItemType.NUMBER_BADGE -> {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = item.colorArgb.toInt()
                    style = Paint.Style.FILL
                }
                val r = minOf(rect.width(), rect.height()) / 2f
                canvas.drawCircle(rect.centerX(), rect.centerY(), r, fill)
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textAlign = Paint.Align.CENTER
                    textSize = r * 1.15f
                    this.typeface = Typeface.create(typeface, Typeface.BOLD)
                }
                canvas.drawText(item.numberValue.toString(), rect.centerX(), rect.centerY() + tp.textSize * 0.35f, tp)
            }
            AnnotationItemType.CHECKBOX -> {
                canvas.drawRoundRect(rect, 6f, 6f, strokePaint)
                if (item.checked) {
                    val path = Path().apply {
                        moveTo(rect.left + rect.width() * 0.2f, rect.top + rect.height() * 0.52f)
                        lineTo(rect.left + rect.width() * 0.44f, rect.top + rect.height() * 0.78f)
                        lineTo(rect.left + rect.width() * 0.82f, rect.top + rect.height() * 0.22f)
                    }
                    canvas.drawPath(path, strokePaint)
                }
            }
            AnnotationItemType.STICKY_NOTE,
            AnnotationItemType.SIDE_COMMENT -> {
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (item.type == AnnotationItemType.STICKY_NOTE) 0xFFFEF08A.toInt() else 0xFFE0E7FF.toInt()
                    style = Paint.Style.FILL
                }
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = item.colorArgb.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                canvas.drawRoundRect(rect, 10f, 10f, bg)
                canvas.drawRoundRect(rect, 10f, 10f, border)
                drawWrappedText(canvas, item.text, rect, Color.BLACK, (w / 420f) * 12f, typeface)
            }
            AnnotationItemType.ORIGINAL_TEXT_EDIT -> {
                val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.FILL
                }
                canvas.drawRect(rect, mask)
                drawWrappedText(canvas, item.text, rect, item.colorArgb.toInt(), (w / 420f) * item.fontSizeSp, typeface)
            }
            AnnotationItemType.TEXT_BOX,
            AnnotationItemType.WATERMARK,
            AnnotationItemType.DATE_STAMP,
            AnnotationItemType.HYPERLINK,
            AnnotationItemType.EDUCATIONAL_STICKER -> {
                if (item.type == AnnotationItemType.EDUCATIONAL_STICKER) {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = item.colorArgb.toInt()
                        alpha = 36
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(rect, 14f, 14f, bg)
                }
                val content = if (item.type == AnnotationItemType.EDUCATIONAL_STICKER && item.text.isBlank()) {
                    item.stickerKey
                } else {
                    item.text
                }
                if (item.type == AnnotationItemType.WATERMARK) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = item.colorArgb.toInt()
                        alpha = (item.alpha * 255f).toInt().coerceIn(0, 255)
                        textSize = (w / 420f * item.fontSizeSp).coerceIn(12f, 180f)
                        textAlign = Paint.Align.CENTER
                        this.typeface = if (item.bold) Typeface.create(typeface, Typeface.BOLD) else typeface
                    }
                    if (item.stickerKey == "TILED") {
                        canvas.save()
                        canvas.rotate(item.rotationDeg, rect.centerX(), rect.centerY())
                        val stepX = (paint.measureText(content) + w * 0.12f).coerceAtLeast(100f)
                        val stepY = (paint.textSize * 3.2f).coerceAtLeast(80f)
                        var y = -h
                        while (y < h * 2f) {
                            var x = -w
                            while (x < w * 2f) {
                                canvas.drawText(content, x, y, paint)
                                x += stepX
                            }
                            y += stepY
                        }
                        canvas.restore()
                    } else {
                        canvas.drawText(content, rect.centerX(), rect.centerY(), paint)
                    }
                } else {
                    drawWrappedText(
                        canvas,
                        content,
                        rect,
                        item.colorArgb.toInt(),
                        (w / 420f) * item.fontSizeSp,
                        if (item.bold) Typeface.create(typeface, Typeface.BOLD) else typeface
                    )
                }
            }
            AnnotationItemType.IMAGE_OVERLAY,
            AnnotationItemType.SIGNATURE -> {
                if (item.imagePath.isNotBlank() && File(item.imagePath).exists()) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(item.imagePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 2200 || bounds.outHeight / sample > 2200 ||
                        (bounds.outWidth / sample.toLong()) * (bounds.outHeight / sample.toLong()) > 4_000_000L
                    ) sample *= 2
                    val bmp = runCatching {
                        BitmapFactory.decodeFile(
                            item.imagePath,
                            BitmapFactory.Options().apply {
                                inSampleSize = sample
                                inPreferredConfig = Bitmap.Config.RGB_565
                            }
                        )
                    }.getOrNull()
                    if (bmp != null) {
                        canvas.drawBitmap(bmp, null, rect, null)
                        bmp.recycle()
                    }
                }
            }
        }
        canvas.restore()
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        rect: RectF,
        textColor: Int,
        textSizePx: Float,
        typeface: Typeface
    ) {
        if (text.isBlank()) return
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = textSizePx.coerceAtLeast(11f)
            this.typeface = typeface
        }
        val availWidth = (rect.width() - 12f).toInt().coerceAtLeast(24)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, availWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        canvas.save()
        canvas.translate(rect.left + 6f, rect.top + 6f)
        layout.draw(canvas)
        canvas.restore()
    }
}
