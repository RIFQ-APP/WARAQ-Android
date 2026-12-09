package com.example.engine.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

enum class DocumentFilterMode {
    ORIGINAL, ENHANCED_COLOR, CLEAN_WHITEBOARD, HIGH_CONTRAST_BW
}

class OcrAndImageEngine(private val context: Context) {

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val visionModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    /**
     * Automatically detects the high-contrast paper bounding box inside a camera photo
     * using edge luminance gradients, returning normalized [0f..1f] coordinates.
     */
    fun detectDocumentBounds(bitmap: Bitmap): RectF {
        // Work on a small copy so edge analysis stays fast on mid-range phones.
        val sampleW = 160
        val sampleH = (bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1) * sampleW)
            .toInt().coerceIn(100, 260)
        val small = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
        val pixels = IntArray(sampleW * sampleH)
        small.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        small.recycle()

        fun luminance(x: Int, y: Int): Int {
            val color = pixels[y * sampleW + x]
            return ((color shr 16 and 0xFF) * 30 +
                (color shr 8 and 0xFF) * 59 +
                (color and 0xFF) * 11) / 100
        }

        val verticalEdges = IntArray(sampleW)
        val horizontalEdges = IntArray(sampleH)
        for (y in 2 until sampleH - 2) {
            for (x in 2 until sampleW - 2) {
                val gx = abs(luminance(x + 1, y) - luminance(x - 1, y))
                val gy = abs(luminance(x, y + 1) - luminance(x, y - 1))
                if (gx > 34) verticalEdges[x]++
                if (gy > 34) horizontalEdges[y]++
            }
        }

        // Smooth the projections over 5 pixels to tolerate slightly skewed page edges.
        fun bestWindow(scores: IntArray, from: Int, to: Int): Pair<Int, Int> {
            var bestIndex = from.coerceIn(2, scores.lastIndex - 2)
            var bestScore = 0
            for (index in (from.coerceIn(2, scores.lastIndex - 2))..(to.coerceIn(2, scores.lastIndex - 2))) {
                val score = scores[index - 2] + scores[index - 1] + scores[index] +
                    scores[index + 1] + scores[index + 2]
                if (score > bestScore) {
                    bestScore = score
                    bestIndex = index
                }
            }
            return bestIndex to bestScore
        }

        val (leftIndex, leftScore) = bestWindow(verticalEdges, 3, (sampleW * 0.38f).toInt())
        val (rightIndex, rightScore) = bestWindow(verticalEdges, (sampleW * 0.62f).toInt(), sampleW - 4)
        val (topIndex, topScore) = bestWindow(horizontalEdges, 3, (sampleH * 0.38f).toInt())
        val (bottomIndex, bottomScore) = bestWindow(horizontalEdges, (sampleH * 0.62f).toInt(), sampleH - 4)

        val detectedLeft = if (leftScore >= sampleH * 0.12f) leftIndex.toFloat() / sampleW else 0.035f
        val detectedRight = if (rightScore >= sampleH * 0.12f) rightIndex.toFloat() / sampleW else 0.965f
        val detectedTop = if (topScore >= sampleW * 0.12f) topIndex.toFloat() / sampleH else 0.025f
        val detectedBottom = if (bottomScore >= sampleW * 0.12f) bottomIndex.toFloat() / sampleH else 0.975f

        val left = (detectedLeft - 0.012f).coerceIn(0.01f, 0.42f)
        val right = (detectedRight + 0.012f).coerceIn(0.58f, 0.99f)
        val top = (detectedTop - 0.012f).coerceIn(0.01f, 0.42f)
        val bottom = (detectedBottom + 0.012f).coerceIn(0.58f, 0.99f)

        // If edge evidence is weak or contradictory, retain nearly the whole photo
        // rather than cutting off the page content based on text edges.
        return if (right - left < 0.35f || bottom - top < 0.35f) {
            RectF(0.02f, 0.02f, 0.98f, 0.98f)
        } else {
            RectF(left, top, right, bottom)
        }
    }

    fun cropAndRotateBitmap(bitmap: Bitmap, normalizedCrop: RectF?, rotationDeg: Float): Bitmap {
        val crop = normalizedCrop ?: RectF(0f, 0f, 1f, 1f)
        val left = (crop.left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
        val top = (crop.top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
        val width = ((crop.width()) * bitmap.width).toInt().coerceIn(1, bitmap.width - left)
        val height = ((crop.height()) * bitmap.height).toInt().coerceIn(1, bitmap.height - top)
        val matrix = Matrix().apply {
            if (rotationDeg != 0f) postRotate(rotationDeg)
        }
        return Bitmap.createBitmap(bitmap, left, top, width, height, matrix, true)
    }

    fun applyDocumentFilter(source: Bitmap, mode: DocumentFilterMode): Bitmap {
        if (mode == DocumentFilterMode.ORIGINAL) return source
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cm = ColorMatrix()
        when (mode) {
            DocumentFilterMode.ENHANCED_COLOR -> {
                val contrast = 1.25f
                val translate = (-0.5f * contrast + 0.5f) * 255f
                cm.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate + 12f,
                        0f, contrast, 0f, 0f, translate + 12f,
                        0f, 0f, contrast, 0f, translate + 12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            DocumentFilterMode.CLEAN_WHITEBOARD -> {
                // Boost white paper background & darken ink
                val contrast = 1.55f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 28f
                cm.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            DocumentFilterMode.HIGH_CONTRAST_BW -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.0f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 20f
                val threshold = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(gray)
                cm.postConcat(threshold)
            }
            DocumentFilterMode.ORIGINAL -> Unit
        }
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    /**
     * 100% offline on-device OCR for Latin/English text using ML Kit.
     */
    suspend fun recognizeTextOfflineLatin(bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = latinRecognizer.process(image).await()
            Result.success(result.text.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("WaraqOCR", "Offline ML Kit OCR failed", e)
            Result.failure(e)
        }
    }

    /**
     * High-accuracy bilingual Arabic + English OCR via Gemini Vision (requires user AI opt-in & internet).
     */
    suspend fun recognizeTextArabicBilingualCloud(bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {
        try {
            val scaled = scaleDownForVision(bitmap, 1600)
            val response = withTimeout(60_000L) {
                visionModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Transcribe ALL visible text in this document image, including handwritten notes, handwriting in Arabic and English, cursive writing, annotations, margin notes, and printed text. " +
                                "Preserve the original language, spelling, reading order, line breaks, headings, numbers, and table structure as closely as possible. " +
                                "If a handwritten word is uncertain, mark it as [غير واضح] rather than inventing text. Return ONLY the transcription without commentary."
                        )
                    }
                )
            }
            if (scaled !== bitmap) scaled.recycle()
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) Result.failure(IllegalStateException("No text recognized."))
            else Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("WaraqOCR", "Cloud Arabic OCR failed", e)
            Result.failure(e)
        }
    }

    /**
     * Builds a real searchable PDF containing each scanned/enhanced page image plus
     * an invisible searchable text layer (and caches text in Waraq Room search index).
     */
    suspend fun createSearchablePdf(
        pages: List<Pair<Bitmap, String>>,
        outFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(pages.isNotEmpty()) { "No pages to export" }
            PDDocument().use { doc ->
                val embeddedFont = runCatching {
                    context.resources.openRawResource(R.font.ibm_plex_sans_arabic).use { stream ->
                        PDType0Font.load(doc, stream, true)
                    }
                }.getOrNull()

                pages.forEach { (bmp, recognizedText) ->
                    val pageW = PDRectangle.A4.width
                    val pageH = PDRectangle.A4.height
                    val page = PDPage(PDRectangle(pageW, pageH))
                    doc.addPage(page)

                    val jpegStream = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, jpegStream)
                    val pdImage = JPEGFactory.createFromByteArray(doc, jpegStream.toByteArray())

                    val scale = minOf((pageW - 24f) / bmp.width.coerceAtLeast(1), (pageH - 24f) / bmp.height.coerceAtLeast(1))
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val drawX = (pageW - drawW) / 2f
                    val drawY = (pageH - drawH) / 2f

                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImage, drawX, drawY, drawW, drawH)

                        if (recognizedText.isNotBlank() && embeddedFont != null) {
                            cs.beginText()
                            cs.setFont(embeddedFont, 10f)
                            cs.setRenderingMode(RenderingMode.NEITHER)
                            cs.newLineAtOffset(36f, pageH - 48f)
                            val lines = recognizedText.split("\n").take(60)
                            lines.forEach { line ->
                                val safeLine = line.filter { ch ->
                                    runCatching { embeddedFont.encode(ch.toString()); true }.getOrDefault(false)
                                }
                                if (safeLine.isNotBlank()) {
                                    runCatching { cs.showText(safeLine) }
                                }
                                cs.newLineAtOffset(0f, -12f)
                            }
                            cs.endText()
                        }
                    }
                }
                doc.save(outFile)
            }
            outFile
        }
    }

    private fun scaleDownForVision(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
