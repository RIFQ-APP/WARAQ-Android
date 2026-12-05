package com.example.engine.formats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Html
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import com.example.data.annotations.PageAnnotations
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

enum class BlankPdfTemplate {
    BLANK, LINED, GRID, DOTTED, CORNELL_NOTES
}

data class EpubChapter(
    val title: String,
    val plainText: String,
    val index: Int
)

data class ParsedDocumentContent(
    val title: String,
    val formatLabel: String,
    val sections: List<EpubChapter>,
    val warningMessage: String? = null
)

class DocumentFormatEngine(private val context: Context) {

    private fun arabicTypeface(): Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic)
    }.getOrNull() ?: Typeface.DEFAULT

    suspend fun createTemplatePdf(
        outFile: File,
        template: BlankPdfTemplate,
        pageCount: Int = 1,
        titleText: String = ""
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context.applicationContext)
            com.tom_roush.pdfbox.pdmodel.PDDocument().use { pd ->
                val pageW = com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4.width
                val pageH = com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4.height
                val font = runCatching {
                    context.resources.openRawResource(R.font.ibm_plex_sans_arabic).use { stream ->
                        com.tom_roush.pdfbox.pdmodel.font.PDType0Font.load(pd, stream, true)
                    }
                }.getOrNull()

                for (i in 0 until pageCount.coerceIn(1, 50)) {
                    val page = com.tom_roush.pdfbox.pdmodel.PDPage(
                        com.tom_roush.pdfbox.pdmodel.common.PDRectangle(pageW, pageH)
                    )
                    pd.addPage(page)

                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream(pd, page).use { cs ->
                        when (template) {
                            BlankPdfTemplate.BLANK -> Unit
                            BlankPdfTemplate.LINED -> {
                                cs.setStrokingColor(0.83f, 0.86f, 0.92f)
                                cs.setLineWidth(0.8f)
                                var y = pageH - 72f
                                while (y > 48f) {
                                    cs.moveTo(40f, y)
                                    cs.lineTo(pageW - 40f, y)
                                    cs.stroke()
                                    y -= 26f
                                }
                            }
                            BlankPdfTemplate.GRID -> {
                                cs.setStrokingColor(0.83f, 0.86f, 0.92f)
                                cs.setLineWidth(0.7f)
                                var x = 40f
                                while (x <= pageW - 40f) {
                                    cs.moveTo(x, 40f)
                                    cs.lineTo(x, pageH - 40f)
                                    cs.stroke()
                                    x += 24f
                                }
                                var y = 40f
                                while (y <= pageH - 40f) {
                                    cs.moveTo(40f, y)
                                    cs.lineTo(pageW - 40f, y)
                                    cs.stroke()
                                    y += 24f
                                }
                            }
                            BlankPdfTemplate.DOTTED -> {
                                cs.setNonStrokingColor(0.58f, 0.64f, 0.72f)
                                var y = 48f
                                while (y <= pageH - 48f) {
                                    var x = 48f
                                    while (x <= pageW - 48f) {
                                        cs.addRect(x, y, 1.5f, 1.5f)
                                        cs.fill()
                                        x += 22f
                                    }
                                    y += 22f
                                }
                            }
                            BlankPdfTemplate.CORNELL_NOTES -> {
                                cs.setStrokingColor(0.88f, 0.11f, 0.28f)
                                cs.setLineWidth(1.1f)
                                cs.moveTo(40f, pageH - 88f); cs.lineTo(pageW - 40f, pageH - 88f); cs.stroke()
                                cs.moveTo(168f, 130f); cs.lineTo(168f, pageH - 88f); cs.stroke()
                                cs.moveTo(40f, 130f); cs.lineTo(pageW - 40f, 130f); cs.stroke()

                                cs.setStrokingColor(0.83f, 0.86f, 0.92f)
                                cs.setLineWidth(0.8f)
                                var y = pageH - 114f
                                while (y > 135f) {
                                    cs.moveTo(174f, y)
                                    cs.lineTo(pageW - 40f, y)
                                    cs.stroke()
                                    y -= 24f
                                }
                            }
                        }

                        if (i == 0 && titleText.isNotBlank() && font != null) {
                            val safeTitle = titleText.filter { ch ->
                                runCatching { font.encode(ch.toString()); true }.getOrDefault(false)
                            }
                            if (safeTitle.isNotBlank()) {
                                cs.beginText()
                                cs.setFont(font, 16f)
                                cs.setNonStrokingColor(0.09f, 0.11f, 0.18f)
                                cs.newLineAtOffset(48f, pageH - 54f)
                                runCatching { cs.showText(safeTitle) }
                                cs.endText()
                            }
                        }
                    }
                }
                pd.save(outFile)
            }
            outFile
        }
    }

    suspend fun imagesToPdf(bitmaps: List<Bitmap>, outFile: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(bitmaps.isNotEmpty()) { "No images provided" }
            val doc = PdfDocument()
            bitmaps.forEachIndexed { idx, bmp ->
                val pageW = 595
                val pageH = 842
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val margin = 24f
                val availW = pageW - margin * 2
                val availH = pageH - margin * 2
                val scale = minOf(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f
                val dest = android.graphics.RectF(left, top, left + drawW, top + drawH)
                canvas.drawBitmap(bmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                doc.finishPage(page)
            }
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            outFile
        }
    }

    suspend fun imageFilesToPdf(imageFiles: List<File>, outFile: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmaps = imageFiles.mapNotNull { BitmapFactory.decodeFile(it.absolutePath) }
            try {
                imagesToPdf(bitmaps, outFile).getOrThrow()
            } finally {
                bitmaps.forEach { it.recycle() }
            }
        }
    }

    suspend fun parseDocument(file: File, extension: String): ParsedDocumentContent = withContext(Dispatchers.IO) {
        when (extension.lowercase()) {
            "epub" -> parseEpub(file)
            "docx" -> parseDocx(file)
            "xlsx" -> parseXlsx(file)
            "pptx" -> parsePptx(file)
            "rtf" -> parseRtf(file)
            "txt" -> parseTxt(file)
            "doc", "xls", "ppt" -> parseLegacyBinaryOrFallback(file, extension)
            else -> parseTxt(file)
        }
    }

    suspend fun convertTextSectionsToPdf(
        title: String,
        sections: List<EpubChapter>,
        outFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            val pageW = 595
            val pageH = 842
            val margin = 48f
            val contentW = (pageW - margin * 2).toInt()
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E3A8AL.toInt()
                textSize = 15f
                typeface = Typeface.create(arabicTypeface(), Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF171D2EL.toInt()
                textSize = 11.5f
                typeface = arabicTypeface()
            }

            var pageNum = 1
            var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var cursorY = margin

            fun newPage() {
                doc.finishPage(currentPage)
                pageNum++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                cursorY = margin
            }

            val docHeader = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentW).build()
            currentPage.canvas.save()
            currentPage.canvas.translate(margin, cursorY)
            docHeader.draw(currentPage.canvas)
            currentPage.canvas.restore()
            cursorY += docHeader.height + 16f

            sections.forEach { chapter ->
                if (chapter.title.isNotBlank()) {
                    val chLayout = StaticLayout.Builder.obtain(chapter.title, 0, chapter.title.length, titlePaint, contentW).build()
                    if (cursorY + chLayout.height > pageH - margin) newPage()
                    currentPage.canvas.save()
                    currentPage.canvas.translate(margin, cursorY)
                    chLayout.draw(currentPage.canvas)
                    currentPage.canvas.restore()
                    cursorY += chLayout.height + 8f
                }

                val paragraphs = chapter.plainText.split("\n").filter { it.isNotBlank() }
                paragraphs.forEach { para ->
                    val layout = StaticLayout.Builder.obtain(para, 0, para.length, bodyPaint, contentW).build()
                    if (cursorY + layout.height > pageH - margin) {
                        newPage()
                    }
                    currentPage.canvas.save()
                    currentPage.canvas.translate(margin, cursorY)
                    layout.draw(currentPage.canvas)
                    currentPage.canvas.restore()
                    cursorY += layout.height + 6f
                }
                cursorY += 12f
            }

            doc.finishPage(currentPage)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            outFile
        }
    }

    suspend fun exportAsWordDocx(
        title: String,
        pagesText: List<Pair<Int, String>>,
        annotationsByPage: Map<Int, PageAnnotations>,
        outFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            fun escXml(raw: String): String = raw
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")

            fun paragraphXml(text: String, bold: Boolean = false): String {
                val rPr = if (bold) "<w:rPr><w:b/></w:rPr>" else ""
                return "<w:p><w:r>$rPr<w:t xml:space=\"preserve\">${escXml(text)}</w:t></w:r></w:p>"
            }

            val bodySb = StringBuilder()
            bodySb.append(paragraphXml(title, bold = true))
            val allPages = (pagesText.map { it.first } + annotationsByPage.keys).distinct().sorted()
            if (allPages.isEmpty()) {
                bodySb.append(paragraphXml(""))
            } else {
                allPages.forEach { pageIdx ->
                    bodySb.append(paragraphXml("--- Page ${pageIdx + 1} ---", bold = true))
                    val txt = pagesText.firstOrNull { it.first == pageIdx }?.second.orEmpty()
                    txt.split("\n").filter { it.isNotBlank() }.forEach { line ->
                        bodySb.append(paragraphXml(line))
                    }
                    val pageAnn = annotationsByPage[pageIdx]
                    if (pageAnn != null) {
                        val textNotes = pageAnn.items.filter { it.text.isNotBlank() }
                        if (textNotes.isNotEmpty()) {
                            bodySb.append(paragraphXml("[Annotations]", bold = true))
                            textNotes.forEach { item ->
                                bodySb.append(paragraphXml("• ${item.type.name}: ${item.text}"))
                            }
                        }
                    }
                }
            }

            val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>""".trimIndent()

            val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>""".trimIndent()

            val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodySb
    <w:sectPr/>
  </w:body>
</w:document>""".trimIndent()

            ZipOutputStream(FileOutputStream(outFile)).use { zos ->
                fun putEntry(name: String, xml: String) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(xml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                putEntry("[Content_Types].xml", contentTypes)
                putEntry("_rels/.rels", rootRels)
                putEntry("word/document.xml", documentXml)
            }
            outFile
        }
    }

    private fun parseTxt(file: File): ParsedDocumentContent {
        val bytes = file.readBytes()
        val text = decodeUtf8OrArabic(bytes)
        val chunks = text.chunked(3500).mapIndexed { idx, chunk ->
            EpubChapter(title = if (idx == 0) file.nameWithoutExtension else "Part ${idx + 1}", plainText = chunk, index = idx)
        }.ifEmpty { listOf(EpubChapter(file.nameWithoutExtension, "", 0)) }
        return ParsedDocumentContent(file.nameWithoutExtension, "TXT", chunks)
    }

    private fun parseRtf(file: File): ParsedDocumentContent {
        val raw = file.readText(Charsets.ISO_8859_1)
        val stripped = stripRtf(raw)
        val chunks = stripped.chunked(3500).mapIndexed { idx, chunk ->
            EpubChapter(title = if (idx == 0) file.nameWithoutExtension else "Section ${idx + 1}", plainText = chunk, index = idx)
        }.ifEmpty { listOf(EpubChapter(file.nameWithoutExtension, stripped, 0)) }
        return ParsedDocumentContent(file.nameWithoutExtension, "RTF", chunks)
    }

    private fun parseEpub(file: File): ParsedDocumentContent {
        return runCatching {
            ZipFile(file).use { zip ->
                val containerEntry = zip.getEntry("META-INF/container.xml")
                val opfPath = if (containerEntry != null) {
                    extractAttributeFromXml(zip.getInputStream(containerEntry).readBytes(), "rootfile", "full-path")
                } else null

                val opfEntry = opfPath?.let { zip.getEntry(it) }
                    ?: zip.entries().asSequence().firstOrNull { it.name.endsWith(".opf", ignoreCase = true) }

                val chapters = mutableListOf<EpubChapter>()
                if (opfEntry != null) {
                    val baseDir = opfEntry.name.substringBeforeLast('/', "")
                    val opfXml = zip.getInputStream(opfEntry).readBytes()
                    val manifest = mutableMapOf<String, String>()
                    val spineIds = mutableListOf<String>()

                    val parser = XmlPullParserFactory.newInstance().newPullParser()
                    parser.setInput(opfXml.inputStream(), "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG) {
                            when (parser.name) {
                                "item" -> {
                                    val id = parser.getAttributeValue(null, "id")
                                    val href = parser.getAttributeValue(null, "href")
                                    if (id != null && href != null) manifest[id] = href
                                }
                                "itemref" -> {
                                    parser.getAttributeValue(null, "idref")?.let { spineIds.add(it) }
                                }
                            }
                        }
                        event = parser.next()
                    }

                    spineIds.forEachIndexed { idx, idRef ->
                        val href = manifest[idRef] ?: return@forEachIndexed
                        val fullPath = if (baseDir.isEmpty()) href else "$baseDir/$href"
                        val entry = zip.getEntry(fullPath) ?: zip.getEntry(href) ?: return@forEachIndexed
                        val htmlStr = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).readText()
                        val titleMatch = Regex("<title>(.*?)</title>|<h1[^>]*>(.*?)</h1>", RegexOption.IGNORE_CASE)
                            .find(htmlStr)?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }
                            ?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_COMPACT).toString().trim() }
                            ?: "Chapter ${idx + 1}"
                        val plain = Html.fromHtml(htmlStr, Html.FROM_HTML_MODE_COMPACT).toString()
                            .replace(Regex("\n{3,}"), "\n\n").trim()
                        if (plain.isNotBlank()) {
                            chapters.add(EpubChapter(title = titleMatch, plainText = plain, index = chapters.size))
                        }
                    }
                }

                if (chapters.isEmpty()) {
                    // Fallback: read all html/xhtml entries in zip
                    zip.entries().asSequence()
                        .filter { it.name.endsWith(".html", true) || it.name.endsWith(".xhtml", true) }
                        .sortedBy { it.name }
                        .forEachIndexed { idx, entry ->
                            val htmlStr = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).readText()
                            val plain = Html.fromHtml(htmlStr, Html.FROM_HTML_MODE_COMPACT).toString().trim()
                            if (plain.isNotBlank()) {
                                chapters.add(EpubChapter("Chapter ${idx + 1}", plain, idx))
                            }
                        }
                }

                ParsedDocumentContent(
                    title = file.nameWithoutExtension,
                    formatLabel = "EPUB",
                    sections = chapters.ifEmpty { listOf(EpubChapter(file.nameWithoutExtension, "Empty EPUB", 0)) }
                )
            }
        }.getOrElse {
            ParsedDocumentContent(file.nameWithoutExtension, "EPUB", listOf(EpubChapter("Error", it.localizedMessage ?: "Cannot parse EPUB", 0)))
        }
    }

    private fun parseDocx(file: File): ParsedDocumentContent {
        return runCatching {
            ZipFile(file).use { zip ->
                val docEntry = zip.getEntry("word/document.xml")
                    ?: return@use parseLegacyBinaryOrFallback(file, "docx")
                val xml = zip.getInputStream(docEntry).readBytes()
                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(xml.inputStream(), "UTF-8")

                val sb = StringBuilder()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            val name = parser.name.substringAfter(':')
                            if (name == "t") {
                                sb.append(parser.nextText())
                            } else if (name == "tab") {
                                sb.append("\t")
                            } else if (name == "br") {
                                sb.append("\n")
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            val name = parser.name.substringAfter(':')
                            if (name == "p" || name == "tr") {
                                sb.append("\n")
                            }
                        }
                    }
                    event = parser.next()
                }
                val text = sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
                val sections = text.chunked(3500).mapIndexed { idx, chunk ->
                    EpubChapter(if (idx == 0) file.nameWithoutExtension else "Page ${idx + 1}", chunk, idx)
                }.ifEmpty { listOf(EpubChapter(file.nameWithoutExtension, "", 0)) }
                ParsedDocumentContent(file.nameWithoutExtension, "DOCX", sections)
            }
        }.getOrElse { parseLegacyBinaryOrFallback(file, "docx") }
    }

    private fun parseXlsx(file: File): ParsedDocumentContent {
        return runCatching {
            ZipFile(file).use { zip ->
                val sharedStrings = mutableListOf<String>()
                zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
                    val parser = XmlPullParserFactory.newInstance().newPullParser()
                    parser.setInput(zip.getInputStream(entry), "UTF-8")
                    var inSi = false
                    val cellSb = StringBuilder()
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                val name = parser.name.substringAfter(':')
                                if (name == "si") {
                                    inSi = true
                                    cellSb.clear()
                                } else if (inSi && name == "t") {
                                    cellSb.append(parser.nextText())
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name.substringAfter(':') == "si") {
                                    sharedStrings.add(cellSb.toString())
                                    inSi = false
                                }
                            }
                        }
                        event = parser.next()
                    }
                }

                val sheets = zip.entries().asSequence()
                    .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
                    .sortedBy { it.name }
                    .mapIndexed { idx, sheetEntry ->
                        val parser = XmlPullParserFactory.newInstance().newPullParser()
                        parser.setInput(zip.getInputStream(sheetEntry), "UTF-8")
                        val sb = StringBuilder()
                        var cellType = ""
                        var inVal = false
                        val rowCells = mutableListOf<String>()
                        var event = parser.eventType
                        while (event != XmlPullParser.END_DOCUMENT) {
                            when (event) {
                                XmlPullParser.START_TAG -> {
                                    when (parser.name.substringAfter(':')) {
                                        "row" -> rowCells.clear()
                                        "c" -> cellType = parser.getAttributeValue(null, "t") ?: ""
                                        "v" -> inVal = true
                                    }
                                }
                                XmlPullParser.TEXT -> {
                                    if (inVal) {
                                        val raw = parser.text ?: ""
                                        val resolved = if (cellType == "s") {
                                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                        } else raw
                                        rowCells.add(resolved)
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    when (parser.name.substringAfter(':')) {
                                        "v" -> inVal = false
                                        "row" -> if (rowCells.isNotEmpty()) sb.append(rowCells.joinToString("  |  ")).append("\n")
                                    }
                                }
                            }
                            event = parser.next()
                        }
                        EpubChapter("Sheet ${idx + 1}", sb.toString().trim(), idx)
                    }.toList()

                ParsedDocumentContent(
                    title = file.nameWithoutExtension,
                    formatLabel = "XLSX",
                    sections = sheets.ifEmpty { listOf(EpubChapter("Sheet 1", "Empty spreadsheet", 0)) }
                )
            }
        }.getOrElse { parseLegacyBinaryOrFallback(file, "xlsx") }
    }

    private fun parsePptx(file: File): ParsedDocumentContent {
        return runCatching {
            ZipFile(file).use { zip ->
                val slides = zip.entries().asSequence()
                    .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
                    .sortedBy {
                        Regex("slide(\\d+)\\.xml").find(it.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    }
                    .mapIndexed { idx, slideEntry ->
                        val parser = XmlPullParserFactory.newInstance().newPullParser()
                        parser.setInput(zip.getInputStream(slideEntry), "UTF-8")
                        val sb = StringBuilder()
                        var event = parser.eventType
                        while (event != XmlPullParser.END_DOCUMENT) {
                            when (event) {
                                XmlPullParser.START_TAG -> {
                                    if (parser.name.substringAfter(':') == "t") {
                                        sb.append(parser.nextText()).append(" ")
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    if (parser.name.substringAfter(':') == "p") sb.append("\n")
                                }
                            }
                            event = parser.next()
                        }
                        EpubChapter("Slide ${idx + 1}", sb.toString().replace(Regex("\n{3,}"), "\n\n").trim(), idx)
                    }.toList()

                ParsedDocumentContent(
                    title = file.nameWithoutExtension,
                    formatLabel = "PPTX",
                    sections = slides.ifEmpty { listOf(EpubChapter("Slide 1", "Empty presentation", 0)) }
                )
            }
        }.getOrElse { parseLegacyBinaryOrFallback(file, "pptx") }
    }

    private fun parseLegacyBinaryOrFallback(file: File, ext: String): ParsedDocumentContent {
        val head = file.inputStream().use {
            val buf = ByteArray(16)
            val n = it.read(buf)
            if (n > 0) String(buf, 0, n, Charsets.ISO_8859_1) else ""
        }
        if (head.startsWith("{\\rtf")) return parseRtf(file)
        if (head.startsWith("PK")) {
            return when (ext.lowercase()) {
                "doc" -> parseDocx(file)
                "xls" -> parseXlsx(file)
                "ppt" -> parsePptx(file)
                else -> parseTxt(file)
            }
        }
        // Binary OLE2 (.doc / .xls / .ppt): extract readable text runs honestly and notify user
        val bytes = file.readBytes()
        val extracted = extractReadableRunsFromBinary(bytes)
        return ParsedDocumentContent(
            title = file.nameWithoutExtension,
            formatLabel = ext.uppercase(),
            sections = listOf(EpubChapter(file.nameWithoutExtension, extracted.ifBlank { "No plain text runs found in binary $ext." }, 0)),
            warningMessage = "Legacy binary .$ext format detected. Extracted readable text runs; for full layout fidelity convert to .${ext}x or PDF."
        )
    }

    private fun extractReadableRunsFromBinary(bytes: ByteArray): String {
        val sb = StringBuilder()
        var current = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126 || c == 10 || c == 13) {
                current.append(c.toChar())
            } else {
                if (current.length >= 6) {
                    sb.append(current).append('\n')
                }
                current.clear()
            }
        }
        if (current.length >= 6) sb.append(current)
        return sb.toString().take(20_000)
    }

    private fun extractAttributeFromXml(xmlBytes: ByteArray, tag: String, attr: String): String? {
        return runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(xmlBytes.inputStream(), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == tag) {
                    return parser.getAttributeValue(null, attr)
                }
                event = parser.next()
            }
            null
        }.getOrNull()
    }

    private fun stripRtf(rtf: String): String {
        val sb = StringBuilder()
        var i = 0
        var depth = 0
        var skipDepth = Int.MAX_VALUE
        while (i < rtf.length) {
            when (val ch = rtf[i]) {
                '{' -> {
                    depth++
                    i++
                }
                '}' -> {
                    if (depth <= skipDepth) skipDepth = Int.MAX_VALUE
                    depth = (depth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    if (i + 1 >= rtf.length) break
                    val next = rtf[i + 1]
                    if (next == '\\' || next == '{' || next == '}') {
                        if (depth < skipDepth) sb.append(next)
                        i += 2
                    } else if (next == '\'') {
                        val hex = rtf.substring(i + 2, (i + 4).coerceAtMost(rtf.length))
                        val code = hex.toIntOrNull(16)
                        if (code != null && depth < skipDepth) sb.append(code.toChar())
                        i += 4
                    } else {
                        var j = i + 1
                        while (j < rtf.length && (rtf[j].isLetter() || rtf[j] == '*')) j++
                        val word = rtf.substring(i + 1, j)
                        while (j < rtf.length && (rtf[j].isDigit() || rtf[j] == '-')) j++
                        if (j < rtf.length && rtf[j] == ' ') j++
                        if (word in listOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "header", "footer")) {
                            skipDepth = depth
                        } else if (word == "par" || word == "line") {
                            if (depth < skipDepth) sb.append('\n')
                        } else if (word == "tab") {
                            if (depth < skipDepth) sb.append('\t')
                        }
                        i = j
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (depth < skipDepth) sb.append(ch)
                    i++
                }
            }
        }
        return sb.toString().trim()
    }

    private fun decodeUtf8OrArabic(bytes: ByteArray): String {
        val utf8 = bytes.toString(Charsets.UTF_8)
        return if (utf8.contains('\uFFFD')) {
            bytes.toString(Charset.forName("Windows-1256"))
        } else {
            utf8
        }
    }
}
