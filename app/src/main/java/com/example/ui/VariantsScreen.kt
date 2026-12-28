package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CvVariant
import com.example.data.TailorTone
import com.example.data.VariantStatus
import androidx.compose.material.icons.rounded.FilterAltOff
import com.example.ui.theme.AtelierAnimatedHeader
import com.example.ui.theme.AtelierEmptyStateCard
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.AtelierVariantCardSkeleton
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicProgressIndicator
import com.example.ui.theme.NeumorphicSearchBar
import com.example.ui.theme.NeumorphicSegmentedControl
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme

private enum class VariantFilter(val label: String) {
    ALL("All"),
    READY("Ready"),
    APPLIED("Applied"),
    DRAFT("Draft"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariantsScreen(
    variantsState: DataUiState<List<CvVariant>>,
    baseCvFilterId: String?,
    baseCvFilterTitle: String?,
    onClearBaseCvFilter: () -> Unit,
    onOpenVariant: (CvVariant) -> Unit,
    onCreateVariantClick: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(VariantFilter.ALL) }

    val allVariants = (variantsState as? DataUiState.Success)?.data.orEmpty()
    val filtered = remember(allVariants, searchQuery, statusFilter, baseCvFilterId) {
        val q = searchQuery.trim().lowercase()
        allVariants.filter { v ->
            val matchesBase = baseCvFilterId == null || v.baseCvId == baseCvFilterId
            val matchesStatus = when (statusFilter) {
                VariantFilter.ALL -> true
                VariantFilter.READY -> v.status == VariantStatus.READY.name
                VariantFilter.APPLIED -> v.status == VariantStatus.APPLIED.name
                VariantFilter.DRAFT -> v.status == VariantStatus.DRAFT.name
            }
            val matchesQuery = q.isEmpty() ||
                v.jobTitle.lowercase().contains(q) ||
                v.companyName.lowercase().contains(q) ||
                v.baseCvTitle.lowercase().contains(q) ||
                v.matchedKeywords.any { it.lowercase().contains(q) }
            matchesBase && matchesStatus && matchesQuery
        }
    }

    val stickerPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.cv_variants_sticker_1798146366975)
    } else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Full-bleed animated edge-to-edge header stretching behind status bar with floating 3D sticker
        item {
            AtelierAnimatedHeader(
                eyebrow = "Application Library",
                title = "Tailored Variants",
                accentColor = palette.primary,
                containerTint = palette.primaryContainer,
                stickerRes = R.drawable.cv_variants_sticker_1798146366975,
                stickerContentDescription = "3D fanned CV variant folders sticker",
            )
        }

        if (baseCvFilterId != null) {
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    NeumorphicChip(
                        text = "Filtered by: ${baseCvFilterTitle ?: "Base CV"}",
                        selected = true,
                        leadingIcon = Icons.Rounded.Close,
                        onClick = onClearBaseCvFilter,
                    )
                }
            }
        }

        if (allVariants.isNotEmpty()) {
            item {
                NeumorphicSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search role, company, or keyword…",
                    testTag = "variants_search_input",
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
            item {
                NeumorphicSegmentedControl(
                    options = VariantFilter.entries,
                    selectedOption = statusFilter,
                    onOptionSelected = { statusFilter = it },
                    labelForOption = { it.label },
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        when (variantsState) {
            is DataUiState.Loading -> {
                items(3) {
                    AtelierVariantCardSkeleton(
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            is DataUiState.Error -> {
                item {
                    AtelierErrorCard(
                        title = "Couldn't load variants",
                        message = variantsState.message,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            is DataUiState.Success -> {
                if (allVariants.isEmpty()) {
                    item {
                        AtelierEmptyStateCard(
                            title = "No tailored variants yet",
                            subtitle = "Paste a job description in the Tailor Studio to generate your first role-specific CV version with certificates preserved.",
                            illustrationRes = R.drawable.cv_variants_sticker_1798146366975,
                            illustrationAspectRatio = 1f,
                            illustrationWidthFraction = 0.62f,
                            accentColor = palette.primary,
                            ctaText = "Tailor a CV Now",
                            ctaIcon = Icons.Rounded.AutoAwesome,
                            onCtaClick = onCreateVariantClick,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                } else if (filtered.isEmpty()) {
                    item {
                        AtelierEmptyStateCard(
                            title = "No matching variants",
                            subtitle = "Try clearing your search or status filter to see all saved versions.",
                            icon = Icons.Rounded.FilterAltOff,
                            accentColor = palette.accent,
                            accentContainerColor = palette.accentContainer,
                            ctaText = "Reset Filters",
                            onCtaClick = {
                                searchQuery = ""
                                statusFilter = VariantFilter.ALL
                                onClearBaseCvFilter()
                            },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { variant ->
                        Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                            VariantSummaryCard(
                                variant = variant,
                                onClick = { onOpenVariant(variant) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VariantSummaryCard(
    variant: CvVariant,
    onClick: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val status = VariantStatus.safeFrom(variant.status)
    val tone = TailorTone.safeFrom(variant.tone)
    val score = variant.atsMatchScore.toInt().coerceIn(0, 100)
    val scoreColor = when {
        score >= 80 -> palette.success
        score >= 60 -> palette.accent
        else -> palette.warning
    }
    val (statusFg, statusBg) = when (status) {
        VariantStatus.APPLIED -> palette.success to palette.successContainer
        VariantStatus.READY -> palette.primary to palette.primaryContainer
        VariantStatus.DRAFT -> palette.warning to palette.warningContainer
    }

    NeumorphicCard(
        onClick = onClick,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = variant.jobTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (variant.companyName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Business,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = variant.companyName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "From ${variant.baseCvTitle.ifBlank { "Base CV" }}  •  ${tone.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            NeumorphicSurface(
                recessed = true,
                cornerRadius = 14.dp,
                surfaceColor = palette.surfaceRecessed,
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "$score%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = scoreColor,
                    )
                    Text(
                        text = "match",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        NeumorphicProgressIndicator(
            progress = score / 100f,
            color = scoreColor,
            trackHeight = 6.dp,
        )

        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val statusIcon = when (status) {
                VariantStatus.APPLIED -> Icons.Rounded.CheckCircle
                VariantStatus.READY -> Icons.Rounded.TaskAlt
                VariantStatus.DRAFT -> Icons.Rounded.EditNote
            }
            NeumorphicChip(
                text = status.label,
                selected = true,
                tint = statusFg,
                containerColor = statusBg,
                leadingIcon = statusIcon,
            )
            variant.matchedKeywords.take(4).forEach { kw ->
                NeumorphicChip(text = kw)
            }
        }
    }
}
