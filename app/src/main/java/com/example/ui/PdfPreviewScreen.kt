package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaseCv
import com.example.data.OfflineDocStore
import com.example.data.PdfReadingFilter
import com.example.data.PdfSignaturePlacement
import com.example.data.PdfStorageManager
import com.example.data.PdfStroke
import com.example.data.PdfTextNote
import com.example.data.PdfToolKind
import com.example.data.PdfViewMode
import com.example.ui.pdf.PdfAnnotationSwatches
import com.example.ui.pdf.PdfAnnotationToolbar
import com.example.ui.pdf.PdfEditBaseCvPane
import com.example.ui.pdf.PdfExportOptionsDialog
import com.example.ui.pdf.PdfExtractedTextPane
import com.example.ui.pdf.PdfFilterBar
import com.example.ui.pdf.PdfPageCard
import com.example.ui.pdf.PdfPageManagerDialog
import com.example.ui.pdf.PdfPageOverlayMode
import com.example.ui.pdf.PdfSignaturePadDialog
import com.example.ui.pdf.PdfStickyNoteEditorDialog
import com.example.ui.pdf.PdfStudioToolDock
import com.example.ui.pdf.PdfThumbnailStrip
import com.example.ui.theme.AtelierPdfExportBanner
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

private data class PendingNoteDraft(
    val pageIndex: Int,
    val xNorm: Float,
    val yNorm: Float,
    val existingNote: PdfTextNote? = null,
)

@Composable
fun PdfPreviewScreen(
    cv: BaseCv,
    pdfManager: PdfStorageManager,
    onBack: () -> Unit,
    onTailorClick: () -> Unit,
    onUpdateBaseCv: (
        title: String,
        contactHeader: String,
        extractedSummary: String,
        extractedText: String,
        detectedSkills: List<String>,
        onDone: () -> Unit,
    ) -> Unit = { _, _, _, _, _, done -> done() },
    onRelinkPdf: (uri: Uri, onDone: (Boolean) -> Unit) -> Unit = { _, done -> done(false) },
) {
    val palette = NeumorphicTheme.palette
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val docStore = remember(context) { OfflineDocStore(context.applicationContext) }

    val totalPages = cv.pageCount.toInt().coerceAtLeast(1)
    val localFile = remember(cv.localPdfPath) {
        if (cv.localPdfPath.isNotBlank()) File(cv.localPdfPath).takeIf { it.exists() && it.canRead() } else null
    }
    val hasLocalFile = localFile != null

    // Offline-persisted viewer state
    var stateLoaded by remember(cv.id) { mutableStateOf(false) }
    var currentPage by remember(cv.id) { mutableIntStateOf(0) }
    var rotationDegrees by remember(cv.id) { mutableIntStateOf(0) }
    var readingFilter by remember(cv.id) { mutableStateOf(PdfReadingFilter.ORIGINAL) }
    var viewMode by remember(cv.id) { mutableStateOf(PdfViewMode.SINGLE) }
    var bookmarkedPages by remember(cv.id) { mutableStateOf(emptySet<Int>()) }
    var annotationsByPage by remember(cv.id) { mutableStateOf<Map<Int, List<PdfStroke>>>(emptyMap()) }
    var notesByPage by remember(cv.id) { mutableStateOf<Map<Int, List<PdfTextNote>>>(emptyMap()) }
    var signaturesByPage by remember(cv.id) { mutableStateOf<Map<Int, List<PdfSignaturePlacement>>>(emptyMap()) }
    var savedSignatureStrokes by remember(cv.id) { mutableStateOf<List<PdfStroke>>(emptyList()) }
    var pageOrder by remember(cv.id) { mutableStateOf<List<Int>>(emptyList()) }
    var hiddenPages by remember(cv.id) { mutableStateOf<Set<Int>>(emptySet()) }

    // Effective ordered visible pages list
    val visiblePageOrder = remember(totalPages, pageOrder, hiddenPages) {
        val valid = pageOrder.filter { it in 0 until totalPages }.distinct()
        val missing = (0 until totalPages).filter { it !in valid }
        val full = (valid + missing)
        full.filter { it !in hiddenPages }.ifEmpty { (0 until totalPages).toList() }
    }
    val currentDisplayPos = remember(visiblePageOrder, currentPage) {
        visiblePageOrder.indexOf(currentPage).takeIf { it >= 0 } ?: 0
    }

    // Transient Studio UI state
    var showChrome by remember { mutableStateOf(true) }
    var showTextTab by remember { mutableStateOf(!hasLocalFile) }
    var showEditCvTab by remember { mutableStateOf(false) }
    var showThumbnails by remember { mutableStateOf(false) }
    var showFilterBar by remember { mutableStateOf(false) }
    var overlayMode by remember { mutableStateOf(PdfPageOverlayMode.VIEW) }
    var activeTool by remember { mutableStateOf(PdfToolKind.HIGHLIGHTER) }
    var activeColorArgb by remember { mutableStateOf(PdfAnnotationSwatches.first().second) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showPageManager by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var pendingNoteDraft by remember { mutableStateOf<PendingNoteDraft?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var isRelinking by remember { mutableStateOf(false) }

    // Single-page zoom & pan state
    var zoomScale by remember(cv.id, currentPage) { mutableFloatStateOf(1f) }
    var panOffset by remember(cv.id, currentPage) { mutableStateOf(Offset.Zero) }
    val animatedZoom by animateFloatAsState(
        targetValue = zoomScale,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 280f),
        label = "pdf_zoom",
    )

    // In-memory bitmap cache for fast offline flipping
    val pageCache = remember(cv.localPdfPath) { mutableStateMapOf<Int, Bitmap>() }
    var loadingSinglePage by remember { mutableStateOf(false) }

    val continuousListState = rememberLazyListState()
    val visibleContinuousPage by remember(visiblePageOrder) {
        derivedStateOf {
            val pos = continuousListState.firstVisibleItemIndex.coerceIn(0, (visiblePageOrder.size - 1).coerceAtLeast(0))
            visiblePageOrder.getOrElse(pos) { 0 }
        }
    }

    val totalStrokeCount = remember(annotationsByPage) { annotationsByPage.values.sumOf { it.size } }
    val totalNoteCount = remember(notesByPage) { notesByPage.values.sumOf { it.size } }
    val totalSigCount = remember(signaturesByPage) { signaturesByPage.values.sumOf { it.size } }
    val totalOverlayCount = totalStrokeCount + totalNoteCount + totalSigCount
    val hasAnnotations = totalOverlayCount > 0
    val hasCustomLayout = pageOrder.isNotEmpty() || hiddenPages.isNotEmpty()

    // Save PDF copy launcher (zero-permission Storage Access Framework)
    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destUri ->
        val src = localFile ?: return@rememberLauncherForActivityResult
        if (destUri != null) {
            scope.launch {
                val sourceToSave = if (hasAnnotations || rotationDegrees != 0 || hasCustomLayout) {
                    pdfManager.exportCustomPagesPdf(
                        sourceFile = src,
                        pageOrderIndices = visiblePageOrder,
                        annotationsByPage = annotationsByPage,
                        notesByPage = notesByPage,
                        signaturesByPage = signaturesByPage,
                        signatureStrokes = savedSignatureStrokes,
                        rotationDegrees = rotationDegrees,
                        title = cv.title,
                    ).getOrDefault(src)
                } else {
                    src
                }
                pdfManager.exportPdfCopyToUri(sourceToSave, destUri)
                    .onSuccess { snackbarHostState.showSnackbar("Saved PDF copy offline") }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to save PDF copy")
                    }
            }
        }
    }

    // Re-link missing local PDF launcher (zero-permission OpenDocument)
    val relinkPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            isRelinking = true
            onRelinkPdf(uri) { ok ->
                isRelinking = false
                if (ok) {
                    showTextTab = false
                    showEditCvTab = false
                }
            }
        }
    }

    // Intercept Back to exit sub-modes before closing viewer
    BackHandler {
        when {
            showEditCvTab -> showEditCvTab = false
            overlayMode != PdfPageOverlayMode.VIEW -> overlayMode = PdfPageOverlayMode.VIEW
            showFilterBar -> showFilterBar = false
            showThumbnails -> showThumbnails = false
            showTextTab && hasLocalFile -> showTextTab = false
            zoomScale > 1.05f -> {
                zoomScale = 1f
                panOffset = Offset.Zero
            }
            else -> onBack()
        }
    }

    // Load offline state once per document
    LaunchedEffect(cv.id) {
        val loaded = docStore.loadDocState(cv.id)
        currentPage = loaded.lastPageIndex.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        rotationDegrees = loaded.rotationDegrees
        readingFilter = loaded.filter
        viewMode = loaded.viewMode
        bookmarkedPages = loaded.bookmarkedPages
        annotationsByPage = loaded.annotationsByPage
        notesByPage = loaded.notesByPage
        signaturesByPage = loaded.signaturesByPage
        savedSignatureStrokes = loaded.savedSignatureStrokes
        pageOrder = loaded.pageOrder
        hiddenPages = loaded.hiddenPages
        stateLoaded = true
    }

    // Ensure current page is visible after hiding pages
    LaunchedEffect(visiblePageOrder, stateLoaded) {
        if (stateLoaded && currentPage !in visiblePageOrder) {
            currentPage = visiblePageOrder.firstOrNull() ?: 0
        }
    }

    // Persist last viewed page whenever it changes
    LaunchedEffect(stateLoaded, currentPage) {
        if (stateLoaded) docStore.saveLastPage(cv.id, currentPage)
    }

    // Keep currentPage synced while continuously scrolling
    LaunchedEffect(viewMode, visibleContinuousPage) {
        if (viewMode == PdfViewMode.CONTINUOUS && stateLoaded && !showTextTab && !showEditCvTab) {
            currentPage = visibleContinuousPage
        }
    }

    // Render active single page offline
    LaunchedEffect(cv.localPdfPath, currentPage, showTextTab, showEditCvTab, viewMode) {
        if (!showTextTab && !showEditCvTab && viewMode == PdfViewMode.SINGLE && localFile != null && !pageCache.containsKey(currentPage)) {
            loadingSinglePage = true
            pdfManager.renderPdfPage(localFile.absolutePath, currentPage, targetWidthPx = 1320)?.let {
                pageCache[currentPage] = it
            }
            loadingSinglePage = false
        }
    }

    fun persistOverlays(
        strokes: Map<Int, List<PdfStroke>> = annotationsByPage,
        notes: Map<Int, List<PdfTextNote>> = notesByPage,
        sigs: Map<Int, List<PdfSignaturePlacement>> = signaturesByPage,
    ) {
        annotationsByPage = strokes
        notesByPage = notes
        signaturesByPage = sigs
        scope.launch { docStore.saveDocOverlays(cv.id, strokes, notes, sigs) }
    }

    fun jumpToPage(origPageIdx: Int) {
        val safe = origPageIdx.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        currentPage = safe
        zoomScale = 1f
        panOffset = Offset.Zero
        if (viewMode == PdfViewMode.CONTINUOUS) {
            val displayPos = visiblePageOrder.indexOf(safe).coerceAtLeast(0)
            scope.launch { continuousListState.animateScrollToItem(displayPos) }
        }
    }

    fun addStrokeToPage(pageIdx: Int, stroke: PdfStroke) {
        val existing = annotationsByPage[pageIdx].orEmpty()
        val updated = annotationsByPage.toMutableMap().apply { put(pageIdx, existing + stroke) }
        persistOverlays(strokes = updated)
    }

    fun undoStrokeOnPage(pageIdx: Int) {
        val existing = annotationsByPage[pageIdx].orEmpty()
        if (existing.isEmpty()) return
        val updated = annotationsByPage.toMutableMap().apply {
            val trimmed = existing.dropLast(1)
            if (trimmed.isEmpty()) remove(pageIdx) else put(pageIdx, trimmed)
        }
        persistOverlays(strokes = updated)
    }

    fun clearPageStrokes(pageIdx: Int) {
        val updated = annotationsByPage.toMutableMap().apply { remove(pageIdx) }
        persistOverlays(strokes = updated)
        scope.launch { snackbarHostState.showSnackbar("Cleared marks on page ${pageIdx + 1}") }
    }

    fun saveStickyNote(draft: PendingNoteDraft, text: String, colorArgb: Long) {
        val list = notesByPage[draft.pageIndex].orEmpty().toMutableList()
        if (draft.existingNote != null) {
            val idx = list.indexOfFirst { it.id == draft.existingNote.id }
            if (idx >= 0) list[idx] = draft.existingNote.copy(text = text, colorArgb = colorArgb)
        } else {
            list.add(
                PdfTextNote(
                    id = UUID.randomUUID().toString(),
                    xNorm = draft.xNorm,
                    yNorm = draft.yNorm,
                    text = text,
                    colorArgb = colorArgb,
                ),
            )
        }
        val updated = notesByPage.toMutableMap().apply { put(draft.pageIndex, list) }
        persistOverlays(notes = updated)
    }

    fun deleteStickyNote(pageIdx: Int, noteId: String) {
        val remaining = notesByPage[pageIdx].orEmpty().filterNot { it.id == noteId }
        val updated = notesByPage.toMutableMap().apply {
            if (remaining.isEmpty()) remove(pageIdx) else put(pageIdx, remaining)
        }
        persistOverlays(notes = updated)
    }

    fun placeSignatureOnPage(pageIdx: Int, xNorm: Float, yNorm: Float) {
        if (savedSignatureStrokes.isEmpty()) {
            showSignaturePad = true
            return
        }
        val sigColor = savedSignatureStrokes.firstOrNull()?.colorArgb ?: 0xFF0F172AL
        val placement = PdfSignaturePlacement(
            id = UUID.randomUUID().toString(),
            xNorm = xNorm,
            yNorm = yNorm,
            colorArgb = sigColor,
        )
        val existing = signaturesByPage[pageIdx].orEmpty()
        val updated = signaturesByPage.toMutableMap().apply { put(pageIdx, existing + placement) }
        persistOverlays(sigs = updated)
        scope.launch { snackbarHostState.showSnackbar("Signature stamped on page ${pageIdx + 1}") }
    }

    fun removeSignatureFromPage(pageIdx: Int, sigId: String) {
        val remaining = signaturesByPage[pageIdx].orEmpty().filterNot { it.id == sigId }
        val updated = signaturesByPage.toMutableMap().apply {
            if (remaining.isEmpty()) remove(pageIdx) else put(pageIdx, remaining)
        }
        persistOverlays(sigs = updated)
    }

    fun exportAndShareOrPrint(
        printMode: Boolean,
        flattenAnnotations: Boolean,
        pageIndicesOverride: List<Int>? = null,
        suffix: String = "annotated",
    ) {
        val src = localFile ?: return
        val needsCustomExport = flattenAnnotations || rotationDegrees != 0 || pageIndicesOverride != null || hasCustomLayout
        if (!needsCustomExport) {
            if (printMode) {
                pdfManager.printPdfFile(context.findActivity() ?: context, src, cv.title)
            } else {
                pdfManager.sharePdfFile(src, cv.title)
            }
            return
        }
        isExporting = true
        scope.launch {
            val result = pdfManager.exportCustomPagesPdf(
                sourceFile = src,
                pageOrderIndices = pageIndicesOverride ?: visiblePageOrder,
                annotationsByPage = if (flattenAnnotations) annotationsByPage else emptyMap(),
                notesByPage = if (flattenAnnotations) notesByPage else emptyMap(),
                signaturesByPage = if (flattenAnnotations) signaturesByPage else emptyMap(),
                signatureStrokes = if (flattenAnnotations) savedSignatureStrokes else emptyList(),
                rotationDegrees = rotationDegrees,
                title = cv.title,
                fileSuffix = suffix,
            )
            isExporting = false
            result.onSuccess { outFile ->
                if (printMode) {
                    pdfManager.printPdfFile(context.findActivity() ?: context, outFile, cv.title)
                } else {
                    pdfManager.sharePdfFile(outFile, cv.title)
                }
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.localizedMessage ?: "Export failed")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Collapsible Top Bar (Zen Reading Mode friendly)
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.background)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NeumorphicIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            testTag = "pdf_back_button",
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cv.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (hasLocalFile) Icons.Rounded.OfflinePin else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (hasLocalFile) palette.success else palette.warning,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = if (hasLocalFile) {
                                        "Offline • ${currentDisplayPos + 1}/${visiblePageOrder.size} • ${formatBytes(cv.fileSizeBytes)}"
                                    } else {
                                        "Text synced • ${cv.pageCount} pg"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        NeumorphicIconButton(
                            icon = Icons.Rounded.EditNote,
                            contentDescription = "Edit Base CV",
                            selected = showEditCvTab,
                            onClick = {
                                overlayMode = PdfPageOverlayMode.VIEW
                                showFilterBar = false
                                showThumbnails = false
                                showTextTab = false
                                showEditCvTab = !showEditCvTab
                            },
                            testTag = "pdf_edit_cv_button",
                        )
                        if (hasLocalFile) {
                            NeumorphicIconButton(
                                icon = Icons.Rounded.Share,
                                contentDescription = "Share PDF",
                                onClick = { showExportDialog = true },
                                testTag = "pdf_share_button",
                            )
                        }
                    }

                    // Bookmark Quick-Jump Ribbon
                    if (bookmarkedPages.isNotEmpty() && !showTextTab && !showEditCvTab) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            bookmarkedPages.sorted().filter { it in visiblePageOrder }.take(5).forEach { bPage ->
                                val isCurrent = bPage == currentPage
                                NeumorphicChip(
                                    text = "P.${bPage + 1}",
                                    selected = isCurrent,
                                    tint = palette.warning,
                                    containerColor = palette.warningContainer,
                                    leadingIcon = Icons.Rounded.Bookmark,
                                    onClick = { jumpToPage(bPage) },
                                )
                            }
                        }
                    }
                }
            }

            // Main Document Canvas / Text View / Edit CV View
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (showEditCvTab) {
                    PdfEditBaseCvPane(
                        cv = cv,
                        onSave = { title, contact, summary, text, skills ->
                            onUpdateBaseCv(title, contact, summary, text, skills) {
                                showEditCvTab = false
                            }
                        },
                        onCancel = { showEditCvTab = false },
                    )
                } else if (showTextTab) {
                    PdfExtractedTextPane(
                        cv = cv,
                        hasLocalFile = hasLocalFile,
                        onCopyText = { text, label ->
                            clipboard.setText(AnnotatedString(text))
                            scope.launch { snackbarHostState.showSnackbar(label) }
                        },
                        onEditCv = {
                            showTextTab = false
                            showEditCvTab = true
                        },
                        onRelinkPdf = {
                            relinkPdfLauncher.launch(arrayOf("application/pdf"))
                        },
                    )
                } else if (localFile == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NeumorphicCard(contentPadding = PaddingValues(22.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Original PDF stored on upload device",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "Re-link a local PDF copy for offline viewing, notes, and signatures, or edit the synced extracted text anytime.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                                NeumorphicButton(
                                    text = if (isRelinking) "Linking PDF…" else "Re-link Local PDF",
                                    leadingIcon = Icons.Rounded.UploadFile,
                                    loading = isRelinking,
                                    enabled = !isRelinking,
                                    onClick = { relinkPdfLauncher.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "relink_pdf_button",
                                )
                                NeumorphicButton(
                                    text = "View Extracted Text",
                                    accentStyle = false,
                                    onClick = { showTextTab = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                } else if (viewMode == PdfViewMode.CONTINUOUS) {
                    LazyColumn(
                        state = continuousListState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = overlayMode != PdfPageOverlayMode.DRAW,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(visiblePageOrder, key = { it }) { origIdx ->
                            LaunchedEffect(localFile.absolutePath, origIdx) {
                                if (!pageCache.containsKey(origIdx)) {
                                    pdfManager.renderPdfPage(localFile.absolutePath, origIdx, targetWidthPx = 1120)
                                        ?.let { pageCache[origIdx] = it }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PdfPageCard(
                                    bitmap = pageCache[origIdx],
                                    loading = !pageCache.containsKey(origIdx),
                                    pageIndex = origIdx,
                                    totalPages = totalPages,
                                    rotationDegrees = rotationDegrees,
                                    filter = readingFilter,
                                    strokes = annotationsByPage[origIdx].orEmpty(),
                                    notes = notesByPage[origIdx].orEmpty(),
                                    signatures = signaturesByPage[origIdx].orEmpty(),
                                    savedSignatureStrokes = savedSignatureStrokes,
                                    overlayMode = overlayMode,
                                    activeTool = activeTool,
                                    activeColorArgb = activeColorArgb,
                                    onAddStroke = { stroke -> addStrokeToPage(origIdx, stroke) },
                                    onTapPage = { showChrome = !showChrome },
                                    onDoubleTapZoom = {
                                        viewMode = PdfViewMode.SINGLE
                                        currentPage = origIdx
                                        zoomScale = 2.1f
                                    },
                                    onAddNoteAt = { x, y ->
                                        pendingNoteDraft = PendingNoteDraft(origIdx, x, y)
                                    },
                                    onClickNote = { note ->
                                        pendingNoteDraft = PendingNoteDraft(origIdx, note.xNorm, note.yNorm, note)
                                    },
                                    onPlaceSignatureAt = { x, y ->
                                        placeSignatureOnPage(origIdx, x, y)
                                    },
                                    onRemoveSignature = { sig ->
                                        removeSignatureFromPage(origIdx, sig.id)
                                    },
                                )
                                Text(
                                    text = "Page ${origIdx + 1} of $totalPages",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = palette.textTertiary,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                )
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                } else {
                    // Single Page Focus Mode with full pinch-to-zoom & pan
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (overlayMode == PdfPageOverlayMode.VIEW) {
                                    Modifier.pointerInput(currentPage, overlayMode) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newZoom = (zoomScale * zoom).coerceIn(1f, 4.5f)
                                            zoomScale = newZoom
                                            if (newZoom > 1.02f) {
                                                val maxPan = (newZoom - 1f) * 520f
                                                panOffset = Offset(
                                                    x = (panOffset.x + pan.x).coerceIn(-maxPan, maxPan),
                                                    y = (panOffset.y + pan.y).coerceIn(-maxPan, maxPan),
                                                )
                                            } else {
                                                panOffset = Offset.Zero
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .verticalScroll(rememberScrollState(), enabled = overlayMode == PdfPageOverlayMode.VIEW && zoomScale <= 1.05f)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = animatedZoom
                                    scaleY = animatedZoom
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                },
                        ) {
                            PdfPageCard(
                                bitmap = pageCache[currentPage],
                                loading = loadingSinglePage || !pageCache.containsKey(currentPage),
                                pageIndex = currentPage,
                                totalPages = totalPages,
                                rotationDegrees = rotationDegrees,
                                filter = readingFilter,
                                strokes = annotationsByPage[currentPage].orEmpty(),
                                notes = notesByPage[currentPage].orEmpty(),
                                signatures = signaturesByPage[currentPage].orEmpty(),
                                savedSignatureStrokes = savedSignatureStrokes,
                                overlayMode = overlayMode,
                                activeTool = activeTool,
                                activeColorArgb = activeColorArgb,
                                onAddStroke = { stroke -> addStrokeToPage(currentPage, stroke) },
                                onTapPage = { showChrome = !showChrome },
                                onDoubleTapZoom = {
                                    if (zoomScale > 1.2f) {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    } else {
                                        zoomScale = 2.25f
                                    }
                                },
                                onAddNoteAt = { x, y ->
                                    pendingNoteDraft = PendingNoteDraft(currentPage, x, y)
                                },
                                onClickNote = { note ->
                                    pendingNoteDraft = PendingNoteDraft(currentPage, note.xNorm, note.yNorm, note)
                                },
                                onPlaceSignatureAt = { x, y ->
                                    placeSignatureOnPage(currentPage, x, y)
                                },
                                onRemoveSignature = { sig ->
                                    removeSignatureFromPage(currentPage, sig.id)
                                },
                            )
                        }
                    }
                }

                // Floating Zoom Pill
                if (!showTextTab && !showEditCvTab && hasLocalFile && viewMode == PdfViewMode.SINGLE && showChrome && overlayMode == PdfPageOverlayMode.VIEW) {
                    NeumorphicSurface(
                        cornerRadius = 50.dp,
                        elevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            NeumorphicIconButton(
                                icon = Icons.Rounded.ZoomOut,
                                contentDescription = "Zoom out",
                                enabled = zoomScale > 1.05f,
                                onClick = {
                                    zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f)
                                    if (zoomScale <= 1.02f) panOffset = Offset.Zero
                                },
                            )
                            Text(
                                text = "${(zoomScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFont,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                            NeumorphicIconButton(
                                icon = Icons.Rounded.ZoomIn,
                                contentDescription = "Zoom in",
                                enabled = zoomScale < 4.2f,
                                onClick = { zoomScale = (zoomScale + 0.5f).coerceAtMost(4.5f) },
                            )
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                )
            }

            // Animated PDF export typesetting banner
            AtelierPdfExportBanner(visible = isExporting)

            // Bottom Studio Controls (Collapsible for Zen Reading Mode)
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.background)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(top = 6.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Contextual Drawing Annotation Toolbar
                    PdfAnnotationToolbar(
                        visible = overlayMode == PdfPageOverlayMode.DRAW && !showTextTab && !showEditCvTab && hasLocalFile,
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        canUndo = !annotationsByPage[currentPage].isNullOrEmpty(),
                        hasStrokesOnPage = !annotationsByPage[currentPage].isNullOrEmpty(),
                        onSelectTool = { activeTool = it },
                        onSelectColor = { activeColorArgb = it },
                        onUndo = { undoStrokeOnPage(currentPage) },
                        onClearPage = { clearPageStrokes(currentPage) },
                        onDone = { overlayMode = PdfPageOverlayMode.VIEW },
                    )

                    // Contextual Sticky Note Mode Banner
                    AnimatedVisibility(
                        visible = overlayMode == PdfPageOverlayMode.NOTE && !showTextTab && !showEditCvTab && hasLocalFile,
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically(),
                    ) {
                        NeumorphicSurface(
                            cornerRadius = 18.dp,
                            elevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.StickyNote2,
                                        contentDescription = null,
                                        tint = palette.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Tap anywhere on the page to add a sticky note",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                    )
                                }
                                NeumorphicChip(
                                    text = "Done",
                                    selected = true,
                                    tint = palette.onPrimary,
                                    containerColor = palette.primary,
                                    leadingIcon = Icons.Rounded.Check,
                                    onClick = { overlayMode = PdfPageOverlayMode.VIEW },
                                )
                            }
                        }
                    }

                    // Contextual Signature Stamp Mode Banner
                    AnimatedVisibility(
                        visible = overlayMode == PdfPageOverlayMode.SIGN && !showTextTab && !showEditCvTab && hasLocalFile,
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically(),
                    ) {
                        NeumorphicSurface(
                            cornerRadius = 18.dp,
                            elevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Brush,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (savedSignatureStrokes.isEmpty()) "Draw signature first" else "Tap page to stamp",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NeumorphicChip(
                                        text = if (savedSignatureStrokes.isEmpty()) "Create" else "Redraw",
                                        selected = false,
                                        leadingIcon = Icons.Rounded.Brush,
                                        onClick = { showSignaturePad = true },
                                    )
                                    NeumorphicChip(
                                        text = "Done",
                                        selected = true,
                                        tint = palette.onPrimary,
                                        containerColor = palette.primary,
                                        leadingIcon = Icons.Rounded.Check,
                                        onClick = { overlayMode = PdfPageOverlayMode.VIEW },
                                    )
                                }
                            }
                        }
                    }

                    // Contextual Reading Filter Strip
                    PdfFilterBar(
                        visible = showFilterBar && !showTextTab && !showEditCvTab && hasLocalFile,
                        selectedFilter = readingFilter,
                        onSelectFilter = { filter ->
                            readingFilter = filter
                            scope.launch { docStore.saveFilter(cv.id, filter) }
                        },
                    )

                    // Contextual Thumbnail Filmstrip
                    AnimatedVisibility(
                        visible = showThumbnails && !showTextTab && !showEditCvTab && hasLocalFile,
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically(),
                    ) {
                        PdfThumbnailStrip(
                            localPath = localFile?.absolutePath.orEmpty(),
                            pageIndices = visiblePageOrder,
                            currentPage = currentPage,
                            bookmarkedPages = bookmarkedPages,
                            annotationsByPage = annotationsByPage,
                            pdfManager = pdfManager,
                            onSelectPage = { idx -> jumpToPage(idx) },
                        )
                    }

                    // Multi-page Scrubber Slider
                    if (!showTextTab && !showEditCvTab && hasLocalFile && visiblePageOrder.size > 1 && overlayMode == PdfPageOverlayMode.VIEW && !showThumbnails) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NeumorphicIconButton(
                                icon = Icons.AutoMirrored.Rounded.NavigateBefore,
                                contentDescription = "Previous page",
                                enabled = currentDisplayPos > 0,
                                onClick = {
                                    visiblePageOrder.getOrNull(currentDisplayPos - 1)?.let(::jumpToPage)
                                },
                            )
                            Slider(
                                value = currentDisplayPos.toFloat(),
                                onValueChange = { value ->
                                    val idx = value.roundToInt().coerceIn(0, visiblePageOrder.lastIndex)
                                    jumpToPage(visiblePageOrder[idx])
                                },
                                valueRange = 0f..(visiblePageOrder.size - 1).toFloat(),
                                steps = (visiblePageOrder.size - 2).coerceAtLeast(0),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.surfaceRecessed,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                            )
                            NeumorphicIconButton(
                                icon = Icons.AutoMirrored.Rounded.NavigateNext,
                                contentDescription = "Next page",
                                enabled = currentDisplayPos < visiblePageOrder.lastIndex,
                                onClick = {
                                    visiblePageOrder.getOrNull(currentDisplayPos + 1)?.let(::jumpToPage)
                                },
                            )
                        }
                    }

                    // Primary 2027 Studio Tool Dock
                    PdfStudioToolDock(
                        showThumbnails = showThumbnails,
                        viewMode = viewMode,
                        showFilterBar = showFilterBar,
                        overlayMode = overlayMode,
                        isBookmarked = currentPage in bookmarkedPages,
                        showTextTab = showTextTab,
                        showEditCvTab = showEditCvTab,
                        hasLocalFile = hasLocalFile,
                        onToggleThumbnails = {
                            showTextTab = false
                            showEditCvTab = false
                            showFilterBar = false
                            overlayMode = PdfPageOverlayMode.VIEW
                            showThumbnails = !showThumbnails
                        },
                        onOpenPageManager = { showPageManager = true },
                        onToggleViewMode = {
                            showTextTab = false
                            showEditCvTab = false
                            val next = if (viewMode == PdfViewMode.SINGLE) PdfViewMode.CONTINUOUS else PdfViewMode.SINGLE
                            viewMode = next
                            zoomScale = 1f
                            panOffset = Offset.Zero
                            scope.launch { docStore.saveViewMode(cv.id, next) }
                        },
                        onRotate = {
                            val nextRot = (rotationDegrees + 90) % 360
                            rotationDegrees = nextRot
                            scope.launch { docStore.saveRotation(cv.id, nextRot) }
                        },
                        onToggleFilterBar = {
                            showTextTab = false
                            showEditCvTab = false
                            showThumbnails = false
                            overlayMode = PdfPageOverlayMode.VIEW
                            showFilterBar = !showFilterBar
                        },
                        onToggleAnnotate = {
                            showTextTab = false
                            showEditCvTab = false
                            showThumbnails = false
                            showFilterBar = false
                            overlayMode = if (overlayMode == PdfPageOverlayMode.DRAW) PdfPageOverlayMode.VIEW else PdfPageOverlayMode.DRAW
                            if (overlayMode == PdfPageOverlayMode.DRAW) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        },
                        onToggleNoteMode = {
                            showTextTab = false
                            showEditCvTab = false
                            showThumbnails = false
                            showFilterBar = false
                            overlayMode = if (overlayMode == PdfPageOverlayMode.NOTE) PdfPageOverlayMode.VIEW else PdfPageOverlayMode.NOTE
                            if (overlayMode == PdfPageOverlayMode.NOTE) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        },
                        onToggleSignMode = {
                            showTextTab = false
                            showEditCvTab = false
                            showThumbnails = false
                            showFilterBar = false
                            if (savedSignatureStrokes.isEmpty()) {
                                showSignaturePad = true
                            } else {
                                overlayMode = if (overlayMode == PdfPageOverlayMode.SIGN) PdfPageOverlayMode.VIEW else PdfPageOverlayMode.SIGN
                                if (overlayMode == PdfPageOverlayMode.SIGN) {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                }
                            }
                        },
                        onToggleBookmark = {
                            val next = if (currentPage in bookmarkedPages) {
                                bookmarkedPages - currentPage
                            } else {
                                bookmarkedPages + currentPage
                            }
                            bookmarkedPages = next
                            scope.launch {
                                docStore.saveBookmarks(cv.id, next)
                                val msg = if (currentPage in next) "Bookmarked page ${currentPage + 1}" else "Removed bookmark"
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onToggleText = {
                            overlayMode = PdfPageOverlayMode.VIEW
                            showFilterBar = false
                            showThumbnails = false
                            showEditCvTab = false
                            showTextTab = !showTextTab
                        },
                        onToggleEditCv = {
                            overlayMode = PdfPageOverlayMode.VIEW
                            showFilterBar = false
                            showThumbnails = false
                            showTextTab = false
                            showEditCvTab = !showEditCvTab
                        },
                        onOpenExport = { showExportDialog = true },
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        PdfExportOptionsDialog(
            hasLocalFile = hasLocalFile,
            hasAnnotations = hasAnnotations,
            totalAnnotationCount = totalOverlayCount,
            onShareOriginal = { exportAndShareOrPrint(printMode = false, flattenAnnotations = false) },
            onShareAnnotated = { exportAndShareOrPrint(printMode = false, flattenAnnotations = true) },
            onPrint = { exportAndShareOrPrint(printMode = true, flattenAnnotations = hasAnnotations) },
            onSaveCopy = {
                val safeName = cv.fileName.ifBlank { "${cv.title}.pdf" }
                    .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
                saveCopyLauncher.launch(safeName)
            },
            onTailor = onTailorClick,
            onRelinkPdf = { relinkPdfLauncher.launch(arrayOf("application/pdf")) },
            onDismiss = { showExportDialog = false },
        )
    }

    val draft = pendingNoteDraft
    if (draft != null) {
        PdfStickyNoteEditorDialog(
            existingNote = draft.existingNote,
            onSave = { text, colorArgb -> saveStickyNote(draft, text, colorArgb) },
            onDelete = draft.existingNote?.let { existing ->
                { deleteStickyNote(draft.pageIndex, existing.id) }
            },
            onDismiss = { pendingNoteDraft = null },
        )
    }

    if (showSignaturePad) {
        PdfSignaturePadDialog(
            initialStrokes = savedSignatureStrokes,
            onSaveSignature = { strokes ->
                savedSignatureStrokes = strokes
                scope.launch {
                    docStore.saveSignatureStrokes(strokes)
                    snackbarHostState.showSnackbar("Signature saved offline — tap page to stamp")
                }
                overlayMode = PdfPageOverlayMode.SIGN
            },
            onDismiss = { showSignaturePad = false },
        )
    }

    if (showPageManager) {
        PdfPageManagerDialog(
            totalPages = totalPages,
            pageOrder = pageOrder,
            hiddenPages = hiddenPages,
            bookmarkedPages = bookmarkedPages,
            onApplyLayout = { newOrder, newHidden ->
                pageOrder = newOrder
                hiddenPages = newHidden
                scope.launch { docStore.savePageLayout(cv.id, newOrder, newHidden) }
            },
            onExportCustomPdf = { indices, suffix ->
                exportAndShareOrPrint(
                    printMode = false,
                    flattenAnnotations = true,
                    pageIndicesOverride = indices,
                    suffix = suffix,
                )
            },
            onDismiss = { showPageManager = false },
        )
    }
}
