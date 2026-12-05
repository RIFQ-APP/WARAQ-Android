package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.stringsFor
import com.example.core.settings.ThemeMode
import com.example.data.annotations.AnnotationItem
import com.example.data.annotations.AnnotationItemType
import com.example.data.annotations.DrawStroke
import com.example.data.annotations.InkToolType
import com.example.data.annotations.PageAnnotations
import com.example.data.annotations.StrokePoint
import com.example.data.local.StorageStats
import com.example.data.local.StudyNoteType
import com.example.data.local.WaraqDatabase
import com.example.data.local.WaraqRepository
import com.example.engine.formats.BlankPdfTemplate
import com.example.engine.formats.DocumentFormatEngine
import com.example.engine.pdf.PagePaperSize
import com.example.engine.pdf.PdfEngine
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.WaraqTheme
import com.example.ui.viewmodel.DocumentTypeFilter
import com.example.ui.viewmodel.SortOrder
import com.example.ui.viewmodel.WorkspaceFilter
import com.example.ui.viewmodel.WorkspaceViewModel
import java.util.zip.ZipFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name and bilingual strings are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("وَرَق | Waraq", appName)

        val ar = stringsFor(AppLanguage.AR)
        val en = stringsFor(AppLanguage.EN)
        assertTrue(ar.appName.contains("وَرَق"))
        assertTrue(en.tagline.contains("Your Documents"))
    }

    @Test
    fun `annotation serialization roundtrip preserves strokes and items`() {
        val original = PageAnnotations(
            strokes = listOf(
                DrawStroke(
                    tool = InkToolType.INK_PEN,
                    colorArgb = 0xFF1E3A8AL,
                    widthNorm = 0.006f,
                    alpha = 0.9f,
                    points = listOf(StrokePoint(0.1f, 0.2f, 0.8f), StrokePoint(0.4f, 0.5f, 0.6f))
                )
            ),
            items = listOf(
                AnnotationItem(
                    type = AnnotationItemType.STICKY_NOTE,
                    x = 0.2f,
                    y = 0.3f,
                    text = "ملاحظة مهمة",
                    bold = true
                ),
                AnnotationItem(
                    type = AnnotationItemType.HYPERLINK,
                    x = 0.5f,
                    y = 0.6f,
                    text = "Source",
                    url = "https://example.org"
                )
            )
        )
        val strokesJson = PageAnnotations.strokesToJson(original.strokes)
        val itemsJson = PageAnnotations.itemsToJson(original.items)
        val restored = PageAnnotations(
            strokes = PageAnnotations.strokesFromJson(strokesJson),
            items = PageAnnotations.itemsFromJson(itemsJson)
        )
        assertEquals(1, restored.strokes.size)
        assertEquals(InkToolType.INK_PEN, restored.strokes.first().tool)
        assertEquals(2, restored.strokes.first().points.size)
        assertEquals(2, restored.items.size)
        assertEquals("ملاحظة مهمة", restored.items[0].text)
        assertEquals("https://example.org", restored.items[1].url)
    }

    @Test
    fun `format engine parses txt and rtf and creates template pdf`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val engine = DocumentFormatEngine(context)
            val dir = File(context.cacheDir, "test_formats_${System.currentTimeMillis()}").apply { mkdirs() }

            val txtFile = File(dir, "arabic_sample.txt").apply {
                writeText("مرحبًا بكم في تطبيق ورق\nHello Waraq", Charsets.UTF_8)
            }
            val parsedTxt = engine.parseDocument(txtFile, "txt")
            assertTrue(parsedTxt.sections.first().plainText.contains("تطبيق ورق"))

            val rtfFile = File(dir, "sample.rtf").apply {
                writeText("{\\rtf1\\ansi Hello \\par World}")
            }
            val parsedRtf = engine.parseDocument(rtfFile, "rtf")
            assertTrue(parsedRtf.sections.first().plainText.contains("Hello"))

            val pdfOut = File(dir, "cornell.pdf")
            val created = engine.createTemplatePdf(pdfOut, BlankPdfTemplate.CORNELL_NOTES, 2, "Physics Notes")
            assertTrue(created.isSuccess)
            assertTrue(pdfOut.exists() && pdfOut.length() > 100)

            dir.deleteRecursively()
        }
    }

    @Test
    fun `pdf engine page management split merge protect and unlock succeed`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val pdfEngine = PdfEngine(context)
            val formatEngine = DocumentFormatEngine(context)
            val dir = File(context.cacheDir, "test_pdf_${System.currentTimeMillis()}").apply { mkdirs() }

            val pdf1 = File(dir, "doc1.pdf")
            formatEngine.createTemplatePdf(pdf1, BlankPdfTemplate.LINED, 2, "Doc 1").getOrThrow()
            assertEquals(2, pdfEngine.inspectPdf(pdf1).pageCount)

            // Add blank page, duplicate, rotate, delete
            val afterAdd = pdfEngine.addBlankPage(pdf1, 1, PagePaperSize.A4).getOrThrow()
            assertEquals(3, afterAdd)
            assertTrue(pdfEngine.rotatePage(pdf1, 0, 90).isSuccess)
            val afterDup = pdfEngine.duplicatePage(pdf1, 0).getOrThrow()
            assertEquals(4, afterDup)
            val afterDel = pdfEngine.deletePage(pdf1, 3).getOrThrow()
            assertEquals(3, afterDel)

            // Extract and merge
            val extracted = File(dir, "extracted.pdf")
            assertEquals(2, pdfEngine.extractPages(pdf1, listOf(0, 2), extracted).getOrThrow())
            val merged = File(dir, "merged.pdf")
            assertEquals(5, pdfEngine.mergePdfs(listOf(pdf1, extracted), merged).getOrThrow())

            // Split
            val splitParts = pdfEngine.splitPdfEveryNPages(merged, 2, dir, "split").getOrThrow()
            assertEquals(3, splitParts.size)

            // Protect & authorized unlock
            val locked = File(dir, "locked.pdf")
            assertTrue(pdfEngine.protectPdfWithPassword(extracted, locked, "12345").isSuccess)
            assertTrue(pdfEngine.inspectPdf(locked).needsPassword)
            val unlocked = File(dir, "unlocked.pdf")
            assertTrue(pdfEngine.removePdfPassword(locked, unlocked, "12345").isSuccess)
            assertFalse(pdfEngine.inspectPdf(unlocked).needsPassword)

            dir.deleteRecursively()
        }
    }

    @Test
    fun `repository persists documents annotations versions study notes flashcards and search`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WaraqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = WaraqRepository(context, db.waraqDao())

        val folder = repo.createFolder("الجامعة", "#172A4E")
        val sampleFile = File(repo.docsDir, "test_repo.txt").apply { writeText("QED Physics") }
        val doc = repo.registerDocument(
            title = "Physics.txt",
            file = sampleFile,
            extension = "txt",
            mimeType = "text/plain",
            pageCount = 1,
            folderId = folder.id
        )
        repo.savePageTextCache(doc.id, 0, "Maxwell equations and optics")
        assertTrue(repo.searchDocumentIdsByContent("Maxwell").contains(doc.id))

        repo.savePageAnnotations(doc.id, 0, PageAnnotations(strokes = listOf(DrawStroke())))
        repo.createVersionSnapshot(doc.id, "v1")
        val versions = repo.observeVersions(doc.id).first()
        assertEquals(1, versions.size)

        repo.saveStudyNote(doc.id, 0, "Ch1", "Optics", "Refraction law", StudyNoteType.FORMULA)
        val card = repo.saveFlashcard(doc.id, 0, "Snell's Law?", "n1 sin θ1 = n2 sin θ2")
        repo.updateFlashcardMastery(card, 2)
        assertEquals(2, repo.observeFlashcards(doc.id).first().first().masteryLevel)

        repo.moveToTrash(doc.id)
        assertEquals(1, repo.trashedDocuments.first().size)
        repo.restoreFromTrash(doc.id)
        assertEquals(0, repo.trashedDocuments.first().size)

        db.close()
    }

    @Test
    fun `format engine exports valid word docx archive with arabic text and annotations`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val engine = DocumentFormatEngine(context)
            val dir = File(context.cacheDir, "test_docx_${System.currentTimeMillis()}").apply { mkdirs() }
            val docxOut = File(dir, "sample_waraq.docx")

            val annotations = mapOf(
                0 to PageAnnotations(
                    items = listOf(
                        AnnotationItem(
                            type = AnnotationItemType.STICKY_NOTE,
                            x = 0.2f,
                            y = 0.2f,
                            text = "ملاحظة المراجعة"
                        )
                    )
                )
            )
            val result = engine.exportAsWordDocx(
                title = "مستند تجريبي",
                pagesText = listOf(0 to "سطر عربي أول\nSecond English Line"),
                annotationsByPage = annotations,
                outFile = docxOut
            )
            assertTrue(result.isSuccess)
            assertTrue(docxOut.exists() && docxOut.length() > 100)

            ZipFile(docxOut).use { zip ->
                val docXmlEntry = zip.getEntry("word/document.xml")
                assertTrue(docXmlEntry != null)
                val xmlText = zip.getInputStream(docXmlEntry).bufferedReader(Charsets.UTF_8).readText()
                assertTrue(xmlText.contains("مستند تجريبي"))
                assertTrue(xmlText.contains("سطر عربي أول"))
                assertTrue(xmlText.contains("ملاحظة المراجعة"))
            }

            dir.deleteRecursively()
        }
    }

    @Test
    fun `dashboard renders clean search bar, filter button, and speed-dial fab in Arabic RTL`() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = WorkspaceViewModel(context)

        composeRule.setContent {
            WaraqTheme(language = AppLanguage.AR, themeMode = ThemeMode.LIGHT) {
                DashboardScreen(
                    viewModel = vm,
                    documents = emptyList(),
                    recentDocuments = emptyList(),
                    folders = emptyList(),
                    selectedFilter = WorkspaceFilter.ALL,
                    selectedFolderId = null,
                    typeFilter = DocumentTypeFilter.ALL,
                    selectedTagFilter = null,
                    sortOrder = SortOrder.DATE_DESC,
                    searchQuery = "",
                    storageStats = StorageStats(1024L, 1024L * 1024L),
                    isWideScreen = false,
                    onOpenDocument = {},
                    onShareDocument = {},
                    onOpenScanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("dashboard_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("advanced_filter_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_create_fab").assertIsDisplayed()
        composeRule.onNodeWithTag("home_create_fab").performClick()
        composeRule.onNodeWithTag("action_new_pdf").assertIsDisplayed()
        composeRule.onNodeWithTag("action_open_file").assertIsDisplayed()
        composeRule.onNodeWithTag("action_scan_camera").assertIsDisplayed()
    }
}
