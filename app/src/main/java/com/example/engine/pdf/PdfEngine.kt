package com.example.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.example.data.annotations.PageAnnotations
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.multipdf.Splitter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class PdfOutlineNode(
    val title: String,
    val pageIndex: Int,
    val level: Int
)

enum class PagePaperSize(val widthPt: Float, val heightPt: Float, val labelAr: String, val labelEn: String) {
    A4(PDRectangle.A4.width, PDRectangle.A4.height, "A4 قياسي", "A4 Standard"),
    LETTER(PDRectangle.LETTER.width, PDRectangle.LETTER.height, "رسالة Letter", "US Letter"),
    A5(PDRectangle.A5.width, PDRectangle.A5.height, "A5 مدمج", "A5 Compact"),
    LEGAL(PDRectangle.LEGAL.width, PDRectangle.LEGAL.height, "قانوني Legal", "Legal")
}

class PdfEngine(private val context: Context) {

    init {
        runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
    }

    private val renderMutex = Mutex()

    // Keep rendered pages within a small fraction of the app heap on low-memory devices.
    private val bitmapCache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 12L).coerceIn(4L * 1024 * 1024L, 16L * 1024 * 1024L).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun clearCacheForFile(filePath: String) {
        val snapshot = bitmapCache.snapshot()
        snapshot.keys.filter { it.startsWith("$filePath#") }.forEach { bitmapCache.remove(it) }
    }

    suspend fun inspectPdf(file: File, password: String? = null): PdfInspectResult = withContext(Dispatchers.IO) {
        // PdfRenderer reads the document from its file descriptor. Avoid loading a very
        // large PDF into PDFBox's object graph just to show the first page.
        val rendererCount = getPageCountViaRenderer(file)
        if (rendererCount <= 0) {
            return@withContext PdfInspectResult(
                pageCount = 0,
                isEncrypted = false,
                needsPassword = false,
                isLikelyScanned = false
            )
        }

        // Text sampling is optional metadata. On large files, skip it to avoid a
        // second full-document allocation that can terminate the app on phones.
        if (file.length() > 8L * 1024L * 1024L) {
            return@withContext PdfInspectResult(
                pageCount = rendererCount,
                isEncrypted = false,
                needsPassword = false,
                isLikelyScanned = false
            )
        }

        runCatching {
            val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
            doc.use { pd ->
                val count = pd.numberOfPages
                val encrypted = pd.isEncrypted
                val sampleText = if (count > 0) {
                    val stripper = PDFTextStripper().apply {
                        startPage = 1
                        endPage = minOf(3, count)
                    }
                    stripper.getText(pd).trim()
                } else ""
                PdfInspectResult(
                    pageCount = count,
                    isEncrypted = encrypted,
                    needsPassword = false,
                    isLikelyScanned = count > 0 && sampleText.length < 15
                )
            }
        }.getOrElse { err ->
            if (err is InvalidPasswordException) {
                PdfInspectResult(pageCount = rendererCount, isEncrypted = true, needsPassword = true, isLikelyScanned = false)
            } else {
                PdfInspectResult(pageCount = rendererCount, isEncrypted = false, needsPassword = false, isLikelyScanned = false)
            }
        }
    }

    private fun getPageCountViaRenderer(file: File): Int {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int,
        isThumbnail: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeWidth = targetWidthPx.coerceIn(120, 1800)
        val cacheKey = "${file.absolutePath}#${file.lastModified()}#$pageIndex#$safeWidth#$isThumbnail"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        renderMutex.withLock {
            bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return@withLock it }
            if (!file.exists()) return@withLock null

            val preferredConfig = Bitmap.Config.RGB_565
            val firstTry = renderPageAtWidth(file, pageIndex, safeWidth, preferredConfig)
            val bitmap = firstTry ?: run {
                // A large/complex page can exceed the remaining heap. Drop cached
                // pages and retry at a lower resolution instead of crashing the app.
                bitmapCache.evictAll()
                renderPageAtWidth(file, pageIndex, (safeWidth * 0.65f).toInt().coerceAtLeast(480), Bitmap.Config.RGB_565)
            }
            if (bitmap != null) bitmapCache.put(cacheKey, bitmap)
            bitmap
        }
    }

    private fun renderPageAtWidth(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int,
        config: Bitmap.Config
    ): Bitmap? {
        var allocated: Bitmap? = null
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val width = targetWidthPx.coerceIn(320, 1800)
                        val height = (width * aspect).toInt().coerceIn(320, 2600)
                        allocated = Bitmap.createBitmap(width, height, config)
                        val bitmap = allocated ?: return null
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (oom: OutOfMemoryError) {
            allocated?.recycle()
            null
        } catch (_: Exception) {
            allocated?.recycle()
            null
        }
    }

    suspend fun generateFirstPageThumbnail(file: File, outFile: File): String? = withContext(Dispatchers.IO) {
        val bmp = renderPageBitmap(file, 0, 320, isThumbnail = true) ?: return@withContext null
        runCatching {
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun extractPageText(file: File, pageIndex: Int, password: String? = null): String =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
                doc.use { pd ->
                    if (pageIndex < 0 || pageIndex >= pd.numberOfPages) return@use ""
                    val stripper = PDFTextStripper().apply {
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                    }
                    stripper.getText(pd).trim()
                }
            }.getOrDefault("")
        }

    suspend fun extractAllPagesText(file: File, password: String? = null): List<Pair<Int, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
                doc.use { pd ->
                    val stripper = PDFTextStripper()
                    (0 until pd.numberOfPages).map { idx ->
                        stripper.startPage = idx + 1
                        stripper.endPage = idx + 1
                        idx to stripper.getText(pd).trim()
                    }
                }
            }.getOrDefault(emptyList())
        }

    suspend fun extractOutline(file: File, password: String? = null): List<PdfOutlineNode> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
                doc.use { pd ->
                    val outline = pd.documentCatalog.documentOutline ?: return@use emptyList()
                    val result = mutableListOf<PdfOutlineNode>()
                    fun walk(item: PDOutlineItem?, level: Int) {
                        var curr = item
                        while (curr != null) {
                            val destPage = runCatching { curr.findDestinationPage(pd) }.getOrNull()
                            val idx = if (destPage != null) pd.pages.indexOf(destPage).coerceAtLeast(0) else 0
                            result.add(PdfOutlineNode(curr.title ?: "Section", idx, level))
                            walk(curr.firstChild, level + 1)
                            curr = curr.nextSibling
                        }
                    }
                    walk(outline.firstChild, 0)
                    result
                }
            }.getOrDefault(emptyList())
        }

    // --- Page Management Operations ---

    suspend fun addBlankPage(file: File, insertAtIndex: Int, size: PagePaperSize = PagePaperSize.A4): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(file).use { pd ->
                    val newPage = PDPage(PDRectangle(size.widthPt, size.heightPt))
                    val targetIdx = insertAtIndex.coerceIn(0, pd.numberOfPages)
                    if (targetIdx >= pd.numberOfPages) {
                        pd.addPage(newPage)
                    } else {
                        val existing = pd.getPage(targetIdx)
                        pd.pages.insertBefore(newPage, existing)
                    }
                    saveDocumentAtomically(pd, file)
                    clearCacheForFile(file.absolutePath)
                    pd.numberOfPages
                }
            }
        }

    suspend fun deletePage(file: File, pageIndex: Int): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { pd ->
                require(pd.numberOfPages > 1) { "Cannot delete the last remaining page." }
                require(pageIndex in 0 until pd.numberOfPages) { "Invalid page index" }
                pd.removePage(pageIndex)
                saveDocumentAtomically(pd, file)
                clearCacheForFile(file.absolutePath)
                pd.numberOfPages
            }
        }
    }

    suspend fun rotatePage(file: File, pageIndex: Int, deltaDegrees: Int = 90): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(file).use { pd ->
                    val page = pd.getPage(pageIndex)
                    page.rotation = (page.rotation + deltaDegrees) % 360
                    saveDocumentAtomically(pd, file)
                    clearCacheForFile(file.absolutePath)
                }
            }
        }

    suspend fun duplicatePage(file: File, pageIndex: Int): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { pd ->
                val imported = pd.importPage(pd.getPage(pageIndex))
                // importPage appends to end; move right after source page
                if (pageIndex + 1 < pd.numberOfPages - 1) {
                    val anchor = pd.getPage(pageIndex + 1)
                    pd.pages.remove(imported)
                    pd.pages.insertBefore(imported, anchor)
                }
                saveDocumentAtomically(pd, file)
                clearCacheForFile(file.absolutePath)
                pd.numberOfPages
            }
        }
    }

    suspend fun reorderPages(file: File, newOrderIndices: List<Int>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { pd ->
                val originals = (0 until pd.numberOfPages).map { pd.getPage(it) }
                require(newOrderIndices.size == originals.size) { "Page order count mismatch" }
                val newDoc = PDDocument()
                newDoc.use { target ->
                    newOrderIndices.forEach { oldIdx ->
                        target.importPage(originals[oldIdx])
                    }
                    saveDocumentAtomically(target, file)
                }
                clearCacheForFile(file.absolutePath)
            }
        }
    }

    suspend fun resizeAllPages(file: File, size: PagePaperSize): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { pd ->
                val targetRect = PDRectangle(size.widthPt, size.heightPt)
                for (i in 0 until pd.numberOfPages) {
                    pd.getPage(i).mediaBox = targetRect
                }
                saveDocumentAtomically(pd, file)
                clearCacheForFile(file.absolutePath)
            }
        }
    }

    suspend fun extractPages(sourceFile: File, pageIndicesZeroBased: List<Int>, outFile: File): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(pageIndicesZeroBased.isNotEmpty()) { "No pages selected" }
                PDDocument.load(sourceFile).use { src ->
                    PDDocument().use { outDoc ->
                        pageIndicesZeroBased.sorted().forEach { idx ->
                            if (idx in 0 until src.numberOfPages) {
                                outDoc.importPage(src.getPage(idx))
                            }
                        }
                        outDoc.save(outFile)
                        outDoc.numberOfPages
                    }
                }
            }
        }

    suspend fun insertPdfIntoPdf(targetFile: File, sourceToInsert: File, insertAtIndex: Int): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(targetFile).use { target ->
                    PDDocument.load(sourceToInsert).use { insertDoc ->
                        val anchor = if (insertAtIndex in 0 until target.numberOfPages) {
                            target.getPage(insertAtIndex)
                        } else null
                        for (i in 0 until insertDoc.numberOfPages) {
                            val imported = target.importPage(insertDoc.getPage(i))
                            if (anchor != null) {
                                target.pages.remove(imported)
                                target.pages.insertBefore(imported, anchor)
                            }
                        }
                        saveDocumentAtomically(target, targetFile)
                        clearCacheForFile(targetFile.absolutePath)
                        target.numberOfPages
                    }
                }
            }
        }

    suspend fun replacePageWithPdfFirstPage(targetFile: File, pageIndex: Int, replacementPdf: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(targetFile).use { target ->
                    PDDocument.load(replacementPdf).use { repl ->
                        require(repl.numberOfPages > 0) { "Replacement file has no pages" }
                        require(pageIndex in 0 until target.numberOfPages) { "Invalid page index" }
                        val existing = target.getPage(pageIndex)
                        val imported = target.importPage(repl.getPage(0))
                        target.pages.remove(imported)
                        target.pages.insertBefore(imported, existing)
                        target.pages.remove(existing)
                        saveDocumentAtomically(target, targetFile)
                        clearCacheForFile(targetFile.absolutePath)
                    }
                }
            }
        }

    suspend fun mergePdfs(inputFiles: List<File>, outFile: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(inputFiles.size >= 2) { "Select at least 2 PDF files to merge" }
            val merger = PDFMergerUtility()
            merger.destinationFileName = outFile.absolutePath
            inputFiles.forEach { merger.addSource(it) }
            merger.mergeDocuments(null)
            inspectPdf(outFile).pageCount
        }
    }

    suspend fun splitPdfEveryNPages(sourceFile: File, pagesPerSplit: Int, outputDir: File, baseName: String): Result<List<File>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeChunk = pagesPerSplit.coerceAtLeast(1)
                PDDocument.load(sourceFile).use { pd ->
                    val splitter = Splitter().apply { setSplitAtPage(safeChunk) }
                    val parts = splitter.split(pd)
                    val outFiles = mutableListOf<File>()
                    parts.forEachIndexed { idx, partDoc ->
                        partDoc.use { part ->
                            val out = File(outputDir, "${baseName}_part_${idx + 1}.pdf")
                            part.save(out)
                            outFiles.add(out)
                        }
                    }
                    outFiles
                }
            }
        }

    suspend fun compressPdf(sourceFile: File, outFile: File, jpegQuality: Int = 65): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        PDDocument().use { outDoc ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { page ->
                                    val w = (page.width * 1.4f).toInt().coerceIn(480, 1400)
                                    val h = (page.height * 1.4f).toInt().coerceIn(480, 2000)
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                    val pdPage = PDPage(PDRectangle(page.width.toFloat(), page.height.toFloat()))
                                    outDoc.addPage(pdPage)
                                    val stream = ByteArrayOutputStream()
                                    bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(30, 90), stream)
                                    bmp.recycle()
                                    val pdImg = JPEGFactory.createFromByteArray(outDoc, stream.toByteArray())
                                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream(outDoc, pdPage).use { cs ->
                                        cs.drawImage(pdImg, 0f, 0f, page.width.toFloat(), page.height.toFloat())
                                    }
                                }
                            }
                            outDoc.save(outFile)
                        }
                    }
                }
                outFile.length()
            }
        }

    suspend fun protectPdfWithPassword(sourceFile: File, outFile: File, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(password.length >= 4) { "Password must be at least 4 characters" }
                PDDocument.load(sourceFile).use { pd ->
                    val ap = AccessPermission()
                    val policy = StandardProtectionPolicy(password, password, ap).apply {
                        encryptionKeyLength = 128
                    }
                    pd.protect(policy)
                    pd.save(outFile)
                }
            }
        }

    suspend fun removePdfPassword(sourceFile: File, outFile: File, currentPassword: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(sourceFile, currentPassword).use { pd ->
                    pd.isAllSecurityToBeRemoved = true
                    pd.save(outFile)
                }
            }
        }

    suspend fun exportPagesAsImages(
        sourceFile: File,
        outDir: File,
        baseName: String,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        quality: Int = 90
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = when (format) {
                Bitmap.CompressFormat.JPEG -> "jpg"
                Bitmap.CompressFormat.WEBP_LOSSY, Bitmap.CompressFormat.WEBP_LOSSLESS -> "webp"
                else -> "png"
            }
            val files = mutableListOf<File>()
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val out = File(outDir, "${baseName}_page_${i + 1}.$ext")
                            FileOutputStream(out).use { fos -> bmp.compress(format, quality, fos) }
                            bmp.recycle()
                            files.add(out)
                        }
                    }
                }
            }
            files
        }
    }

    /**
     * Renders every page of [sourceFile] and flattens all Waraq annotations (strokes, shapes,
     * Arabic text boxes, sticky notes, highlights, signatures, stamps, images) into a clean
     * shareable PDF document using native Android PdfDocument + HarfBuzz shaping.
     */
    suspend fun exportFlattenedAnnotatedPdf(
        sourceFile: File,
        outFile: File,
        annotationsByPage: Map<Int, PageAnnotations>,
        paperStyle: PaperBackgroundStyle = PaperBackgroundStyle.BLANK
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outPdf = PdfDocument()
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val renderW = (page.width * 2).coerceIn(600, 1800)
                            val renderH = (page.height * 2).coerceIn(800, 2500)
                            val pageBmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            pageBmp.eraseColor(Color.WHITE)
                            page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                            val pdfPage = outPdf.startPage(pageInfo)
                            val canvas = pdfPage.canvas
                            val matrix = Matrix().apply {
                                setScale(page.width.toFloat() / renderW, page.height.toFloat() / renderH)
                            }
                            canvas.drawBitmap(pageBmp, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
                            pageBmp.recycle()

                            AnnotationCanvasRenderer.drawPaperBackground(
                                canvas = canvas,
                                widthPx = page.width.toFloat(),
                                heightPx = page.height.toFloat(),
                                paperStyle = paperStyle,
                                nightMode = false
                            )

                            val pageAnn = annotationsByPage[i]
                            if (pageAnn != null && !pageAnn.isEmpty()) {
                                AnnotationCanvasRenderer.drawAnnotationsOnCanvas(
                                    context = context,
                                    canvas = canvas,
                                    widthPx = page.width.toFloat(),
                                    heightPx = page.height.toFloat(),
                                    annotations = pageAnn
                                )
                            }
                            outPdf.finishPage(pdfPage)
                        }
                    }
                }
            }
            FileOutputStream(outFile).use { fos -> outPdf.writeTo(fos) }
            outPdf.close()
            outFile
        }
    }

    suspend fun exportFlattenedAnnotatedImages(
        sourceFile: File,
        isImageSource: Boolean,
        outDir: File,
        baseName: String,
        annotationsByPage: Map<Int, PageAnnotations>,
        paperStyle: PaperBackgroundStyle,
        format: Bitmap.CompressFormat,
        quality: Int = 92
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = if (format == Bitmap.CompressFormat.JPEG) "jpg" else "png"
            val files = mutableListOf<File>()
            if (isImageSource) {
                val src = android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath)
                    ?: throw IllegalStateException("Cannot decode image")
                val outBmp = src.copy(Bitmap.Config.ARGB_8888, true)
                src.recycle()
                val canvas = Canvas(outBmp)
                AnnotationCanvasRenderer.drawPaperBackground(canvas, outBmp.width.toFloat(), outBmp.height.toFloat(), paperStyle, false)
                annotationsByPage[0]?.let {
                    AnnotationCanvasRenderer.drawAnnotationsOnCanvas(
                        context = context,
                        canvas = canvas,
                        widthPx = outBmp.width.toFloat(),
                        heightPx = outBmp.height.toFloat(),
                        annotations = it
                    )
                }
                val out = File(outDir, "${baseName}_page_1.$ext")
                FileOutputStream(out).use { fos -> outBmp.compress(format, quality, fos) }
                outBmp.recycle()
                files.add(out)
            } else {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val w = (page.width * 2).coerceIn(720, 1800)
                                val h = (page.height * 2).coerceIn(960, 2400)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val canvas = Canvas(bmp)
                                AnnotationCanvasRenderer.drawPaperBackground(canvas, w.toFloat(), h.toFloat(), paperStyle, false)
                                annotationsByPage[i]?.let {
                                    AnnotationCanvasRenderer.drawAnnotationsOnCanvas(
                                        context = context,
                                        canvas = canvas,
                                        widthPx = w.toFloat(),
                                        heightPx = h.toFloat(),
                                        annotations = it
                                    )
                                }
                                val out = File(outDir, "${baseName}_page_${i + 1}.$ext")
                                FileOutputStream(out).use { fos -> bmp.compress(format, quality, fos) }
                                bmp.recycle()
                                files.add(out)
                            }
                        }
                    }
                }
            }
            files
        }
    }

    private fun saveDocumentAtomically(pd: PDDocument, targetFile: File) {
        val tmp = File(targetFile.parentFile, "${targetFile.name}.tmp")
        pd.save(tmp)
        if (targetFile.exists()) targetFile.delete()
        tmp.renameTo(targetFile)
    }
}

data class PdfInspectResult(
    val pageCount: Int,
    val isEncrypted: Boolean,
    val needsPassword: Boolean,
    val isLikelyScanned: Boolean
)
