package com.example.ui.theme

import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Draws soft dual Neumorphic drop shadows (top-left light highlight + bottom-right dark shadow)
 * using Android's native Paint shadowLayer for hardware-smooth appearance on API 24-37+.
 */
fun Modifier.neumorphicRaised(
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 6.dp,
    lightShadowColor: Color,
    darkShadowColor: Color,
    surfaceColor: Color,
    borderColor: Color = Color.Transparent,
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val offsetPx = elevation.toPx() * 0.72f
    val blurPx = (elevation.toPx() * 1.9f).coerceAtLeast(1f)

    drawIntoCanvas { canvas ->
        val darkPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor.toArgb()
            setShadowLayer(blurPx, offsetPx, offsetPx, darkShadowColor.toArgb())
        }
        val lightPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor.toArgb()
            setShadowLayer(blurPx, -offsetPx * 0.85f, -offsetPx * 0.85f, lightShadowColor.toArgb())
        }
        val nc = canvas.nativeCanvas
        nc.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, lightPaint)
        nc.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, darkPaint)
    }

    // Subtle directional surface sheen for tactile dimensionality
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (surfaceColor.red > 0.5f) 0.25f else 0.04f),
                surfaceColor,
                darkShadowColor.copy(alpha = 0.06f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
    )

    if (borderColor.alpha > 0f) {
        drawRoundRect(
            color = borderColor,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
        )
    }
}

/**
 * Draws a soft recessed Neumorphic groove (inner shadows along top/left and inner highlight bottom/right).
 */
fun Modifier.neumorphicRecessed(
    cornerRadius: Dp = 18.dp,
    depth: Dp = 3.5.dp,
    lightShadowColor: Color,
    darkShadowColor: Color,
    surfaceColor: Color,
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val strokePx = depth.toPx()

    drawRoundRect(
        color = surfaceColor,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
    )

    // Subtle top-left inner dark gradient stroke
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                darkShadowColor.copy(alpha = 0.55f),
                Color.Transparent,
                lightShadowColor.copy(alpha = 0.55f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx),
    )
}

@Composable
fun NeumorphicSurface(
    modifier: Modifier = Modifier,
    recessed: Boolean = false,
    cornerRadius: Dp = NeumorphicTheme.tokens.radiusMedium,
    elevation: Dp = NeumorphicTheme.tokens.elevationMedium,
    surfaceColor: Color? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val resolvedColor = surfaceColor ?: if (recessed) palette.surfaceRecessed else palette.surfaceRaised
    val shape = RoundedCornerShape(cornerRadius)

    val depthModifier = if (recessed) {
        Modifier.neumorphicRecessed(
            cornerRadius = cornerRadius,
            depth = 2.5.dp,
            lightShadowColor = palette.shadowLight,
            darkShadowColor = palette.shadowDark,
            surfaceColor = resolvedColor,
        )
    } else {
        Modifier.neumorphicRaised(
            cornerRadius = cornerRadius,
            elevation = elevation,
            lightShadowColor = palette.shadowLight,
            darkShadowColor = palette.shadowDark,
            surfaceColor = resolvedColor,
            borderColor = palette.surfaceBorder,
        )
    }

    Box(
        modifier = modifier
            .then(depthModifier)
            .clip(shape),
        contentAlignment = contentAlignment,
        content = content,
    )
}

@Composable
fun NeumorphicCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = NeumorphicTheme.tokens.radiusLarge,
    elevation: Dp = NeumorphicTheme.tokens.elevationMedium,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    surfaceColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(stiffness = 650f),
        label = "card_scale",
    )
    val animatedElev by animateDpAsState(
        targetValue = if (pressed && onClick != null) 2.dp else elevation,
        animationSpec = spring(stiffness = 650f),
        label = "card_elev",
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = palette.primary.copy(alpha = 0.14f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    NeumorphicSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        cornerRadius = cornerRadius,
        elevation = animatedElev,
        surfaceColor = surfaceColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(clickMod)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun NeumorphicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    accentStyle: Boolean = true,
    testTag: String? = null,
) {
    val palette = NeumorphicTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.97f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "btn_scale",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> palette.surfaceRecessed
            accentStyle -> palette.primary
            else -> palette.surfaceRaised
        },
        label = "btn_bg",
    )
    val contentColor = when {
        !enabled -> palette.textTertiary
        accentStyle -> palette.onPrimary
        else -> palette.primary
    }

    val shape = RoundedCornerShape(NeumorphicTheme.tokens.radiusMedium)
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier

    Box(
        modifier = modifier
            .then(tagMod)
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (enabled) {
                    Modifier.neumorphicRaised(
                        cornerRadius = NeumorphicTheme.tokens.radiusMedium,
                        elevation = if (pressed) 2.dp else 6.dp,
                        lightShadowColor = if (accentStyle) palette.shadowLight.copy(alpha = 0.55f) else palette.shadowLight,
                        darkShadowColor = palette.shadowDark,
                        surfaceColor = bgColor,
                        borderColor = if (accentStyle) Color.White.copy(alpha = 0.18f) else palette.surfaceBorder,
                    )
                } else {
                    Modifier.neumorphicRecessed(
                        cornerRadius = NeumorphicTheme.tokens.radiusMedium,
                        depth = 2.dp,
                        lightShadowColor = palette.shadowLight,
                        darkShadowColor = palette.shadowDark,
                        surfaceColor = bgColor,
                    )
                }
            )
            .clip(shape)
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                AtelierKineticDots(
                    color = contentColor,
                    height = 18.dp,
                )
                Spacer(Modifier.width(10.dp))
            } else if (leadingIconContent != null) {
                leadingIconContent()
                Spacer(Modifier.width(10.dp))
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeumorphicIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val palette = NeumorphicTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val visualTint = tint ?: if (selected) palette.primary else palette.textPrimary
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier

    Box(
        modifier = modifier
            .then(tagMod)
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 24.dp, color = palette.primary.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        val innerSize = 40.dp
        Box(
            modifier = Modifier
                .size(innerSize)
                .then(
                    if (selected || pressed) {
                        Modifier.neumorphicRecessed(
                            cornerRadius = 20.dp,
                            depth = 2.5.dp,
                            lightShadowColor = palette.shadowLight,
                            darkShadowColor = palette.shadowDark,
                            surfaceColor = palette.surfaceRecessed,
                        )
                    } else {
                        Modifier.neumorphicRaised(
                            cornerRadius = 20.dp,
                            elevation = 4.dp,
                            lightShadowColor = palette.shadowLight,
                            darkShadowColor = palette.shadowDark,
                            surfaceColor = palette.surfaceRaised,
                            borderColor = palette.surfaceBorder,
                        )
                    }
                )
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) visualTint else palette.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun NeumorphicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    leadingIcon: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    isError: Boolean = false,
    supportingText: String? = null,
    testTag: String? = null,
) {
    val palette = NeumorphicTheme.palette
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRecessed(
                    cornerRadius = NeumorphicTheme.tokens.radiusMedium,
                    depth = 2.5.dp,
                    lightShadowColor = palette.shadowLight,
                    darkShadowColor = if (isError) palette.error.copy(alpha = 0.7f) else palette.shadowDark,
                    surfaceColor = palette.surfaceRecessed,
                )
                .padding(horizontal = 16.dp, vertical = if (singleLine) 15.dp else 14.dp),
        ) {
            Row(verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (isError) palette.error else palette.textTertiary,
                        modifier = Modifier
                            .padding(end = 10.dp, top = if (singleLine) 0.dp else 2.dp)
                            .size(20.dp),
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textTertiary,
                            maxLines = maxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = singleLine,
                        minLines = minLines,
                        maxLines = maxLines,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.primary),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(tagMod),
                    )
                }
            }
        }
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) palette.error else palette.textTertiary,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp),
            )
        }
    }
}

@Composable
fun NeumorphicSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_bar_input",
) {
    val palette = NeumorphicTheme.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .neumorphicRecessed(
                cornerRadius = NeumorphicTheme.tokens.radiusPill,
                depth = 2.5.dp,
                lightShadowColor = palette.shadowLight,
                darkShadowColor = palette.shadowDark,
                surfaceColor = palette.surfaceRecessed,
            )
            .padding(start = 18.dp, end = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = { onQueryChange("") },
                        )
                        .semantics { contentDescription = "Clear search" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
fun <T> NeumorphicSegmentedControl(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    labelForOption: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .neumorphicRecessed(
                cornerRadius = 16.dp,
                depth = 2.5.dp,
                lightShadowColor = palette.shadowLight,
                darkShadowColor = palette.shadowDark,
                surfaceColor = palette.surfaceRecessed,
            )
            .padding(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                val textColor by animateColorAsState(
                    targetValue = if (selected) palette.primary else palette.textSecondary,
                    label = "seg_txt",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 42.dp)
                        .then(
                            if (selected) {
                                Modifier.neumorphicRaised(
                                    cornerRadius = 12.dp,
                                    elevation = 4.dp,
                                    lightShadowColor = palette.shadowLight,
                                    darkShadowColor = palette.shadowDark,
                                    surfaceColor = palette.surfaceRaised,
                                    borderColor = palette.surfaceBorder,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOptionSelected(option) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelForOption(option),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun NeumorphicDataCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    icon: ImageVector? = null,
) {
    val palette = NeumorphicTheme.palette
    val resolvedAccent = accentColor ?: palette.primary
    NeumorphicSurface(
        modifier = modifier,
        cornerRadius = 18.dp,
        elevation = 5.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedAccent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = resolvedAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeumorphicChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    tint: Color? = null,
    containerColor: Color? = null,
    leadingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = NeumorphicTheme.palette
    val bg = containerColor ?: if (selected) palette.primaryContainer else palette.surfaceRecessed
    val fg = tint ?: if (selected) palette.primary else palette.textSecondary
    val shape = RoundedCornerShape(NeumorphicTheme.tokens.radiusPill)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.95f else 1f,
        animationSpec = spring(stiffness = 750f),
        label = "chip_scale",
    )

    val clickMod = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = fg.copy(alpha = 0.16f)),
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(clickMod),
        shape = shape,
        color = bg,
        border = if (selected) BorderStroke(1.dp, fg.copy(alpha = 0.35f)) else null,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeumorphicProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color? = null,
    trackHeight: Dp = 8.dp,
) {
    val palette = NeumorphicTheme.palette
    val fill = color ?: palette.accent
    val animatedFill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 240f),
        label = "progress_fill",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .neumorphicRecessed(
                cornerRadius = trackHeight / 2,
                depth = 1.5.dp,
                lightShadowColor = palette.shadowLight,
                darkShadowColor = palette.shadowDark,
                surfaceColor = palette.surfaceRecessed,
            )
            .clip(RoundedCornerShape(trackHeight / 2)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedFill)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(palette.primary, fill),
                    ),
                    shape = RoundedCornerShape(trackHeight / 2),
                ),
        )
    }
}

@Composable
fun NeumorphicSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Toggle setting",
) {
    val palette = NeumorphicTheme.palette
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = spring(stiffness = 600f),
        label = "switch_thumb",
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(30.dp)
                .neumorphicRecessed(
                    cornerRadius = 15.dp,
                    depth = 2.dp,
                    lightShadowColor = palette.shadowLight,
                    darkShadowColor = palette.shadowDark,
                    surfaceColor = if (checked) palette.primaryContainer else palette.surfaceRecessed,
                )
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                    .size(24.dp)
                    .neumorphicRaised(
                        cornerRadius = 12.dp,
                        elevation = 3.dp,
                        lightShadowColor = palette.shadowLight,
                        darkShadowColor = palette.shadowDark,
                        surfaceColor = if (checked) palette.primary else palette.surfaceRaised,
                    ),
            )
        }
    }
}

@Composable
fun NeumorphicLoadingSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 112.dp,
    cornerRadius: Dp = 20.dp,
) {
    val palette = NeumorphicTheme.palette
    val widthPxState = remember { androidx.compose.runtime.mutableIntStateOf(800) }
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val shimmerP by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_p",
    )
    val safeW = widthPxState.intValue.coerceAtLeast(320).toFloat()
    val shimmerX = safeW * shimmerP
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            palette.surfaceRecessed,
            palette.shadowLight.copy(alpha = if (palette.isDark) 0.25f else 0.78f),
            palette.surfaceRecessed,
        ),
        start = Offset(shimmerX, 0f),
        end = Offset(shimmerX + safeW * 0.45f, 120f),
    )

    NeumorphicSurface(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { widthPxState.intValue = it.width }
            .height(height),
        cornerRadius = cornerRadius,
        elevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(shimmerBrush),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shimmerBrush),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(shimmerBrush),
                )
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(shimmerBrush),
                )
            }
        }
    }
}

data class NeumorphicNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun NeumorphicNavigationBar(
    items: List<NeumorphicNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        NeumorphicSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            elevation = 8.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(
                        targetValue = if (selected) palette.primary else palette.textSecondary,
                        label = "nav_tint",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag(item.testTag)
                            .then(
                                if (selected) {
                                    Modifier.neumorphicRecessed(
                                        cornerRadius = 18.dp,
                                        depth = 2.dp,
                                        lightShadowColor = palette.shadowLight,
                                        darkShadowColor = palette.shadowDark,
                                        surfaceColor = palette.surfaceRecessed,
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                role = Role.Tab,
                                onClick = { onItemSelected(index) },
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NeumorphicDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "Cancel",
    destructive: Boolean = false,
) {
    val palette = NeumorphicTheme.palette
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        NeumorphicCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            cornerRadius = 26.dp,
            elevation = 12.dp,
            contentPadding = PaddingValues(24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeumorphicButton(
                    text = dismissText,
                    onClick = onDismiss,
                    accentStyle = false,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .neumorphicRaised(
                            cornerRadius = NeumorphicTheme.tokens.radiusMedium,
                            elevation = 6.dp,
                            lightShadowColor = palette.shadowLight.copy(alpha = 0.45f),
                            darkShadowColor = palette.shadowDark,
                            surfaceColor = if (destructive) palette.error else palette.primary,
                        )
                        .clip(RoundedCornerShape(NeumorphicTheme.tokens.radiusMedium))
                        .clickable(role = Role.Button, onClick = onConfirm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = confirmText,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onPrimary,
                    )
                }
            }
        }
    }
}
