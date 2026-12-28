package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed 3D perspective animated splash overlay for CV Atelier.
 *
 * Renders a layered 3D document stack (Certificate sheet, ATS Variant sheet, and Hero Brand Crest)
 * surrounded by depth-sorted orbiting glass spheres, a dynamic floor shadow, specular glass sheen,
 * and volumetric ambient lighting — all harmonized with the app's light/dark Neumorphic themes.
 */
@Composable
fun Atelier3DSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val scope = rememberCoroutineScope()

    // Core choreography animatables
    val entryProgress = remember { Animatable(0f) }   // 0 -> 1 hero scale/lift-in
    val fanProgress = remember { Animatable(0f) }     // 0 -> 1 side sheets fan open in 3D
    val tiltX = remember { Animatable(38f) }          // 3D pitch
    val tiltY = remember { Animatable(-34f) }         // 3D yaw
    val sheenProgress = remember { Animatable(-0.6f) }// Diagonal glass sweep
    val loadBarProgress = remember { Animatable(0f) } // Bottom progress rail

    var showBrandText by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(false) }

    val ambient = rememberInfiniteTransition(label = "splash_3d_ambient")
    val orbitAngle by ambient.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splash_orbit_rad",
    )
    val floatPhase by ambient.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splash_float_phase",
    )
    val glowPulse by ambient.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splash_glow_pulse",
    )

    fun triggerExit() {
        if (exiting) return
        exiting = true
        scope.launch {
            delay(360)
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        // Phase 1: Dynamic 3D entrance & pitch/yaw tumble
        launch {
            entryProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch {
            tiltX.animateTo(
                targetValue = 9f,
                animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            )
            // Phase 2: Gently tilt to opposite side while fanned out
            tiltX.animateTo(
                targetValue = 4f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            )
            // Phase 3: Heroic upright poise
            tiltX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
            )
        }
        launch {
            tiltY.animateTo(
                targetValue = 11f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            )
            tiltY.animateTo(
                targetValue = -6f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            )
            tiltY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
            )
        }
        launch {
            loadBarProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2150, easing = FastOutSlowInEasing),
            )
        }

        delay(260)
        // Fan open certificate & ATS variant 3D planes
        launch {
            fanProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessVeryLow,
                ),
            )
        }

        delay(240)
        showBrandText = true

        // Diagonal specular sheen sweep across hero card
        launch {
            sheenProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            )
        }

        delay(1050)
        // Brief second gentle sheen glint before handing off
        launch {
            sheenProgress.snapTo(-0.5f)
            sheenProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            )
        }

        delay(760)
        if (!skipped) {
            triggerExit()
        }
    }

    val iconPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.cv_atelier_icon_1798145264595)
    } else null

    val hoverY = sin(floatPhase) * 8f

    AnimatedVisibility(
        visible = !exiting,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(340, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.07f, animationSpec = tween(360, easing = FastOutSlowInEasing)),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Skip intro animation",
                    onClick = {
                        skipped = true
                        triggerExit()
                    },
                )
                .semantics { contentDescription = "CV Atelier 3D loading screen. Tap to continue." }
                .testTag("splash_3d_overlay"),
        ) {
            // Atmospheric backdrop: volumetric light orbs + subtle 3D horizon grid
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h * 0.42f

                // Primary ambient glow
                val primaryGlowR = w * 0.72f * glowPulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.primary.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                            palette.accent.copy(alpha = if (palette.isDark) 0.10f else 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = primaryGlowR,
                    ),
                    radius = primaryGlowR,
                    center = Offset(cx, cy),
                )

                // Drifting teal rim orb
                val orbX = cx + cos(orbitAngle * 0.6f) * w * 0.28f
                val orbY = cy - h * 0.12f + sin(orbitAngle * 0.6f) * 44f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.17f),
                            Color.Transparent,
                        ),
                        center = Offset(orbX, orbY),
                        radius = w * 0.36f,
                    ),
                    radius = w * 0.36f,
                    center = Offset(orbX, orbY),
                )

                // Subtle 3D perspective studio floor grid lines
                drawPerspectiveFloorGrid(
                    gridColor = (if (palette.isDark) palette.primary else palette.textTertiary)
                        .copy(alpha = if (palette.isDark) 0.10f else 0.08f),
                    horizonY = h * 0.62f,
                )
            }

            // Main Content Column
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.weight(1.1f))

                // 3D Centerpiece Stage
                Box(
                    modifier = Modifier
                        .size(width = 320.dp, height = 280.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val scale = (0.58f + 0.42f * entryProgress.value).coerceAtLeast(0.1f)
                    val fan = fanProgress.value.coerceIn(0f, 1.3f)

                    // Grounded soft 3D shadow ellipse beneath floating stack
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(width = 220.dp, height = 42.dp)
                            .graphicsLayer {
                                val shadowScale = (0.65f + 0.35f * entryProgress.value) *
                                    (1f - (hoverY / 110f))
                                scaleX = shadowScale * (1f + fan * 0.18f)
                                scaleY = shadowScale
                                alpha = (0.45f * entryProgress.value).coerceIn(0f, 0.55f)
                            },
                    ) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (palette.isDark) Color.Black else palette.shadowDark)
                                        .copy(alpha = if (palette.isDark) 0.72f else 0.52f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.width * 0.5f,
                            ),
                        )
                    }

                    // BACK ORBIT LAYER (nodes behind the 3D card stack: sin < 0)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (entryProgress.value * 1.15f).coerceIn(0f, 1f)
                                scaleX = scale
                                scaleY = scale
                            },
                    ) {
                        draw3DOrbitLayer(
                            orbitAngle = orbitAngle,
                            drawFrontHalf = false,
                            ringColor = palette.primary.copy(alpha = if (palette.isDark) 0.28f else 0.22f),
                            accentRingColor = palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.18f),
                            nodeColors = listOf(palette.primary, palette.accent, palette.success),
                        )
                    }

                    // 3D Card Stack with unified perspective camera
                    Box(
                        modifier = Modifier
                            .size(width = 280.dp, height = 220.dp)
                            .graphicsLayer {
                                cameraDistance = 14f * density
                                scaleX = scale
                                scaleY = scale
                                translationY = hoverY + (1f - entryProgress.value) * 90f
                                rotationX = tiltX.value + cos(floatPhase) * 2.2f
                                rotationY = tiltY.value + sin(floatPhase * 0.8f) * 3.0f
                                alpha = entryProgress.value.coerceIn(0f, 1f)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        // Left Back 3D Sheet: Certificates & Diploma
                        FloatingCertificateSheet(
                            modifier = Modifier.graphicsLayer {
                                cameraDistance = 14f * density
                                translationX = -76f * fan
                                translationY = 14f * fan
                                rotationZ = -13f * fan
                                rotationY = 24f * fan
                                rotationX = 6f * fan
                                scaleX = 0.82f + 0.08f * fan
                                scaleY = 0.82f + 0.08f * fan
                                alpha = (0.35f + 0.65f * fan).coerceIn(0f, 1f)
                            },
                        )

                        // Right Back 3D Sheet: ATS Score / Tailored Variant
                        FloatingVariantSheet(
                            modifier = Modifier.graphicsLayer {
                                cameraDistance = 14f * density
                                translationX = 76f * fan
                                translationY = 10f * fan
                                rotationZ = 12f * fan
                                rotationY = -24f * fan
                                rotationX = 6f * fan
                                scaleX = 0.82f + 0.08f * fan
                                scaleY = 0.82f + 0.08f * fan
                                alpha = (0.35f + 0.65f * fan).coerceIn(0f, 1f)
                            },
                        )

                        // Center Hero 3D Crest Card with live diagonal specular glass sweep
                        NeumorphicSurface(
                            cornerRadius = 32.dp,
                            elevation = 14.dp,
                            modifier = Modifier
                                .size(138.dp)
                                .border(
                                    width = 1.6.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = if (palette.isDark) 0.42f else 0.90f),
                                            palette.primary.copy(alpha = 0.35f),
                                            palette.accent.copy(alpha = 0.30f),
                                        ),
                                    ),
                                    shape = RoundedCornerShape(32.dp),
                                )
                                .clip(RoundedCornerShape(32.dp))
                                .drawWithContent {
                                    drawContent()
                                    // Live metallic specular sheen sweep
                                    val sheenX = size.width * sheenProgress.value
                                    val bandW = size.width * 0.48f
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.White.copy(alpha = if (palette.isDark) 0.28f else 0.46f),
                                                Color.Transparent,
                                            ),
                                            start = Offset(sheenX - bandW, 0f),
                                            end = Offset(sheenX + bandW, size.height),
                                        ),
                                    )
                                },
                        ) {
                            AsyncImage(
                                model = R.drawable.cv_atelier_icon_1798145264595,
                                contentDescription = "CV Atelier 3D brand crest",
                                placeholder = iconPreview,
                                error = iconPreview,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // FRONT ORBIT LAYER (nodes passing in front of the 3D card stack: sin >= 0)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (entryProgress.value * 1.15f).coerceIn(0f, 1f)
                                scaleX = scale
                                scaleY = scale
                            },
                    ) {
                        draw3DOrbitLayer(
                            orbitAngle = orbitAngle,
                            drawFrontHalf = true,
                            ringColor = palette.primary.copy(alpha = if (palette.isDark) 0.42f else 0.32f),
                            accentRingColor = palette.accent.copy(alpha = if (palette.isDark) 0.36f else 0.26f),
                            nodeColors = listOf(palette.primary, palette.accent, palette.success),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Staggered Wordmark & Tagline
                AnimatedVisibility(
                    visible = showBrandText,
                    enter = fadeIn(tween(420)) +
                        slideInVertically(tween(460, easing = FastOutSlowInEasing)) { it / 3 },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "CV Atelier",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(
                                    palette.primaryContainer.copy(alpha = if (palette.isDark) 0.55f else 0.85f),
                                )
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Crafted for every opportunity",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = palette.primary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1.3f))

                // Minimal glowing progress bar + subtle skip hint
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 26.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(168.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(palette.surfaceRecessed),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(loadBarProgress.value.coerceIn(0.05f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(50.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(palette.primary, palette.accent, palette.success),
                                    ),
                                ),
                        )
                    }
                    Text(
                        text = "Tap anywhere to continue",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary.copy(alpha = if (showBrandText) 0.85f else 0f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingCertificateSheet(modifier: Modifier = Modifier) {
    val palette = NeumorphicTheme.palette
    NeumorphicSurface(
        cornerRadius = 22.dp,
        elevation = 8.dp,
        surfaceColor = if (palette.isDark) palette.successContainer.copy(alpha = 0.92f) else Color(0xFFEAF7F3),
        modifier = modifier
            .size(width = 112.dp, height = 148.dp)
            .border(
                width = 1.dp,
                color = palette.success.copy(alpha = 0.36f),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "CERT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                    ),
                    color = palette.success,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.86f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.success.copy(alpha = 0.45f)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.68f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.success.copy(alpha = 0.28f)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.76f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.success.copy(alpha = 0.24f)),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(palette.success.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun FloatingVariantSheet(modifier: Modifier = Modifier) {
    val palette = NeumorphicTheme.palette
    NeumorphicSurface(
        cornerRadius = 22.dp,
        elevation = 8.dp,
        surfaceColor = if (palette.isDark) palette.primaryContainer.copy(alpha = 0.94f) else Color(0xFFEBF2FC),
        modifier = modifier
            .size(width = 112.dp, height = 148.dp)
            .border(
                width = 1.dp,
                color = palette.primary.copy(alpha = 0.34f),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ATS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                    ),
                    color = palette.primary,
                )
                Text(
                    text = "96%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                    ),
                    color = palette.accent,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.primary.copy(alpha = 0.16f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.9f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(listOf(palette.primary, palette.accent)),
                            ),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.84f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.primary.copy(alpha = 0.34f)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.62f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.primary.copy(alpha = 0.24f)),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .width(30.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(palette.accent.copy(alpha = 0.28f)),
                )
                Box(
                    Modifier
                        .width(24.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(palette.primary.copy(alpha = 0.24f)),
                )
            }
        }
    }
}

private fun DrawScope.draw3DOrbitLayer(
    orbitAngle: Float,
    drawFrontHalf: Boolean,
    ringColor: Color,
    accentRingColor: Color,
    nodeColors: List<Color>,
) {
    val cx = size.width / 2f
    val cy = size.height * 0.48f
    val rx = size.width * 0.45f
    val ry = size.height * 0.17f

    // Draw back/front half of tilted elliptical 3D orbit ring
    rotate(degrees = -12f, pivot = Offset(cx, cy)) {
        drawArc(
            color = ringColor,
            startAngle = if (drawFrontHalf) 0f else 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // Secondary counter-tilted thin orbital ring
    rotate(degrees = 14f, pivot = Offset(cx, cy)) {
        val rx2 = rx * 0.88f
        val ry2 = ry * 0.78f
        drawArc(
            color = accentRingColor,
            startAngle = if (drawFrontHalf) 0f else 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rx2, cy - ry2),
            size = Size(rx2 * 2f, ry2 * 2f),
            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // Orbiting glossy 3D spheres with depth-scaled radius & specular highlight
    val tiltRad = -12f * (PI / 180.0).toFloat()
    val cosT = cos(tiltRad)
    val sinT = sin(tiltRad)
    for (i in nodeColors.indices) {
        val theta = orbitAngle + i * (2f * PI.toFloat() / nodeColors.size)
        val isFront = sin(theta) >= 0f
        if (isFront != drawFrontHalf) continue

        val localX = cos(theta) * rx
        val localY = sin(theta) * ry
        val px = cx + localX * cosT - localY * sinT
        val py = cy + localX * sinT + localY * cosT

        val depthFactor = (sin(theta) + 1f) * 0.5f // 0 far back -> 1 closest front
        val sphereR = (4.8f + depthFactor * 4.4f).dp.toPx()
        val alpha = 0.55f + depthFactor * 0.45f
        val baseColor = nodeColors[i]

        drawCircle(
            color = baseColor.copy(alpha = alpha * 0.24f),
            radius = sphereR * 1.9f,
            center = Offset(px, py),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f * alpha),
                    baseColor.copy(alpha = alpha),
                    baseColor.copy(alpha = alpha * 0.75f),
                ),
                center = Offset(px - sphereR * 0.32f, py - sphereR * 0.32f),
                radius = sphereR * 1.25f,
            ),
            radius = sphereR,
            center = Offset(px, py),
        )
    }
}

private fun DrawScope.drawPerspectiveFloorGrid(
    gridColor: Color,
    horizonY: Float,
) {
    val w = size.width
    val h = size.height
    val vanishX = w / 2f

    // Horizontal depth lines getting wider near the bottom
    val rows = 6
    for (i in 1..rows) {
        val t = (i.toFloat() / rows)
        val y = horizonY + (h - horizonY) * (t * t)
        drawLine(
            color = gridColor.copy(alpha = gridColor.alpha * t),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1.dp.toPx(),
        )
    }

    // Converging perspective rays
    val rayPath = Path()
    for (k in -4..4) {
        val bottomX = vanishX + k * (w * 0.26f)
        rayPath.moveTo(vanishX, horizonY)
        rayPath.lineTo(bottomX, h)
    }
    drawPath(
        path = rayPath,
        color = gridColor.copy(alpha = gridColor.alpha * 0.65f),
        style = Stroke(width = 1.dp.toPx()),
    )
}
