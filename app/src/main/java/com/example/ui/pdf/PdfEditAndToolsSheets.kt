package com.example.ui.pdf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BaseCv
import com.example.data.NormalizedPoint
import com.example.data.PdfStroke
import com.example.data.PdfTextNote
import com.example.data.PdfToolKind
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme

val PdfNoteSwatches: List<Pair<String, Long>> = listOf(
    "Butter" to 0xFFFDE68AL,
    "Mint" to 0xFFCCFBF1L,
    "Sky" to 0xFFDBEAFEL,
    "Blush" to 0xFFFFE4E6L,
)

val PdfSignatureInks: List<Pair<String, Long>> = listOf(
    "Ink Black" to 0xFF0F172AL,
    "Cobalt" to 0xFF1D4ED8L,
    "Emerald" to 0xFF047857L,
)

@Composable
fun PdfStickyNoteEditorDialog(
    existingNote: PdfTextNote?,
    onSave: (text: String, colorArgb: Long) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    var text by remember(existingNote) { mutableStateOf(existingNote?.text.orEmpty()) }
    var colorArgb by remember(existingNote) {
        mutableStateOf(existingNote?.colorArgb ?: PdfNoteSwatches.first().second)
    }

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
            contentPadding = PaddingValues(20.dp),
        ) {
            Text(
                text = if (existingNote == null) "Add Sticky Note" else "Edit Sticky Note",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary,
            )
            Text(
                text = "Notes stay saved offline and flatten onto exported PDFs.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )
            NeumorphicTextField(
                value = text,
                onValueChange = { text = it.take(280) },
                label = "Note text",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                testTag = "pdf_note_text_input",
            )
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PdfNoteSwatches.forEach { (name, argb) ->
                    val selected = argb == colorArgb
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.RadioButton) { colorArgb = argb }
                            .semantics { contentDescription = "$name note color" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) palette.primary else palette.surfaceBorder,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onDelete != null) {
                    NeumorphicIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete note",
                        tint = palette.error,
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                    )
                }
                NeumorphicButton(
                    text = "Cancel",
                    accentStyle = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicButton(
                    text = "Save",
                    enabled = text.isNotBlank(),
                    leadingIcon = Icons.Rounded.Check,
                    onClick = {
                        onSave(text.trim(), colorArgb)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "pdf_note_save_button",
                )
            }
        }
    }
}

@Composable
fun PdfSignaturePadDialog(
    initialStrokes: List<PdfStroke>,
    onSaveSignature: (List<PdfStroke>) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val strokes = remember(initialStrokes) {
        mutableStateListOf<PdfStroke>().apply { addAll(initialStrokes) }
    }
    val activePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var activeInkArgb by remember { mutableStateOf(PdfSignatureInks.first().second) }
    var padSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        NeumorphicCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            cornerRadius = 26.dp,
            elevation = 12.dp,
            contentPadding = PaddingValues(20.dp),
        ) {
            Text(
                text = "Handwritten Signature",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary,
            )
            Text(
                text = "Draw once and reuse it offline on any page.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
                    .onSizeChanged { padSize = it }
                    .pointerInput(activeInkArgb) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                if (padSize.width > 0 && padSize.height > 0) {
                                    activePoints.clear()
                                    activePoints.add(
                                        NormalizedPoint(
                                            (offset.x / padSize.width).coerceIn(0f, 1f),
                                            (offset.y / padSize.height).coerceIn(0f, 1f),
                                        ),
                                    )
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (padSize.width > 0 && padSize.height > 0) {
                                    activePoints.add(
                                        NormalizedPoint(
                                            (change.position.x / padSize.width).coerceIn(0f, 1f),
                                            (change.position.y / padSize.height).coerceIn(0f, 1f),
                                        ),
                                    )
                                }
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    strokes.add(
                                        PdfStroke(
                                            tool = PdfToolKind.PEN,
                                            colorArgb = activeInkArgb,
                                            strokeWidthNorm = 0.014f,
                                            points = activePoints.toList(),
                                        ),
                                    )
                                    activePoints.clear()
                                }
                            },
                            onDragCancel = { activePoints.clear() },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (strokes.isEmpty() && activePoints.isEmpty()) {
                    Text(
                        text = "Sign here with your finger",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF94A3B8),
                    )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val baselineY = size.height * 0.78f
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(24f, baselineY),
                        end = Offset(size.width - 24f, baselineY),
                        strokeWidth = 2f,
                    )
                    fun drawSigStroke(s: PdfStroke) {
                        if (s.points.isEmpty()) return
                        val path = Path().apply {
                            val first = s.points.first()
                            moveTo(first.x * size.width, first.y * size.height)
                            for (i in 1 until s.points.size) {
                                val pt = s.points[i]
                                lineTo(pt.x * size.width, pt.y * size.height)
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color(s.colorArgb),
                            style = Stroke(
                                width = (size.height * 0.024f).coerceIn(3f, 8f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    strokes.forEach(::drawSigStroke)
                    if (activePoints.isNotEmpty()) {
                        drawSigStroke(
                            PdfStroke(PdfToolKind.PEN, activeInkArgb, 0.014f, activePoints),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PdfSignatureInks.forEach { (name, argb) ->
                        val selected = argb == activeInkArgb
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.RadioButton) { activeInkArgb = argb }
                                .semantics { contentDescription = "$name signature ink" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) palette.primary else palette.surfaceBorder,
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
                Row {
                    NeumorphicIconButton(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo signature stroke",
                        enabled = strokes.isNotEmpty(),
                        onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    )
                    NeumorphicIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear signature",
                        tint = palette.error,
                        enabled = strokes.isNotEmpty(),
                        onClick = { strokes.clear() },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeumorphicButton(
                    text = "Cancel",
                    accentStyle = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicButton(
                    text = "Save Stamp",
                    leadingIcon = Icons.Rounded.Save,
                    enabled = strokes.isNotEmpty(),
                    onClick = {
                        onSaveSignature(strokes.toList())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.2f),
                    testTag = "pdf_signature_save_button",
                )
            }
        }
    }
}

@Composable
fun PdfPageManagerDialog(
    totalPages: Int,
    pageOrder: List<Int>,
    hiddenPages: Set<Int>,
    bookmarkedPages: Set<Int>,
    onApplyLayout: (newOrder: List<Int>, newHidden: Set<Int>) -> Unit,
    onExportCustomPdf: (indices: List<Int>, suffix: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val initialOrder = remember(totalPages, pageOrder) {
        val valid = pageOrder.filter { it in 0 until totalPages }.distinct()
        val missing = (0 until totalPages).filter { it !in valid }
        (valid + missing).ifEmpty { (0 until totalPages).toList() }
    }
    var workingOrder by remember(initialOrder) { mutableStateOf(initialOrder) }
    var workingHidden by remember(hiddenPages) { mutableStateOf(hiddenPages.filter { it in 0 until totalPages }.toSet()) }

    val activeIndices = workingOrder.filter { it !in workingHidden }
    val activeBookmarked = workingOrder.filter { it in bookmarkedPages && it !in workingHidden }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        NeumorphicCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            cornerRadius = 26.dp,
            elevation = 12.dp,
            contentPadding = PaddingValues(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Page Manager",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${activeIndices.size} active • ${workingHidden.size} hidden",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                        color = palette.textSecondary,
                    )
                }
                NeumorphicIconButton(
                    icon = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset page order",
                    onClick = {
                        workingOrder = (0 until totalPages).toList()
                        workingHidden = emptySet()
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(workingOrder, key = { _, pageIdx -> pageIdx }) { pos, origIdx ->
                    val isHidden = origIdx in workingHidden
                    val isBookmarked = origIdx in bookmarkedPages
                    NeumorphicSurface(
                        recessed = isHidden,
                        cornerRadius = 14.dp,
                        surfaceColor = if (isHidden) palette.surfaceRecessed else palette.surfaceRaised,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Page ${origIdx + 1}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFont,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (isHidden) palette.textTertiary else palette.textPrimary,
                                )
                                if (isBookmarked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = "Bookmarked",
                                        tint = palette.warning,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                if (isHidden) {
                                    Text(
                                        text = "Hidden",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.warning,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NeumorphicIconButton(
                                    icon = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move page up",
                                    enabled = pos > 0,
                                    onClick = {
                                        val mutable = workingOrder.toMutableList()
                                        val tmp = mutable[pos - 1]
                                        mutable[pos - 1] = mutable[pos]
                                        mutable[pos] = tmp
                                        workingOrder = mutable
                                    },
                                )
                                NeumorphicIconButton(
                                    icon = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move page down",
                                    enabled = pos < workingOrder.lastIndex,
                                    onClick = {
                                        val mutable = workingOrder.toMutableList()
                                        val tmp = mutable[pos + 1]
                                        mutable[pos + 1] = mutable[pos]
                                        mutable[pos] = tmp
                                        workingOrder = mutable
                                    },
                                )
                                NeumorphicIconButton(
                                    icon = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (isHidden) "Restore page" else "Hide page",
                                    tint = if (isHidden) palette.warning else palette.primary,
                                    onClick = {
                                        val nextHidden = workingHidden.toMutableSet()
                                        if (isHidden) {
                                            nextHidden.remove(origIdx)
                                        } else if (activeIndices.size > 1) {
                                            nextHidden.add(origIdx)
                                        }
                                        workingHidden = nextHidden
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeumorphicButton(
                    text = "Save Order & Export PDF (${activeIndices.size} pg)",
                    leadingIcon = Icons.Rounded.IosShare,
                    enabled = activeIndices.isNotEmpty(),
                    onClick = {
                        onApplyLayout(workingOrder, workingHidden)
                        onDismiss()
                        onExportCustomPdf(activeIndices, "reordered")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "page_manager_export_button",
                )
                if (activeBookmarked.isNotEmpty()) {
                    NeumorphicButton(
                        text = "Export Bookmarked Only (${activeBookmarked.size} pg)",
                        leadingIcon = Icons.Rounded.Bookmark,
                        accentStyle = false,
                        onClick = {
                            onApplyLayout(workingOrder, workingHidden)
                            onDismiss()
                            onExportCustomPdf(activeBookmarked, "bookmarked")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NeumorphicButton(
                        text = "Cancel",
                        accentStyle = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    NeumorphicButton(
                        text = "Apply Layout",
                        leadingIcon = Icons.Rounded.Check,
                        onClick = {
                            onApplyLayout(workingOrder, workingHidden)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun PdfEditBaseCvPane(
    cv: BaseCv,
    onSave: (
        title: String,
        contactHeader: String,
        extractedSummary: String,
        extractedText: String,
        detectedSkills: List<String>,
    ) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    var title by remember(cv.id, cv.updatedAt) { mutableStateOf(cv.title) }
    var contact by remember(cv.id, cv.updatedAt) { mutableStateOf(cv.contactHeader) }
    var summary by remember(cv.id, cv.updatedAt) { mutableStateOf(cv.extractedSummary) }
    var skillsRaw by remember(cv.id, cv.updatedAt) { mutableStateOf(cv.detectedSkills.joinToString(", ")) }
    var extractedText by remember(cv.id, cv.updatedAt) { mutableStateOf(cv.extractedText) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = "Edit Base CV",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "Updates sync to cloud & power future AI tailoring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeumorphicTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = "CV Title",
                    testTag = "edit_base_cv_title_input",
                )
                NeumorphicTextField(
                    value = contact,
                    onValueChange = { contact = it.take(500) },
                    label = "Contact Header",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                )
                NeumorphicTextField(
                    value = summary,
                    onValueChange = { summary = it.take(2500) },
                    label = "Executive Summary",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                )
                NeumorphicTextField(
                    value = skillsRaw,
                    onValueChange = { skillsRaw = it },
                    label = "Detected Skills (comma-separated)",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                )
                NeumorphicTextField(
                    value = extractedText,
                    onValueChange = { extractedText = it.take(24000) },
                    label = "Full Extracted CV Text",
                    singleLine = false,
                    minLines = 8,
                    maxLines = 18,
                    testTag = "edit_base_cv_text_input",
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeumorphicButton(
                    text = "Cancel",
                    accentStyle = false,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicButton(
                    text = "Save CV",
                    leadingIcon = Icons.Rounded.Save,
                    enabled = title.isNotBlank(),
                    onClick = {
                        val skills = skillsRaw.split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .take(25)
                        onSave(title.trim(), contact.trim(), summary.trim(), extractedText.trim(), skills)
                    },
                    modifier = Modifier.weight(1.2f),
                    testTag = "save_base_cv_button",
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
