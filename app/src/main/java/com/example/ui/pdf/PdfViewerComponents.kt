package com.example.ui.pdf

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BaseCv
import com.example.data.NormalizedPoint
import com.example.data.PdfReadingFilter
import com.example.data.PdfSignaturePlacement
import com.example.data.PdfStorageManager
import com.example.data.PdfStroke
import com.example.data.PdfTextNote
import com.example.data.PdfToolKind
import com.example.data.PdfViewMode
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import com.example.ui.formatBytes
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicLoadingSkeleton
import com.example.ui.theme.NeumorphicSearchBar
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme

val PdfAnnotationSwatches: List<Pair<String, Long>> = listOf(
    "Amber" to 0xFFF59E0BL,
    "Teal" to 0xFF0D9488L,
    "Cobalt" to 0xFF254A85L,
    "Rose" to 0xFFE11D48L,
)

enum class PdfPageOverlayMode {
    VIEW,
    DRAW,
    NOTE,
    SIGN,
}

fun PdfReadingFilter.toColorFilter(): ColorFilter? = when (this) {
    PdfReadingFilter.ORIGINAL -> null
    PdfReadingFilter.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.96f, 0.08f, 0.02f, 0f, 8f,
                0.04f, 0.90f, 0.02f, 0f, 2f,
                0.02f, 0.06f, 0.72f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    PdfReadingFilter.NIGHT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.86f, 0f, 0f, 235f,
                0f, 0f, -0.80f, 0f, 240f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    PdfReadingFilter.HIGH_CONTRAST -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                1.35f, 0f, 0f, 0f, -38f,
                0f, 1.35f, 0f, 0f, -38f,
                0f, 0f, 1.35f, 0f, -38f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

@Composable
fun PdfPageCard(
    bitmap: Bitmap?,
    loading: Boolean,
    pageIndex: Int,
    totalPages: Int,
    rotationDegrees: Int,
    filter: PdfReadingFilter,
    strokes: List<PdfStroke>,
    notes: List<PdfTextNote> = emptyList(),
    signatures: List<PdfSignaturePlacement> = emptyList(),
    savedSignatureStrokes: List<PdfStroke> = emptyList(),
    overlayMode: PdfPageOverlayMode = PdfPageOverlayMode.VIEW,
    activeTool: PdfToolKind,
    activeColorArgb: Long,
    onAddStroke: (PdfStroke) -> Unit,
    onTapPage: () -> Unit,
    onDoubleTapZoom: () -> Unit,
    onAddNoteAt: (xNorm: Float, yNorm: Float) -> Unit = { _, _ -> },
    onClickNote: (PdfTextNote) -> Unit = {},
    onPlaceSignatureAt: (xNorm: Float, yNorm: Float) -> Unit = { _, _ -> },
    onRemoveSignature: (PdfSignaturePlacement) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val annotateMode = overlayMode == PdfPageOverlayMode.DRAW
    val animatedRotation by animateFloatAsState(
        targetValue = rotationDegrees.toFloat(),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "pdf_rotation",
    )
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val activePoints = remember { mutableStateListOf<NormalizedPoint>() }

    val paperBg = if (filter == PdfReadingFilter.NIGHT) palette.surfaceRecessed else Color.White

    NeumorphicSurface(
        cornerRadius = 16.dp,
        elevation = 9.dp,
        surfaceColor = paperBg,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { rotationZ = animatedRotation },
    ) {
        if (loading || bitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.71f)
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                NeumorphicLoadingSkeleton(
                    height = 220.dp,
                    cornerRadius = 16.dp,
                )
            }
        } else {
            val aspect = (bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f))
                .coerceIn(0.4f, 2.2f)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(16.dp))
                    .onSizeChanged { boxSize = it }
                    .then(
                        when (overlayMode) {
                            PdfPageOverlayMode.DRAW -> Modifier.pointerInput(pageIndex, activeTool, activeColorArgb) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        if (boxSize.width > 0 && boxSize.height > 0) {
                                            activePoints.clear()
                                            activePoints.add(
                                                NormalizedPoint(
                                                    x = (offset.x / boxSize.width).coerceIn(0f, 1f),
                                                    y = (offset.y / boxSize.height).coerceIn(0f, 1f),
                                                ),
                                            )
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (boxSize.width > 0 && boxSize.height > 0) {
                                            activePoints.add(
                                                NormalizedPoint(
                                                    x = (change.position.x / boxSize.width).coerceIn(0f, 1f),
                                                    y = (change.position.y / boxSize.height).coerceIn(0f, 1f),
                                                ),
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        if (activePoints.isNotEmpty()) {
                                            val widthNorm = if (activeTool == PdfToolKind.HIGHLIGHTER) 0.036f else 0.0065f
                                            onAddStroke(
                                                PdfStroke(
                                                    tool = activeTool,
                                                    colorArgb = activeColorArgb,
                                                    strokeWidthNorm = widthNorm,
                                                    points = activePoints.toList(),
                                                ),
                                            )
                                            activePoints.clear()
                                        }
                                    },
                                    onDragCancel = { activePoints.clear() },
                                )
                            }
                            PdfPageOverlayMode.NOTE -> Modifier.pointerInput(pageIndex, overlayMode) {
                                detectTapGestures(
                                    onTap = { offset ->
                                        if (boxSize.width > 0 && boxSize.height > 0) {
                                            onAddNoteAt(
                                                (offset.x / boxSize.width).coerceIn(0.08f, 0.92f),
                                                (offset.y / boxSize.height).coerceIn(0.06f, 0.94f),
                                            )
                                        }
                                    },
                                )
                            }
                            PdfPageOverlayMode.SIGN -> Modifier.pointerInput(pageIndex, overlayMode) {
                                detectTapGestures(
                                    onTap = { offset ->
                                        if (boxSize.width > 0 && boxSize.height > 0) {
                                            onPlaceSignatureAt(
                                                (offset.x / boxSize.width).coerceIn(0.15f, 0.85f),
                                                (offset.y / boxSize.height).coerceIn(0.08f, 0.92f),
                                            )
                                        }
                                    },
                                )
                            }
                            PdfPageOverlayMode.VIEW -> Modifier.pointerInput(pageIndex) {
                                detectTapGestures(
                                    onTap = { onTapPage() },
                                    onDoubleTap = { onDoubleTapZoom() },
                                )
                            }
                        },
                    ),
            ) {
                val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1} of $totalPages",
                    contentScale = ContentScale.FillBounds,
                    colorFilter = filter.toColorFilter(),
                    modifier = Modifier.fillMaxSize(),
                )

                // Saved + live vector annotation & signature overlay
                if (strokes.isNotEmpty() || activePoints.isNotEmpty() || (signatures.isNotEmpty() && savedSignatureStrokes.isNotEmpty())) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (size.width <= 0f || size.height <= 0f) return@Canvas
                        strokes.forEach { stroke ->
                            drawStrokePath(stroke)
                        }
                        if (savedSignatureStrokes.isNotEmpty()) {
                            signatures.forEach { placement ->
                                val boxW = placement.widthNorm * size.width
                                val boxH = placement.heightNorm * size.height
                                val left = (placement.xNorm * size.width - boxW / 2f).coerceIn(0f, (size.width - boxW).coerceAtLeast(0f))
                                val top = (placement.yNorm * size.height - boxH / 2f).coerceIn(0f, (size.height - boxH).coerceAtLeast(0f))
                                val sigColor = Color(placement.colorArgb)
                                savedSignatureStrokes.forEach { s ->
                                    if (s.points.isEmpty()) return@forEach
                                    val path = Path().apply {
                                        val first = s.points.first()
                                        moveTo(left + first.x * boxW, top + first.y * boxH)
                                        for (i in 1 until s.points.size) {
                                            val pt = s.points[i]
                                            lineTo(left + pt.x * boxW, top + pt.y * boxH)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = sigColor.copy(alpha = 0.94f),
                                        style = Stroke(
                                            width = (boxH * 0.068f).coerceIn(2f, 6f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round,
                                        ),
                                    )
                                }
                            }
                        }
                        if (activePoints.isNotEmpty()) {
                            val liveWidth = if (activeTool == PdfToolKind.HIGHLIGHTER) 0.036f else 0.0065f
                            drawStrokePath(
                                PdfStroke(
                                    tool = activeTool,
                                    colorArgb = activeColorArgb,
                                    strokeWidthNorm = liveWidth,
                                    points = activePoints,
                                ),
                            )
                        }
                    }
                }

                // Signature delete handle chips when in SIGN mode
                if (overlayMode == PdfPageOverlayMode.SIGN && signatures.isNotEmpty()) {
                    signatures.forEach { placement ->
                        val chipX = ((placement.xNorm + placement.widthNorm * 0.42f) * containerW).roundToInt().coerceIn(0, (containerW - 40f).roundToInt().coerceAtLeast(0))
                        val chipY = ((placement.yNorm - placement.heightNorm * 0.55f) * containerH).roundToInt().coerceIn(0, (containerH - 40f).roundToInt().coerceAtLeast(0))
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(chipX, chipY) }
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(palette.error)
                                .clickable(role = Role.Button) { onRemoveSignature(placement) }
                                .semantics { contentDescription = "Remove signature stamp" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                // On-page sticky text notes
                notes.forEach { note ->
                    val approxW = (containerW * 0.34f).coerceAtLeast(110f)
                    val noteX = (note.xNorm * containerW - approxW / 2f).roundToInt().coerceIn(4, (containerW - approxW).roundToInt().coerceAtLeast(4))
                    val noteY = (note.yNorm * containerH - 22f).roundToInt().coerceIn(4, (containerH - 44f).roundToInt().coerceAtLeast(4))
                    Surface(
                        color = Color(note.colorArgb),
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, Color(0x550F172A)),
                        modifier = Modifier
                            .offset { IntOffset(noteX, noteY) }
                            .widthIn(min = 64.dp, max = 160.dp)
                            .clickable(role = Role.Button) { onClickNote(note) }
                            .semantics { contentDescription = "Sticky note: ${note.text}" },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StickyNote2,
                                contentDescription = null,
                                tint = Color(0xFF334155),
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF0F172A),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokePath(stroke: PdfStroke) {
    if (stroke.points.isEmpty()) return
    val base = Color(stroke.colorArgb)
    val alpha = if (stroke.tool == PdfToolKind.HIGHLIGHTER) 0.36f else 0.92f
    val strokeW = (stroke.strokeWidthNorm * size.width).coerceAtLeast(2f)
    if (stroke.points.size == 1) {
        val pt = stroke.points.first()
        drawCircle(
            color = base.copy(alpha = alpha),
            radius = strokeW / 2f,
            center = Offset(pt.x * size.width, pt.y * size.height),
        )
        return
    }
    val path = Path().apply {
        val first = stroke.points.first()
        moveTo(first.x * size.width, first.y * size.height)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            lineTo(pt.x * size.width, pt.y * size.height)
        }
    }
    drawPath(
        path = path,
        color = base.copy(alpha = alpha),
        style = Stroke(
            width = strokeW,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

@Composable
fun PdfThumbnailStrip(
    localPath: String,
    pageIndices: List<Int>,
    currentPage: Int,
    bookmarkedPages: Set<Int>,
    annotationsByPage: Map<Int, List<PdfStroke>>,
    pdfManager: PdfStorageManager,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette

    NeumorphicSurface(
        recessed = true,
        cornerRadius = 20.dp,
        surfaceColor = palette.surfaceRecessed,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(pageIndices, key = { it }) { idx ->
                var thumb by remember(localPath, idx) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(localPath, idx) {
                    thumb = pdfManager.renderPdfThumbnail(localPath, idx)
                }
                val isSelected = idx == currentPage
                val isBookmarked = idx in bookmarkedPages
                val hasStrokes = !annotationsByPage[idx].isNullOrEmpty()

                Box(
                    modifier = Modifier
                        .width(66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.surfaceBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable(role = Role.Button) { onSelectPage(idx) }
                        .background(if (isSelected) palette.primaryContainer else palette.surfaceRaised)
                        .padding(4.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.71f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            val bmp = thumb
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Thumbnail page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textTertiary,
                                )
                            }
                            if (isBookmarked) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = "Bookmarked",
                                    tint = palette.warning,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(14.dp),
                                )
                            }
                            if (hasStrokes) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(3.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isSelected) palette.primary else palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PdfFilterBar(
    visible: Boolean,
    selectedFilter: PdfReadingFilter,
    onSelectFilter: (PdfReadingFilter) -> Unit,
) {
    val palette = NeumorphicTheme.palette
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(),
        exit = fadeOut(tween(150)) + shrinkVertically(),
    ) {
        NeumorphicSurface(
            recessed = true,
            cornerRadius = 18.dp,
            surfaceColor = palette.surfaceRecessed,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tonality,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp),
                )
                PdfReadingFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    NeumorphicChip(
                        text = filter.label,
                        selected = selected,
                        tint = if (selected) palette.primary else palette.textSecondary,
                        containerColor = if (selected) palette.primaryContainer else palette.surfaceRaised,
                        leadingIcon = if (selected) Icons.Rounded.Check else null,
                        onClick = { onSelectFilter(filter) },
                    )
                }
            }
        }
    }
}

@Composable
fun PdfAnnotationToolbar(
    visible: Boolean,
    activeTool: PdfToolKind,
    activeColorArgb: Long,
    canUndo: Boolean,
    hasStrokesOnPage: Boolean,
    onSelectTool: (PdfToolKind) -> Unit,
    onSelectColor: (Long) -> Unit,
    onUndo: () -> Unit,
    onClearPage: () -> Unit,
    onDone: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + expandVertically(),
        exit = fadeOut(tween(160)) + shrinkVertically(),
    ) {
        NeumorphicSurface(
            cornerRadius = 20.dp,
            elevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeumorphicChip(
                            text = PdfToolKind.HIGHLIGHTER.label,
                            selected = activeTool == PdfToolKind.HIGHLIGHTER,
                            leadingIcon = Icons.Rounded.Brush,
                            onClick = { onSelectTool(PdfToolKind.HIGHLIGHTER) },
                        )
                        NeumorphicChip(
                            text = PdfToolKind.PEN.label,
                            selected = activeTool == PdfToolKind.PEN,
                            leadingIcon = Icons.Rounded.Edit,
                            onClick = { onSelectTool(PdfToolKind.PEN) },
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeumorphicIconButton(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo last stroke",
                            enabled = canUndo,
                            onClick = onUndo,
                        )
                        NeumorphicIconButton(
                            icon = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear annotations on page",
                            tint = palette.error,
                            enabled = hasStrokesOnPage,
                            onClick = onClearPage,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PdfAnnotationSwatches.forEach { (name, argb) ->
                            val selected = argb == activeColorArgb
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.RadioButton) { onSelectColor(argb) }
                                    .semantics { contentDescription = "$name ink" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) palette.textPrimary else Color.White.copy(alpha = 0.6f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    NeumorphicChip(
                        text = "Done",
                        selected = true,
                        tint = palette.onPrimary,
                        containerColor = palette.primary,
                        leadingIcon = Icons.Rounded.Check,
                        onClick = onDone,
                    )
                }
            }
        }
    }
}

@Composable
fun PdfStudioToolDock(
    showThumbnails: Boolean,
    viewMode: PdfViewMode,
    showFilterBar: Boolean,
    overlayMode: PdfPageOverlayMode,
    isBookmarked: Boolean,
    showTextTab: Boolean,
    showEditCvTab: Boolean,
    hasLocalFile: Boolean,
    onToggleThumbnails: () -> Unit,
    onOpenPageManager: () -> Unit,
    onToggleViewMode: () -> Unit,
    onRotate: () -> Unit,
    onToggleFilterBar: () -> Unit,
    onToggleAnnotate: () -> Unit,
    onToggleNoteMode: () -> Unit,
    onToggleSignMode: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleText: () -> Unit,
    onToggleEditCv: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NeumorphicSurface(
        cornerRadius = 26.dp,
        elevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasLocalFile) {
                ToolDockItem(
                    icon = Icons.Rounded.GridView,
                    label = "Pages",
                    active = showThumbnails,
                    onClick = onToggleThumbnails,
                )
                ToolDockItem(
                    icon = Icons.Rounded.Layers,
                    label = "Manage",
                    active = false,
                    onClick = onOpenPageManager,
                )
                ToolDockItem(
                    icon = if (viewMode == PdfViewMode.SINGLE) Icons.Rounded.ViewCarousel else Icons.Rounded.ViewAgenda,
                    label = viewMode.label,
                    active = viewMode == PdfViewMode.CONTINUOUS,
                    onClick = onToggleViewMode,
                )
                ToolDockItem(
                    icon = Icons.AutoMirrored.Rounded.RotateRight,
                    label = "Rotate",
                    active = false,
                    onClick = onRotate,
                )
                ToolDockItem(
                    icon = Icons.Rounded.Tonality,
                    label = "Filter",
                    active = showFilterBar,
                    onClick = onToggleFilterBar,
                )
                ToolDockItem(
                    icon = Icons.Rounded.Draw,
                    label = "Draw",
                    active = overlayMode == PdfPageOverlayMode.DRAW,
                    onClick = onToggleAnnotate,
                )
                ToolDockItem(
                    icon = Icons.Rounded.StickyNote2,
                    label = "Note",
                    active = overlayMode == PdfPageOverlayMode.NOTE,
                    onClick = onToggleNoteMode,
                )
                ToolDockItem(
                    icon = Icons.Rounded.Brush,
                    label = "Sign",
                    active = overlayMode == PdfPageOverlayMode.SIGN,
                    onClick = onToggleSignMode,
                )
            }
            ToolDockItem(
                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                label = "Save",
                active = isBookmarked,
                onClick = onToggleBookmark,
            )
            ToolDockItem(
                icon = Icons.Rounded.Description,
                label = "Text",
                active = showTextTab,
                onClick = onToggleText,
            )
            ToolDockItem(
                icon = Icons.Rounded.EditNote,
                label = "Edit CV",
                active = showEditCvTab,
                onClick = onToggleEditCv,
            )
            ToolDockItem(
                icon = Icons.Rounded.IosShare,
                label = "Export",
                active = false,
                onClick = onOpenExport,
            )
        }
    }
}

@Composable
private fun ToolDockItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val fg = if (active) palette.primary else palette.textSecondary
    val bg = if (active) palette.primaryContainer else Color.Transparent

    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 58.dp, minHeight = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfExtractedTextPane(
    cv: BaseCv,
    hasLocalFile: Boolean,
    onCopyText: (String, String) -> Unit,
    onEditCv: () -> Unit = {},
    onRelinkPdf: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    var searchQuery by remember { mutableStateOf("") }
    val fullText = remember(cv.extractedText, cv.extractedSummary) {
        cv.extractedText.ifBlank { cv.extractedSummary.ifBlank { "No text extracted yet." } }
    }
    val matchCount = remember(fullText, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) 0
        else Regex(Regex.escape(q), RegexOption.IGNORE_CASE).findAll(fullText).count()
    }
    val highlighted = remember(fullText, searchQuery, palette.warningContainer, palette.warning) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            buildAnnotatedString { append(fullText) }
        } else {
            buildAnnotatedString {
                append(fullText)
                Regex(Regex.escape(q), RegexOption.IGNORE_CASE).findAll(fullText).forEach { match ->
                    addStyle(
                        style = SpanStyle(
                            background = palette.warningContainer,
                            color = palette.warning,
                            fontWeight = FontWeight.Bold,
                        ),
                        start = match.range.first,
                        end = match.range.last + 1,
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Offline & File Summary Card
        NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Document Summary",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                }
                NeumorphicChip(
                    text = if (hasLocalFile) "Offline Ready" else "Cloud Only",
                    selected = true,
                    tint = if (hasLocalFile) palette.success else palette.warning,
                    containerColor = if (hasLocalFile) palette.successContainer else palette.warningContainer,
                    leadingIcon = Icons.Rounded.OfflinePin,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${cv.pageCount} page${if (cv.pageCount == 1L) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    color = palette.textSecondary,
                )
                Text("•", color = palette.textTertiary)
                Text(
                    text = formatBytes(cv.fileSizeBytes),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    color = palette.textSecondary,
                )
                Text("•", color = palette.textTertiary)
                Text(
                    text = "${cv.detectedSkills.size} skills",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    color = palette.textSecondary,
                )
            }
            if (cv.detectedSkills.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    cv.detectedSkills.forEach { skill ->
                        NeumorphicChip(text = skill)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    NeumorphicChip(
                        text = "Copy Skills List",
                        selected = true,
                        leadingIcon = Icons.Rounded.ContentCopy,
                        onClick = { onCopyText(cv.detectedSkills.joinToString(", "), "Skills copied") },
                    )
                    NeumorphicChip(
                        text = "Edit Base CV",
                        selected = true,
                        leadingIcon = Icons.Rounded.EditNote,
                        onClick = onEditCv,
                    )
                    if (!hasLocalFile) {
                        NeumorphicChip(
                            text = "Re-link PDF",
                            selected = true,
                            tint = palette.warning,
                            containerColor = palette.warningContainer,
                            leadingIcon = Icons.Rounded.UploadFile,
                            onClick = onRelinkPdf,
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeumorphicChip(
                        text = "Edit Base CV",
                        selected = true,
                        leadingIcon = Icons.Rounded.EditNote,
                        onClick = onEditCv,
                    )
                    if (!hasLocalFile) {
                        NeumorphicChip(
                            text = "Re-link PDF",
                            selected = true,
                            tint = palette.warning,
                            containerColor = palette.warningContainer,
                            leadingIcon = Icons.Rounded.UploadFile,
                            onClick = onRelinkPdf,
                        )
                    }
                }
            }
        }

        // Offline Instant Search
        NeumorphicSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search inside document text (offline)…",
            testTag = "pdf_text_search_input",
        )
        if (searchQuery.isNotBlank()) {
            Text(
                text = "$matchCount match${if (matchCount == 1) "" else "es"} found",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                color = if (matchCount > 0) palette.success else palette.warning,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        // Full Extracted Text Card with One-Tap Copy
        NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Extracted Resume Text",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.primary,
                )
                NeumorphicChip(
                    text = "Copy All",
                    selected = true,
                    leadingIcon = Icons.Rounded.ContentCopy,
                    onClick = { onCopyText(fullText, "Full text copied") },
                )
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(Modifier.height(10.dp))
            Text(
                text = highlighted,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun PdfExportOptionsDialog(
    hasLocalFile: Boolean,
    hasAnnotations: Boolean,
    totalAnnotationCount: Int,
    onShareOriginal: () -> Unit,
    onShareAnnotated: () -> Unit,
    onPrint: () -> Unit,
    onSaveCopy: () -> Unit,
    onTailor: () -> Unit,
    onRelinkPdf: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        NeumorphicCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            cornerRadius = 26.dp,
            elevation = 12.dp,
            contentPadding = PaddingValues(22.dp),
        ) {
            Text(
                text = "Document Actions",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary,
            )
            Text(
                text = if (hasLocalFile) "All tools work 100% offline on this device." else "Original PDF is only on the upload device.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasLocalFile) {
                    if (hasAnnotations) {
                        NeumorphicButton(
                            text = "Share Annotated PDF ($totalAnnotationCount marks)",
                            leadingIcon = Icons.Rounded.Draw,
                            onClick = {
                                onDismiss()
                                onShareAnnotated()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    NeumorphicButton(
                        text = "Share Original PDF",
                        leadingIcon = Icons.Rounded.Share,
                        accentStyle = !hasAnnotations,
                        onClick = {
                            onDismiss()
                            onShareOriginal()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    NeumorphicButton(
                        text = if (hasAnnotations) "Print Annotated PDF" else "Print PDF",
                        leadingIcon = Icons.Rounded.Print,
                        accentStyle = false,
                        onClick = {
                            onDismiss()
                            onPrint()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    NeumorphicButton(
                        text = "Save PDF Copy to Device",
                        leadingIcon = Icons.Rounded.Download,
                        accentStyle = false,
                        onClick = {
                            onDismiss()
                            onSaveCopy()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!hasLocalFile) {
                    NeumorphicButton(
                        text = "Re-link Local PDF",
                        leadingIcon = Icons.Rounded.UploadFile,
                        accentStyle = true,
                        onClick = {
                            onDismiss()
                            onRelinkPdf()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                NeumorphicButton(
                    text = "Tailor Variant from This CV",
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    accentStyle = !hasLocalFile,
                    onClick = {
                        onDismiss()
                        onTailor()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                    onClick = onDismiss,
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Close",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}
