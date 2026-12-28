package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.BaseCv
import com.example.data.CvVariant
import com.example.data.ExperienceRole
import com.example.data.NormalizedPoint
import com.example.data.OfflineDocStore
import com.example.data.PdfReadingFilter
import com.example.data.PdfSignaturePlacement
import com.example.data.PdfStroke
import com.example.data.PdfTextNote
import com.example.data.PdfToolKind
import com.example.data.PdfViewMode
import com.example.ui.pdf.PdfAnnotationToolbar
import com.example.ui.pdf.PdfEditBaseCvPane
import com.example.ui.pdf.PdfExtractedTextPane
import com.example.ui.pdf.PdfFilterBar
import com.example.ui.pdf.PdfPageCard
import com.example.ui.pdf.PdfPageOverlayMode
import com.example.ui.pdf.PdfStudioToolDock
import com.example.ui.recalculateAtsAlignment
import com.example.ui.theme.CVAtelierTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfStudioSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun offlineDocStorePersistsStateOverlaysSignaturesAndPageLayout() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = OfflineDocStore(context)
        val docId = "test_cv_offline_02"

        val sigStrokes = listOf(
            PdfStroke(
                tool = PdfToolKind.PEN,
                colorArgb = 0xFF0F172AL,
                strokeWidthNorm = 0.014f,
                points = listOf(NormalizedPoint(0.1f, 0.7f), NormalizedPoint(0.4f, 0.3f), NormalizedPoint(0.8f, 0.6f)),
            ),
        )
        store.saveLastPage(docId, 2)
        store.saveRotation(docId, 90)
        store.saveFilter(docId, PdfReadingFilter.NIGHT)
        store.saveViewMode(docId, PdfViewMode.CONTINUOUS)
        store.saveBookmarks(docId, setOf(0, 2))
        store.savePageLayout(docId, listOf(2, 0, 1), setOf(1))
        store.saveSignatureStrokes(sigStrokes)
        store.saveDocOverlays(
            docId = docId,
            annotationsByPage = mapOf(
                2 to listOf(
                    PdfStroke(
                        tool = PdfToolKind.HIGHLIGHTER,
                        colorArgb = 0xFFF59E0BL,
                        strokeWidthNorm = 0.036f,
                        points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.6f, 0.25f)),
                    ),
                ),
            ),
            notesByPage = mapOf(
                0 to listOf(
                    PdfTextNote(id = "n1", xNorm = 0.4f, yNorm = 0.3f, text = "Quantify impact metric"),
                ),
            ),
            signaturesByPage = mapOf(
                2 to listOf(
                    PdfSignaturePlacement(id = "s1", xNorm = 0.72f, yNorm = 0.86f),
                ),
            ),
        )

        val loaded = store.loadDocState(docId)
        assertEquals(2, loaded.lastPageIndex)
        assertEquals(90, loaded.rotationDegrees)
        assertEquals(PdfReadingFilter.NIGHT, loaded.filter)
        assertEquals(PdfViewMode.CONTINUOUS, loaded.viewMode)
        assertEquals(setOf(0, 2), loaded.bookmarkedPages)
        assertEquals(listOf(2, 0, 1), loaded.pageOrder)
        assertEquals(setOf(1), loaded.hiddenPages)
        assertTrue(loaded.annotationsByPage[2]?.size == 1)
        assertEquals("Quantify impact metric", loaded.notesByPage[0]?.firstOrNull()?.text)
        assertTrue(loaded.signaturesByPage[2]?.size == 1)
        assertTrue(loaded.savedSignatureStrokes.size == 1)
    }

    @Test
    fun recalculateAtsAlignmentUpdatesScoreAfterManualEdit() {
        val variant = CvVariant(
            id = "v1",
            atsMatchScore = 50L,
            matchedKeywords = listOf("Kotlin", "Compose"),
            missingKeywords = listOf("GraphQL", "CI"),
        )
        val result = recalculateAtsAlignment(
            variant = variant,
            headline = "Staff Android Engineer",
            summary = "Expert in Kotlin, Jetpack Compose, GraphQL APIs, and CI automation.",
            skills = listOf("Kotlin", "Compose", "GraphQL"),
            roles = listOf(ExperienceRole("Lead", "Acme", "2023-Now", listOf("Built CI pipelines"))),
            education = "BSc CS",
            projects = "",
        )
        assertEquals(100, result.score)
        assertEquals(4, result.matched.size)
        assertTrue(result.missing.isEmpty())
    }

    @Test
    fun renderPdfStudioComponentsWithoutCrashing() {
        val sampleBmp = Bitmap.createBitmap(400, 560, Bitmap.Config.ARGB_8888)
        val sampleCv = BaseCv(
            id = "cv1",
            title = "Senior Android CV",
            fileName = "android_cv.pdf",
            pageCount = 2L,
            extractedText = "Experienced Kotlin and Jetpack Compose engineer building offline-first mobile apps.",
            detectedSkills = listOf("Kotlin", "Compose", "Coroutines"),
        )
        val sig = listOf(
            PdfStroke(
                tool = PdfToolKind.PEN,
                colorArgb = 0xFF0F172AL,
                strokeWidthNorm = 0.014f,
                points = listOf(NormalizedPoint(0.1f, 0.7f), NormalizedPoint(0.9f, 0.4f)),
            ),
        )
        composeRule.setContent {
            CVAtelierTheme(darkTheme = true) {
                Column {
                    PdfPageCard(
                        bitmap = sampleBmp,
                        loading = false,
                        pageIndex = 0,
                        totalPages = 2,
                        rotationDegrees = 0,
                        filter = PdfReadingFilter.SEPIA,
                        strokes = listOf(
                            PdfStroke(
                                tool = PdfToolKind.PEN,
                                colorArgb = 0xFF0D9488L,
                                strokeWidthNorm = 0.006f,
                                points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.5f, 0.4f)),
                            ),
                        ),
                        notes = listOf(
                            PdfTextNote(id = "n1", xNorm = 0.5f, yNorm = 0.3f, text = "Check dates"),
                        ),
                        signatures = listOf(
                            PdfSignaturePlacement(id = "s1", xNorm = 0.7f, yNorm = 0.85f),
                        ),
                        savedSignatureStrokes = sig,
                        overlayMode = PdfPageOverlayMode.SIGN,
                        activeTool = PdfToolKind.HIGHLIGHTER,
                        activeColorArgb = 0xFFF59E0BL,
                        onAddStroke = {},
                        onTapPage = {},
                        onDoubleTapZoom = {},
                    )
                    PdfAnnotationToolbar(
                        visible = true,
                        activeTool = PdfToolKind.HIGHLIGHTER,
                        activeColorArgb = 0xFFF59E0BL,
                        canUndo = true,
                        hasStrokesOnPage = true,
                        onSelectTool = {},
                        onSelectColor = {},
                        onUndo = {},
                        onClearPage = {},
                        onDone = {},
                    )
                    PdfFilterBar(
                        visible = true,
                        selectedFilter = PdfReadingFilter.NIGHT,
                        onSelectFilter = {},
                    )
                    PdfStudioToolDock(
                        showThumbnails = false,
                        viewMode = PdfViewMode.SINGLE,
                        showFilterBar = true,
                        overlayMode = PdfPageOverlayMode.NOTE,
                        isBookmarked = true,
                        showTextTab = false,
                        showEditCvTab = false,
                        hasLocalFile = true,
                        onToggleThumbnails = {},
                        onOpenPageManager = {},
                        onToggleViewMode = {},
                        onRotate = {},
                        onToggleFilterBar = {},
                        onToggleAnnotate = {},
                        onToggleNoteMode = {},
                        onToggleSignMode = {},
                        onToggleBookmark = {},
                        onToggleText = {},
                        onToggleEditCv = {},
                        onOpenExport = {},
                    )
                    PdfExtractedTextPane(
                        cv = sampleCv,
                        hasLocalFile = true,
                        onCopyText = { _, _ -> },
                    )
                    PdfEditBaseCvPane(
                        cv = sampleCv,
                        onSave = { _, _, _, _, _ -> },
                        onCancel = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}
