package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import java.io.File
import java.util.Locale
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BaseCv
import com.example.data.CvVariant
import com.example.ui.theme.AtelierAnimatedHeader
import com.example.ui.theme.AtelierCvCardSkeleton
import com.example.ui.theme.AtelierEmptyStateCard
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.AtelierFloatingSticker
import com.example.ui.theme.AtelierSuccessBanner
import com.example.ui.theme.AtelierUploadScannerStage
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicDataCard
import com.example.ui.theme.NeumorphicDialog
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSearchBar
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme
import androidx.compose.material.icons.rounded.SearchOff

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultScreen(
    userDisplayName: String,
    cvsState: DataUiState<List<BaseCv>>,
    variantsState: DataUiState<List<CvVariant>>,
    uploadState: UploadCvState,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    onPdfSelected: (Uri) -> Unit,
    onDismissUploadBanner: () -> Unit,
    onPreviewCv: (BaseCv) -> Unit,
    onTailorFromCv: (BaseCv) -> Unit,
    onRenameCv: (BaseCv, String) -> Unit,
    onDeleteCv: (BaseCv) -> Unit,
    onViewVariantsForCv: (BaseCv) -> Unit,
    onOpenWhatsAppChannels: () -> Unit = {},
    onOpenTracker: () -> Unit = {},
) {
    val palette = NeumorphicTheme.palette
    var searchQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<BaseCv?>(null) }
    var pendingRename by remember { mutableStateOf<BaseCv?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onPdfSelected(uri)
        }
    }

    val cvs = (cvsState as? DataUiState.Success)?.data.orEmpty()
    val variants = (variantsState as? DataUiState.Success)?.data.orEmpty()
    val avgScore = remember(variants) {
        if (variants.isEmpty()) "—"
        else "${variants.map { it.atsMatchScore }.average().toInt()}%"
    }
    val variantCountByCv = remember(variants) {
        variants.groupingBy { it.baseCvId }.eachCount()
    }
    val filteredCvs = remember(cvs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) cvs
        else cvs.filter { cv ->
            cv.title.lowercase().contains(q) ||
                cv.fileName.lowercase().contains(q) ||
                cv.detectedSkills.any { it.lowercase().contains(q) }
        }
    }

    val tailorStickerPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.cv_tailor_sticker_1798146366901)
    } else null

    val infiniteTransition = rememberInfiniteTransition(label = "float")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "float_y",
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Full-bleed animated edge-to-edge header stretching behind status bar
        item {
            AtelierAnimatedHeader(
                eyebrow = if (userDisplayName.isNotBlank()) "Hello, ${userDisplayName.substringBefore(' ')}" else "CV Atelier",
                title = "My CV Vault",
                accentColor = palette.primary,
                containerTint = palette.primaryContainer,
                actions = {
                    NeumorphicIconButton(
                        icon = Icons.Rounded.Campaign,
                        contentDescription = "Open WhatsApp job channels",
                        tint = palette.success,
                        onClick = onOpenWhatsAppChannels,
                        testTag = "vault_whatsapp_channels_button",
                    )
                    NeumorphicIconButton(
                        icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                        onClick = onToggleTheme,
                        testTag = "vault_theme_toggle",
                    )
                    NeumorphicIconButton(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        onClick = onSignOut,
                        testTag = "sign_out_button",
                    )
                },
            )
        }

        // Quick Metrics Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeumorphicDataCard(
                    label = "Base CVs",
                    value = "${cvs.size}",
                    accentColor = palette.primary,
                    icon = Icons.Rounded.FolderCopy,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicDataCard(
                    label = "Variants",
                    value = "${variants.size}",
                    accentColor = palette.accent,
                    icon = Icons.Rounded.Layers,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicDataCard(
                    label = "Avg Match",
                    value = avgScore,
                    accentColor = palette.success,
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Quick Connect Channels Strip (Gmail & Tracker + WhatsApp Channels)
        item {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeumorphicChip(
                    text = "Gmail & Tracker",
                    selected = true,
                    tint = palette.primary,
                    containerColor = palette.primaryContainer,
                    leadingIcon = Icons.Rounded.Mail,
                    onClick = onOpenTracker,
                )
                NeumorphicChip(
                    text = "WhatsApp Channels",
                    selected = true,
                    tint = palette.success,
                    containerColor = palette.successContainer,
                    leadingIcon = Icons.Rounded.Campaign,
                    onClick = onOpenWhatsAppChannels,
                )
            }
        }

        // Upload Master PDF Hero Card with Floating 3D Sticker, Celebratory Banner & Custom Scanner Stage
        item {
            LaunchedEffect(uploadState) {
                if (uploadState is UploadCvState.Success) {
                    kotlinx.coroutines.delay(4200L)
                    onDismissUploadBanner()
                }
            }
            val isSuccess = uploadState is UploadCvState.Success
            val isUploading = uploadState is UploadCvState.ImportingPdf || uploadState is UploadCvState.ParsingWithAi
            val isParsing = uploadState is UploadCvState.ParsingWithAi
            val activeFileName = (uploadState as? UploadCvState.ParsingWithAi)?.fileName.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
            ) {
                AtelierSuccessBanner(
                    visible = isSuccess,
                    title = (uploadState as? UploadCvState.Success)?.let { "Saved \"${it.title}\"" }.orEmpty(),
                    subtitle = "Extracted and ready to tailor for any job",
                    modifier = Modifier.padding(bottom = if (isSuccess) 14.dp else 0.dp),
                )
                NeumorphicCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    elevation = 8.dp,
                    contentPadding = PaddingValues(18.dp),
                ) {
                AnimatedVisibility(
                    visible = !isUploading,
                    enter = fadeIn(tween(240)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AtelierFloatingSticker(
                            stickerRes = R.drawable.cv_tailor_sticker_1798146366901,
                            contentDescription = "3D tailored resume illustration sticker",
                            size = 74.dp,
                            cornerRadius = 20.dp,
                            accentColor = palette.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Upload Existing PDF CV",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Save your master resume once, then create tailored variants for any job.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isUploading,
                    enter = fadeIn(tween(280)) + expandVertically(),
                    exit = fadeOut(tween(200)) + shrinkVertically(),
                ) {
                    AtelierUploadScannerStage(
                        isParsing = isParsing,
                        fileName = activeFileName,
                    )
                }

                if (uploadState is UploadCvState.Error) {
                    Spacer(Modifier.height(12.dp))
                    AtelierErrorCard(
                        title = "Upload didn't finish",
                        message = uploadState.message,
                        onRetry = {
                            onDismissUploadBanner()
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        },
                    )
                }

                Spacer(Modifier.height(14.dp))
                NeumorphicButton(
                    text = when (uploadState) {
                        is UploadCvState.ImportingPdf -> "Importing PDF…"
                        is UploadCvState.ParsingWithAi -> "Scanning with AI…"
                        else -> "Choose PDF Resume"
                    },
                    leadingIcon = Icons.Rounded.UploadFile,
                    loading = isUploading,
                    enabled = !isUploading,
                    testTag = "upload_pdf_button",
                    onClick = {
                        onDismissUploadBanner()
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            }
        }

        // Recessed Search Bar
        if (cvs.isNotEmpty()) {
            item {
                NeumorphicSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search CVs or skills…",
                    testTag = "vault_search_input",
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        // Content States
        when (cvsState) {
            is DataUiState.Loading -> {
                items(2) {
                    AtelierCvCardSkeleton(
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            is DataUiState.Error -> {
                item {
                    AtelierErrorCard(
                        title = "Couldn't load vault",
                        message = cvsState.message,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            is DataUiState.Success -> {
                if (cvs.isEmpty()) {
                    item {
                        AtelierEmptyStateCard(
                            title = "Your vault is empty",
                            subtitle = "Upload your master PDF CV once — including any certificate pages — and reuse it to tailor every application.",
                            illustrationRes = R.drawable.cv_empty_vault_1798145268196,
                            illustrationAspectRatio = 4f / 3f,
                            illustrationWidthFraction = 0.80f,
                            accentColor = palette.primary,
                            ctaText = "Upload Your First PDF",
                            ctaIcon = Icons.Rounded.UploadFile,
                            onCtaClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                } else if (filteredCvs.isEmpty()) {
                    item {
                        AtelierEmptyStateCard(
                            title = "No matching CVs",
                            subtitle = "We couldn't find any resume or skill matching \"$searchQuery\".",
                            icon = Icons.Rounded.SearchOff,
                            accentColor = palette.accent,
                            accentContainerColor = palette.accentContainer,
                            ctaText = "Clear Search",
                            onCtaClick = { searchQuery = "" },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                } else {
                    items(filteredCvs, key = { it.id }) { cv ->
                        Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                            BaseCvCard(
                                cv = cv,
                                variantCount = variantCountByCv[cv.id] ?: 0,
                                onPreview = { onPreviewCv(cv) },
                                onTailor = { onTailorFromCv(cv) },
                                onRename = {
                                    renameInput = cv.title
                                    pendingRename = cv
                                },
                                onDelete = { pendingDelete = cv },
                                onViewVariants = { onViewVariantsForCv(cv) },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { cvToDelete ->
        NeumorphicDialog(
            title = "Delete Base CV?",
            message = "Remove \"${cvToDelete.title}\" from your vault? Existing tailored variants will remain saved.",
            confirmText = "Delete",
            destructive = true,
            onConfirm = {
                onDeleteCv(cvToDelete)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }

    pendingRename?.let { cvToRename ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { pendingRename = null },
        ) {
            NeumorphicCard(
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(22.dp),
            ) {
                Text(
                    text = "Rename CV",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(14.dp))
                NeumorphicTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = "CV Label",
                    placeholder = "e.g. Senior Android Engineer CV",
                    testTag = "rename_cv_input",
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NeumorphicButton(
                        text = "Cancel",
                        accentStyle = false,
                        onClick = { pendingRename = null },
                        modifier = Modifier.weight(1f),
                    )
                    NeumorphicButton(
                        text = "Save",
                        enabled = renameInput.isNotBlank(),
                        onClick = {
                            onRenameCv(cvToRename, renameInput.trim())
                            pendingRename = null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BaseCvCard(
    cv: BaseCv,
    variantCount: Int,
    onPreview: () -> Unit,
    onTailor: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onViewVariants: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val formattedSize = remember(cv.fileSizeBytes) { formatBytes(cv.fileSizeBytes) }

    NeumorphicCard(
        onClick = onPreview,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cv.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val isOfflineReady = remember(cv.localPdfPath) {
                    cv.localPdfPath.isNotBlank() && File(cv.localPdfPath).exists()
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isOfflineReady) {
                        Icon(
                            imageVector = Icons.Rounded.OfflinePin,
                            contentDescription = "Available offline",
                            tint = palette.success,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = (if (isOfflineReady) "Offline  •  " else "") + "${cv.fileName}  •  ${cv.pageCount} pg  •  $formattedSize",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOfflineReady) palette.success else palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row {
                NeumorphicIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Rename CV",
                    onClick = onRename,
                )
                NeumorphicIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete CV",
                    tint = palette.error,
                    onClick = onDelete,
                )
            }
        }

        if (cv.extractedSummary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = cv.extractedSummary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (cv.detectedSkills.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                cv.detectedSkills.take(5).forEach { skill ->
                    NeumorphicChip(text = skill)
                }
                if (cv.detectedSkills.size > 5) {
                    NeumorphicChip(
                        text = "+${cv.detectedSkills.size - 5}",
                        tint = palette.primary,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeumorphicButton(
                text = "Preview",
                leadingIcon = Icons.Rounded.Visibility,
                accentStyle = false,
                onClick = onPreview,
                modifier = Modifier.weight(1f),
            )
            NeumorphicButton(
                text = "Tailor CV",
                leadingIcon = Icons.Rounded.AutoAwesome,
                accentStyle = true,
                testTag = "tailor_from_cv_button",
                onClick = onTailor,
                modifier = Modifier.weight(1f),
            )
        }

        if (variantCount > 0) {
            Spacer(Modifier.height(10.dp))
            NeumorphicChip(
                text = "$variantCount tailored variant${if (variantCount == 1) "" else "s"} • View",
                selected = true,
                tint = palette.accent,
                containerColor = palette.accentContainer,
                leadingIcon = Icons.Rounded.Layers,
                onClick = onViewVariants,
            )
        }
    }
}

@Composable
private fun EmptyVaultCard(onUploadClick: () -> Unit) {
    val palette = NeumorphicTheme.palette
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.cv_empty_vault_1798145268196)
    } else null

    NeumorphicCard(
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = R.drawable.cv_empty_vault_1798145268196,
                contentDescription = "Empty CV vault 3D illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(22.dp)),
            )
            Text(
                text = "Your vault is empty",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary,
            )
            Text(
                text = "Upload your existing PDF CV to keep it saved and start creating tailored versions for every job you apply to.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            NeumorphicButton(
                text = "Upload Your First PDF",
                leadingIcon = Icons.Rounded.UploadFile,
                onClick = onUploadClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes.toFloat() / (1024f * 1024f))
    }
}
