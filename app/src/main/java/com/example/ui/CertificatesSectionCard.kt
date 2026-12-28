package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExtraCertificateFile
import com.example.data.PdfStorageManager
import com.example.ui.theme.AtelierFloatingSticker
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme
import java.util.Locale

@Composable
fun CertificatesSectionCard(
    sourcePdfPath: String,
    sourcePageCount: Int,
    attachedPageIndices: List<Int>,
    extraCertFiles: List<ExtraCertificateFile>,
    pdfManager: PdfStorageManager,
    onToggleSourcePage: (Int) -> Unit,
    onSelectAllAfterPage1: () -> Unit,
    onClearSourcePages: () -> Unit,
    onAttachExtraClick: () -> Unit,
    onDeleteExtraFile: (ExtraCertificateFile) -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val hasSourcePdf = sourcePdfPath.isNotBlank() && sourcePageCount > 0
    val selectedSet = attachedPageIndices.toSet()

    NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    AtelierFloatingSticker(
                        stickerRes = R.drawable.img_certificates_sticker_1798361004620,
                        contentDescription = "Certificates and diploma sticker",
                        size = 48.dp,
                        cornerRadius = 14.dp,
                        accentColor = palette.success,
                        amplitudeDp = 2f,
                    )
                    Column {
                        Text(
                            text = "Certificates & Supporting Pages",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = buildString {
                                append("${attachedPageIndices.size} source page(s)")
                                if (extraCertFiles.isNotEmpty()) {
                                    append(" • ${extraCertFiles.size} extra file(s)")
                                }
                                append(" merged on export")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary,
                        )
                    }
                }
            }

            if (hasSourcePdf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "From master PDF ($sourcePageCount pg)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (sourcePageCount > 1) {
                            NeumorphicChip(
                                text = "Keep p.2–$sourcePageCount",
                                selected = false,
                                onClick = onSelectAllAfterPage1,
                            )
                        }
                        if (attachedPageIndices.isNotEmpty()) {
                            NeumorphicChip(
                                text = "Clear",
                                selected = false,
                                onClick = onClearSourcePages,
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sourcePageCount) { pageIdx ->
                        val isSelected = pageIdx in selectedSet
                        SourcePageThumbChip(
                            sourcePdfPath = sourcePdfPath,
                            pageIndex = pageIdx,
                            selected = isSelected,
                            pdfManager = pdfManager,
                            onClick = { onToggleSourcePage(pageIdx) },
                        )
                    }
                }
                Text(
                    text = "Tap any original page (diploma, license, transcript, reference letter) to include or exclude it from exported, printed, Gmail & WhatsApp PDFs.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                )
            } else {
                NeumorphicSurface(
                    recessed = true,
                    cornerRadius = 14.dp,
                    surfaceColor = palette.surfaceRecessed,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Original multi-page PDF isn't stored locally on this device yet. You can still attach certificate PDFs or photos below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Extra attached PDFs / images
            if (extraCertFiles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Extra attached files",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                    )
                    extraCertFiles.forEach { item ->
                        NeumorphicSurface(
                            recessed = true,
                            cornerRadius = 14.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sizeKb = (item.sizeBytes / 1024f).coerceAtLeast(1f)
                                    Text(
                                        text = if (sizeKb >= 1024f) {
                                            String.format(Locale.US, "%.1f MB • Appended PDF", sizeKb / 1024f)
                                        } else {
                                            String.format(Locale.US, "%.0f KB • Appended PDF", sizeKb)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textTertiary,
                                    )
                                }
                                NeumorphicIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove certificate ${item.displayName}",
                                    tint = palette.error,
                                    onClick = { onDeleteExtraFile(item) },
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeumorphicChip(
                    text = "Attach Certificate (PDF / Image)",
                    selected = true,
                    tint = palette.primary,
                    containerColor = palette.primaryContainer,
                    leadingIcon = Icons.Rounded.AttachFile,
                    onClick = onAttachExtraClick,
                )
            }
        }
    }
}

@Composable
private fun SourcePageThumbChip(
    sourcePdfPath: String,
    pageIndex: Int,
    selected: Boolean,
    pdfManager: PdfStorageManager,
    onClick: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    var thumbnail by remember(sourcePdfPath, pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(sourcePdfPath, pageIndex) {
        thumbnail = pdfManager.renderPdfThumbnail(sourcePdfPath, pageIndex, targetWidthPx = 180)
    }

    val borderColor = if (selected) palette.success else palette.divider
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(82.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 100.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = thumbnail
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Source PDF page ${pageIndex + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AddCircleOutline,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(palette.success),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Included in export",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Pg ${pageIndex + 1}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
            color = if (selected) palette.success else palette.textSecondary,
        )
    }
}
