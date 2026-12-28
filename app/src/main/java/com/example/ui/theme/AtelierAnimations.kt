package com.example.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact harmonic wave bars used inside buttons and inline chips instead of a default spinner.
 */
@Composable
fun AtelierKineticDots(
    color: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 3,
    height: Dp = 18.dp,
) {
    val transition = rememberInfiniteTransition(label = "kinetic_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "kinetic_phase",
    )

    Row(
        modifier = modifier.height(height),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
    ) {
        for (i in 0 until barCount) {
            val wave = (((sin(phase - i * 0.95f) + 1f) * 0.5f)).coerceIn(0f, 1f)
            val fraction = (0.36f + wave * 0.64f).coerceIn(0.25f, 1f)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(color.copy(alpha = (0.65f + wave * 0.35f).coerceIn(0f, 1f))),
            )
        }
    }
}

/**
 * Glowing progress bar with an animated specular sheen sweeping across the active gradient fill.
 */
@Composable
fun AtelierShimmerProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    trackHeight: Dp = 10.dp,
) {
    val palette = NeumorphicTheme.palette
    val fillAccent = accentColor ?: palette.accent
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.04f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "shimmer_progress",
    )
    val transition = rememberInfiniteTransition(label = "bar_sheen")
    val sheenOffset by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheen_x",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .neumorphicRecessed(
                cornerRadius = trackHeight / 2,
                depth = 2.dp,
                lightShadowColor = palette.shadowLight,
                darkShadowColor = palette.shadowDark,
                surfaceColor = palette.surfaceRecessed,
            )
            .clip(RoundedCornerShape(trackHeight / 2)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress.coerceIn(0.04f, 1f)),
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val corner = CornerRadius(size.height / 2, size.height / 2)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(palette.primary, fillAccent),
                ),
                cornerRadius = corner,
            )
            // Luminous moving sheen
            val centerX = size.width * sheenOffset
            val sheenWidth = (size.width * 0.45f).coerceAtLeast(36f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                    startX = centerX - sheenWidth / 2f,
                    endX = centerX + sheenWidth / 2f,
                ),
                cornerRadius = corner,
            )
        }
    }
}

/**
 * Innovative PDF Upload & AI Document Scanner stage for VaultScreen.
 * Visualizes a floating miniature CV sheet being laser-scanned, rising upload particles,
 * orbiting skill sparkles, and a live multi-stage pipeline stepper.
 */
@Composable
fun AtelierUploadScannerStage(
    isParsing: Boolean,
    fileName: String,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "upload_scanner")

    val scanPos by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isParsing) 1400 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_pos",
    )
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )
    val particlePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particle_phase",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scanner_pulse",
    )

    NeumorphicSurface(
        recessed = true,
        cornerRadius = 22.dp,
        surfaceColor = palette.surfaceRecessed,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Interactive Canvas Stage
                Box(
                    modifier = Modifier
                        .size(width = 104.dp, height = 112.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    palette.primary.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                                    palette.accent.copy(alpha = if (palette.isDark) 0.10f else 0.05f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (size.width <= 0f || size.height <= 0f) return@Canvas
                        val cx = size.width / 2f
                        val cy = size.height / 2f

                        // Outer concentric pulse ring
                        drawCircle(
                            color = (if (isParsing) palette.accent else palette.primary).copy(alpha = 0.14f),
                            radius = size.minDimension * 0.42f * pulse,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx()),
                        )

                        // Floating miniature CV sheet
                        val docW = size.width * 0.56f
                        val docH = size.height * 0.72f
                        val floatY = sin(orbitAngle * PI / 180.0).toFloat() * 3.dp.toPx()
                        val left = cx - docW / 2f
                        val top = cy - docH / 2f + floatY
                        val radius = CornerRadius(9.dp.toPx(), 9.dp.toPx())

                        // Soft drop shadow beneath sheet
                        drawRoundRect(
                            color = palette.shadowDark.copy(alpha = 0.35f),
                            topLeft = Offset(left + 3.dp.toPx(), top + 6.dp.toPx()),
                            size = Size(docW, docH),
                            cornerRadius = radius,
                        )
                        // Sheet body
                        drawRoundRect(
                            color = palette.surfaceRaised,
                            topLeft = Offset(left, top),
                            size = Size(docW, docH),
                            cornerRadius = radius,
                        )
                        // Top header bar on sheet
                        drawRoundRect(
                            color = palette.primary.copy(alpha = 0.85f),
                            topLeft = Offset(left + 7.dp.toPx(), top + 9.dp.toPx()),
                            size = Size(docW * 0.52f, 5.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                        drawRoundRect(
                            color = palette.accent.copy(alpha = 0.65f),
                            topLeft = Offset(left + 7.dp.toPx(), top + 18.dp.toPx()),
                            size = Size(docW * 0.34f, 3.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )

                        // Mini CV lines that glow brightly as the laser scan passes over them
                        val lineFractions = listOf(0.76f, 0.66f, 0.72f, 0.58f, 0.70f, 0.48f)
                        val beamY = top + docH * scanPos
                        lineFractions.forEachIndexed { idx, wFrac ->
                            val ly = top + 28.dp.toPx() + idx * 7.5.dp.toPx()
                            val dist = kotlin.math.abs(beamY - ly)
                            val lit = (1f - dist / (16.dp.toPx())).coerceIn(0f, 1f)
                            val lineColor = if (lit > 0.1f) {
                                lerpColor(palette.textTertiary.copy(alpha = 0.3f), palette.accent, lit)
                            } else {
                                palette.textTertiary.copy(alpha = 0.25f)
                            }
                            drawRoundRect(
                                color = lineColor,
                                topLeft = Offset(left + 7.dp.toPx(), ly),
                                size = Size(docW * wFrac, 3.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            )
                        }

                        // Subtle skill badge pills at bottom of mini CV
                        val pillY = top + docH - 12.dp.toPx()
                        for (p in 0..2) {
                            val px = left + 7.dp.toPx() + p * 15.dp.toPx()
                            val lit = (1f - kotlin.math.abs(beamY - pillY) / (18.dp.toPx())).coerceIn(0f, 1f)
                            drawRoundRect(
                                color = if (isParsing) {
                                    lerpColor(palette.primary.copy(alpha = 0.22f), palette.primary, lit)
                                } else {
                                    palette.primary.copy(alpha = 0.18f)
                                },
                                topLeft = Offset(px, pillY),
                                size = Size(12.dp.toPx(), 4.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            )
                        }

                        // Luminous laser scan beam + soft halo trail
                        val beamColor = if (isParsing) palette.accent else palette.primary
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    beamColor.copy(alpha = 0.36f),
                                    Color.Transparent,
                                ),
                                startY = beamY - 12.dp.toPx(),
                                endY = beamY + 12.dp.toPx(),
                            ),
                            topLeft = Offset(left - 5.dp.toPx(), beamY - 12.dp.toPx()),
                            size = Size(docW + 10.dp.toPx(), 24.dp.toPx()),
                        )
                        drawLine(
                            color = beamColor,
                            start = Offset(left - 7.dp.toPx(), beamY),
                            end = Offset(left + docW + 7.dp.toPx(), beamY),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.9f),
                            radius = 2.5.dp.toPx(),
                            center = Offset(left - 7.dp.toPx(), beamY),
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.9f),
                            radius = 2.5.dp.toPx(),
                            center = Offset(left + docW + 7.dp.toPx(), beamY),
                        )

                        // Rising upload particles or orbiting AI sparkles
                        if (isParsing) {
                            val sparkleColors = listOf(palette.primary, palette.accent, palette.success)
                            for (i in 0..2) {
                                val angleRad = (orbitAngle + i * 120f) * (PI / 180.0)
                                val sx = cx + cos(angleRad).toFloat() * (docW * 0.68f)
                                val sy = cy + sin(angleRad).toFloat() * (docH * 0.44f)
                                drawSparkleStar(
                                    center = Offset(sx, sy),
                                    radius = (4.5f + 1.5f * sin(particlePhase * 2f * PI + i).toFloat()).dp.toPx(),
                                    color = sparkleColors[i],
                                )
                            }
                        } else {
                            for (i in 0..3) {
                                val pProgress = (particlePhase + i * 0.25f) % 1f
                                val px = cx + (i - 1.5f) * 14.dp.toPx()
                                val py = top + docH - pProgress * (docH + 14.dp.toPx())
                                val alpha = sin(pProgress * PI).toFloat().coerceIn(0f, 1f)
                                drawCircle(
                                    color = palette.primary.copy(alpha = alpha * 0.85f),
                                    radius = (2.2f + alpha * 1.6f).dp.toPx(),
                                    center = Offset(px, py),
                                )
                            }
                        }
                    }
                }

                // Live Animated Status Copy
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isParsing) Icons.Rounded.DocumentScanner else Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = if (isParsing) palette.accent else palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isParsing) "ANALYZING WITH AI" else "SECURING PDF",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (isParsing) palette.accent else palette.primary,
                        )
                    }
                    AnimatedContent(
                        targetState = isParsing,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically { it / 3 }) togetherWith
                                (fadeOut(tween(180)) + slideOutVertically { -it / 3 })
                        },
                        label = "upload_title_anim",
                    ) { parsing ->
                        Text(
                            text = if (parsing) {
                                "Reading your experience & skills…"
                            } else {
                                "Copying resume safely to your vault…"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                    }
                    if (fileName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = palette.textTertiary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = fileName,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    AtelierShimmerProgressBar(
                        progress = if (isParsing) 0.68f else 0.30f,
                        accentColor = if (isParsing) palette.accent else palette.primary,
                        trackHeight = 7.dp,
                    )
                }
            }

            // 3-step live pipeline chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PipelineStepPill(
                    label = "Import PDF",
                    state = if (isParsing) StepVisualState.DONE else StepVisualState.ACTIVE,
                    modifier = Modifier.weight(1f),
                )
                PipelineStepPill(
                    label = "AI Scan",
                    state = if (isParsing) StepVisualState.ACTIVE else StepVisualState.UPCOMING,
                    modifier = Modifier.weight(1f),
                )
                PipelineStepPill(
                    label = "Save Vault",
                    state = StepVisualState.UPCOMING,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Innovative Dual-Document AI Synthesis stage for TailorStudioScreen.
 * Shows the Base CV and Job Spec streaming glowing keyword particles along Bezier curves
 * into a rotating central diamond forge core, paired with live stage captions and shimmer progress.
 */
@Composable
fun AtelierTailorForgeStage(
    jobTitle: String,
    charsReceived: Int,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "tailor_forge")

    val flowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flow_phase",
    )
    val coreAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "core_angle",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "core_breathe",
    )

    val stageIndex = when {
        charsReceived < 250 -> 0
        charsReceived < 1150 -> 1
        charsReceived < 2250 -> 2
        else -> 3
    }
    val stageCaption = when (stageIndex) {
        0 -> "Reading job requirements & role nuance…"
        1 -> "Mapping your strongest matching skills…"
        2 -> "Sharpening truthful impact bullets for ATS…"
        else -> "Polishing summary & final ATS score…"
    }
    val pseudoProgress = (0.10f + (charsReceived / 3500f)).coerceAtMost(0.95f)

    NeumorphicCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        elevation = 8.dp,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Crafting for ${jobTitle.ifBlank { "this role" }}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                NeumorphicSurface(
                    recessed = true,
                    cornerRadius = 10.dp,
                    surfaceColor = palette.surfaceRecessed,
                ) {
                    Text(
                        text = "$charsReceived ch",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Dual-document Bezier synthesis Canvas
            NeumorphicSurface(
                recessed = true,
                cornerRadius = 18.dp,
                surfaceColor = palette.surfaceRecessed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val cardW = 46.dp.toPx()
                    val cardH = 62.dp.toPx()
                    val leftX = size.width * 0.14f - cardW / 2f
                    val rightX = size.width * 0.86f - cardW / 2f
                    val cardY = cy - cardH / 2f

                    // Expanding sonar ripples from central AI forge core
                    for (r in 0..1) {
                        val rippleP = (flowPhase + r * 0.5f) % 1f
                        drawCircle(
                            color = palette.accent.copy(alpha = (1f - rippleP) * 0.28f),
                            radius = 16.dp.toPx() + rippleP * 40.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.8.dp.toPx()),
                        )
                    }

                    // Bezier energy streams from Left CV -> Center -> Right JD
                    val leftStart = Offset(leftX + cardW, cy)
                    val rightStart = Offset(rightX, cy)
                    val curveTopL = Path().apply {
                        moveTo(leftStart.x, leftStart.y - 10.dp.toPx())
                        quadraticTo((leftStart.x + cx) / 2f, cy - 34.dp.toPx(), cx, cy)
                    }
                    val curveBotL = Path().apply {
                        moveTo(leftStart.x, leftStart.y + 10.dp.toPx())
                        quadraticTo((leftStart.x + cx) / 2f, cy + 34.dp.toPx(), cx, cy)
                    }
                    val curveTopR = Path().apply {
                        moveTo(rightStart.x, rightStart.y - 10.dp.toPx())
                        quadraticTo((rightStart.x + cx) / 2f, cy - 34.dp.toPx(), cx, cy)
                    }
                    val curveBotR = Path().apply {
                        moveTo(rightStart.x, rightStart.y + 10.dp.toPx())
                        quadraticTo((rightStart.x + cx) / 2f, cy + 34.dp.toPx(), cx, cy)
                    }

                    drawPath(curveTopL, palette.primary.copy(alpha = 0.26f), style = Stroke(2.dp.toPx()))
                    drawPath(curveBotL, palette.primary.copy(alpha = 0.20f), style = Stroke(2.dp.toPx()))
                    drawPath(curveTopR, palette.accent.copy(alpha = 0.26f), style = Stroke(2.dp.toPx()))
                    drawPath(curveBotR, palette.accent.copy(alpha = 0.20f), style = Stroke(2.dp.toPx()))

                    // Flowing keyword particles gliding along the Bezier curves into the center
                    for (i in 0..2) {
                        val t = (flowPhase + i * 0.33f) % 1f
                        drawCircle(
                            color = palette.primary,
                            radius = 3.2.dp.toPx(),
                            center = evalQuadBezier(
                                start = Offset(leftStart.x, leftStart.y - 10.dp.toPx()),
                                control = Offset((leftStart.x + cx) / 2f, cy - 34.dp.toPx()),
                                end = Offset(cx, cy),
                                t = t,
                            ),
                        )
                        drawCircle(
                            color = palette.accent,
                            radius = 3.2.dp.toPx(),
                            center = evalQuadBezier(
                                start = Offset(rightStart.x, rightStart.y + 10.dp.toPx()),
                                control = Offset((rightStart.x + cx) / 2f, cy + 34.dp.toPx()),
                                end = Offset(cx, cy),
                                t = t,
                            ),
                        )
                    }

                    // Draw miniature Base CV card (left)
                    drawMiniDocument(
                        topLeft = Offset(leftX, cardY),
                        cardSize = Size(cardW, cardH),
                        surfaceColor = palette.surfaceRaised,
                        headerColor = palette.primary,
                        lineColor = palette.textTertiary.copy(alpha = 0.35f),
                        shadowColor = palette.shadowDark.copy(alpha = 0.30f),
                    )
                    // Draw miniature Job Description card (right)
                    drawMiniDocument(
                        topLeft = Offset(rightX, cardY),
                        cardSize = Size(cardW, cardH),
                        surfaceColor = palette.surfaceRaised,
                        headerColor = palette.accent,
                        lineColor = palette.accent.copy(alpha = 0.30f),
                        shadowColor = palette.shadowDark.copy(alpha = 0.30f),
                    )

                    // Central glowing radial halo + rotating faceted core + sparkle star
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.primary.copy(alpha = 0.38f),
                                palette.accent.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = 28.dp.toPx() * breathe,
                        ),
                        radius = 28.dp.toPx() * breathe,
                        center = Offset(cx, cy),
                    )
                    rotate(degrees = coreAngle, pivot = Offset(cx, cy)) {
                        drawRoundRect(
                            brush = Brush.linearGradient(listOf(palette.primary, palette.accent)),
                            topLeft = Offset(cx - 14.dp.toPx(), cy - 14.dp.toPx()),
                            size = Size(28.dp.toPx(), 28.dp.toPx()),
                            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                        )
                    }
                    drawSparkleStar(
                        center = Offset(cx, cy),
                        radius = 8.5.dp.toPx() * (0.9f + (breathe - 0.85f) * 0.4f),
                        color = Color.White,
                    )
                }
            }

            // Animated status line
            AnimatedContent(
                targetState = stageCaption,
                transitionSpec = {
                    (fadeIn(tween(280)) + slideInVertically { it / 2 }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically { -it / 2 })
                },
                label = "tailor_stage_caption",
            ) { caption ->
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textSecondary,
                )
            }

            AtelierShimmerProgressBar(
                progress = pseudoProgress,
                accentColor = palette.accent,
                trackHeight = 9.dp,
            )

            // 4-step animated pipeline pills
            val labels = listOf("Read JD", "Keywords", "Rewrite", "Score")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                labels.forEachIndexed { idx, label ->
                    val st = when {
                        idx < stageIndex -> StepVisualState.DONE
                        idx == stageIndex -> StepVisualState.ACTIVE
                        else -> StepVisualState.UPCOMING
                    }
                    PipelineStepPill(
                        label = label,
                        state = st,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Compact celebratory banner when a PDF finishes importing & parsing into the Vault.
 */
@Composable
fun AtelierSuccessBanner(
    visible: Boolean,
    title: String,
    subtitle: String = "Saved to your vault and ready to tailor",
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
        ) { -it / 2 },
        exit = fadeOut(tween(200)) + slideOutVertically { -it / 2 },
        modifier = modifier,
    ) {
        NeumorphicSurface(
            recessed = true,
            cornerRadius = 18.dp,
            surfaceColor = palette.successContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.success.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.success,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Sleek printing/exporting mini-sheet animation banner shown while building a tailored PDF.
 */
@Composable
fun AtelierPdfExportBanner(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "pdf_export")
    val sheetSlide by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheet_slide",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        NeumorphicSurface(
            recessed = true,
            cornerRadius = 16.dp,
            surfaceColor = palette.primaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Canvas(modifier = Modifier.size(30.dp)) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val slotY = size.height * 0.28f
                    // Printer slot
                    drawRoundRect(
                        color = palette.primary,
                        topLeft = Offset(2.dp.toPx(), slotY - 3.dp.toPx()),
                        size = Size(size.width - 4.dp.toPx(), 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                    // Sliding paper sheet
                    val sheetH = (size.height * 0.56f) * (0.3f + 0.7f * sheetSlide)
                    drawRoundRect(
                        color = palette.surfaceRaised,
                        topLeft = Offset(6.dp.toPx(), slotY + 2.dp.toPx()),
                        size = Size(size.width - 12.dp.toPx(), sheetH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                    if (sheetH > 10.dp.toPx()) {
                        drawLine(
                            color = palette.primary.copy(alpha = 0.5f),
                            start = Offset(9.dp.toPx(), slotY + 7.dp.toPx()),
                            end = Offset(size.width - 9.dp.toPx(), slotY + 7.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx(),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Typesetting crisp A4 PDF…",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primary,
                    )
                    Text(
                        text = "Rendering typography & layout vectors",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
                AtelierKineticDots(color = palette.primary, height = 16.dp)
            }
        }
    }
}

private enum class StepVisualState { UPCOMING, ACTIVE, DONE }

@Composable
private fun PipelineStepPill(
    label: String,
    state: StepVisualState,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val bg = when (state) {
        StepVisualState.DONE -> palette.successContainer
        StepVisualState.ACTIVE -> palette.primaryContainer
        StepVisualState.UPCOMING -> palette.background.copy(alpha = 0.55f)
    }
    val fg = when (state) {
        StepVisualState.DONE -> palette.success
        StepVisualState.ACTIVE -> palette.primary
        StepVisualState.UPCOMING -> palette.textTertiary
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        when (state) {
            StepVisualState.DONE -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp),
            )
            StepVisualState.ACTIVE -> AtelierKineticDots(color = fg, barCount = 3, height = 10.dp)
            StepVisualState.UPCOMING -> Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.5f)),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (state == StepVisualState.ACTIVE) FontWeight.Bold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun DrawScope.drawMiniDocument(
    topLeft: Offset,
    cardSize: Size,
    surfaceColor: Color,
    headerColor: Color,
    lineColor: Color,
    shadowColor: Color,
) {
    val r = CornerRadius(8.dp.toPx(), 8.dp.toPx())
    drawRoundRect(
        color = shadowColor,
        topLeft = Offset(topLeft.x + 2.dp.toPx(), topLeft.y + 4.dp.toPx()),
        size = cardSize,
        cornerRadius = r,
    )
    drawRoundRect(
        color = surfaceColor,
        topLeft = topLeft,
        size = cardSize,
        cornerRadius = r,
    )
    drawRoundRect(
        color = headerColor,
        topLeft = Offset(topLeft.x + 6.dp.toPx(), topLeft.y + 8.dp.toPx()),
        size = Size(cardSize.width * 0.55f, 4.5.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    val lines = listOf(0.70f, 0.58f, 0.68f, 0.45f)
    lines.forEachIndexed { idx, w ->
        drawRoundRect(
            color = lineColor,
            topLeft = Offset(topLeft.x + 6.dp.toPx(), topLeft.y + 19.dp.toPx() + idx * 8.dp.toPx()),
            size = Size(cardSize.width * w, 2.8.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
    }
}

private fun DrawScope.drawSparkleStar(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun evalQuadBezier(start: Offset, control: Offset, end: Offset, t: Float): Offset {
    val inv = 1f - t
    return Offset(
        x = inv * inv * start.x + 2f * inv * t * control.x + t * t * end.x,
        y = inv * inv * start.y + 2f * inv * t * control.y + t * t * end.y,
    )
}

private fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * f,
        green = start.green + (stop.green - start.green) * f,
        blue = start.blue + (stop.blue - start.blue) * f,
        alpha = start.alpha + (stop.alpha - start.alpha) * f,
    )
}
