package com.example.ui

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.AtelierKineticDots
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme

/**
 * Tactile Neumorphic card displaying the picked job advert image with a live vertical
 * laser-beam OCR scan animation while Gemini Vision extracts the role details.
 */
@Composable
fun JobImageScanningCard(
    previewUri: Uri,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "job_img_scan")
    val beamY by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_beam_y",
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_glow_alpha",
    )

    NeumorphicCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = 6.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Live image preview with laser scan beam + corner viewfinder brackets
            Box(
                modifier = Modifier
                    .size(width = 78.dp, height = 98.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceRecessed)
                    .border(
                        width = 1.2.dp,
                        color = palette.primary.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                    ),
            ) {
                AsyncImage(
                    model = previewUri,
                    contentDescription = "Job advert image being scanned",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Soft dark tint so the laser beam pops clearly on white job posters
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.22f)),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height * beamY
                    val bandH = size.height * 0.22f
                    // Glowing trailing wash behind beam
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette.accent.copy(alpha = 0.42f * glowPulse),
                                Color.Transparent,
                            ),
                            startY = (y - bandH).coerceAtLeast(0f),
                            endY = (y + bandH).coerceAtMost(size.height),
                        ),
                    )
                    // Sharp laser line
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(palette.primary, palette.accent, Color.White, palette.accent, palette.primary),
                        ),
                        start = Offset(4.dp.toPx(), y),
                        end = Offset(size.width - 4.dp.toPx(), y),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )

                    // Viewfinder corner brackets
                    val pad = 7.dp.toPx()
                    val len = 11.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val bracketColor = Color.White.copy(alpha = 0.92f)
                    // Top-left
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), stroke, StrokeCap.Round)
                    // Top-right
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), stroke, StrokeCap.Round)
                    // Bottom-left
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), stroke, StrokeCap.Round)
                    // Bottom-right
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), stroke, StrokeCap.Round)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Reading Job Image",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                }
                Text(
                    text = "Extracting job title, company, requirements, deadlines & recruiter email…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AtelierKineticDots(color = palette.accent, barCount = 4, height = 14.dp)
                    Text(
                        text = "Vision AI active",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                    )
                }
            }
        }
    }
}

/**
 * Compact confirmation banner showing the scanned job advert thumbnail, extracted highlights,
 * and quick actions to pick another image or clear it.
 */
@Composable
fun JobImageScannedChipCard(
    previewUri: Uri,
    summaryLabel: String,
    channelHint: String,
    onRescanClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    NeumorphicSurface(
        recessed = true,
        cornerRadius = 16.dp,
        surfaceColor = palette.successContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = previewUri,
                contentDescription = "Scanned job advert thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 46.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, palette.success.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (channelHint.isNotBlank()) "Scanned • Apply via $channelHint" else "Job scanned from image",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.success,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = summaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NeumorphicChip(
                text = "New",
                selected = false,
                tint = palette.primary,
                leadingIcon = Icons.Rounded.Refresh,
                onClick = onRescanClick,
            )
            NeumorphicIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Remove scanned image",
                tint = palette.textSecondary,
                onClick = onClearClick,
            )
        }
    }
}
