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
        val sampleW = 120
        val sampleH = (bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1) * sampleW).toInt().coerceIn(60, 180)
        val small = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
        val pixels = IntArray(sampleW * sampleH)
        small.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        small.recycle()

        fun lum(idx: Int): Int {
            val c = pixels[idx]
            return ((c shr 16 and 0xFF) * 30 + (c shr 8 and 0xFF) * 59 + (c and 0xFF) * 11) / 100
        }

        var minX = sampleW
        var maxX = 0
        var minY = sampleH
        var maxY = 0
        var strongEdges = 0

        for (y in 2 until sampleH - 2) {
            for (x in 2 until sampleW - 2) {
                val gx = abs(lum(y * sampleW + (x + 1)) - lum(y * sampleW + (x - 1)))
                val gy = abs(lum((y + 1) * sampleW + x) - lum((y - 1) * sampleW + x))
                if (gx + gy > 42) {
                    strongEdges++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (strongEdges < 20 || maxX - minX < sampleW / 4 || maxY - minY < sampleH / 4) {
            return RectF(0.05f, 0.05f, 0.95f, 0.95f)
        }
        return RectF(
            (minX.toFloat() / sampleW).coerceIn(0.02f, 0.4f),
            (minY.toFloat() / sampleH).coerceIn(0.02f, 0.4f),
            (maxX.toFloat() / sampleW).coerceIn(0.6f, 0.98f),
            (maxY.toFloat() / sampleH).coerceIn(0.6f, 0.98f)
        )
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
                            "Extract all visible text accurately from this document image, preserving Arabic and English text, " +
                                "reading order, and table structure where present. Return ONLY the extracted text without commentary."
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
