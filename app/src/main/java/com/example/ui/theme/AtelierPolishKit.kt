package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed edge-to-edge Neumorphic header featuring gentle drifting ambient light orbs,
 * smooth entrance typography, and an optional floating 3D clay sticker tile.
 */
@Composable
fun AtelierAnimatedHeader(
    eyebrow: String,
    title: String,
    accentColor: Color,
    containerTint: Color,
    modifier: Modifier = Modifier,
    @DrawableRes stickerRes: Int? = null,
    stickerContentDescription: String? = null,
    stickerSize: Dp = 74.dp,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    subtitle: String? = null,
) {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "header_ambient")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "header_drift",
    )
    val floatY by transition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "header_sticker_float",
    )
    val tiltDeg by transition.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "header_sticker_tilt",
    )

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val stickerPreview = if (stickerRes != null && LocalInspectionMode.current) {
        painterResource(stickerRes)
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        containerTint.copy(alpha = if (palette.isDark) 0.58f else 0.78f),
                        containerTint.copy(alpha = if (palette.isDark) 0.22f else 0.30f),
                        palette.background,
                    ),
                ),
            ),
    ) {
        // Subtle ambient floating light orbs behind content
        Canvas(modifier = Modifier.matchParentSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val orb1X = size.width * 0.16f + cos(drift) * 26f
            val orb1Y = size.height * 0.32f + sin(drift) * 14f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (palette.isDark) 0.18f else 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(orb1X, orb1Y),
                    radius = size.width * 0.34f,
                ),
                radius = size.width * 0.34f,
                center = Offset(orb1X, orb1Y),
            )
            val orb2X = size.width * 0.85f + sin(drift * 0.8f) * 22f
            val orb2Y = size.height * 0.45f + cos(drift * 0.8f) * 16f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = if (palette.isDark) 0.16f else 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(orb2X, orb2Y),
                    radius = size.width * 0.30f,
                ),
                radius = size.width * 0.30f,
                center = Offset(orb2X, orb2Y),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(
                    start = if (leading != null) 14.dp else 20.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 12.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leading != null) {
                leading()
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        alpha = if (visible) 1f else 0f
                    },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.72f + 0.28f * sin(drift * 2f).coerceIn(0f, 1f))),
                    )
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = androidx.compose.ui.unit.TextUnit(0.4f, androidx.compose.ui.unit.TextUnitType.Sp),
                        ),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (actions != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            } else if (stickerRes != null) {
                NeumorphicSurface(
                    cornerRadius = 22.dp,
                    elevation = 7.dp,
                    modifier = Modifier
                        .size(stickerSize)
                        .graphicsLayer {
                            translationY = floatY
                            rotationZ = tiltDeg
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.75f),
                                        accentColor.copy(alpha = 0.28f),
                                    ),
                                ),
                                shape = RoundedCornerShape(22.dp),
                            ),
                    ) {
                        AsyncImage(
                            model = stickerRes,
                            contentDescription = stickerContentDescription,
                            placeholder = stickerPreview,
                            error = stickerPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating 3D clay sticker tile with subtle breathing hover motion for cards and sheets.
 */
@Composable
fun AtelierFloatingSticker(
    @DrawableRes stickerRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 70.dp,
    cornerRadius: Dp = 20.dp,
    accentColor: Color? = null,
    amplitudeDp: Float = 3.5f,
) {
    val palette = NeumorphicTheme.palette
    val resolvedAccent = accentColor ?: palette.primary
    val transition = rememberInfiniteTransition(label = "floating_sticker")
    val floatY by transition.animateFloat(
        initialValue = -amplitudeDp,
        targetValue = amplitudeDp,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sticker_float_y",
    )
    val preview = if (LocalInspectionMode.current) painterResource(stickerRes) else null

    NeumorphicSurface(
        cornerRadius = cornerRadius,
        elevation = 6.dp,
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = floatY },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.18f else 0.70f),
                            resolvedAccent.copy(alpha = 0.25f),
                        ),
                    ),
                    shape = RoundedCornerShape(cornerRadius),
                ),
        ) {
            AsyncImage(
                model = stickerRes,
                contentDescription = contentDescription,
                placeholder = preview,
                error = preview,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerRadius)),
            )
        }
    }
}

/**
 * Unified polished empty state card supporting either a bespoke 3D illustration or a
 * soft radial-halo icon badge (for filter/search zero-result states).
 */
@Composable
fun AtelierEmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    @DrawableRes illustrationRes: Int? = null,
    illustrationAspectRatio: Float = 1f,
    illustrationWidthFraction: Float = 0.62f,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    accentContainerColor: Color? = null,
    ctaText: String? = null,
    ctaIcon: ImageVector? = null,
    onCtaClick: (() -> Unit)? = null,
    ctaTestTag: String? = null,
) {
    val palette = NeumorphicTheme.palette
    val resolvedAccent = accentColor ?: palette.primary
    val resolvedContainer = accentContainerColor ?: palette.primaryContainer

    val transition = rememberInfiniteTransition(label = "empty_state_float")
    val hoverY by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "empty_hover_y",
    )
    val haloScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "empty_halo_scale",
    )

    val preview = if (illustrationRes != null && LocalInspectionMode.current) {
        painterResource(illustrationRes)
    } else null

    NeumorphicCard(
        modifier = modifier,
        cornerRadius = 26.dp,
        elevation = 6.dp,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (illustrationRes != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    // Ambient halo behind illustration
                    Canvas(
                        modifier = Modifier
                            .size(160.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                            },
                    ) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    resolvedAccent.copy(alpha = if (palette.isDark) 0.20f else 0.16f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                    }
                    NeumorphicSurface(
                        cornerRadius = 26.dp,
                        elevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth(illustrationWidthFraction)
                            .aspectRatio(illustrationAspectRatio)
                            .graphicsLayer { translationY = hoverY },
                    ) {
                        AsyncImage(
                            model = illustrationRes,
                            contentDescription = title,
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(26.dp)),
                        )
                    }
                }
            } else if (icon != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(86.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                            }
                            .clip(CircleShape)
                            .background(resolvedContainer.copy(alpha = 0.55f)),
                    )
                    NeumorphicSurface(
                        cornerRadius = 22.dp,
                        elevation = 6.dp,
                        surfaceColor = resolvedContainer,
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(62.dp)
                            .graphicsLayer { translationY = hoverY * 0.6f },
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = resolvedAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (ctaText != null && onCtaClick != null) {
                Spacer(Modifier.height(4.dp))
                NeumorphicButton(
                    text = ctaText,
                    leadingIcon = ctaIcon,
                    onClick = onCtaClick,
                    testTag = ctaTestTag,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Polished recessed error state card with icon badge and optional retry chip.
 */
@Composable
fun AtelierErrorCard(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "Something went wrong",
    onRetry: (() -> Unit)? = null,
) {
    val palette = NeumorphicTheme.palette
    NeumorphicSurface(
        recessed = true,
        cornerRadius = 20.dp,
        surfaceColor = palette.errorContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.error.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = palette.error,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.error,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary.copy(alpha = 0.85f),
                )
            }
            if (onRetry != null) {
                NeumorphicChip(
                    text = "Retry",
                    selected = true,
                    tint = palette.error,
                    containerColor = palette.surfaceRaised,
                    leadingIcon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                )
            }
        }
    }
}

/**
 * Reusable width-responsive shimmer brush for layout-matched skeletons.
 */
@Composable
private fun rememberResponsiveShimmerBrush(widthPx: Int): Brush {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "resp_shimmer")
    val progress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "resp_shimmer_p",
    )
    val safeW = widthPx.coerceAtLeast(320).toFloat()
    val startX = safeW * progress
    val band = safeW * 0.45f
    return Brush.linearGradient(
        colors = listOf(
            palette.surfaceRecessed,
            palette.shadowLight.copy(alpha = if (palette.isDark) 0.24f else 0.78f),
            palette.surfaceRecessed,
        ),
        start = Offset(startX, 0f),
        end = Offset(startX + band, 140f),
    )
}

@Composable
fun AtelierCvCardSkeleton(modifier: Modifier = Modifier) {
    var widthPx by remember { mutableIntStateOf(800) }
    val brush = rememberResponsiveShimmerBrush(widthPx)
    NeumorphicSurface(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width },
        cornerRadius = 22.dp,
        elevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(brush),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.68f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(brush),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.45f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth(0.92f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { idx ->
                    Box(
                        Modifier
                            .width((58 + idx * 14).dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(brush),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(brush),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(brush),
                )
            }
        }
    }
}

@Composable
fun AtelierVariantCardSkeleton(modifier: Modifier = Modifier) {
    var widthPx by remember { mutableIntStateOf(800) }
    val brush = rememberResponsiveShimmerBrush(widthPx)
    NeumorphicSurface(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width },
        cornerRadius = 22.dp,
        elevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(brush),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.42f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .size(width = 58.dp, height = 46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(brush),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { idx ->
                    Box(
                        Modifier
                            .width((62 + idx * 10).dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(brush),
                    )
                }
            }
        }
    }
}

@Composable
fun AtelierTrackerCardSkeleton(modifier: Modifier = Modifier) {
    var widthPx by remember { mutableIntStateOf(800) }
    val brush = rememberResponsiveShimmerBrush(widthPx)
    NeumorphicSurface(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width },
        cornerRadius = 22.dp,
        elevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(0.62f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(brush),
            )
            Box(
                Modifier
                    .fillMaxWidth(0.38f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(68.dp).height(24.dp).clip(RoundedCornerShape(12.dp)).background(brush))
                Box(Modifier.width(60.dp).height(24.dp).clip(RoundedCornerShape(12.dp)).background(brush))
                Box(Modifier.width(86.dp).height(24.dp).clip(RoundedCornerShape(12.dp)).background(brush))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(brush),
            )
        }
    }
}

/**
 * Animated 4-step AI Application Agent Radar / Orbit Stage shown while assembling
 * a complete application packet (Tailor CV + Certificates + Gmail/WA Drafts + Interview Prep).
 */
@Composable
fun AtelierAgentStage(
    stepIndex: Int,
    totalSteps: Int,
    stepLabel: String,
    @DrawableRes agentStickerRes: Int,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val transition = rememberInfiniteTransition(label = "agent_radar")
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "agent_orbit_angle",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "agent_pulse",
    )
    val preview = if (LocalInspectionMode.current) painterResource(agentStickerRes) else null
    val progress = (stepIndex.toFloat() / totalSteps.coerceAtLeast(1).toFloat()).coerceIn(0.12f, 1f)

    NeumorphicCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        elevation = 8.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val baseR = size.minDimension * 0.34f
                        // Expanding radar pulse ring
                        drawCircle(
                            color = palette.primary.copy(alpha = (1f - pulse) * 0.32f),
                            radius = baseR + pulse * size.minDimension * 0.16f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        // Static orbit track
                        drawCircle(
                            color = palette.accent.copy(alpha = 0.22f),
                            radius = size.minDimension * 0.43f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                        // Orbiting satellite nodes
                        val colors = listOf(palette.primary, palette.accent, palette.success)
                        for (i in 0..2) {
                            val rad = (orbitAngle + i * 120f) * (PI / 180.0)
                            val ox = cx + cos(rad).toFloat() * size.minDimension * 0.43f
                            val oy = cy + sin(rad).toFloat() * size.minDimension * 0.43f
                            drawCircle(color = colors[i], radius = 3.8.dp.toPx(), center = Offset(ox, oy))
                        }
                        // Sweep arc
                        rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(Color.Transparent, palette.primary.copy(alpha = 0.55f)),
                                ),
                                startAngle = 0f,
                                sweepAngle = 90f,
                                useCenter = false,
                                topLeft = Offset(cx - baseR, cy - baseR),
                                size = Size(baseR * 2f, baseR * 2f),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                        }
                    }
                    NeumorphicSurface(
                        cornerRadius = 18.dp,
                        elevation = 5.dp,
                        modifier = Modifier.size(56.dp),
                    ) {
                        AsyncImage(
                            model = agentStickerRes,
                            contentDescription = "AI Application Agent working",
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp)),
                        )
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
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "AI AGENT  •  STEP $stepIndex/$totalSteps",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.primary,
                        )
                    }
                    AnimatedContent(
                        targetState = stepLabel,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically { it / 2 }) togetherWith
                                (fadeOut(tween(180)) + slideOutVertically { -it / 2 })
                        },
                        label = "agent_step_label",
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AtelierShimmerProgressBar(
                        progress = progress,
                        accentColor = palette.accent,
                        trackHeight = 8.dp,
                    )
                }
            }

            val stepLabels = listOf("Tailor", "Keep Certs", "Draft Mail", "Prep Q&A")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                stepLabels.forEachIndexed { idx, label ->
                    val done = idx + 1 < stepIndex
                    val active = idx + 1 == stepIndex
                    val bg = when {
                        done -> palette.successContainer
                        active -> palette.primaryContainer
                        else -> palette.surfaceRecessed
                    }
                    val fg = when {
                        done -> palette.success
                        active -> palette.primary
                        else -> palette.textTertiary
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    ) {
                        when {
                            done -> Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(12.dp),
                            )
                            active -> AtelierKineticDots(color = fg, barCount = 3, height = 10.dp)
                            else -> Box(
                                Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(fg.copy(alpha = 0.5f)),
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
